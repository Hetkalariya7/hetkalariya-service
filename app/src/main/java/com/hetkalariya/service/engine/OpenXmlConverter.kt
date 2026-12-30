package com.hetkalariya.service.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin, zero-dependency OpenXML converter for valid .docx, .xlsx, and .pptx files.
 * Works 100% offline with zero Apache POI bloat.
 */
object OpenXmlConverter {

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length + 16)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t', '\n', '\r' -> sb.append(ch)
                else -> if (ch.code >= 0x20) sb.append(ch)
            }
        }
        return sb.toString()
    }

    // ==================== CREATE VALID .DOCX ====================
    fun createDocx(pagesText: List<String>, outputFile: File, title: String = "Converted Document") {
        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            zipText(
                zip, "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""
            )
            zipText(
                zip, "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            )
            zipText(
                zip, "word/_rels/document.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            zipText(
                zip, "word/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:sz w:val="22"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="Heading 1"/>
    <w:rPr><w:b/><w:color w:val="2563EB"/><w:sz w:val="32"/></w:rPr>
  </w:style>
</w:styles>"""
            )

            val body = StringBuilder()
            body.append(
                """<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>${escapeXml(title)}</w:t></w:r></w:p>"""
            )
            pagesText.forEachIndexed { pageIndex, text ->
                if (pageIndex > 0) {
                    body.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                }
                if (pagesText.size > 1) {
                    body.append(
                        """<w:p><w:r><w:rPr><w:b/><w:color w:val="7C3AED"/><w:sz w:val="20"/></w:rPr><w:t>Page ${pageIndex + 1}</w:t></w:r></w:p>"""
                    )
                }
                text.replace("\r\n", "\n").split("\n").forEach { line ->
                    body.append(
                        """<w:p><w:r><w:t xml:space="preserve">${escapeXml(line)}</w:t></w:r></w:p>"""
                    )
                }
            }

            zipText(
                zip, "word/document.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $body
    <w:sectPr>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/>
    </w:sectPr>
  </w:body>
</w:document>"""
            )
        }
    }

    // ==================== PARSE .DOCX -> TEXT ====================
    fun extractTextFromDocx(file: File): List<String> {
        val paragraphs = mutableListOf<String>()
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("word/document.xml") ?: return emptyList()
            zip.getInputStream(entry).use { stream ->
                val parser = Xml.newPullParser()
                parser.setInput(stream, "UTF-8")
                var event = parser.eventType
                val currentPara = StringBuilder()
                var inText = false
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            val name = parser.name
                            if (name.endsWith(":t") || name == "t") inText = true
                            if (name.endsWith(":br") || name == "br") currentPara.append("\n")
                            if (name.endsWith(":tab") || name == "tab") currentPara.append("\t")
                        }
                        XmlPullParser.TEXT -> {
                            if (inText) currentPara.append(parser.text ?: "")
                        }
                        XmlPullParser.END_TAG -> {
                            val name = parser.name
                            if (name.endsWith(":t") || name == "t") inText = false
                            if (name.endsWith(":p") || name == "p") {
                                paragraphs.add(currentPara.toString())
                                currentPara.setLength(0)
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        }
        return paragraphs
    }

    // ==================== CREATE VALID .XLSX ====================
    fun createXlsx(rows: List<List<String>>, outputFile: File, sheetName: String = "Extracted Data") {
        val safeSheet = escapeXml(sheetName.take(31).ifEmpty { "Sheet1" })
        val sheetXml = StringBuilder()
        sheetXml.append(
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>"""
        )
        rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            sheetXml.append("""<row r="$rNum">""")
            row.forEachIndexed { cIdx, cellVal ->
                val colRef = columnLetter(cIdx) + rNum
                val num = cellVal.trim().replace(",", "").toDoubleOrNull()
                if (num != null && cellVal.trim().isNotEmpty() && !cellVal.startsWith("0") || cellVal == "0") {
                    sheetXml.append("""<c r="$colRef"><v>${escapeXml(num.toString())}</v></c>""")
                } else {
                    val styleAttr = if (rIdx == 0) """ s="1"""" else ""
                    sheetXml.append(
                        """<c r="$colRef" t="inlineStr"$styleAttr><is><t>${escapeXml(cellVal)}</t></is></c>"""
                    )
                }
            }
            sheetXml.append("</row>")
        }
        sheetXml.append("</sheetData></worksheet>")

        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            zipText(
                zip, "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            zipText(
                zip, "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            zipText(
                zip, "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            zipText(
                zip, "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="$safeSheet" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            zipText(
                zip, "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF2563EB"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )
            zipText(zip, "xl/worksheets/sheet1.xml", sheetXml.toString())
        }
    }

    // ==================== PARSE .XLSX OR .CSV -> ROWS ====================
    fun extractRowsFromSpreadsheet(file: File): List<List<String>> {
        if (file.extension.lowercase() == "csv") {
            return file.readLines().map { line ->
                parseCsvLine(line)
            }
        }
        val sharedStrings = mutableListOf<String>()
        val rows = mutableListOf<List<String>>()
        ZipFile(file).use { zip ->
            zip.getEntry("xl/sharedStrings.xml")?.let { entry ->
                zip.getInputStream(entry).use { stream ->
                    val parser = Xml.newPullParser()
                    parser.setInput(stream, "UTF-8")
                    var event = parser.eventType
                    val buf = StringBuilder()
                    var inT = false
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                if (parser.name == "t") inT = true
                                if (parser.name == "si") buf.setLength(0)
                            }
                            XmlPullParser.TEXT -> if (inT) buf.append(parser.text ?: "")
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "t") inT = false
                                if (parser.name == "si") sharedStrings.add(buf.toString())
                            }
                        }
                        event = parser.next()
                    }
                }
            }
            val sheetEntry = zip.getEntry("xl/worksheets/sheet1.xml") ?: return rows
            zip.getInputStream(sheetEntry).use { stream ->
                val parser = Xml.newPullParser()
                parser.setInput(stream, "UTF-8")
                var event = parser.eventType
                var currentRow = mutableListOf<String>()
                var cellType = ""
                var inVal = false
                val valBuf = StringBuilder()
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> when (parser.name) {
                            "row" -> currentRow = mutableListOf()
                            "c" -> cellType = parser.getAttributeValue(null, "t") ?: ""
                            "v", "t" -> {
                                inVal = true
                                valBuf.setLength(0)
                            }
                        }
                        XmlPullParser.TEXT -> if (inVal) valBuf.append(parser.text ?: "")
                        XmlPullParser.END_TAG -> when (parser.name) {
                            "v", "t" -> {
                                inVal = false
                                val raw = valBuf.toString()
                                val resolved = if (cellType == "s") {
                                    sharedStrings.getOrNull(raw.toIntOrNull() ?: -1) ?: raw
                                } else raw
                                if (parser.name == "v" || cellType == "inlineStr") {
                                    currentRow.add(resolved)
                                }
                            }
                            "row" -> if (currentRow.isNotEmpty()) rows.add(currentRow)
                        }
                    }
                    event = parser.next()
                }
            }
        }
        return rows
    }

    // ==================== CREATE VALID .PPTX FROM SLIDE IMAGES ====================
    fun createPptx(slideImages: List<Bitmap>, outputFile: File) {
        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            val count = slideImages.size
            val slideOverrides = (1..count).joinToString("\n") {
                """  <Override PartName="/ppt/slides/slide$it.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
            }
            zipText(
                zip, "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
  <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
$slideOverrides
</Types>"""
            )
            zipText(
                zip, "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""
            )
            val presRels = (1..count).joinToString("\n") {
                """  <Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$it.xml"/>"""
            }
            zipText(
                zip, "ppt/_rels/presentation.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
$presRels
</Relationships>"""
            )
            val sldIds = (1..count).joinToString("\n") {
                """    <p:sldId id="${255 + it}" r:id="rId${it + 1}"/>"""
            }
            // Widescreen 16:9 EMU: 12192000 x 6858000
            zipText(
                zip, "ppt/presentation.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
  <p:sldIdLst>
$sldIds
  </p:sldIdLst>
  <p:sldSz cx="12192000" cy="6858000" type="screen16x9"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""
            )
            zipText(
                zip, "ppt/slideMasters/slideMaster1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""
            )
            zipText(
                zip, "ppt/slideMasters/_rels/slideMaster1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>"""
            )
            zipText(
                zip, "ppt/slideLayouts/slideLayout1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
</p:sldLayout>"""
            )
            zipText(
                zip, "ppt/slideLayouts/_rels/slideLayout1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""
            )

            slideImages.forEachIndexed { idx, bmp ->
                val slideNum = idx + 1
                val imgStream = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, imgStream)
                zipBytes(zip, "ppt/media/image$slideNum.jpg", imgStream.toByteArray())

                // Compute aspect-fit inside 12192000 x 6858000 EMU
                val maxW = 12192000L
                val maxH = 6858000L
                val scale = minOf(maxW.toFloat() / bmp.width, maxH.toFloat() / bmp.height)
                val cx = (bmp.width * scale).toLong()
                val cy = (bmp.height * scale).toLong()
                val ox = (maxW - cx) / 2
                val oy = (maxH - cy) / 2

                zipText(
                    zip, "ppt/slides/_rels/slide$slideNum.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$slideNum.jpg"/>
</Relationships>"""
                )
                zipText(
                    zip, "ppt/slides/slide$slideNum.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr/>
      <p:pic>
        <p:nvPicPr>
          <p:cNvPr id="2" name="SlideImage$slideNum"/>
          <p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr>
          <p:nvPr/>
        </p:nvPicPr>
        <p:blipFill>
          <a:blip r:embed="rId2"/>
          <a:stretch><a:fillRect/></a:stretch>
        </p:blipFill>
        <p:spPr>
          <a:xfrm><a:off x="$ox" y="$oy"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
        </p:spPr>
      </p:pic>
    </p:spTree>
  </p:cSld>
</p:sld>"""
                )
            }
        }
    }

    // ==================== PARSE .PPTX -> PDF ====================
    fun pptxToPdf(pptxFile: File, outputFile: File, onProgress: (Float, String) -> Unit = { _, _ -> }) {
        val pdf = PdfDocument()
        ZipFile(pptxFile).use { zip ->
            val slideEntries = zip.entries().toList()
                .filter { it.name.matches(Regex("ppt/slides/slide\\d+\\.xml")) }
                .sortedBy {
                    Regex("slide(\\d+)\\.xml").find(it.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                }
            if (slideEntries.isEmpty()) {
                throw IllegalArgumentException("No slides found in presentation.")
            }

            val pageW = 960
            val pageH = 540
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E3A8A")
                textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 15f
                typeface = Typeface.SANS_SERIF
            }
            val barPaint = Paint().apply { color = Color.parseColor("#2563EB") }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 11f
            }

            slideEntries.forEachIndexed { idx, entry ->
                onProgress((idx + 1).toFloat() / slideEntries.size, "Converting slide ${idx + 1} of ${slideEntries.size}...")
                val texts = mutableListOf<String>()
                zip.getInputStream(entry).use { stream ->
                    val parser = Xml.newPullParser()
                    parser.setInput(stream, "UTF-8")
                    var event = parser.eventType
                    var inText = false
                    val buf = StringBuilder()
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                if (parser.name.endsWith(":t") || parser.name == "t") {
                                    inText = true
                                    buf.setLength(0)
                                }
                            }
                            XmlPullParser.TEXT -> if (inText) buf.append(parser.text ?: "")
                            XmlPullParser.END_TAG -> {
                                if (parser.name.endsWith(":t") || parser.name == "t") {
                                    inText = false
                                    val t = buf.toString().trim()
                                    if (t.isNotEmpty()) texts.add(t)
                                }
                            }
                        }
                        event = parser.next()
                    }
                }

                // Check if slide has an embedded image
                val relPath = "ppt/slides/_rels/${entry.name.substringAfterLast('/')}.rels"
                var embeddedBitmap: Bitmap? = null
                zip.getEntry(relPath)?.let { relEntry ->
                    val relXml = zip.getInputStream(relEntry).bufferedReader().readText()
                    val imgMatch = Regex("""Target="\.\./media/([^"]+\.(?:jpg|jpeg|png))"""").find(relXml)
                    if (imgMatch != null) {
                        val mediaEntry = zip.getEntry("ppt/media/${imgMatch.groupValues[1]}")
                        if (mediaEntry != null) {
                            zip.getInputStream(mediaEntry).use { s ->
                                embeddedBitmap = BitmapFactory.decodeStream(s)
                            }
                        }
                    }
                }

                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                if (embeddedBitmap != null && texts.isEmpty()) {
                    val bmp = embeddedBitmap!!
                    val scale = minOf(pageW.toFloat() / bmp.width, pageH.toFloat() / bmp.height)
                    val w = (bmp.width * scale).toInt()
                    val h = (bmp.height * scale).toInt()
                    val left = (pageW - w) / 2
                    val top = (pageH - h) / 2
                    canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), Rect(left, top, left + w, top + h), null)
                    bmp.recycle()
                } else {
                    canvas.drawRect(0f, 0f, pageW.toFloat(), 8f, barPaint)
                    canvas.drawText("Slide ${idx + 1}", pageW - 90f, pageH - 20f, mutedPaint)
                    var y = 64f
                    if (texts.isNotEmpty()) {
                        canvas.drawText(texts.first().take(58), 48f, y, titlePaint)
                        y += 42f
                    }
                    texts.drop(1).forEach { line ->
                        if (y < pageH - 50f) {
                            wrapLine(line, bodyPaint, (pageW - 96f)).forEach { wrapped ->
                                if (y < pageH - 42f) {
                                    canvas.drawText("• $wrapped", 56f, y, bodyPaint)
                                    y += 24f
                                }
                            }
                            y += 6f
                        }
                    }
                    embeddedBitmap?.let { bmp ->
                        val dst = RectF(pageW - 280f, 110f, pageW - 44f, pageH - 60f)
                        canvas.drawBitmap(bmp, null, dst, null)
                        bmp.recycle()
                    }
                }
                pdf.finishPage(page)
            }
        }
        FileOutputStream(outputFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    // ==================== RENDER PARAGRAPHS -> PDF ====================
    fun textLinesToPdf(
        lines: List<String>,
        title: String,
        outputFile: File,
        fontSize: Float = 12f
    ) {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 48f
        val maxWidth = pageW - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = fontSize
            typeface = Typeface.SANS_SERIF
        }
        val lineHeight = fontSize * 1.55f
        val wrappedAll = mutableListOf<String>()
        lines.forEach { raw ->
            if (raw.isBlank()) wrappedAll.add("")
            else wrappedAll.addAll(wrapLine(raw, bodyPaint, maxWidth))
        }

        var pageNum = 1
        var idx = 0
        while (idx < wrappedAll.size || pageNum == 1) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            var y = margin + 12f
            if (pageNum == 1 && title.isNotBlank()) {
                canvas.drawText(title.take(60), margin, y, titlePaint)
                y += 14f
                val divider = Paint().apply {
                    color = Color.parseColor("#7C3AED")
                    strokeWidth = 2f
                }
                canvas.drawLine(margin, y, pageW - margin, y, divider)
                y += 24f
            }
            while (idx < wrappedAll.size && y < pageH - margin) {
                canvas.drawText(wrappedAll[idx], margin, y, bodyPaint)
                y += lineHeight
                idx++
            }
            val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 9f
            }
            canvas.drawText("Page $pageNum  •  Hetkalariya Service", margin, pageH - 22f, footPaint)
            pdf.finishPage(page)
            pageNum++
            if (idx >= wrappedAll.size) break
        }
        FileOutputStream(outputFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    // ==================== RENDER TABLE ROWS -> PDF ====================
    fun tableToPdf(rows: List<List<String>>, title: String, outputFile: File) {
        val pdf = PdfDocument()
        val pageW = 842 // Landscape A4 for tables
        val pageH = 595
        val margin = 32f
        val maxCols = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val colW = (pageW - margin * 2) / maxCols.coerceAtMost(10)
        val rowH = 26f

        val headerBg = Paint().apply { color = Color.parseColor("#2563EB") }
        val altBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        var rowIdx = 0
        var pageNum = 1
        while (rowIdx < rows.size || pageNum == 1) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            val canvas: Canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            var y = margin + 16f
            canvas.drawText(title, margin, y, titlePaint)
            y += 18f

            while (rowIdx < rows.size && y + rowH < pageH - margin) {
                val row = rows[rowIdx]
                val isHeader = rowIdx == 0
                val displayCols = minOf(maxCols, 10)
                if (isHeader) {
                    canvas.drawRect(margin, y, margin + colW * displayCols, y + rowH, headerBg)
                } else if (rowIdx % 2 == 0) {
                    canvas.drawRect(margin, y, margin + colW * displayCols, y + rowH, altBg)
                }
                for (c in 0 until displayCols) {
                    val x = margin + c * colW
                    canvas.drawRect(x, y, x + colW, y + rowH, borderPaint)
                    val value = row.getOrNull(c)?.take(22) ?: ""
                    canvas.drawText(value, x + 5f, y + 17f, if (isHeader) headerText else cellText)
                }
                y += rowH
                rowIdx++
            }
            pdf.finishPage(page)
            pageNum++
            if (rowIdx >= rows.size) break
        }
        FileOutputStream(outputFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString().trim())
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
        }
        out.add(cur.toString().trim())
        return out
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun wrapLine(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("")
        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = w
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        return lines
    }

    private fun zipText(zip: ZipOutputStream, path: String, content: String) {
        zipBytes(zip, path, content.toByteArray(Charsets.UTF_8))
    }

    private fun zipBytes(zip: ZipOutputStream, path: String, data: ByteArray) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(data)
        zip.closeEntry()
    }
}
