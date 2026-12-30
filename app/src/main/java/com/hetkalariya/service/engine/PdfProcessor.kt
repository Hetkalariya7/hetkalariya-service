package com.hetkalariya.service.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.hetkalariya.service.utils.FileUtils
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class PdfCompareResult(
    val file1Name: String,
    val file2Name: String,
    val file1Pages: Int,
    val file2Pages: Int,
    val addedLines: List<String>,
    val removedLines: List<String>,
    val unchangedCount: Int,
    val reportFile: File
)

object PdfProcessor {

    fun getPageCount(context: Context, uri: Uri, password: String = ""): Int {
        val temp = FileUtils.copyUriToTempFile(context, uri, "count")
        return try {
            val doc = if (password.isNotEmpty()) PDDocument.load(temp, password) else PDDocument.load(temp)
            doc.use { it.numberOfPages }
        } catch (_: Exception) {
            try {
                ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { it.pageCount }
                }
            } catch (_: Exception) {
                0
            }
        } finally {
            temp.delete()
        }
    }

    fun renderPageBitmap(file: File, pageIndex: Int, maxWidth: Int = 1200): Bitmap? {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = maxWidth.toFloat() / page.width.coerceAtLeast(1)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    // 1. MERGE PDF
    fun mergePdfs(
        context: Context,
        uris: List<Uri>,
        onProgress: (Float, String) -> Unit
    ): File {
        if (uris.size < 2) throw IllegalArgumentException("Please select at least 2 PDF files to merge.")
        val tempFiles = mutableListOf<File>()
        try {
            val merger = PDFMergerUtility()
            val out = FileUtils.createOutputFile(context, "merged", "pdf")
            merger.destinationFileName = out.absolutePath
            uris.forEachIndexed { i, uri ->
                onProgress((i + 1).toFloat() / (uris.size + 1), "Preparing PDF ${i + 1} of ${uris.size}...")
                val tmp = FileUtils.copyUriToTempFile(context, uri, "merge_$i")
                tempFiles.add(tmp)
                merger.addSource(tmp)
            }
            onProgress(0.85f, "Merging documents...")
            merger.mergeDocuments(MemoryUsageSetting.setupMixed(16 * 1024 * 1024))
            onProgress(1f, "Merge complete!")
            return out
        } finally {
            tempFiles.forEach { it.delete() }
        }
    }

    // 2. SPLIT PDF (by page ranges or split every page into ZIP)
    fun splitPdf(
        context: Context,
        uri: Uri,
        rangeSpec: String,
        splitEachPage: Boolean,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "split")
        try {
            PDDocument.load(temp).use { src ->
                val total = src.numberOfPages
                if (splitEachPage) {
                    val zipOut = FileUtils.createOutputFile(context, "split_pages", "zip")
                    ZipOutputStream(FileOutputStream(zipOut)).use { zip ->
                        for (i in 0 until total) {
                            onProgress((i + 1).toFloat() / total, "Exporting page ${i + 1} of $total...")
                            val single = PDDocument()
                            single.importPage(src.getPage(i))
                            val singleFile = File(FileUtils.getTempDir(context), "page_${i + 1}.pdf")
                            single.save(singleFile)
                            single.close()
                            zip.putNextEntry(ZipEntry("page_${i + 1}.pdf"))
                            singleFile.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                            singleFile.delete()
                        }
                    }
                    onProgress(1f, "Split into $total pages!")
                    return zipOut
                } else {
                    val pages = FileUtils.parsePageRange(rangeSpec, total)
                    if (pages.isEmpty()) throw IllegalArgumentException("Invalid page range. Use e.g. 1-3, 5")
                    val outDoc = PDDocument()
                    pages.forEachIndexed { idx, pNum ->
                        onProgress((idx + 1).toFloat() / pages.size, "Extracting page $pNum...")
                        outDoc.importPage(src.getPage(pNum - 1))
                    }
                    val out = FileUtils.createOutputFile(context, "split", "pdf")
                    outDoc.save(out)
                    outDoc.close()
                    onProgress(1f, "Split complete!")
                    return out
                }
            }
        } finally {
            temp.delete()
        }
    }

    // 3. COMPRESS PDF (re-render & JPEG re-encode at requested quality/scale)
    fun compressPdf(
        context: Context,
        uri: Uri,
        quality: Int,
        dpiScale: Float = 1.35f,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "compress")
        try {
            val outDoc = PDDocument()
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    for (i in 0 until count) {
                        onProgress((i + 1).toFloat() / (count + 0.5f), "Compressing page ${i + 1} of $count...")
                        renderer.openPage(i).use { page ->
                            val w = (page.width * dpiScale).toInt().coerceIn(400, 1800)
                            val h = (page.height * dpiScale).toInt().coerceIn(400, 2400)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            val pdPage = PDPage(PDRectangle(page.width.toFloat(), page.height.toFloat()))
                            outDoc.addPage(pdPage)
                            val xObj = JPEGFactory.createFromImage(
                                outDoc,
                                bmp,
                                (quality.coerceIn(20, 95) / 100f)
                            )
                            PDPageContentStream(outDoc, pdPage).use { cs ->
                                cs.drawImage(xObj, 0f, 0f, pdPage.mediaBox.width, pdPage.mediaBox.height)
                            }
                            bmp.recycle()
                        }
                    }
                }
            }
            onProgress(0.95f, "Saving compressed PDF...")
            val out = FileUtils.createOutputFile(context, "compressed", "pdf")
            outDoc.save(out)
            outDoc.close()
            onProgress(1f, "Compression complete!")
            return out
        } finally {
            temp.delete()
        }
    }

    // 4. PDF TO WORD (.docx)
    fun pdfToWord(context: Context, uri: Uri, onProgress: (Float, String) -> Unit): File {
        val pages = extractTextByPage(context, uri) { p, msg -> onProgress(p * 0.8f, msg) }
        onProgress(0.9f, "Building Word (.docx) file...")
        val info = FileUtils.getFileInfo(context, uri)
        val out = FileUtils.createOutputFile(context, info.name.substringBeforeLast('.'), "docx")
        OpenXmlConverter.createDocx(pages, out, info.name.substringBeforeLast('.'))
        onProgress(1f, "Converted to Word!")
        return out
    }

    // 5. WORD (.docx / .txt) TO PDF
    fun wordToPdf(context: Context, uri: Uri, onProgress: (Float, String) -> Unit): File {
        val info = FileUtils.getFileInfo(context, uri)
        val temp = FileUtils.copyUriToTempFile(context, uri, "word")
        try {
            onProgress(0.35f, "Reading document content...")
            val lines = if (info.name.lowercase().endsWith(".docx")) {
                OpenXmlConverter.extractTextFromDocx(temp)
            } else {
                temp.readLines()
            }
            onProgress(0.75f, "Rendering PDF pages...")
            val out = FileUtils.createOutputFile(context, info.name.substringBeforeLast('.'), "pdf")
            OpenXmlConverter.textLinesToPdf(lines, info.name.substringBeforeLast('.'), out)
            onProgress(1f, "Converted to PDF!")
            return out
        } finally {
            temp.delete()
        }
    }

    // 6. PDF TO EXCEL (.xlsx)
    fun pdfToExcel(context: Context, uri: Uri, onProgress: (Float, String) -> Unit): File {
        val rows = extractTables(context, uri) { p, msg -> onProgress(p * 0.8f, msg) }
        onProgress(0.9f, "Creating Excel (.xlsx) workbook...")
        val info = FileUtils.getFileInfo(context, uri)
        val out = FileUtils.createOutputFile(context, info.name.substringBeforeLast('.'), "xlsx")
        val finalRows = if (rows.isEmpty()) listOf(listOf("No tabular data detected")) else rows
        OpenXmlConverter.createXlsx(finalRows, out, "PDF Data")
        onProgress(1f, "Converted to Excel!")
        return out
    }

    // 7. EXCEL (.xlsx / .csv) TO PDF
    fun excelToPdf(context: Context, uri: Uri, onProgress: (Float, String) -> Unit): File {
        val info = FileUtils.getFileInfo(context, uri)
        val temp = FileUtils.copyUriToTempFile(context, uri, "excel")
        try {
            onProgress(0.35f, "Parsing spreadsheet...")
            val rows = OpenXmlConverter.extractRowsFromSpreadsheet(temp)
            if (rows.isEmpty()) throw IllegalArgumentException("Spreadsheet appears empty.")
            onProgress(0.75f, "Rendering table to PDF...")
            val out = FileUtils.createOutputFile(context, info.name.substringBeforeLast('.'), "pdf")
            OpenXmlConverter.tableToPdf(rows, info.name.substringBeforeLast('.'), out)
            onProgress(1f, "Converted to PDF!")
            return out
        } finally {
            temp.delete()
        }
    }

    // 8. PDF TO POWERPOINT (.pptx)
    fun pdfToPpt(context: Context, uri: Uri, onProgress: (Float, String) -> Unit): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pptsrc")
        val slides = mutableListOf<Bitmap>()
        try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(60)
                    for (i in 0 until count) {
                        onProgress((i + 1).toFloat() / (count + 1) * 0.8f, "Rendering slide ${i + 1} of $count...")
                        renderer.openPage(i).use { page ->
                            val bmp = Bitmap.createBitmap(1280, (1280f * page.height / page.width).toInt().coerceAtLeast(360), Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            slides.add(bmp)
                        }
                    }
                }
            }
            onProgress(0.9f, "Packaging PowerPoint (.pptx)...")
            val info = FileUtils.getFileInfo(context, uri)
            val out = FileUtils.createOutputFile(context, info.name.substringBeforeLast('.'), "pptx")
            OpenXmlConverter.createPptx(slides, out)
            onProgress(1f, "Converted to PowerPoint!")
            return out
        } finally {
            slides.forEach { it.recycle() }
            temp.delete()
        }
    }

    // 9. POWERPOINT (.pptx) TO PDF
    fun pptToPdf(context: Context, uri: Uri, onProgress: (Float, String) -> Unit): File {
        val info = FileUtils.getFileInfo(context, uri)
        val temp = FileUtils.copyUriToTempFile(context, uri, "pptx")
        try {
            val out = FileUtils.createOutputFile(context, info.name.substringBeforeLast('.'), "pdf")
            OpenXmlConverter.pptxToPdf(temp, out, onProgress)
            onProgress(1f, "Converted to PDF!")
            return out
        } finally {
            temp.delete()
        }
    }

    // 10 & 12. PDF TO JPG / PNG (returns single image if 1 page, ZIP if multi-page)
    fun pdfToImages(
        context: Context,
        uri: Uri,
        format: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdfimg")
        val ext = if (format.equals("png", ignoreCase = true)) "png" else "jpg"
        val compressFmt = if (ext == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count == 1) {
                        onProgress(0.5f, "Rendering page 1 as ${ext.uppercase()}...")
                        val out = FileUtils.createOutputFile(context, "page_1", ext)
                        renderer.openPage(0).use { page ->
                            val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            FileOutputStream(out).use { bmp.compress(compressFmt, 92, it) }
                            bmp.recycle()
                        }
                        onProgress(1f, "Exported as ${ext.uppercase()}!")
                        return out
                    } else {
                        val zipOut = FileUtils.createOutputFile(context, "pdf_pages_$ext", "zip")
                        ZipOutputStream(FileOutputStream(zipOut)).use { zip ->
                            for (i in 0 until count) {
                                onProgress((i + 1).toFloat() / count, "Rendering page ${i + 1} of $count...")
                                renderer.openPage(i).use { page ->
                                    val bmp = Bitmap.createBitmap(
                                        (page.width * 1.8f).toInt().coerceAtMost(2000),
                                        (page.height * 1.8f).toInt().coerceAtMost(2600),
                                        Bitmap.Config.ARGB_8888
                                    )
                                    bmp.eraseColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val entryFile = File(FileUtils.getTempDir(context), "page_${i + 1}.$ext")
                                    FileOutputStream(entryFile).use { bmp.compress(compressFmt, 90, it) }
                                    bmp.recycle()
                                    zip.putNextEntry(ZipEntry("page_${i + 1}.$ext"))
                                    entryFile.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                    entryFile.delete()
                                }
                            }
                        }
                        onProgress(1f, "Exported $count pages!")
                        return zipOut
                    }
                }
            }
        } finally {
            temp.delete()
        }
    }

    // 14. ROTATE PDF
    fun rotatePdf(
        context: Context,
        uri: Uri,
        degrees: Int,
        rangeSpec: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "rotate")
        try {
            PDDocument.load(temp).use { doc ->
                val targets = FileUtils.parsePageRange(rangeSpec, doc.numberOfPages).toSet()
                targets.forEachIndexed { idx, pNum ->
                    onProgress((idx + 1).toFloat() / targets.size, "Rotating page $pNum...")
                    val page = doc.getPage(pNum - 1)
                    page.rotation = (page.rotation + degrees + 360) % 360
                }
                val out = FileUtils.createOutputFile(context, "rotated", "pdf")
                doc.save(out)
                onProgress(1f, "Rotation complete!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 15. ORGANIZE PDF (custom order e.g. "3, 1, 2")
    fun organizePdf(
        context: Context,
        uri: Uri,
        orderSpec: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "organize")
        try {
            PDDocument.load(temp).use { src ->
                val order = orderSpec.split(',', ' ')
                    .mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in 1..src.numberOfPages }
                if (order.isEmpty()) throw IllegalArgumentException("Enter valid page numbers (1 to ${src.numberOfPages}).")
                val outDoc = PDDocument()
                order.forEachIndexed { idx, pNum ->
                    onProgress((idx + 1).toFloat() / order.size, "Placing page $pNum at position ${idx + 1}...")
                    outDoc.importPage(src.getPage(pNum - 1))
                }
                val out = FileUtils.createOutputFile(context, "organized", "pdf")
                outDoc.save(out)
                outDoc.close()
                onProgress(1f, "Organized!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 16. REMOVE PDF PAGES
    fun removePages(
        context: Context,
        uri: Uri,
        removeSpec: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "remove")
        try {
            PDDocument.load(temp).use { doc ->
                val toRemove = FileUtils.parsePageRange(removeSpec, doc.numberOfPages)
                    .sortedDescending()
                if (toRemove.isEmpty()) throw IllegalArgumentException("Specify pages to remove (e.g. 2, 4).")
                if (toRemove.size >= doc.numberOfPages) throw IllegalArgumentException("Cannot remove all pages.")
                toRemove.forEachIndexed { idx, pNum ->
                    onProgress((idx + 1).toFloat() / toRemove.size, "Removing page $pNum...")
                    doc.removePage(pNum - 1)
                }
                val out = FileUtils.createOutputFile(context, "pages_removed", "pdf")
                doc.save(out)
                onProgress(1f, "Removed ${toRemove.size} page(s)!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 17. EXTRACT PDF PAGES
    fun extractPages(
        context: Context,
        uri: Uri,
        rangeSpec: String,
        onProgress: (Float, String) -> Unit
    ): File = splitPdf(context, uri, rangeSpec, splitEachPage = false, onProgress = onProgress)

    // 18. ADD PAGE NUMBERS
    fun addPageNumbers(
        context: Context,
        uri: Uri,
        position: String = "bottom_center",
        format: String = "Page {n} of {total}",
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pagenum")
        try {
            PDDocument.load(temp).use { doc ->
                val total = doc.numberOfPages
                val font = PDType1Font.HELVETICA
                val fontSize = 10f
                for (i in 0 until total) {
                    onProgress((i + 1).toFloat() / total, "Numbering page ${i + 1} of $total...")
                    val page = doc.getPage(i)
                    val box = page.mediaBox
                    val label = format
                        .replace("{n}", (i + 1).toString())
                        .replace("{total}", total.toString())
                    val textW = font.getStringWidth(label) / 1000f * fontSize
                    val x = when {
                        position.contains("left") -> 36f
                        position.contains("right") -> box.width - textW - 36f
                        else -> (box.width - textW) / 2f
                    }
                    val y = if (position.startsWith("top")) box.height - 28f else 22f
                    PDPageContentStream(
                        doc, page, PDPageContentStream.AppendMode.APPEND, true, true
                    ).use { cs ->
                        cs.beginText()
                        cs.setFont(font, fontSize)
                        cs.setNonStrokingColor(80, 90, 110)
                        cs.newLineAtOffset(x, y)
                        cs.showText(sanitizeAscii(label))
                        cs.endText()
                    }
                }
                val out = FileUtils.createOutputFile(context, "numbered", "pdf")
                doc.save(out)
                onProgress(1f, "Page numbers added!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 19. ADD WATERMARK
    fun addWatermark(
        context: Context,
        uri: Uri,
        watermarkText: String,
        opacity: Float = 0.25f,
        fontSize: Float = 44f,
        onProgress: (Float, String) -> Unit
    ): File {
        if (watermarkText.isBlank()) throw IllegalArgumentException("Enter watermark text.")
        val temp = FileUtils.copyUriToTempFile(context, uri, "watermark")
        try {
            PDDocument.load(temp).use { doc ->
                val font = PDType1Font.HELVETICA_BOLD
                val safeText = sanitizeAscii(watermarkText.trim())
                val total = doc.numberOfPages
                for (i in 0 until total) {
                    onProgress((i + 1).toFloat() / total, "Watermarking page ${i + 1} of $total...")
                    val page = doc.getPage(i)
                    val box = page.mediaBox
                    val textW = font.getStringWidth(safeText) / 1000f * fontSize
                    PDPageContentStream(
                        doc, page, PDPageContentStream.AppendMode.APPEND, true, true
                    ).use { cs ->
                        val gs = PDExtendedGraphicsState().apply {
                            nonStrokingAlphaConstant = opacity.coerceIn(0.08f, 0.9f)
                        }
                        cs.setGraphicsStateParameters(gs)
                        cs.setNonStrokingColor(91, 77, 240)
                        cs.beginText()
                        cs.setFont(font, fontSize)
                        val cx = box.width / 2f
                        val cy = box.height / 2f
                        val matrix = Matrix.getRotateInstance(Math.toRadians(40.0), cx, cy)
                        matrix.translate(-textW / 2f, -fontSize / 4f)
                        cs.setTextMatrix(matrix)
                        cs.showText(safeText)
                        cs.endText()
                    }
                }
                val out = FileUtils.createOutputFile(context, "watermarked", "pdf")
                doc.save(out)
                onProgress(1f, "Watermark applied!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 20. ADD SIGNATURE
    fun addSignature(
        context: Context,
        uri: Uri,
        signatureBitmap: Bitmap,
        targetPageSpec: String = "last",
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "sign")
        try {
            PDDocument.load(temp).use { doc ->
                val pageIndices = when (targetPageSpec.lowercase().trim()) {
                    "all" -> (0 until doc.numberOfPages).toList()
                    "first" -> listOf(0)
                    else -> listOf((doc.numberOfPages - 1).coerceAtLeast(0))
                }
                val sigXObj = LosslessFactory.createFromImage(doc, signatureBitmap)
                pageIndices.forEachIndexed { i, pIdx ->
                    onProgress((i + 1).toFloat() / pageIndices.size, "Signing page ${pIdx + 1}...")
                    val page = doc.getPage(pIdx)
                    val box = page.mediaBox
                    val sigW = 160f
                    val sigH = sigW * (signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1))
                    val x = box.width - sigW - 44f
                    val y = 44f
                    PDPageContentStream(
                        doc, page, PDPageContentStream.AppendMode.APPEND, true, true
                    ).use { cs ->
                        cs.drawImage(sigXObj, x, y, sigW, sigH.coerceAtMost(90f))
                    }
                }
                val out = FileUtils.createOutputFile(context, "signed", "pdf")
                doc.save(out)
                onProgress(1f, "Signature placed!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 21. EDIT PDF (add text annotation at chosen coordinates)
    fun editPdfAddText(
        context: Context,
        uri: Uri,
        pageNumber: Int,
        textToAdd: String,
        xPercent: Float,
        yPercent: Float,
        fontSize: Float = 16f,
        onProgress: (Float, String) -> Unit
    ): File {
        if (textToAdd.isBlank()) throw IllegalArgumentException("Enter text to add.")
        val temp = FileUtils.copyUriToTempFile(context, uri, "edit")
        try {
            onProgress(0.4f, "Applying text annotation...")
            PDDocument.load(temp).use { doc ->
                val pIdx = (pageNumber - 1).coerceIn(0, doc.numberOfPages - 1)
                val page = doc.getPage(pIdx)
                val box = page.mediaBox
                val x = (xPercent.coerceIn(0.05f, 0.9f) * box.width)
                val y = ((1f - yPercent.coerceIn(0.05f, 0.95f)) * box.height)
                PDPageContentStream(
                    doc, page, PDPageContentStream.AppendMode.APPEND, true, true
                ).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize)
                    cs.setNonStrokingColor(37, 99, 235)
                    cs.newLineAtOffset(x, y)
                    cs.showText(sanitizeAscii(textToAdd))
                    cs.endText()
                }
                val out = FileUtils.createOutputFile(context, "edited", "pdf")
                doc.save(out)
                onProgress(1f, "PDF updated!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 22. CROP PDF (trim margins in points from each side)
    fun cropPdf(
        context: Context,
        uri: Uri,
        marginPercent: Float,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "crop")
        try {
            PDDocument.load(temp).use { doc ->
                val frac = (marginPercent / 100f).coerceIn(0f, 0.35f)
                for (i in 0 until doc.numberOfPages) {
                    onProgress((i + 1).toFloat() / doc.numberOfPages, "Cropping page ${i + 1}...")
                    val page = doc.getPage(i)
                    val mb = page.mediaBox
                    val dx = mb.width * frac
                    val dy = mb.height * frac
                    page.cropBox = PDRectangle(
                        mb.lowerLeftX + dx,
                        mb.lowerLeftY + dy,
                        mb.width - dx * 2,
                        mb.height - dy * 2
                    )
                }
                val out = FileUtils.createOutputFile(context, "cropped", "pdf")
                doc.save(out)
                onProgress(1f, "Cropped!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 23. REPAIR PDF (lenient load & clean rewrite of catalog/xref)
    fun repairPdf(context: Context, uri: Uri, onProgress: (Float, String) -> Unit): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "repair")
        try {
            onProgress(0.35f, "Scanning PDF structure...")
            val doc = PDDocument.load(temp, MemoryUsageSetting.setupMixed(16 * 1024 * 1024))
            val rebuilt = PDDocument()
            for (i in 0 until doc.numberOfPages) {
                onProgress(0.35f + 0.5f * ((i + 1).toFloat() / doc.numberOfPages), "Rebuilding page ${i + 1}...")
                rebuilt.importPage(doc.getPage(i))
            }
            val out = FileUtils.createOutputFile(context, "repaired", "pdf")
            rebuilt.save(out)
            rebuilt.close()
            doc.close()
            onProgress(1f, "PDF repaired!")
            return out
        } finally {
            temp.delete()
        }
    }

    // 24. PROTECT PDF (AES encryption)
    fun protectPdf(
        context: Context,
        uri: Uri,
        password: String,
        onProgress: (Float, String) -> Unit
    ): File {
        if (password.length < 3) throw IllegalArgumentException("Password must be at least 3 characters.")
        val temp = FileUtils.copyUriToTempFile(context, uri, "protect")
        try {
            onProgress(0.4f, "Encrypting PDF...")
            PDDocument.load(temp).use { doc ->
                val ap = AccessPermission()
                val spp = StandardProtectionPolicy(password, password, ap).apply {
                    encryptionKeyLength = 128
                }
                doc.protect(spp)
                val out = FileUtils.createOutputFile(context, "protected", "pdf")
                doc.save(out)
                onProgress(1f, "PDF protected!")
                return out
            }
        } finally {
            temp.delete()
        }
    }

    // 25. UNLOCK PDF
    fun unlockPdf(
        context: Context,
        uri: Uri,
        password: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "unlock")
        try {
            onProgress(0.4f, "Decrypting PDF...")
            val doc = PDDocument.load(temp, password)
            doc.isAllSecurityToBeRemoved = true
            val out = FileUtils.createOutputFile(context, "unlocked", "pdf")
            doc.save(out)
            doc.close()
            onProgress(1f, "Password removed!")
            return out
        } finally {
            temp.delete()
        }
    }

    // 26. REDACT PDF (paints solid black box AND rasterizes page so text cannot be copied!)
    fun redactPdf(
        context: Context,
        uri: Uri,
        pageNumber: Int,
        leftFrac: Float,
        topFrac: Float,
        rightFrac: Float,
        bottomFrac: Float,
        onProgress: (Float, String) -> Unit
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "redact")
        try {
            val outDoc = PDDocument()
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    val targetIdx = (pageNumber - 1).coerceIn(0, count - 1)
                    for (i in 0 until count) {
                        onProgress((i + 1).toFloat() / count, "Processing page ${i + 1} of $count...")
                        renderer.openPage(i).use { page ->
                            val bmp = Bitmap.createBitmap(
                                (page.width * 1.8f).toInt().coerceAtMost(2000),
                                (page.height * 1.8f).toInt().coerceAtMost(2600),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            if (i == targetIdx) {
                                val canvas = android.graphics.Canvas(bmp)
                                val paint = android.graphics.Paint().apply {
                                    color = Color.BLACK
                                    style = android.graphics.Paint.Style.FILL
                                }
                                canvas.drawRect(
                                    leftFrac.coerceIn(0f, 1f) * bmp.width,
                                    topFrac.coerceIn(0f, 1f) * bmp.height,
                                    rightFrac.coerceIn(0f, 1f) * bmp.width,
                                    bottomFrac.coerceIn(0f, 1f) * bmp.height,
                                    paint
                                )
                            }
                            val pdPage = PDPage(PDRectangle(page.width.toFloat(), page.height.toFloat()))
                            outDoc.addPage(pdPage)
                            val xObj = JPEGFactory.createFromImage(outDoc, bmp, 0.9f)
                            PDPageContentStream(outDoc, pdPage).use { cs ->
                                cs.drawImage(xObj, 0f, 0f, pdPage.mediaBox.width, pdPage.mediaBox.height)
                            }
                            bmp.recycle()
                        }
                    }
                }
            }
            val out = FileUtils.createOutputFile(context, "redacted", "pdf")
            outDoc.save(out)
            outDoc.close()
            onProgress(1f, "Redaction permanently applied!")
            return out
        } finally {
            temp.delete()
        }
    }

    // 27. COMPARE PDF
    fun comparePdfs(
        context: Context,
        uri1: Uri,
        uri2: Uri,
        onProgress: (Float, String) -> Unit
    ): PdfCompareResult {
        val info1 = FileUtils.getFileInfo(context, uri1)
        val info2 = FileUtils.getFileInfo(context, uri2)
        onProgress(0.25f, "Reading first PDF...")
        val p1 = extractTextByPage(context, uri1)
        onProgress(0.55f, "Reading second PDF...")
        val p2 = extractTextByPage(context, uri2)

        onProgress(0.8f, "Comparing differences...")
        val lines1 = p1.joinToString("\n").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lines2 = p2.joinToString("\n").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val set1 = lines1.toSet()
        val set2 = lines2.toSet()

        val removed = lines1.filter { it !in set2 }.distinct().take(150)
        val added = lines2.filter { it !in set1 }.distinct().take(150)
        val unchanged = lines1.count { it in set2 }

        val reportLines = mutableListOf(
            "Comparison Summary",
            "Document A: ${info1.name} (${p1.size} pages)",
            "Document B: ${info2.name} (${p2.size} pages)",
            "Unchanged lines: $unchanged | Removed: ${removed.size} | Added: ${added.size}",
            "",
            "--- REMOVED FROM A ---"
        )
        if (removed.isEmpty()) reportLines.add("(none)") else removed.forEach { reportLines.add("- $it") }
        reportLines.add("")
        reportLines.add("+++ ADDED IN B +++")
        if (added.isEmpty()) reportLines.add("(none)") else added.forEach { reportLines.add("+ $it") }

        val reportFile = FileUtils.createOutputFile(context, "comparison_report", "pdf")
        OpenXmlConverter.textLinesToPdf(reportLines, "PDF Comparison Report", reportFile, fontSize = 11f)
        onProgress(1f, "Comparison finished!")
        return PdfCompareResult(
            file1Name = info1.name,
            file2Name = info2.name,
            file1Pages = p1.size,
            file2Pages = p2.size,
            addedLines = added,
            removedLines = removed,
            unchangedCount = unchanged,
            reportFile = reportFile
        )
    }

    // ==================== TEXT & TABLE HELPERS ====================
    fun extractTextByPage(
        context: Context,
        uri: Uri,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): List<String> {
        val temp = FileUtils.copyUriToTempFile(context, uri, "text")
        try {
            PDDocument.load(temp).use { doc ->
                val stripper = PDFTextStripper()
                val total = doc.numberOfPages
                val result = mutableListOf<String>()
                for (i in 1..total) {
                    onProgress(i.toFloat() / total, "Extracting text from page $i of $total...")
                    stripper.startPage = i
                    stripper.endPage = i
                    result.add(stripper.getText(doc).trim())
                }
                return result
            }
        } finally {
            temp.delete()
        }
    }

    fun extractTables(
        context: Context,
        uri: Uri,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): List<List<String>> {
        val pages = extractTextByPage(context, uri, onProgress)
        val rows = mutableListOf<List<String>>()
        pages.forEach { text ->
            text.lines().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isNotEmpty()) {
                    // Split by tabs, pipes, or 2+ consecutive spaces for table columns
                    val cols = when {
                        line.contains('\t') -> line.split('\t')
                        line.contains('|') -> line.split('|')
                        else -> line.split(Regex("\\s{2,}"))
                    }.map { it.trim() }.filter { it.isNotEmpty() }
                    if (cols.isNotEmpty()) rows.add(cols)
                }
            }
        }
        return rows
    }

    private fun sanitizeAscii(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch.code in 32..126) sb.append(ch) else sb.append(' ')
        }
        return sb.toString()
    }
}
