package com.mg.reg.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.BudgetExpense
import com.mg.reg.models.BudgetFund
import com.mg.reg.models.ExpenseEntry
import com.mg.reg.models.ExpenseGroup
import com.mg.reg.models.Transaction
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportHelper {

    fun exportDailyXlsx(
        context: Context,
        repo: LedgerRepository,
        dateLabel: String,
        transactions: List<Transaction>
    ): String {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تقرير الإدخال اليومي - Mg Reg 0.9", "", "", "", "", ""))
        rows.add(listOf("التاريخ", dateLabel, "عدد العمليات", transactions.size.toString(), "", ""))
        rows.add(listOf("", "", "", "", "", ""))
        rows.add(listOf("م", "اسم العملية", "المبلغ", "من", "إلى", "وقت التسجيل"))
        var sum = 0.0
        transactions.forEachIndexed { idx, tx ->
            sum += tx.amount
            rows.add(
                listOf(
                    (idx + 1).toString(),
                    tx.opType.ifBlank { (idx + 1).toString() },
                    repo.formatNumber(tx.amount),
                    tx.fromParty,
                    tx.toParty,
                    tx.recordedAt
                )
            )
        }
        rows.add(listOf("", "الإجمالي", repo.formatNumber(sum), "", "", ""))

        val xlsxBytes = buildXlsxBytes("الإدخال اليومي", rows)
        val safeName = "Mg_Reg_0.9_Daily_${dateLabel.replace(" / ", "-").replace(" ", "_")}.xlsx"
        return writeToDownloads(
            context,
            safeName,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes
        )
    }

    fun exportDailyPdf(
        context: Context,
        repo: LedgerRepository,
        dateLabel: String,
        transactions: List<Transaction>
    ): String {
        val lines = mutableListOf<String>()
        lines.add("تاريخ التقرير: $dateLabel")
        var sum = 0.0
        transactions.forEach { sum += it.amount }
        lines.add("إجمالي العمليات: ${repo.formatNumber(sum)}  |  عدد العمليات: ${transactions.size}")
        lines.add("----------------------------------------------------------------------")
        transactions.forEachIndexed { idx, tx ->
            val title = tx.opType.ifBlank { (idx + 1).toString() }
            lines.add("${idx + 1} - $title | المبلغ: ${repo.formatNumber(tx.amount)} | ${tx.recordedAt}")
        }
        val pdfBytes = buildArabicReportPdf(
            reportTitle = "فاتورة وتقرير الإدخال اليومي - Mg Reg 0.9",
            summaryLines = lines.take(2),
            tableHeaders = listOf("م", "اسم العملية", "المبلغ", "التاريخ والوقت"),
            tableRows = transactions.mapIndexed { idx, tx ->
                listOf(
                    (idx + 1).toString(),
                    tx.opType.ifBlank { (idx + 1).toString() },
                    repo.formatNumber(tx.amount),
                    tx.recordedAt.ifBlank { tx.operationDate }
                )
            }
        )
        val safeName = "Mg_Reg_0.9_Daily_${dateLabel.replace(" / ", "-").replace(" ", "_")}.pdf"
        return writeToDownloads(context, safeName, "application/pdf", pdfBytes)
    }

    fun exportFundExcel(
        context: Context,
        repo: LedgerRepository,
        fund: BudgetFund,
        remaining: Double,
        expenses: List<BudgetExpense>
    ): String {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تقرير المبلغ المخصص - Mg Reg 0.9", "", "", "", "", ""))
        rows.add(listOf("العنوان", fund.title, "التاريخ", fund.dateText, "", ""))
        rows.add(listOf("المبلغ المخصص الأساسي", repo.formatNumber(fund.initialAmount), "الرصيد المتبقي", repo.formatNumber(remaining), "", ""))
        rows.add(listOf("", "", "", "", "", ""))
        rows.add(listOf("م", "العملية", "النوع", "المبلغ", "تاريخ العملية", "وقت التسجيل"))
        expenses.forEachIndexed { idx, e ->
            val typeStr = if (e.isAddition) "إضافة" else "خصم"
            val sign = if (e.isAddition) "+" else "-"
            rows.add(
                listOf(
                    (idx + 1).toString(),
                    e.title.ifBlank { (idx + 1).toString() },
                    typeStr,
                    "$sign${repo.formatNumber(e.amount)}",
                    e.dateText,
                    e.recordedAt
                )
            )
        }
        val xlsxBytes = buildXlsxBytes("المبالغ المخصصة", rows)
        val safeName = "Mg_Reg_0.9_Budget_${fund.title.replace(" ", "_")}.xlsx"
        return writeToDownloads(
            context,
            safeName,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes
        )
    }

    fun exportFundPdf(
        context: Context,
        repo: LedgerRepository,
        fund: BudgetFund,
        remaining: Double,
        expenses: List<BudgetExpense>
    ): String {
        val pdfBytes = buildArabicReportPdf(
            reportTitle = "فاتورة وتقرير المخصص: ${fund.title} - Mg Reg 0.9",
            summaryLines = listOf(
                "التاريخ: ${fund.dateText}  |  المبلغ المخصص الأساسي: ${repo.formatNumber(fund.initialAmount)}",
                "الرصيد المتبقي: ${repo.formatNumber(remaining)}  |  عدد العمليات: ${expenses.size}"
            ),
            tableHeaders = listOf("م", "العملية", "المبلغ", "التاريخ"),
            tableRows = expenses.mapIndexed { idx, e ->
                val sign = if (e.isAddition) "+" else "-"
                listOf(
                    (idx + 1).toString(),
                    e.title.ifBlank { (idx + 1).toString() },
                    "$sign${repo.formatNumber(e.amount)}",
                    e.dateText
                )
            }
        )
        val safeName = "Mg_Reg_0.9_Budget_${fund.title.replace(" ", "_")}.pdf"
        return writeToDownloads(context, safeName, "application/pdf", pdfBytes)
    }

    fun exportExpenseGroupExcel(
        context: Context,
        repo: LedgerRepository,
        group: ExpenseGroup,
        total: Double,
        entries: List<ExpenseEntry>
    ): String {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تقرير المصروفات - Mg Reg 0.9", "", "", "", ""))
        rows.add(listOf("البند", group.title, "إجمالي المصروفات", repo.formatNumber(total), ""))
        rows.add(listOf("", "", "", "", ""))
        rows.add(listOf("م", "العملية", "المبلغ", "التاريخ", "وقت التسجيل"))
        entries.forEachIndexed { idx, e ->
            rows.add(
                listOf(
                    (idx + 1).toString(),
                    e.title.ifBlank { (idx + 1).toString() },
                    repo.formatNumber(e.amount),
                    e.dateText,
                    e.recordedAt
                )
            )
        }
        val xlsxBytes = buildXlsxBytes("المصروفات", rows)
        val safeName = "Mg_Reg_0.9_Expenses_${group.title.replace(" ", "_")}.xlsx"
        return writeToDownloads(
            context,
            safeName,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes
        )
    }

    fun exportExpenseGroupPdf(
        context: Context,
        repo: LedgerRepository,
        group: ExpenseGroup,
        total: Double,
        entries: List<ExpenseEntry>
    ): String {
        val pdfBytes = buildArabicReportPdf(
            reportTitle = "فاتورة وتقرير المصروفات: ${group.title} - Mg Reg 0.9",
            summaryLines = listOf(
                "إجمالي المصروفات التراكمي: ${repo.formatNumber(total)}  |  عدد العمليات: ${entries.size}"
            ),
            tableHeaders = listOf("م", "العملية", "المبلغ", "التاريخ"),
            tableRows = entries.mapIndexed { idx, e ->
                listOf(
                    (idx + 1).toString(),
                    e.title.ifBlank { (idx + 1).toString() },
                    repo.formatNumber(e.amount),
                    e.dateText
                )
            }
        )
        val safeName = "Mg_Reg_0.9_Expenses_${group.title.replace(" ", "_")}.pdf"
        return writeToDownloads(context, safeName, "application/pdf", pdfBytes)
    }

    private fun buildArabicReportPdf(
        reportTitle: String,
        summaryLines: List<String>,
        tableHeaders: List<String>,
        tableRows: List<List<String>>
    ): ByteArray {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        val bannerPaint = Paint().apply { color = Color.parseColor("#163A5F") }
        val bannerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 15f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val summaryBgPaint = Paint().apply { color = Color.parseColor("#EEF2F6") }
        val summaryTextPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val headerBgPaint = Paint().apply { color = Color.parseColor("#1E8E6E") }
        val headerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 11.5f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val rowEvenPaint = Paint().apply { color = Color.WHITE }
        val rowOddPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val cellTextPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            textAlign = Paint.Align.RIGHT
        }

        val marginX = 28f
        val contentWidth = pageWidth - marginX * 2
        val colWidths = listOf(42f, contentWidth - 42f - 110f - 135f, 110f, 135f)

        fun drawHeaderAndSummary(): Float {
            canvas.drawRect(marginX, 28f, pageWidth - marginX, 66f, bannerPaint)
            canvas.drawText(reportTitle, pageWidth - marginX - 12f, 52f, bannerTextPaint)

            var currY = 76f
            summaryLines.forEach { sLine ->
                canvas.drawRect(marginX, currY, pageWidth - marginX, currY + 26f, summaryBgPaint)
                canvas.drawRect(marginX, currY, pageWidth - marginX, currY + 26f, borderPaint)
                canvas.drawText(sLine, pageWidth - marginX - 10f, currY + 17f, summaryTextPaint)
                currY += 30f
            }

            currY += 8f
            canvas.drawRect(marginX, currY, pageWidth - marginX, currY + 28f, headerBgPaint)
            canvas.drawRect(marginX, currY, pageWidth - marginX, currY + 28f, borderPaint)
            var rightEdge = pageWidth - marginX
            tableHeaders.forEachIndexed { i, hText ->
                val cw = colWidths.getOrElse(i) { 100f }
                canvas.drawText(hText, rightEdge - 8f, currY + 18f, headerTextPaint)
                rightEdge -= cw
                if (i < tableHeaders.lastIndex) {
                    canvas.drawLine(rightEdge, currY, rightEdge, currY + 28f, borderPaint)
                }
            }
            return currY + 28f
        }

        var y = drawHeaderAndSummary()
        val rowH = 26f

        tableRows.forEachIndexed { idx, rCols ->
            if (y + rowH > pageHeight - 36f) {
                pdfDocument.finishPage(page)
                pageNum++
                page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = drawHeaderAndSummary()
            }
            val rowPaint = if (idx % 2 == 0) rowEvenPaint else rowOddPaint
            canvas.drawRect(marginX, y, pageWidth - marginX, y + rowH, rowPaint)
            canvas.drawRect(marginX, y, pageWidth - marginX, y + rowH, borderPaint)

            var rightEdge = pageWidth - marginX
            rCols.forEachIndexed { cIdx, valStr ->
                val cw = colWidths.getOrElse(cIdx) { 100f }
                val clipped = if (valStr.length > 34) valStr.take(32) + ".." else valStr
                canvas.drawText(clipped, rightEdge - 8f, y + 17f, cellTextPaint)
                rightEdge -= cw
                if (cIdx < rCols.lastIndex) {
                    canvas.drawLine(rightEdge, y, rightEdge, y + rowH, borderPaint)
                }
            }
            y += rowH
        }

        pdfDocument.finishPage(page)
        val out = ByteArrayOutputStream()
        pdfDocument.writeTo(out)
        pdfDocument.close()
        return out.toByteArray()
    }

    private fun xmlEsc(s: String): String {
        return s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace(""", "&quot;")
    }

    private fun colLetter(idx: Int): String {
        var n = idx + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun buildXlsxBytes(sheetName: String, rows: List<List<String>>): ByteArray {
        val safeSheet = xmlEsc(sheetName.take(31).ifBlank { "Sheet1" })
        val sheetRowsXml = StringBuilder()
        rows.forEachIndexed { rIdx, cols ->
            val rNum = rIdx + 1
            sheetRowsXml.append("<row r="$rNum">")
            cols.forEachIndexed { cIdx, rawVal ->
                val ref = "${colLetter(cIdx)}$rNum"
                val numVal = rawVal.trim().toDoubleOrNull()
                if (numVal != null && !rawVal.contains("/") && !rawVal.contains("-") && rawVal.trim().matches(Regex("^-?\d+(\.\d+)?$"))) {
                    sheetRowsXml.append("<c r="$ref"><v>$numVal</v></c>")
                } else {
                    sheetRowsXml.append("<c r="$ref" t="inlineStr"><is><t>${xmlEsc(rawVal)}</t></is></c>")
                }
            }
            sheetRowsXml.append("</row>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeSheet" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val worksheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews>
    <sheetView rightToLeft="1" activeTab="0" windowProtection="0" showFormulas="0" showGridLines="1" zoomScale="100" workbookViewId="0"/>
  </sheetViews>
  <sheetData>$sheetRowsXml</sheetData>
</worksheet>"""

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            fun putEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            putEntry("[Content_Types].xml", contentTypes)
            putEntry("_rels/.rels", rootRels)
            putEntry("xl/workbook.xml", workbookXml)
            putEntry("xl/_rels/workbook.xml.rels", workbookRels)
            putEntry("xl/worksheets/sheet1.xml", worksheetXml)
        }
        return zipOut.toByteArray()
    }

    fun saveBackupToCustomFolder(
        context: Context,
        treeUriString: String,
        fileName: String,
        jsonText: String
    ): String? {
        if (treeUriString.isBlank()) return null
        return try {
            val treeUri = Uri.parse(treeUriString)
            val pickedDir = DocumentFile.fromTreeUri(context, treeUri) ?: return null
            val newFile = pickedDir.createFile("application/json", fileName) ?: return null
            context.contentResolver.openOutputStream(newFile.uri)?.use { out ->
                out.write(jsonText.toByteArray(Charsets.UTF_8))
            }
            newFile.uri.toString()
        } catch (e: Exception) {
            null
        }
    }

    fun saveBackupToDownloads(context: Context, fileName: String, jsonText: String): String {
        return writeToDownloads(context, fileName, "application/json", jsonText.toByteArray(Charsets.UTF_8))
    }

    fun writeToDownloads(
        context: Context,
        displayName: String,
        mimeType: String,
        data: ByteArray
    ): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { stream: OutputStream ->
                        stream.write(data)
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Downloads/$displayName"
                } else {
                    saveFallbackFile(context, displayName, data)
                }
            } else {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, displayName)
                FileOutputStream(file).use { it.write(data) }
                file.absolutePath
            }
        } catch (_: Exception) {
            saveFallbackFile(context, displayName, data)
        }
    }

    private fun saveFallbackFile(context: Context, displayName: String, data: ByteArray): String {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, displayName)
        FileOutputStream(file).use { it.write(data) }
        return file.absolutePath
    }
}
