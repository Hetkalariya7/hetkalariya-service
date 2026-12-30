package com.hetkalariya.service.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hetkalariya.service.engine.*
import com.hetkalariya.service.model.DocTool
import com.hetkalariya.service.model.ToolInputType
import com.hetkalariya.service.ui.components.*
import com.hetkalariya.service.ui.theme.AccentEmerald
import com.hetkalariya.service.ui.theme.AccentRose
import com.hetkalariya.service.ui.theme.BrandBlue
import com.hetkalariya.service.ui.theme.BrandPurple
import com.hetkalariya.service.utils.FileUtils
import com.hetkalariya.service.utils.SelectedFileInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolWorkspaceScreen(
    tool: DocTool,
    defaultQuality: Int,
    autoSaveDownloads: Boolean,
    initialUris: List<Uri> = emptyList(),
    onBack: () -> Unit,
    onOutputSaved: (toolId: String, toolName: String, file: File, mimeType: String) -> Unit,
    onPreviewFile: (File, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Selected files state
    var selectedFiles by remember {
        mutableStateOf(
            initialUris.mapNotNull { uri ->
                try { FileUtils.getFileInfo(context, uri) } catch (_: Exception) { null }
            }
        )
    }
    var secondPdf by remember { mutableStateOf<SelectedFileInfo?>(null) }
    var detectedPageCount by remember { mutableIntStateOf(0) }

    // Execution state
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusMessage by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var outputMime by remember { mutableStateOf("application/pdf") }

    // Rich interactive outputs
    var extractedTextResult by remember { mutableStateOf<String?>(null) }
    var summaryResult by remember { mutableStateOf<SummaryResult?>(null) }
    var compareResult by remember { mutableStateOf<PdfCompareResult?>(null) }
    var tableRowsResult by remember { mutableStateOf<List<List<String>>?>(null) }
    var qaHistory by remember { mutableStateOf<List<QaAnswer>>(emptyList()) }
    var pdfPagesCache by remember { mutableStateOf<List<String>>(emptyList()) }

    // Tool-specific options
    var pageRangeSpec by remember { mutableStateOf("") }
    var splitEachPage by remember { mutableStateOf(false) }
    var compressionQuality by remember { mutableFloatStateOf(defaultQuality.toFloat()) }
    var rotateDegrees by remember { mutableIntStateOf(90) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var resizeW by remember { mutableStateOf("1080") }
    var resizeH by remember { mutableStateOf("1080") }
    var cropLeft by remember { mutableFloatStateOf(0.05f) }
    var cropTop by remember { mutableFloatStateOf(0.05f) }
    var cropRight by remember { mutableFloatStateOf(0.95f) }
    var cropBottom by remember { mutableFloatStateOf(0.95f) }
    var pdfCropMargin by remember { mutableFloatStateOf(8f) }
    var pageNumPosition by remember { mutableStateOf("bottom_center") }
    var watermarkText by remember { mutableStateOf("CONFIDENTIAL") }
    var watermarkOpacity by remember { mutableFloatStateOf(0.28f) }
    var signaturePageTarget by remember { mutableStateOf("last") }
    val signatureController = remember { SignaturePadController() }
    var editText by remember { mutableStateOf("") }
    var editPageNum by remember { mutableStateOf("1") }
    var editX by remember { mutableFloatStateOf(0.1f) }
    var editY by remember { mutableFloatStateOf(0.15f) }
    var passwordText by remember { mutableStateOf("") }
    var redactPageNum by remember { mutableStateOf("1") }
    var redactTop by remember { mutableFloatStateOf(0.2f) }
    var redactBottom by remember { mutableFloatStateOf(0.32f) }
    var redactLeft by remember { mutableFloatStateOf(0.08f) }
    var redactRight by remember { mutableFloatStateOf(0.85f) }
    var scanFilter by remember { mutableStateOf(ScanFilter.ENHANCED) }
    var summarySentences by remember { mutableFloatStateOf(5f) }
    var selectedLang by remember { mutableStateOf(AiAndOcrEngine.supportedLanguages.first()) }
    var questionInput by remember { mutableStateOf("") }

    // Form builders state
    var textDocTitle by remember { mutableStateOf("My Notes") }
    var textDocBody by remember { mutableStateOf("") }
    var wordCountInput by remember { mutableStateOf("") }

    // Resume builder
    var resName by remember { mutableStateOf("") }
    var resTitle by remember { mutableStateOf("") }
    var resEmail by remember { mutableStateOf("") }
    var resPhone by remember { mutableStateOf("") }
    var resLocation by remember { mutableStateOf("") }
    var resSummary by remember { mutableStateOf("") }
    var resExperience by remember { mutableStateOf("") }
    var resEducation by remember { mutableStateOf("") }
    var resSkills by remember { mutableStateOf("") }

    // Invoice builder
    var invBiz by remember { mutableStateOf("") }
    var invBizAddr by remember { mutableStateOf("") }
    var invClient by remember { mutableStateOf("") }
    var invClientAddr by remember { mutableStateOf("") }
    var invNumber by remember { mutableStateOf("INV-1001") }
    var invCurrency by remember { mutableStateOf("₹") }
    var invTax by remember { mutableStateOf("18") }
    var invNotes by remember { mutableStateOf("Thank you for your business!") }
    var invItems by remember {
        mutableStateOf(
            listOf(
                InvoiceItem("Service / Product", 1.0, 500.0)
            )
        )
    }

    // Certificate builder
    var certRecipient by remember { mutableStateOf("") }
    var certTitle by remember { mutableStateOf("Certificate of Achievement") }
    var certReason by remember { mutableStateOf("For successfully completing the training program with excellence.") }
    var certIssuer by remember { mutableStateOf("Hetkalariya Service") }
    var certTheme by remember { mutableStateOf("Royal Blue") }
    val todayDate = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }

    // Update page count when first PDF changes
    LaunchedEffect(selectedFiles.firstOrNull()?.uri) {
        val first = selectedFiles.firstOrNull()
        if (first != null && (first.mimeType == "application/pdf" || first.name.lowercase().endsWith(".pdf"))) {
            val count = withContext(Dispatchers.IO) { PdfProcessor.getPageCount(context, first.uri) }
            detectedPageCount = count
            if (tool.id == "organize_pdf" && pageRangeSpec.isBlank() && count > 0) {
                pageRangeSpec = (1..count).joinToString(", ")
            }
            if (tool.id == "word_counter") {
                val pages = withContext(Dispatchers.IO) {
                    try { PdfProcessor.extractTextByPage(context, first.uri) } catch (_: Exception) { emptyList() }
                }
                wordCountInput = pages.joinToString("\n\n")
            }
        } else if (first != null && tool.id == "word_counter") {
            val text = withContext(Dispatchers.IO) {
                val tmp = FileUtils.copyUriToTempFile(context, first.uri, "wc")
                try {
                    if (first.name.lowercase().endsWith(".docx")) {
                        OpenXmlConverter.extractTextFromDocx(tmp).joinToString("\n")
                    } else {
                        tmp.readText()
                    }
                } finally {
                    tmp.delete()
                }
            }
            wordCountInput = text
        }
    }

    // File pickers
    val multiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedFiles = selectedFiles + uris.map { FileUtils.getFileInfo(context, it) }
            errorMessage = null
        }
    }

    val singlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedFiles = listOf(FileUtils.getFileInfo(context, uri))
            errorMessage = null
            outputFile = null
            extractedTextResult = null
            summaryResult = null
            compareResult = null
            tableRowsResult = null
            qaHistory = emptyList()
            pdfPagesCache = emptyList()
        }
    }

    val secondPdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            secondPdf = FileUtils.getFileInfo(context, uri)
            errorMessage = null
        }
    }

    // Camera capture for Document Scanner
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            selectedFiles = selectedFiles + FileUtils.getFileInfo(context, uri)
        }
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = FileUtils.createCameraCaptureFile(context)
            val uri = FileUtils.getContentUri(context, file)
            pendingCameraFile = file
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            Toast.makeText(context, "Camera permission needed to scan documents.", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchPicker() {
        val mimes = tool.acceptedMimeTypes.ifEmpty { listOf("*/*") }.toTypedArray()
        when (tool.inputType) {
            ToolInputType.PDF_MULTI, ToolInputType.IMAGE_MULTI -> multiPicker.launch(mimes)
            else -> singlePicker.launch(mimes)
        }
    }

    fun saveAndRecord(file: File, mime: String) {
        outputFile = file
        outputMime = mime
        onOutputSaved(tool.id, tool.name, file, mime)
        if (autoSaveDownloads) {
            FileUtils.saveToDownloads(context, file, mime)
        }
    }

    fun copyTextToClipboard(text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(tool.name, text))
        Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
    }

    fun executeTool() {
        scope.launch {
            errorMessage = null
            isProcessing = true
            progress = 0.08f
            statusMessage = "Starting ${tool.name}..."
            try {
                val onProg: (Float, String) -> Unit = { p, msg ->
                    progress = p
                    statusMessage = msg
                }

                when (tool.id) {
                    // ==================== PDF TOOLS ====================
                    "merge_pdf" -> {
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.mergePdfs(context, selectedFiles.map { it.uri }, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "split_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.splitPdf(context, first.uri, pageRangeSpec, splitEachPage, onProg)
                        }
                        saveAndRecord(file, if (splitEachPage) "application/zip" else "application/pdf")
                    }
                    "compress_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.compressPdf(context, first.uri, compressionQuality.toInt(), 1.35f, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "pdf_to_word" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.pdfToWord(context, first.uri, onProg)
                        }
                        saveAndRecord(file, FileUtils.mimeTypeForExtension("docx"))
                    }
                    "word_to_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a .docx or .txt file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.wordToPdf(context, first.uri, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "pdf_to_excel" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.pdfToExcel(context, first.uri, onProg)
                        }
                        saveAndRecord(file, FileUtils.mimeTypeForExtension("xlsx"))
                    }
                    "excel_to_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select an .xlsx or .csv file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.excelToPdf(context, first.uri, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "pdf_to_ppt" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.pdfToPpt(context, first.uri, onProg)
                        }
                        saveAndRecord(file, FileUtils.mimeTypeForExtension("pptx"))
                    }
                    "ppt_to_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a .pptx file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.pptToPdf(context, first.uri, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "pdf_to_jpg" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.pdfToImages(context, first.uri, "jpg", onProg)
                        }
                        saveAndRecord(file, FileUtils.mimeTypeForExtension(file.extension))
                    }
                    "pdf_to_png" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.pdfToImages(context, first.uri, "png", onProg)
                        }
                        saveAndRecord(file, FileUtils.mimeTypeForExtension(file.extension))
                    }
                    "jpg_to_pdf", "png_to_pdf", "image_to_pdf" -> {
                        if (selectedFiles.isEmpty()) error("Select one or more images first.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.imagesToPdf(context, selectedFiles.map { it.uri }, 18, ScanFilter.ORIGINAL, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "rotate_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.rotatePdf(context, first.uri, rotateDegrees, pageRangeSpec, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "organize_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.organizePdf(context, first.uri, pageRangeSpec, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "remove_pdf_pages" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.removePages(context, first.uri, pageRangeSpec, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "extract_pdf_pages" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.extractPages(context, first.uri, pageRangeSpec, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "add_page_numbers" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.addPageNumbers(context, first.uri, pageNumPosition, "Page {n} of {total}", onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "add_watermark" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.addWatermark(context, first.uri, watermarkText, watermarkOpacity, 44f, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "add_signature" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        if (signatureController.isEmpty()) error("Please draw your signature first.")
                        val sigBmp = signatureController.exportBitmap()
                        val file = withContext(Dispatchers.IO) {
                            try {
                                PdfProcessor.addSignature(context, first.uri, sigBmp, signaturePageTarget, onProg)
                            } finally {
                                sigBmp.recycle()
                            }
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "edit_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.editPdfAddText(
                                context,
                                first.uri,
                                editPageNum.toIntOrNull() ?: 1,
                                editText,
                                editX,
                                editY,
                                16f,
                                onProg
                            )
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "crop_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.cropPdf(context, first.uri, pdfCropMargin, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "repair_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.repairPdf(context, first.uri, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "protect_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.protectPdf(context, first.uri, passwordText, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "unlock_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.unlockPdf(context, first.uri, passwordText, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "redact_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val file = withContext(Dispatchers.IO) {
                            PdfProcessor.redactPdf(
                                context,
                                first.uri,
                                redactPageNum.toIntOrNull() ?: 1,
                                redactLeft,
                                redactTop,
                                redactRight,
                                redactBottom,
                                onProg
                            )
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "compare_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select Document A.")
                        val second = secondPdf ?: error("Select Document B.")
                        val res = withContext(Dispatchers.IO) {
                            PdfProcessor.comparePdfs(context, first.uri, second.uri, onProg)
                        }
                        compareResult = res
                        saveAndRecord(res.reportFile, "application/pdf")
                    }

                    // ==================== IMAGE TOOLS ====================
                    "compress_image" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select an image first.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.compressImage(context, first.uri, compressionQuality.toInt(), 2200, onProg)
                        }
                        saveAndRecord(file, "image/jpeg")
                    }
                    "resize_image" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select an image first.")
                        val w = resizeW.toIntOrNull() ?: error("Enter a valid width.")
                        val h = resizeH.toIntOrNull() ?: error("Enter a valid height.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.resizeImage(context, first.uri, w, h, 92, onProg)
                        }
                        saveAndRecord(file, "image/jpeg")
                    }
                    "crop_image" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select an image first.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.cropImage(context, first.uri, cropLeft, cropTop, cropRight, cropBottom, onProg)
                        }
                        saveAndRecord(file, "image/png")
                    }
                    "jpg_to_png" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a JPG image first.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.convertFormat(context, first.uri, "png", 100, onProg)
                        }
                        saveAndRecord(file, "image/png")
                    }
                    "png_to_jpg", "webp_to_jpg" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select an image first.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.convertFormat(context, first.uri, "jpg", compressionQuality.toInt(), onProg)
                        }
                        saveAndRecord(file, "image/jpeg")
                    }
                    "rotate_image" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select an image first.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.rotateAndFlipImage(context, first.uri, rotateDegrees.toFloat(), flipH, flipV, onProg)
                        }
                        saveAndRecord(file, "image/png")
                    }

                    // ==================== DOCUMENT TOOLS ====================
                    "document_scanner" -> {
                        if (selectedFiles.isEmpty()) error("Capture or pick at least one page.")
                        val file = withContext(Dispatchers.IO) {
                            ImageProcessor.imagesToPdf(context, selectedFiles.map { it.uri }, 10, scanFilter, onProg)
                        }
                        saveAndRecord(file, "application/pdf")
                    }
                    "ocr", "image_to_text" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select an image or PDF first.")
                        val text = AiAndOcrEngine.runOcrOnUri(context, first.uri, onProg)
                        extractedTextResult = text.ifBlank { "(No text detected)" }
                        val txtFile = withContext(Dispatchers.IO) {
                            val out = FileUtils.createOutputFile(context, "ocr_text", "txt")
                            out.writeText(extractedTextResult ?: "", Charsets.UTF_8)
                            out
                        }
                        saveAndRecord(txtFile, "text/plain")
                    }
                    "text_to_pdf" -> {
                        if (textDocBody.isBlank()) error("Enter some text first.")
                        onProg(0.6f, "Generating PDF...")
                        val file = withContext(Dispatchers.IO) {
                            DocumentBuilders.textToPdf(context, textDocTitle, textDocBody, 12f)
                        }
                        onProg(1f, "Done!")
                        saveAndRecord(file, "application/pdf")
                    }
                    "resume_maker" -> {
                        if (resName.isBlank()) error("Enter your full name.")
                        onProg(0.6f, "Designing PDF resume...")
                        val file = withContext(Dispatchers.IO) {
                            DocumentBuilders.buildResumePdf(
                                context,
                                ResumeData(resName, resTitle, resEmail, resPhone, resLocation, resSummary, resExperience, resEducation, resSkills)
                            )
                        }
                        onProg(1f, "Resume ready!")
                        saveAndRecord(file, "application/pdf")
                    }
                    "invoice_generator" -> {
                        if (invItems.isEmpty()) error("Add at least one line item.")
                        onProg(0.6f, "Generating PDF invoice...")
                        val file = withContext(Dispatchers.IO) {
                            DocumentBuilders.buildInvoicePdf(
                                context,
                                InvoiceData(
                                    invBiz, invBizAddr, invClient, invClientAddr, invNumber,
                                    todayDate, invCurrency, invTax.toDoubleOrNull() ?: 0.0, invItems, invNotes
                                )
                            )
                        }
                        onProg(1f, "Invoice ready!")
                        saveAndRecord(file, "application/pdf")
                    }
                    "certificate_generator" -> {
                        if (certRecipient.isBlank()) error("Enter recipient name.")
                        onProg(0.6f, "Creating certificate PDF...")
                        val file = withContext(Dispatchers.IO) {
                            DocumentBuilders.buildCertificatePdf(
                                context,
                                CertificateData(certRecipient, certTitle, certReason, certIssuer, todayDate, certTheme)
                            )
                        }
                        onProg(1f, "Certificate ready!")
                        saveAndRecord(file, "application/pdf")
                    }

                    // ==================== AI TOOLS ====================
                    "pdf_summarizer" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val pages = withContext(Dispatchers.IO) {
                            PdfProcessor.extractTextByPage(context, first.uri) { p, msg -> onProg(p * 0.75f, msg) }
                        }
                        onProg(0.9f, "Running offline extractive summarizer...")
                        val summary = withContext(Dispatchers.IO) {
                            AiAndOcrEngine.summarizeText(pages.joinToString("\n"), summarySentences.toInt(), first.name)
                        }
                        summaryResult = summary
                        val summaryPdf = withContext(Dispatchers.IO) {
                            DocumentBuilders.textToPdf(
                                context,
                                "Summary: ${first.name.substringBeforeLast('.')}",
                                summary.keyBullets.joinToString("\n\n") { "• $it" },
                                12f
                            )
                        }
                        onProg(1f, "Summary ready!")
                        saveAndRecord(summaryPdf, "application/pdf")
                    }
                    "pdf_translator" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val pages = withContext(Dispatchers.IO) {
                            PdfProcessor.extractTextByPage(context, first.uri) { p, msg -> onProg(p * 0.3f, msg) }
                        }
                        val full = pages.joinToString("\n\n")
                        val translated = AiAndOcrEngine.translateText(full, selectedLang.code) { p, msg ->
                            onProg(0.3f + p * 0.65f, msg)
                        }
                        extractedTextResult = translated
                        val txtOut = withContext(Dispatchers.IO) {
                            val out = FileUtils.createOutputFile(context, "translated_${selectedLang.name.lowercase()}", "txt")
                            out.writeText(translated, Charsets.UTF_8)
                            out
                        }
                        onProg(1f, "Translated!")
                        saveAndRecord(txtOut, "text/plain")
                    }
                    "ask_pdf" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        if (pdfPagesCache.isEmpty()) {
                            pdfPagesCache = withContext(Dispatchers.IO) {
                                PdfProcessor.extractTextByPage(context, first.uri, onProg)
                            }
                        }
                        if (questionInput.isBlank()) error("Type a question about the PDF.")
                        val ans = withContext(Dispatchers.IO) {
                            AiAndOcrEngine.answerQuestion(questionInput, pdfPagesCache)
                        }
                        qaHistory = qaHistory + ans
                        questionInput = ""
                        onProg(1f, "Answer found!")
                    }
                    "extract_tables" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val rows = withContext(Dispatchers.IO) {
                            PdfProcessor.extractTables(context, first.uri, onProg)
                        }
                        tableRowsResult = rows
                        val xlsx = withContext(Dispatchers.IO) {
                            val out = FileUtils.createOutputFile(context, "extracted_tables", "xlsx")
                            OpenXmlConverter.createXlsx(
                                if (rows.isEmpty()) listOf(listOf("No table detected")) else rows,
                                out,
                                "Tables"
                            )
                            out
                        }
                        saveAndRecord(xlsx, FileUtils.mimeTypeForExtension("xlsx"))
                    }
                    "extract_text" -> {
                        val first = selectedFiles.firstOrNull() ?: error("Select a PDF file first.")
                        val pages = withContext(Dispatchers.IO) {
                            PdfProcessor.extractTextByPage(context, first.uri, onProg)
                        }
                        val combined = pages.mapIndexed { i, t -> "=== Page ${i + 1} ===\n$t" }.joinToString("\n\n")
                        extractedTextResult = combined
                        val out = withContext(Dispatchers.IO) {
                            val f = FileUtils.createOutputFile(context, "extracted_text", "txt")
                            f.writeText(combined, Charsets.UTF_8)
                            f
                        }
                        saveAndRecord(out, "text/plain")
                    }
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Operation failed. Please check your input file and try again."
            } finally {
                isProcessing = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tool.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tool.icon, null, tint = tool.accent, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(tool.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tool.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Description pill
            item {
                Text(
                    tool.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ==================== FILE SELECTOR CARD ====================
            if (tool.inputType != ToolInputType.FORM_BUILDER) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { launchPicker() },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            tool.inputType == ToolInputType.PDF_MULTI -> "Add PDFs"
                                            tool.inputType == ToolInputType.IMAGE_MULTI -> "Add Images"
                                            tool.inputType == ToolInputType.PDF_COMPARE_TWO -> "Select PDF A"
                                            else -> "Select File"
                                        }
                                    )
                                }
                                if (tool.id == "document_scanner") {
                                    FilledTonalButton(
                                        onClick = {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                val file = FileUtils.createCameraCaptureFile(context)
                                                val uri = FileUtils.getContentUri(context, file)
                                                pendingCameraFile = file
                                                pendingCameraUri = uri
                                                cameraLauncher.launch(uri)
                                            } else {
                                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Camera")
                                    }
                                }
                            }

                            if (tool.inputType == ToolInputType.PDF_COMPARE_TWO) {
                                OutlinedButton(
                                    onClick = { secondPdfPicker.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(secondPdf?.name ?: "Select PDF B")
                                }
                            }

                            selectedFiles.forEachIndexed { idx, info ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.InsertDriveFile, null, tint = tool.accent, modifier = Modifier.size(18.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(info.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val meta = buildString {
                                                append(FileUtils.formatFileSize(info.sizeBytes))
                                                if (idx == 0 && detectedPageCount > 0) append(" • $detectedPageCount pages")
                                            }
                                            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(
                                            onClick = { selectedFiles = selectedFiles.filterIndexed { i, _ -> i != idx } },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, "Remove", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==================== TOOL-SPECIFIC CONTROLS ====================
            item {
                when (tool.id) {
                    "split_pdf" -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Split every page into separate PDFs (ZIP)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Switch(checked = splitEachPage, onCheckedChange = { splitEachPage = it })
                                }
                                if (!splitEachPage) {
                                    OutlinedTextField(
                                        value = pageRangeSpec,
                                        onValueChange = { pageRangeSpec = it },
                                        label = { Text("Pages to extract (e.g. 1-3, 5)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                }
                            }
                        }
                    }
                    "compress_pdf", "compress_image", "png_to_jpg", "webp_to_jpg" -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Output Quality", style = MaterialTheme.typography.titleSmall)
                                    Text("${compressionQuality.toInt()}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(value = compressionQuality, onValueChange = { compressionQuality = it }, valueRange = 25f..95f)
                                Text("Lower quality produces a smaller file size.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    "rotate_pdf" -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Rotation Angle", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(90, 180, 270).forEach { deg ->
                                        FilterChip(selected = rotateDegrees == deg, onClick = { rotateDegrees = deg }, label = { Text("${deg}°") })
                                    }
                                }
                                OutlinedTextField(
                                    value = pageRangeSpec,
                                    onValueChange = { pageRangeSpec = it },
                                    label = { Text("Pages (blank = all pages)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                        }
                    }
                    "organize_pdf", "remove_pdf_pages", "extract_pdf_pages" -> {
                        OutlinedTextField(
                            value = pageRangeSpec,
                            onValueChange = { pageRangeSpec = it },
                            label = {
                                Text(
                                    when (tool.id) {
                                        "organize_pdf" -> "New page order (e.g. 3, 1, 2)"
                                        "remove_pdf_pages" -> "Pages to remove (e.g. 2, 4-5)"
                                        else -> "Pages to extract (e.g. 1-3, 5)"
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    "add_page_numbers" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("bottom_center" to "Bottom Center", "bottom_right" to "Bottom Right", "bottom_left" to "Bottom Left", "top_center" to "Top Center").forEach { (id, label) ->
                                FilterChip(selected = pageNumPosition == id, onClick = { pageNumPosition = id }, label = { Text(label) })
                            }
                        }
                    }
                    "add_watermark" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = watermarkText, onValueChange = { watermarkText = it }, label = { Text("Watermark text") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Opacity")
                                Text("${(watermarkOpacity * 100).toInt()}%", fontWeight = FontWeight.Bold)
                            }
                            Slider(value = watermarkOpacity, onValueChange = { watermarkOpacity = it }, valueRange = 0.1f..0.8f)
                        }
                    }
                    "add_signature" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Draw your signature", style = MaterialTheme.typography.titleSmall)
                            SignaturePad(controller = signatureController)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("last" to "Last Page", "first" to "First Page", "all" to "All Pages").forEach { (v, l) ->
                                    FilterChip(selected = signaturePageTarget == v, onClick = { signaturePageTarget = v }, label = { Text(l) })
                                }
                            }
                        }
                    }
                    "edit_pdf" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = editText, onValueChange = { editText = it }, label = { Text("Text to add onto page") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = editPageNum, onValueChange = { editPageNum = it }, label = { Text("Page number") }, singleLine = true)
                            Text("Horizontal Position: ${(editX * 100).toInt()}%")
                            Slider(value = editX, onValueChange = { editX = it }, valueRange = 0.05f..0.8f)
                            Text("Vertical Position (from top): ${(editY * 100).toInt()}%")
                            Slider(value = editY, onValueChange = { editY = it }, valueRange = 0.05f..0.9f)
                        }
                    }
                    "crop_pdf" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Trim Margins from All Sides")
                                Text("${pdfCropMargin.toInt()}%", fontWeight = FontWeight.Bold)
                            }
                            Slider(value = pdfCropMargin, onValueChange = { pdfCropMargin = it }, valueRange = 2f..30f)
                        }
                    }
                    "protect_pdf", "unlock_pdf" -> {
                        OutlinedTextField(
                            value = passwordText,
                            onValueChange = { passwordText = it },
                            label = { Text(if (tool.id == "protect_pdf") "Set encryption password" else "Current PDF password") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    "redact_pdf" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = redactPageNum, onValueChange = { redactPageNum = it }, label = { Text("Page number") }, singleLine = true)
                            Text("Top: ${(redactTop * 100).toInt()}%  •  Bottom: ${(redactBottom * 100).toInt()}%")
                            Slider(value = redactTop, onValueChange = { redactTop = it.coerceAtMost(redactBottom - 0.04f) }, valueRange = 0f..0.9f)
                            Slider(value = redactBottom, onValueChange = { redactBottom = it.coerceAtLeast(redactTop + 0.04f) }, valueRange = 0.05f..1f)
                            Text("Left: ${(redactLeft * 100).toInt()}%  •  Right: ${(redactRight * 100).toInt()}%")
                            Slider(value = redactLeft, onValueChange = { redactLeft = it.coerceAtMost(redactRight - 0.05f) }, valueRange = 0f..0.9f)
                            Slider(value = redactRight, onValueChange = { redactRight = it.coerceAtLeast(redactLeft + 0.05f) }, valueRange = 0.05f..1f)
                        }
                    }
                    "resize_image" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = resizeW, onValueChange = { resizeW = it }, label = { Text("Width (px)") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = resizeH, onValueChange = { resizeH = it }, label = { Text("Height (px)") }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                    }
                    "crop_image" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Crop Bounds (%) — L:${(cropLeft * 100).toInt()} T:${(cropTop * 100).toInt()} R:${(cropRight * 100).toInt()} B:${(cropBottom * 100).toInt()}")
                            Slider(value = cropLeft, onValueChange = { cropLeft = it.coerceAtMost(cropRight - 0.1f) }, valueRange = 0f..0.8f)
                            Slider(value = cropRight, onValueChange = { cropRight = it.coerceAtLeast(cropLeft + 0.1f) }, valueRange = 0.2f..1f)
                            Slider(value = cropTop, onValueChange = { cropTop = it.coerceAtMost(cropBottom - 0.1f) }, valueRange = 0f..0.8f)
                            Slider(value = cropBottom, onValueChange = { cropBottom = it.coerceAtLeast(cropTop + 0.1f) }, valueRange = 0.2f..1f)
                        }
                    }
                    "rotate_image" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(90, 180, 270).forEach { d ->
                                    FilterChip(selected = rotateDegrees == d, onClick = { rotateDegrees = d }, label = { Text("${d}°") })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = flipH, onClick = { flipH = !flipH }, label = { Text("Flip Horizontal") })
                                FilterChip(selected = flipV, onClick = { flipV = !flipV }, label = { Text("Flip Vertical") })
                            }
                        }
                    }
                    "document_scanner" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            ScanFilter.entries.forEach { f ->
                                FilterChip(selected = scanFilter == f, onClick = { scanFilter = f }, label = { Text(f.label) })
                            }
                        }
                    }
                    "text_to_pdf" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = textDocTitle, onValueChange = { textDocTitle = it }, label = { Text("Document Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(value = textDocBody, onValueChange = { textDocBody = it }, label = { Text("Type or paste your text here...") }, modifier = Modifier.fillMaxWidth().height(200.dp))
                        }
                    }
                    "word_counter" -> {
                        val stats = remember(wordCountInput) { DocumentBuilders.countWords(wordCountInput) }
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = wordCountInput,
                                onValueChange = { wordCountInput = it },
                                label = { Text("Type, paste, or select a .txt/.docx/.pdf above") },
                                modifier = Modifier.fillMaxWidth().height(170.dp)
                            )
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        StatBox("Words", stats.words.toString(), Modifier.weight(1f))
                                        StatBox("Chars", stats.characters.toString(), Modifier.weight(1f))
                                        StatBox("No Spaces", stats.charactersNoSpaces.toString(), Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        StatBox("Sentences", stats.sentences.toString(), Modifier.weight(1f))
                                        StatBox("Paragraphs", stats.paragraphs.toString(), Modifier.weight(1f))
                                        StatBox("Read Time", "${stats.readingMinutes}m", Modifier.weight(1f))
                                    }
                                    if (stats.topKeywords.isNotEmpty()) {
                                        HorizontalDivider()
                                        Text("Top keywords: " + stats.topKeywords.joinToString(", ") { "${it.first} (${it.second})" }, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    "resume_maker" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(resName, { resName = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(resTitle, { resTitle = it }, label = { Text("Professional Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(resEmail, { resEmail = it }, label = { Text("Email") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(resPhone, { resPhone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            OutlinedTextField(resLocation, { resLocation = it }, label = { Text("City, Country") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(resSummary, { resSummary = it }, label = { Text("Summary") }, modifier = Modifier.fillMaxWidth().height(90.dp))
                            OutlinedTextField(resExperience, { resExperience = it }, label = { Text("Experience") }, modifier = Modifier.fillMaxWidth().height(100.dp))
                            OutlinedTextField(resEducation, { resEducation = it }, label = { Text("Education") }, modifier = Modifier.fillMaxWidth().height(80.dp))
                            OutlinedTextField(resSkills, { resSkills = it }, label = { Text("Skills (comma separated)") }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    "invoice_generator" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(invBiz, { invBiz = it }, label = { Text("Your Business Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(invBizAddr, { invBizAddr = it }, label = { Text("Business Address") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(invClient, { invClient = it }, label = { Text("Client Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(invClientAddr, { invClientAddr = it }, label = { Text("Client Address") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(invNumber, { invNumber = it }, label = { Text("Invoice #") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(invCurrency, { invCurrency = it }, label = { Text("Currency") }, modifier = Modifier.width(80.dp), singleLine = true)
                                OutlinedTextField(invTax, { invTax = it }, label = { Text("Tax %") }, modifier = Modifier.width(80.dp), singleLine = true)
                            }
                            Text("Line Items", style = MaterialTheme.typography.titleSmall)
                            invItems.forEachIndexed { i, item ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        item.description,
                                        { v -> invItems = invItems.toMutableList().also { it[i] = item.copy(description = v) } },
                                        label = { Text("Item") },
                                        modifier = Modifier.weight(1.6f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        item.quantity.toInt().toString(),
                                        { v -> invItems = invItems.toMutableList().also { it[i] = item.copy(quantity = v.toDoubleOrNull() ?: 1.0) } },
                                        label = { Text("Qty") },
                                        modifier = Modifier.width(64.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        item.unitPrice.toString(),
                                        { v -> invItems = invItems.toMutableList().also { it[i] = item.copy(unitPrice = v.toDoubleOrNull() ?: 0.0) } },
                                        label = { Text("Price") },
                                        modifier = Modifier.width(84.dp),
                                        singleLine = true
                                    )
                                }
                            }
                            TextButton(onClick = { invItems = invItems + InvoiceItem("New Item", 1.0, 100.0) }) {
                                Icon(Icons.Rounded.Add, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Add Line Item")
                            }
                            OutlinedTextField(invNotes, { invNotes = it }, label = { Text("Notes / Payment Terms") }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    "certificate_generator" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(certTitle, { certTitle = it }, label = { Text("Certificate Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(certRecipient, { certRecipient = it }, label = { Text("Recipient Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(certReason, { certReason = it }, label = { Text("Achievement Description") }, modifier = Modifier.fillMaxWidth().height(90.dp))
                            OutlinedTextField(certIssuer, { certIssuer = it }, label = { Text("Issuer / Organization") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Royal Blue", "Royal Purple", "Emerald Prestige").forEach { t ->
                                    FilterChip(selected = certTheme == t, onClick = { certTheme = t }, label = { Text(t) })
                                }
                            }
                        }
                    }
                    "pdf_summarizer" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Summary Length")
                                Text("${summarySentences.toInt()} key sentences", fontWeight = FontWeight.Bold)
                            }
                            Slider(value = summarySentences, onValueChange = { summarySentences = it }, valueRange = 3f..10f, steps = 6)
                        }
                    }
                    "pdf_translator" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Target Language (on-device ML Kit)", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                AiAndOcrEngine.supportedLanguages.forEach { lang ->
                                    FilterChip(selected = selectedLang == lang, onClick = { selectedLang = lang }, label = { Text(lang.name) })
                                }
                            }
                        }
                    }
                    "ask_pdf" -> {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            label = { Text("Ask a question about your PDF...") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }

            // Primary Action Button (not needed for live word_counter)
            if (tool.id != "word_counter") {
                item {
                    Button(
                        onClick = { executeTool() },
                        enabled = !isProcessing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Processing...")
                        } else {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when (tool.id) {
                                    "ask_pdf" -> "Ask Question"
                                    "resume_maker" -> "Generate Resume PDF"
                                    "invoice_generator" -> "Generate Invoice PDF"
                                    "certificate_generator" -> "Generate Certificate PDF"
                                    else -> "Run ${tool.name}"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Real Progress Card
            if (isProcessing) {
                item {
                    ProcessingProgressCard(progress = progress, status = statusMessage)
                }
            }

            // Error Card
            if (errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AccentRose.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, AccentRose.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = AccentRose)
                            Text(errorMessage ?: "", color = AccentRose, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Rich Output: Summarizer
            summaryResult?.let { sum ->
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, BrandPurple.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("AI Summary (${sum.savedPercent}% shorter)", style = MaterialTheme.typography.titleSmall, color = BrandPurple)
                                TextButton(onClick = { copyTextToClipboard(sum.summaryParagraph) }) {
                                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                            }
                            Text(
                                "${sum.originalWordCount} words → ${sum.summaryWordCount} words",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            sum.keyBullets.forEach { bullet ->
                                Text("• $bullet", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // Rich Output: Ask PDF QA Chat
            if (qaHistory.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        qaHistory.reversed().forEach { qa ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Q: ${qa.question}", style = MaterialTheme.typography.titleSmall, color = BrandBlue)
                                    Text(qa.answer, style = MaterialTheme.typography.bodySmall)
                                    if (qa.citations.isNotEmpty()) {
                                        Text(
                                            "Sources: ${qa.citations.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandPurple,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Rich Output: Compare PDF summary
            compareResult?.let { cmp ->
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Comparison Results", style = MaterialTheme.typography.titleSmall)
                            Text("Unchanged: ${cmp.unchangedCount} • Removed: ${cmp.removedLines.size} • Added: ${cmp.addedLines.size}", style = MaterialTheme.typography.bodySmall)
                            cmp.addedLines.take(6).forEach {
                                Text("+ $it", color = AccentEmerald, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            cmp.removedLines.take(6).forEach {
                                Text("- $it", color = AccentRose, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Rich Output: Extracted Tables preview + CSV export
            tableRowsResult?.let { rows ->
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${rows.size} rows extracted", style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = {
                                    val csv = AiAndOcrEngine.exportRowsToCsv(context, rows)
                                    saveAndRecord(csv, "text/csv")
                                    Toast.makeText(context, "Saved CSV copy!", Toast.LENGTH_SHORT).show()
                                }) { Text("Export CSV") }
                            }
                            Column(modifier = Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                rows.take(12).forEach { r ->
                                    Text(r.joinToString("  |  "), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Rich Output: OCR / Extracted / Translated text
            extractedTextResult?.let { txt ->
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Extracted Text", style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = { copyTextToClipboard(txt) }) {
                                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                            }
                            Text(txt.take(2500), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Output Success Card (Preview / Save Copy / Share / Open With)
            outputFile?.let { file ->
                item {
                    OutputResultCard(
                        file = file,
                        mimeType = outputMime,
                        originalSizeBytes = selectedFiles.firstOrNull()?.sizeBytes,
                        onPreview = { onPreviewFile(file, outputMime) },
                        onSaveToDownloads = {
                            val saved = FileUtils.saveToDownloads(context, file, outputMime)
                            Toast.makeText(
                                context,
                                if (saved != null) "Saved to Downloads/HetkalariyaService" else "Could not save copy",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onShare = { FileUtils.shareFile(context, file, outputMime) },
                        onOpenWith = { FileUtils.openFileExternal(context, file, outputMime) }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = BrandBlue, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
