package com.hetkalariya.service.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.hetkalariya.service.utils.FileUtils
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ln

data class SummaryResult(
    val title: String,
    val summaryParagraph: String,
    val keyBullets: List<String>,
    val originalWordCount: Int,
    val summaryWordCount: Int,
    val savedPercent: Int
)

data class QaAnswer(
    val question: String,
    val answer: String,
    val citations: List<String>
)

data class TranslationLanguage(
    val name: String,
    val code: String
)

object AiAndOcrEngine {

    val supportedLanguages: List<TranslationLanguage> = listOf(
        TranslationLanguage("Hindi", TranslateLanguage.HINDI),
        TranslationLanguage("Gujarati", TranslateLanguage.GUJARATI),
        TranslationLanguage("Spanish", TranslateLanguage.SPANISH),
        TranslationLanguage("French", TranslateLanguage.FRENCH),
        TranslationLanguage("German", TranslateLanguage.GERMAN),
        TranslationLanguage("Portuguese", TranslateLanguage.PORTUGUESE),
        TranslationLanguage("Arabic", TranslateLanguage.ARABIC),
        TranslationLanguage("Russian", TranslateLanguage.RUSSIAN),
        TranslationLanguage("Japanese", TranslateLanguage.JAPANESE),
        TranslationLanguage("Chinese", TranslateLanguage.CHINESE),
        TranslationLanguage("Korean", TranslateLanguage.KOREAN),
        TranslationLanguage("English", TranslateLanguage.ENGLISH)
    )

    private val stopWords = setOf(
        "the", "and", "for", "that", "this", "with", "are", "from", "was", "were",
        "have", "has", "had", "not", "but", "you", "your", "can", "all", "will",
        "into", "more", "its", "they", "their", "about", "which", "when", "what",
        "there", "been", "also", "other", "than", "then", "them", "these", "those",
        "could", "would", "should", "such", "only", "very", "just", "some", "may"
    )

    // ==================== OFFLINE ON-DEVICE OCR (ML KIT) ====================
    suspend fun recognizeTextFromBitmap(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text)
                    recognizer.close()
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                    recognizer.close()
                }
        }

    suspend fun runOcrOnUri(
        context: Context,
        uri: Uri,
        onProgress: (Float, String) -> Unit
    ): String {
        val info = FileUtils.getFileInfo(context, uri)
        return if (info.mimeType == "application/pdf" || info.name.lowercase().endsWith(".pdf")) {
            val temp = FileUtils.copyUriToTempFile(context, uri, "ocrpdf")
            try {
                val sb = StringBuilder()
                ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount.coerceAtMost(20)
                        for (i in 0 until count) {
                            onProgress((i + 1).toFloat() / count, "Running OCR on page ${i + 1} of $count...")
                            renderer.openPage(i).use { page ->
                                val bmp = Bitmap.createBitmap(
                                    (page.width * 2).coerceAtMost(2000),
                                    (page.height * 2).coerceAtMost(2600),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val pageText = recognizeTextFromBitmap(bmp)
                                bmp.recycle()
                                sb.append("=== Page ${i + 1} ===\n").append(pageText.trim()).append("\n\n")
                            }
                        }
                    }
                }
                onProgress(1f, "OCR complete!")
                sb.toString().trim()
            } finally {
                temp.delete()
            }
        } else {
            onProgress(0.35f, "Scanning image text...")
            val bmp = ImageProcessor.loadOrientedBitmap(context, uri, 2200)
            val text = try {
                recognizeTextFromBitmap(bmp)
            } finally {
                bmp.recycle()
            }
            onProgress(1f, "Text recognized!")
            text.trim()
        }
    }

    // ==================== OFFLINE EXTRACTION SUMMARIZER ====================
    fun summarizeText(fullText: String, maxSentences: Int = 5, title: String = "Document Summary"): SummaryResult {
        val cleaned = fullText.replace(Regex("\\s+"), " ").trim()
        val origWords = if (cleaned.isEmpty()) 0 else cleaned.split(' ').size
        if (origWords == 0) {
            return SummaryResult(title, "No readable text found in this document.", emptyList(), 0, 0, 0)
        }

        val sentences = cleaned.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length >= 25 && it.split(' ').size >= 5 }

        if (sentences.isEmpty()) {
            return SummaryResult(title, cleaned.take(500), listOf(cleaned.take(200)), origWords, origWords, 0)
        }

        // Compute TF-IDF inspired importance score
        val wordFreq = mutableMapOf<String, Int>()
        val sentenceWords = sentences.map { tokenize(it) }
        sentenceWords.forEach { tokens ->
            tokens.forEach { t -> wordFreq[t] = (wordFreq[t] ?: 0) + 1 }
        }
        val maxFreq = (wordFreq.values.maxOrNull() ?: 1).toFloat()

        val scored = sentences.mapIndexed { idx, sentence ->
            val tokens = sentenceWords[idx]
            if (tokens.isEmpty()) {
                Triple(idx, sentence, 0f)
            } else {
                var score = tokens.sumOf { (wordFreq[it] ?: 0).toDouble() / maxFreq }.toFloat() / tokens.size
                // Slight position boost for opening sentences (lead bias)
                if (idx == 0) score *= 1.3f
                else if (idx < 3) score *= 1.15f
                // Penalize excessively long sentences
                if (tokens.size > 45) score *= 0.8f
                Triple(idx, sentence, score)
            }
        }

        val topPicked = scored
            .sortedByDescending { it.third }
            .take(maxSentences.coerceIn(2, 12))
            .sortedBy { it.first }
            .map { it.second }

        val summaryParagraph = topPicked.joinToString(" ")
        val summaryWords = summaryParagraph.split(Regex("\\s+")).size
        val saved = if (origWords > 0) (((origWords - summaryWords) * 100f) / origWords).toInt().coerceIn(0, 99) else 0

        return SummaryResult(
            title = title,
            summaryParagraph = summaryParagraph,
            keyBullets = topPicked,
            originalWordCount = origWords,
            summaryWordCount = summaryWords,
            savedPercent = saved
        )
    }

    // ==================== OFFLINE BM25 QUESTION ANSWERING ====================
    fun answerQuestion(question: String, pages: List<String>): QaAnswer {
        val qTokens = tokenize(question)
        if (qTokens.isEmpty()) {
            return QaAnswer(question, "Please ask a more specific question with key terms from the PDF.", emptyList())
        }

        data class Passage(val pageNum: Int, val text: String, val tokens: List<String>)
        val passages = mutableListOf<Passage>()
        pages.forEachIndexed { idx, pageText ->
            pageText.replace(Regex("\\s+"), " ").trim()
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.length > 20 }
                .forEach { sentence ->
                    passages.add(Passage(idx + 1, sentence, tokenize(sentence)))
                }
        }

        if (passages.isEmpty()) {
            return QaAnswer(question, "This PDF does not contain searchable text. Try running OCR first.", emptyList())
        }

        val avgLen = passages.map { it.tokens.size }.average().coerceAtLeast(1.0)
        val nDocs = passages.size.toDouble()
        val df = mutableMapOf<String, Int>()
        qTokens.toSet().forEach { term ->
            df[term] = passages.count { p -> p.tokens.contains(term) }
        }

        val k1 = 1.5
        val b = 0.75
        val ranked = passages.map { p ->
            var score = 0.0
            for (term in qTokens) {
                val tf = p.tokens.count { it == term }
                if (tf == 0) continue
                val docFreq = df[term] ?: 1
                val idf = ln(((nDocs - docFreq + 0.5) / (docFreq + 0.5)) + 1.0)
                val denom = tf + k1 * (1.0 - b + b * (p.tokens.size / avgLen))
                score += idf * ((tf * (k1 + 1.0)) / denom)
            }
            p to score
        }.filter { it.second > 0.0 }
            .sortedByDescending { it.second }
            .take(3)

        if (ranked.isEmpty()) {
            return QaAnswer(
                question,
                "No direct match found for \"$question\" in the document text. Try rephrasing with keywords from the file.",
                emptyList()
            )
        }

        val answerText = ranked.joinToString(" ") { it.first.text }
        val citations = ranked.map { "Page ${it.first.pageNum}" }.distinct()
        return QaAnswer(question, answerText, citations)
    }

    // ==================== ON-DEVICE TRANSLATION (ML KIT) ====================
    suspend fun translateText(
        text: String,
        targetLangCode: String,
        onProgress: (Float, String) -> Unit
    ): String {
        val sample = text.trim().take(4500)
        if (sample.isEmpty()) throw IllegalArgumentException("No text found to translate.")
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(targetLangCode)
            .build()
        val translator = Translation.getClient(options)
        try {
            onProgress(0.25f, "Preparing offline language model...")
            val conditions = DownloadConditions.Builder().build()
            suspendCancellableCoroutine<Unit> { cont ->
                translator.downloadModelIfNeeded(conditions)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                    .addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
            }
            val chunks = sample.split(Regex("\\n+")).filter { it.isNotBlank() }
            val out = StringBuilder()
            chunks.forEachIndexed { idx, chunk ->
                onProgress(
                    0.35f + 0.6f * ((idx + 1).toFloat() / chunks.size.coerceAtLeast(1)),
                    "Translating paragraph ${idx + 1} of ${chunks.size}..."
                )
                val translated = suspendCancellableCoroutine<String> { cont ->
                    translator.translate(chunk)
                        .addOnSuccessListener { res -> if (cont.isActive) cont.resume(res) }
                        .addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
                }
                out.append(translated).append("\n\n")
            }
            onProgress(1f, "Translation complete!")
            return out.toString().trim()
        } finally {
            translator.close()
        }
    }

    fun exportRowsToCsv(context: Context, rows: List<List<String>>, prefix: String = "tables"): File {
        val out = FileUtils.createOutputFile(context, prefix, "csv")
        val content = rows.joinToString("\n") { row ->
            row.joinToString(",") { cell ->
                val escaped = cell.replace("\"", "\"\"")
                if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) "\"$escaped\"" else escaped
            }
        }
        out.writeText(content, Charsets.UTF_8)
        return out
    }

    private fun tokenize(text: String): List<String> {
        return text.lowercase(Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in stopWords }
    }
}
