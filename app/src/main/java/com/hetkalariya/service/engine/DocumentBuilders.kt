package com.hetkalariya.service.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.hetkalariya.service.utils.FileUtils
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ResumeData(
    val fullName: String,
    val title: String,
    val email: String,
    val phone: String,
    val location: String,
    val summary: String,
    val experience: String,
    val education: String,
    val skills: String
)

data class InvoiceItem(
    val description: String,
    val quantity: Double,
    val unitPrice: Double
)

data class InvoiceData(
    val businessName: String,
    val businessAddress: String,
    val clientName: String,
    val clientAddress: String,
    val invoiceNumber: String,
    val date: String,
    val currency: String,
    val taxPercent: Double,
    val items: List<InvoiceItem>,
    val notes: String
)

data class CertificateData(
    val recipientName: String,
    val title: String,
    val reason: String,
    val issuerName: String,
    val date: String,
    val themeName: String = "Royal Blue"
)

data class WordCountStats(
    val words: Int,
    val characters: Int,
    val charactersNoSpaces: Int,
    val sentences: Int,
    val paragraphs: Int,
    val readingMinutes: Int,
    val speakingMinutes: Int,
    val topKeywords: List<Pair<String, Int>>
)

object DocumentBuilders {

    // TEXT TO PDF
    fun textToPdf(
        context: Context,
        title: String,
        body: String,
        fontSize: Float = 12f
    ): File {
        val out = FileUtils.createOutputFile(
            context,
            title.ifBlank { "notes" }.take(24),
            "pdf"
        )
        val lines = body.replace("\r\n", "\n").split("\n")
        OpenXmlConverter.textLinesToPdf(lines, title, out, fontSize)
        return out
    }

    // RESUME MAKER (Modern two-tone Blue & Purple executive PDF)
    fun buildResumePdf(context: Context, data: ResumeData): File {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas: Canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        // Gradient header banner
        val headerPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, pageW.toFloat(), 120f,
                Color.parseColor("#2563EB"),
                Color.parseColor("#7C3AED"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, pageW.toFloat(), 118f, headerPaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0E7FF")
            textSize = 13f
        }
        val contactPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#C7D2FE")
            strokeWidth = 1.5f
        }

        val m = 42f
        canvas.drawText(data.fullName.ifBlank { "Your Name" }, m, 48f, namePaint)
        canvas.drawText(data.title.ifBlank { "Professional Title" }, m, 72f, subPaint)
        val contact = listOf(data.email, data.phone, data.location).filter { it.isNotBlank() }.joinToString("   |   ")
        canvas.drawText(contact, m, 98f, contactPaint)

        var y = 148f
        fun drawSection(heading: String, content: String) {
            if (content.isBlank() || y > pageH - 60f) return
            canvas.drawText(heading.uppercase(Locale.US), m, y, sectionPaint)
            y += 6f
            canvas.drawLine(m, y, pageW - m, y, linePaint)
            y += 18f
            content.lines().forEach { raw ->
                wrap(raw, bodyPaint, pageW - m * 2).forEach { wLine ->
                    if (y < pageH - 36f) {
                        canvas.drawText(wLine, m, y, bodyPaint)
                        y += 15f
                    }
                }
                y += 3f
            }
            y += 12f
        }

        drawSection("Professional Summary", data.summary)
        drawSection("Work Experience", data.experience)
        drawSection("Education", data.education)
        drawSection("Skills & Tools", data.skills)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 8.5f
        }
        canvas.drawText("Created with Hetkalariya Service", m, pageH - 20f, footerPaint)
        pdf.finishPage(page)

        val out = FileUtils.createOutputFile(context, "resume_${data.fullName.ifBlank { "cv" }}", "pdf")
        FileOutputStream(out).use { pdf.writeTo(it) }
        pdf.close()
        return out
    }

    // INVOICE GENERATOR
    fun buildInvoicePdf(context: Context, data: InvoiceData): File {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val m = 40f
        val accentPaint = Paint().apply { color = Color.parseColor("#2563EB") }
        val purplePaint = Paint().apply { color = Color.parseColor("#7C3AED") }
        canvas.drawRect(0f, 0f, pageW.toFloat(), 10f, accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawText("INVOICE", m, 58f, titlePaint)
        canvas.drawText(data.businessName.ifBlank { "Your Business" }, m, 82f, boldPaint)
        var by = 98f
        data.businessAddress.lines().take(3).forEach {
            canvas.drawText(it, m, by, bodyPaint)
            by += 14f
        }

        val rightX = 390f
        canvas.drawText("Invoice #: ${data.invoiceNumber.ifBlank { "INV-001" }}", rightX, 58f, boldPaint)
        canvas.drawText("Date: ${data.date}", rightX, 76f, bodyPaint)

        // Bill To box
        val boxY = 152f
        val cardBg = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val cardBorder = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val billRect = RectF(m, boxY, pageW - m, boxY + 72f)
        canvas.drawRoundRect(billRect, 8f, 8f, cardBg)
        canvas.drawRoundRect(billRect, 8f, 8f, cardBorder)
        canvas.drawText("BILL TO", m + 14f, boxY + 20f, boldPaint)
        canvas.drawText(data.clientName.ifBlank { "Client Name" }, m + 14f, boxY + 38f, boldPaint)
        canvas.drawText(data.clientAddress.replace("\n", ", "), m + 14f, boxY + 54f, bodyPaint)

        // Table Header
        var y = boxY + 98f
        val rowH = 26f
        canvas.drawRect(m, y, pageW - m, y + rowH, accentPaint)
        canvas.drawText("Description", m + 10f, y + 17f, whiteBold)
        canvas.drawText("Qty", 350f, y + 17f, whiteBold)
        canvas.drawText("Price", 410f, y + 17f, whiteBold)
        canvas.drawText("Total", 485f, y + 17f, whiteBold)
        y += rowH

        var subtotal = 0.0
        val stripeBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val borderLine = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.8f }

        data.items.forEachIndexed { idx, item ->
            if (idx % 2 == 1) canvas.drawRect(m, y, pageW - m, y + rowH, stripeBg)
            val lineTotal = item.quantity * item.unitPrice
            subtotal += lineTotal
            canvas.drawText(item.description.take(40), m + 10f, y + 17f, bodyPaint)
            canvas.drawText(String.format(Locale.US, "%.0f", item.quantity), 350f, y + 17f, bodyPaint)
            canvas.drawText(String.format(Locale.US, "%s%.2f", data.currency, item.unitPrice), 410f, y + 17f, bodyPaint)
            canvas.drawText(String.format(Locale.US, "%s%.2f", data.currency, lineTotal), 485f, y + 17f, boldPaint)
            y += rowH
            canvas.drawLine(m, y, pageW - m, y, borderLine)
        }

        // Totals
        val taxAmt = subtotal * (data.taxPercent / 100.0)
        val grandTotal = subtotal + taxAmt
        y += 26f
        canvas.drawText("Subtotal:", 390f, y, bodyPaint)
        canvas.drawText(String.format(Locale.US, "%s%.2f", data.currency, subtotal), 480f, y, bodyPaint)
        y += 18f
        canvas.drawText(String.format(Locale.US, "Tax (%.1f%%):", data.taxPercent), 390f, y, bodyPaint)
        canvas.drawText(String.format(Locale.US, "%s%.2f", data.currency, taxAmt), 480f, y, bodyPaint)
        y += 10f
        canvas.drawRect(380f, y, pageW - m, y + 30f, purplePaint)
        canvas.drawText("TOTAL:", 390f, y + 20f, whiteBold)
        canvas.drawText(String.format(Locale.US, "%s%.2f", data.currency, grandTotal), 475f, y + 20f, whiteBold)

        if (data.notes.isNotBlank()) {
            y += 64f
            canvas.drawText("Notes:", m, y, boldPaint)
            y += 16f
            wrap(data.notes, bodyPaint, pageW - m * 2).forEach {
                canvas.drawText(it, m, y, bodyPaint)
                y += 14f
            }
        }

        pdf.finishPage(page)
        val out = FileUtils.createOutputFile(context, "invoice_${data.invoiceNumber.ifBlank { "bill" }}", "pdf")
        FileOutputStream(out).use { pdf.writeTo(it) }
        pdf.close()
        return out
    }

    // CERTIFICATE GENERATOR (Landscape A4 decorative PDF)
    fun buildCertificatePdf(context: Context, data: CertificateData): File {
        val pdf = PdfDocument()
        val pageW = 842
        val pageH = 595
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.parseColor("#FCFDFF"))

        val primaryColor = when (data.themeName) {
            "Royal Purple" -> Color.parseColor("#6D28D9")
            "Emerald Prestige" -> Color.parseColor("#047857")
            else -> Color.parseColor("#1D4ED8")
        }
        val secondaryColor = when (data.themeName) {
            "Royal Purple" -> Color.parseColor("#D97706")
            "Emerald Prestige" -> Color.parseColor("#0D9488")
            else -> Color.parseColor("#7C3AED")
        }

        val outerBorder = Paint().apply {
            color = primaryColor
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        val innerBorder = Paint().apply {
            color = secondaryColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRect(24f, 24f, pageW - 24f, pageH - 24f, outerBorder)
        canvas.drawRect(38f, 38f, pageW - 38f, pageH - 38f, innerBorder)

        val center = pageW / 2f
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 15f
            textAlign = Paint.Align.CENTER
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 38f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        }
        val reasonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 15f
            textAlign = Paint.Align.CENTER
        }
        val signPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 13f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint().apply { color = Color.parseColor("#64748B"); strokeWidth = 1.2f }

        canvas.drawText(data.title.ifBlank { "CERTIFICATE OF ACHIEVEMENT" }.uppercase(Locale.US), center, 130f, headingPaint)
        canvas.drawText("This certificate is proudly presented to", center, 185f, subPaint)
        canvas.drawText(data.recipientName.ifBlank { "Recipient Name" }, center, 260f, namePaint)
        canvas.drawLine(center - 190f, 276f, center + 190f, 276f, innerBorder)

        var ry = 328f
        wrap(data.reason.ifBlank { "For outstanding dedication and successful completion." }, reasonPaint, 560f).forEach {
            canvas.drawText(it, center, ry, reasonPaint)
            ry += 24f
        }

        // Bottom signature & date
        canvas.drawLine(140f, 470f, 320f, 470f, linePaint)
        canvas.drawText(data.date, 230f, 460f, signPaint)
        canvas.drawText("DATE", 230f, 492f, subPaint)

        canvas.drawLine(pageW - 320f, 470f, pageW - 140f, 470f, linePaint)
        canvas.drawText(data.issuerName.ifBlank { "Hetkalariya Service" }, pageW - 230f, 460f, signPaint)
        canvas.drawText("AUTHORIZED SIGNATURE", pageW - 230f, 492f, subPaint)

        pdf.finishPage(page)
        val out = FileUtils.createOutputFile(context, "certificate_${data.recipientName.ifBlank { "award" }}", "pdf")
        FileOutputStream(out).use { pdf.writeTo(it) }
        pdf.close()
        return out
    }

    // WORD COUNTER
    fun countWords(text: String): WordCountStats {
        val trimmed = text.trim()
        val wordsList = if (trimmed.isEmpty()) emptyList() else trimmed.split(Regex("\\s+"))
        val words = wordsList.size
        val chars = text.length
        val charsNoSpace = text.count { !it.isWhitespace() }
        val sentences = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("[.!?]+")).count { it.isNotBlank() }
        val paragraphs = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\n\\s*\\n+")).count { it.isNotBlank() }
        val readMin = if (words == 0) 0 else ((words + 199) / 200)
        val speakMin = if (words == 0) 0 else ((words + 129) / 130)

        val stopWords = setOf(
            "the", "and", "for", "that", "this", "with", "are", "from", "was", "have",
            "not", "but", "you", "your", "can", "all", "will", "into", "has", "more",
            "its", "they", "their", "about", "which", "when", "what", "there", "been"
        )
        val freq = mutableMapOf<String, Int>()
        wordsList.forEach { raw ->
            val w = raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            if (w.length >= 3 && w !in stopWords) {
                freq[w] = (freq[w] ?: 0) + 1
            }
        }
        val top = freq.entries.sortedByDescending { it.value }.take(6).map { it.key to it.value }
        return WordCountStats(words, chars, charsNoSpace, sentences, paragraphs, readMin, speakMin, top)
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("")
        val words = text.split(Regex("\\s+"))
        val out = mutableListOf<String>()
        var cur = ""
        for (w in words) {
            val cand = if (cur.isEmpty()) w else "$cur $w"
            if (paint.measureText(cand) <= maxWidth) cur = cand
            else {
                if (cur.isNotEmpty()) out.add(cur)
                cur = w
            }
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }
}
