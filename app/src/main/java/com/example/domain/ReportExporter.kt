package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ReportExporter {

    fun exportPdf(context: Context, report: GeneratedReport): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = report.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
            val file = File(exportDir, "${safeName}_${System.currentTimeMillis()}.pdf")

            try {
                writeAndroidPdf(file, report)
            } catch (_: Throwable) {
                writePureKotlinPdf(file, report)
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeAndroidPdf(file: File, report: GeneratedReport) {
        val document = PdfDocument()
        val pageWidth = 842 // A4 landscape
        val pageHeight = 595
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0D6E52")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 10f
        }
        val headerPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#0D6E52")
            style = Paint.Style.FILL
        }
        val cellPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
        }
        val rowAltPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }

        val colCount = report.headers.size.coerceAtLeast(1)
        val usableWidth = pageWidth - (margin * 2)
        val colWidth = usableWidth / colCount

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas
        var y = margin + 16f

        fun drawHeaderBlock() {
            canvas.drawText(report.title, margin, y, titlePaint)
            y += 16f
            canvas.drawText(report.subtitle, margin, y, subPaint)
            y += 18f

            if (report.summaryCards.isNotEmpty() && pageNum == 1) {
                val summaryLine = report.summaryCards.joinToString("   |   ") { "${it.first}: ${it.second}" }
                canvas.drawText(summaryLine, margin, y, subPaint)
                y += 18f
            }

            canvas.drawRect(margin, y, pageWidth - margin, y + 20f, headerBgPaint)
            report.headers.forEachIndexed { idx, h ->
                val x = margin + idx * colWidth + 4f
                canvas.drawText(h.take(22), x, y + 13f, headerPaint)
            }
            y += 22f
        }

        drawHeaderBlock()

        report.rows.forEachIndexed { rowIdx, row ->
            if (y > pageHeight - margin - 24f) {
                document.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                y = margin + 16f
                drawHeaderBlock()
            }
            if (rowIdx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + 18f, rowAltPaint)
            }
            row.forEachIndexed { colIdx, cell ->
                val x = margin + colIdx * colWidth + 4f
                canvas.drawText(cell.take(28), x, y + 12f, cellPaint)
            }
            y += 18f
        }

        document.finishPage(page)
        FileOutputStream(file).use { document.writeTo(it) }
        document.close()
    }

    private fun writePureKotlinPdf(file: File, report: GeneratedReport) {
        fun esc(s: String): String = s
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .replace(Regex("[^\\x20-\\x7E]"), " ")

        val lines = buildList {
            add(report.title)
            add(report.subtitle)
            if (report.summaryCards.isNotEmpty()) {
                add(report.summaryCards.joinToString(" | ") { "${it.first}: ${it.second}" })
            }
            add(report.headers.joinToString(" | "))
            report.rows.take(40).forEach { row -> add(row.joinToString(" | ")) }
        }

        val streamContent = buildString {
            append("BT\n/F1 10 Tf\n36 560 Td\n14 TL\n")
            lines.forEachIndexed { idx, line ->
                if (idx == 0) append("(${esc(line)}) Tj\n")
                else append("T* (${esc(line)}) Tj\n")
            }
            append("ET\n")
        }

        val obj1 = "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n"
        val obj2 = "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n"
        val obj3 = "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 842 595] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n"
        val obj4 = "4 0 obj << /Length ${streamContent.toByteArray(Charsets.US_ASCII).size} >> stream\n${streamContent}endstream endobj\n"
        val obj5 = "5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n"

        val header = "%PDF-1.4\n"
        val objs = listOf(obj1, obj2, obj3, obj4, obj5)
        val offsets = mutableListOf<Int>()
        var cursor = header.length
        objs.forEach { o ->
            offsets.add(cursor)
            cursor += o.length
        }

        val pdfText = buildString {
            append(header)
            objs.forEach { append(it) }
            val xrefOffset = length
            append("xref\n0 6\n0000000000 65535 f \n")
            offsets.forEach { off ->
                append("${off.toString().padStart(10, '0')} 00000 n \n")
            }
            append("trailer << /Size 6 /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        }
        file.writeText(pdfText, Charsets.US_ASCII)
    }

    /**
     * Generates a genuine OpenXML .xlsx spreadsheet archive readable by Microsoft Excel,
     * Google Sheets, and LibreOffice without external dependencies.
     */
    fun exportExcelXlsx(context: Context, report: GeneratedReport): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = report.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
            val file = File(exportDir, "${safeName}_${System.currentTimeMillis()}.xlsx")

            fun escapeXml(text: String): String = text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")

            fun colLetter(index: Int): String {
                var n = index
                val sb = StringBuilder()
                while (n >= 0) {
                    sb.insert(0, ('A' + (n % 26)))
                    n = (n / 26) - 1
                }
                return sb.toString()
            }

            val allRows = mutableListOf<List<String>>()
            allRows.add(listOf(report.title))
            allRows.add(listOf(report.subtitle))
            if (report.summaryCards.isNotEmpty()) {
                allRows.add(report.summaryCards.map { "${it.first}: ${it.second}" })
            }
            allRows.add(emptyList())
            allRows.add(report.headers)
            allRows.addAll(report.rows)

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                allRows.forEachIndexed { rIdx, row ->
                    val rowNum = rIdx + 1
                    append("""<row r="$rowNum">""")
                    row.forEachIndexed { cIdx, cellVal ->
                        val cellRef = "${colLetter(cIdx)}$rowNum"
                        append("""<c r="$cellRef" t="inlineStr"><is><t>${escapeXml(cellVal)}</t></is></c>""")
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }

            ZipOutputStream(FileOutputStream(file)).use { zip ->
                fun writeEntry(name: String, content: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }

                writeEntry(
                    "[Content_Types].xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
                )
                writeEntry(
                    "_rels/.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
                )
                writeEntry(
                    "xl/workbook.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="Laporan" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
                )
                writeEntry(
                    "xl/_rels/workbook.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
                )
                writeEntry("xl/worksheets/sheet1.xml", sheetXml)
            }

            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
