package com.hetkalariya.service.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.hetkalariya.service.ui.theme.*

enum class ToolCategory(val label: String, val shortLabel: String) {
    PDF("PDF Tools", "PDF"),
    IMAGE("Image Tools", "Images"),
    DOCUMENT("Document Tools", "Docs"),
    AI("AI Tools", "AI")
}

enum class ToolInputType {
    PDF_SINGLE,
    PDF_MULTI,
    PDF_COMPARE_TWO,
    IMAGE_SINGLE,
    IMAGE_MULTI,
    IMAGE_OR_PDF,
    WORD_DOC,
    EXCEL_DOC,
    PPT_DOC,
    TEXT_OR_DOC,
    CAMERA_SCAN,
    FORM_BUILDER
}

data class DocTool(
    val id: String,
    val name: String,
    val description: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val accent: Color,
    val inputType: ToolInputType,
    val acceptedMimeTypes: List<String>,
    val isPopular: Boolean = false,
    val badge: String? = null
)

object ToolCatalog {

    val allTools: List<DocTool> = listOf(
        // ==================== PDF TOOLS (27) ====================
        DocTool(
            id = "merge_pdf",
            name = "Merge PDF",
            description = "Combine multiple PDF files into one document",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.CallMerge,
            accent = BrandBlue,
            inputType = ToolInputType.PDF_MULTI,
            acceptedMimeTypes = listOf("application/pdf"),
            isPopular = true
        ),
        DocTool(
            id = "split_pdf",
            name = "Split PDF",
            description = "Separate pages or split into ranges",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.CallSplit,
            accent = BrandPurple,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            isPopular = true
        ),
        DocTool(
            id = "compress_pdf",
            name = "Compress PDF",
            description = "Reduce PDF file size offline",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Compress,
            accent = AccentEmerald,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            isPopular = true
        ),
        DocTool(
            id = "pdf_to_word",
            name = "PDF to Word",
            description = "Convert PDF text to editable .docx",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Description,
            accent = BrandBlue,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            isPopular = true
        ),
        DocTool(
            id = "word_to_pdf",
            name = "Word to PDF",
            description = "Convert .docx documents into PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Article,
            accent = BrandIndigo,
            inputType = ToolInputType.WORD_DOC,
            acceptedMimeTypes = listOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "text/plain"
            )
        ),
        DocTool(
            id = "pdf_to_excel",
            name = "PDF to Excel",
            description = "Extract PDF tables to .xlsx spreadsheet",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.TableChart,
            accent = AccentEmerald,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "excel_to_pdf",
            name = "Excel to PDF",
            description = "Convert .xlsx or .csv sheets to PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.GridOn,
            accent = AccentTeal,
            inputType = ToolInputType.EXCEL_DOC,
            acceptedMimeTypes = listOf(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "text/csv",
                "text/comma-separated-values"
            )
        ),
        DocTool(
            id = "pdf_to_ppt",
            name = "PDF to PowerPoint",
            description = "Convert PDF pages into .pptx slides",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Slideshow,
            accent = AccentOrange,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "ppt_to_pdf",
            name = "PowerPoint to PDF",
            description = "Convert .pptx presentations to PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.CoPresent,
            accent = AccentRose,
            inputType = ToolInputType.PPT_DOC,
            acceptedMimeTypes = listOf(
                "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            )
        ),
        DocTool(
            id = "pdf_to_jpg",
            name = "PDF to JPG",
            description = "Render each PDF page as JPG image",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.PhotoLibrary,
            accent = AccentAmber,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            isPopular = true
        ),
        DocTool(
            id = "jpg_to_pdf",
            name = "JPG to PDF",
            description = "Turn JPG images into a clean PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.PictureAsPdf,
            accent = BrandBlue,
            inputType = ToolInputType.IMAGE_MULTI,
            acceptedMimeTypes = listOf("image/jpeg", "image/jpg"),
            isPopular = true
        ),
        DocTool(
            id = "pdf_to_png",
            name = "PDF to PNG",
            description = "Export PDF pages as crisp PNGs",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Collections,
            accent = AccentCyan,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "png_to_pdf",
            name = "PNG to PDF",
            description = "Convert PNG images into a PDF file",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Image,
            accent = BrandPurple,
            inputType = ToolInputType.IMAGE_MULTI,
            acceptedMimeTypes = listOf("image/png")
        ),
        DocTool(
            id = "rotate_pdf",
            name = "Rotate PDF",
            description = "Rotate pages 90°, 180° or 270°",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.RotateRight,
            accent = BrandIndigo,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "organize_pdf",
            name = "Organize PDF",
            description = "Reorder or duplicate PDF pages",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Reorder,
            accent = BrandBlue,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "remove_pdf_pages",
            name = "Remove PDF Pages",
            description = "Delete unwanted pages from PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.DeleteSweep,
            accent = AccentRose,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "extract_pdf_pages",
            name = "Extract PDF Pages",
            description = "Save selected pages as a new PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.ContentCopy,
            accent = AccentTeal,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "add_page_numbers",
            name = "Add Page Numbers",
            description = "Stamp page numbering on PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.FormatListNumbered,
            accent = BrandPurple,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "add_watermark",
            name = "Add Watermark",
            description = "Apply custom text watermark to PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.BrandingWatermark,
            accent = BrandIndigo,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "add_signature",
            name = "Add Signature",
            description = "Draw & place your signature on PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Draw,
            accent = BrandBlue,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            isPopular = true
        ),
        DocTool(
            id = "edit_pdf",
            name = "Edit PDF",
            description = "Add custom text annotations & notes",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.EditNote,
            accent = BrandPurple,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "crop_pdf",
            name = "Crop PDF",
            description = "Trim margins around PDF pages",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Crop,
            accent = AccentCyan,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "repair_pdf",
            name = "Repair PDF",
            description = "Rebuild xref & fix damaged PDFs",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Build,
            accent = AccentAmber,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "protect_pdf",
            name = "Protect PDF",
            description = "Encrypt PDF with a strong password",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Lock,
            accent = AccentEmerald,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "unlock_pdf",
            name = "Unlock PDF",
            description = "Remove password from your PDF",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.LockOpen,
            accent = AccentOrange,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "redact_pdf",
            name = "Redact PDF",
            description = "Permanently black out sensitive areas",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.VisibilityOff,
            accent = AccentRose,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "compare_pdf",
            name = "Compare PDF",
            description = "Compare text changes between 2 PDFs",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.Compare,
            accent = BrandIndigo,
            inputType = ToolInputType.PDF_COMPARE_TWO,
            acceptedMimeTypes = listOf("application/pdf")
        ),

        // ==================== IMAGE TOOLS (8) ====================
        DocTool(
            id = "compress_image",
            name = "Compress Image",
            description = "Shrink image size with quality control",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.PhotoSizeSelectSmall,
            accent = AccentEmerald,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/*"),
            isPopular = true
        ),
        DocTool(
            id = "resize_image",
            name = "Resize Image",
            description = "Change width & height accurately",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.PhotoSizeSelectLarge,
            accent = BrandBlue,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/*")
        ),
        DocTool(
            id = "crop_image",
            name = "Crop Image",
            description = "Crop photos with preset ratios",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.CropFree,
            accent = BrandPurple,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/*")
        ),
        DocTool(
            id = "jpg_to_png",
            name = "JPG to PNG",
            description = "Convert JPEG images to PNG format",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.Transform,
            accent = AccentCyan,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/jpeg", "image/jpg", "image/*")
        ),
        DocTool(
            id = "png_to_jpg",
            name = "PNG to JPG",
            description = "Convert PNG images to compact JPG",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.Filter,
            accent = AccentAmber,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/png", "image/*")
        ),
        DocTool(
            id = "webp_to_jpg",
            name = "WebP to JPG",
            description = "Convert WebP images into standard JPG",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.BurstMode,
            accent = AccentOrange,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/webp", "image/*")
        ),
        DocTool(
            id = "rotate_image",
            name = "Rotate Image",
            description = "Rotate or flip photos horizontally",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.Rotate90DegreesCcw,
            accent = BrandIndigo,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/*")
        ),
        DocTool(
            id = "image_to_pdf",
            name = "Image to PDF",
            description = "Combine multiple photos into a PDF",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.AddPhotoAlternate,
            accent = BrandBlue,
            inputType = ToolInputType.IMAGE_MULTI,
            acceptedMimeTypes = listOf("image/*")
        ),

        // ==================== DOCUMENT TOOLS (8) ====================
        DocTool(
            id = "document_scanner",
            name = "Document Scanner",
            description = "Capture & enhance pages to PDF",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.DocumentScanner,
            accent = BrandBlue,
            inputType = ToolInputType.CAMERA_SCAN,
            acceptedMimeTypes = listOf("image/*"),
            isPopular = true
        ),
        DocTool(
            id = "ocr",
            name = "OCR",
            description = "Recognize text from scans & PDFs",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.TextSnippet,
            accent = BrandPurple,
            inputType = ToolInputType.IMAGE_OR_PDF,
            acceptedMimeTypes = listOf("image/*", "application/pdf")
        ),
        DocTool(
            id = "image_to_text",
            name = "Image to Text",
            description = "Extract editable text from photos",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.FindInPage,
            accent = AccentCyan,
            inputType = ToolInputType.IMAGE_SINGLE,
            acceptedMimeTypes = listOf("image/*")
        ),
        DocTool(
            id = "text_to_pdf",
            name = "Text to PDF",
            description = "Turn typed notes into styled PDF",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.TextFields,
            accent = BrandIndigo,
            inputType = ToolInputType.FORM_BUILDER,
            acceptedMimeTypes = listOf("text/plain")
        ),
        DocTool(
            id = "resume_maker",
            name = "Resume Maker",
            description = "Create a clean professional PDF CV",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.Badge,
            accent = BrandBlue,
            inputType = ToolInputType.FORM_BUILDER,
            acceptedMimeTypes = emptyList()
        ),
        DocTool(
            id = "invoice_generator",
            name = "Invoice Generator",
            description = "Generate itemized business PDF bills",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.ReceiptLong,
            accent = AccentEmerald,
            inputType = ToolInputType.FORM_BUILDER,
            acceptedMimeTypes = emptyList()
        ),
        DocTool(
            id = "certificate_generator",
            name = "Certificate Generator",
            description = "Design printable award PDF certificates",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.WorkspacePremium,
            accent = AccentAmber,
            inputType = ToolInputType.FORM_BUILDER,
            acceptedMimeTypes = emptyList()
        ),
        DocTool(
            id = "word_counter",
            name = "Word Counter",
            description = "Count words, chars & reading time",
            category = ToolCategory.DOCUMENT,
            icon = Icons.Rounded.Numbers,
            accent = AccentTeal,
            inputType = ToolInputType.TEXT_OR_DOC,
            acceptedMimeTypes = listOf(
                "text/plain",
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            )
        ),

        // ==================== AI TOOLS (5) ====================
        DocTool(
            id = "pdf_summarizer",
            name = "PDF Summarizer",
            description = "Offline extractive summary & key points",
            category = ToolCategory.AI,
            icon = Icons.Rounded.AutoAwesome,
            accent = BrandPurple,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            isPopular = true,
            badge = "Offline AI"
        ),
        DocTool(
            id = "pdf_translator",
            name = "PDF Translator",
            description = "On-device translation to 12+ languages",
            category = ToolCategory.AI,
            icon = Icons.Rounded.Translate,
            accent = BrandBlue,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            badge = "Offline AI"
        ),
        DocTool(
            id = "ask_pdf",
            name = "Ask Questions from PDF",
            description = "Query your PDF & get cited answers",
            category = ToolCategory.AI,
            icon = Icons.Rounded.QuestionAnswer,
            accent = BrandIndigo,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf"),
            badge = "Offline AI"
        ),
        DocTool(
            id = "extract_tables",
            name = "Extract Tables",
            description = "Detect tables & export CSV / Excel",
            category = ToolCategory.AI,
            icon = Icons.Rounded.TableRows,
            accent = AccentEmerald,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        ),
        DocTool(
            id = "extract_text",
            name = "Extract Text",
            description = "Copy full structured text from PDF",
            category = ToolCategory.AI,
            icon = Icons.Rounded.Subject,
            accent = AccentCyan,
            inputType = ToolInputType.PDF_SINGLE,
            acceptedMimeTypes = listOf("application/pdf")
        )
    )

    fun byId(id: String): DocTool? = allTools.firstOrNull { it.id == id }

    fun byCategory(category: ToolCategory): List<DocTool> =
        allTools.filter { it.category == category }

    fun popular(): List<DocTool> = allTools.filter { it.isPopular }

    fun search(query: String): List<DocTool> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return allTools
        return allTools.filter {
            it.name.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.category.label.lowercase().contains(q)
        }
    }
}
