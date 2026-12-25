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
import com.mg.reg.models.DebtRecord
import com.mg.reg.models.ExpenseEntry
import com.mg.reg.models.ExpenseGroup
import com.mg.reg.models.ShoppingItem
import com.mg.reg.models.ShoppingList
import com.mg.reg.models.Transaction
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportHelper {

    private fun sanitizeFileToken(raw: String): String {
        val cleaned = raw
            .replace("‏", "")
            .replace("‎", "")
            .replace(Regex("""[\\/:*?"<>|]+"""), " ")
            .replace(Regex("""\s+"""), "_")
            .trim('_')
        return cleaned.take(32).ifBlank { "item" }
    }

    fun buildCleanFileName(
        prefix: String,
        extension: String,
        tag: String? = null,
        includeTime: Boolean = false
    ): String {
        val pattern = if (includeTime) "yyyy-MM-dd_HH-mm" else "yyyy-MM-dd"
        val stamp = SimpleDateFormat(pattern, Locale.US).format(Date())
        val safePrefix = sanitizeFileToken(prefix)
        val safeExt = extension.trim().removePrefix(".").lowercase(Locale.US)
        val cleanTag = tag?.trim()?.takeIf { it.isNotBlank() }?.let { sanitizeFileToken(it) }
        return if (cleanTag != null) {
            "MG_${safePrefix}_${cleanTag}_${stamp}.$safeExt"
        } else {
            "MG_${safePrefix}_${stamp}.$safeExt"
        }
    }

    private fun splitNameAndExt(displayName: String): Pair<String, String> {
        val dot = displayName.lastIndexOf('.')
        return if (dot > 0) displayName.substring(0, dot) to displayName.substring(dot) else displayName to ""
    }

    private fun resolveUniqueMediaStoreName(
        context: Context,
        displayName: String
    ): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return displayName
        val (base, ext) = splitNameAndExt(displayName)
        val resolver = context.contentResolver
        val projection = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
        val existing = mutableSetOf<String>()
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            arrayOf("%${Environment.DIRECTORY_DOWNLOADS}%", "$base%$ext"),
            null
        )?.use { cursor ->
            val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                if (nameCol >= 0) {
                    cursor.getString(nameCol)?.let { existing.add(it) }
                }
            }
        }
        if (displayName !in existing) return displayName
        var counter = 2
        while ("${base}_$counter$ext" in existing) counter++
        return "${base}_$counter$ext"
    }

    private fun resolveUniqueFile(dir: File, displayName: String): File {
        val initial = File(dir, displayName)
        if (!initial.exists()) return initial
        val (base, ext) = splitNameAndExt(displayName)
        var counter = 2
        var candidate = File(dir, "${base}_$counter$ext")
        while (candidate.exists()) {
            counter++
            candidate = File(dir, "${base}_$counter$ext")
        }
        return candidate
    }

    private fun resolveUniqueDocumentName(pickedDir: DocumentFile, displayName: String): String {
        if (pickedDir.findFile(displayName) == null) return displayName
        val (base, ext) = splitNameAndExt(displayName)
        var counter = 2
        var candidate = "${base}_$counter$ext"
        while (pickedDir.findFile(candidate) != null) {
            counter++
            candidate = "${base}_$counter$ext"
        }
        return candidate
    }

    fun exportDailyXlsx(
        context: Context,
        repo: LedgerRepository,
        dateLabel: String,
        transactions: List<Transaction>
    ): String {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تقرير المهام اليومية - Mg Reg 0.13.0", "", "", "", "", ""))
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

        val xlsxBytes = buildXlsxBytes("Daily_Report", rows)
        val safeName = buildCleanFileName("Daily", "xlsx", dateLabel)
        return saveToConfiguredDestination(
            context,
            repo,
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
        var sum = 0.0
        transactions.forEach { sum += it.amount }
        val pdfBytes = buildArabicReportPdf(
            reportTitle = "فاتورة وتقرير المهام اليومية - Mg Reg 0.13.0",
            summaryLines = listOf(
                "تاريخ التقرير: $dateLabel",
                "إجمالي العمليات: ${repo.formatNumber(sum)}  |  عدد العمليات: ${transactions.size}"
            ),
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
        val safeName = buildCleanFileName("Daily", "pdf", dateLabel)
        return saveToConfiguredDestination(context, repo, safeName, "application/pdf", pdfBytes)
    }

    fun exportFundExcel(
        context: Context,
        repo: LedgerRepository,
        fund: BudgetFund,
        remaining: Double,
        expenses: List<BudgetExpense>
    ): String {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تقرير المبلغ المخصص - Mg Reg 0.13.0", "", "", "", "", ""))
        rows.add(listOf("العنوان", fund.title, "التاريخ", fund.dateText, "", ""))
        rows.add(
            listOf(
                "المبلغ المخصص الأساسي",
                repo.formatNumber(fund.initialAmount),
                "الرصيد المتبقي",
                repo.formatNumber(remaining),
                "",
                ""
            )
        )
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
        val xlsxBytes = buildXlsxBytes("Budget_Report", rows)
        val safeName = buildCleanFileName("Budget", "xlsx", fund.title)
        return saveToConfiguredDestination(
            context,
            repo,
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
            reportTitle = "فاتورة وتقرير المخصص: ${fund.title} - Mg Reg 0.13.0",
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
        val safeName = buildCleanFileName("Budget", "pdf", fund.title)
        return saveToConfiguredDestination(context, repo, safeName, "application/pdf", pdfBytes)
    }

    fun exportShoppingListExcel(
        context: Context,
        repo: LedgerRepository,
        list: ShoppingList,
        total: Double,
        items: List<ShoppingItem>
    ): String {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("قائمة وفاتورة المشتريات - Mg Reg 0.13.0", "", "", "", ""))
        rows.add(listOf("اسم القائمة", list.title, "التاريخ", list.dateText, ""))
        rows.add(listOf("إجمالي المشتريات", repo.formatNumber(total), "عدد الأصناف", items.size.toString(), ""))
        rows.add(listOf("", "", "", "", ""))
        rows.add(listOf("م", "الصنف / المشتريات", "المبلغ", "الحالة", "التاريخ"))
        items.forEachIndexed { idx, item ->
            rows.add(
                listOf(
                    (idx + 1).toString(),
                    item.name.ifBlank { (idx + 1).toString() },
                    repo.formatNumber(item.amount),
                    if (item.isPurchased) "تم الشراء" else "قيد الشراء",
                    item.dateText
                )
            )
        }
        val xlsxBytes = buildXlsxBytes("Shopping_List", rows)
        val safeName = buildCleanFileName("Shopping", "xlsx", list.title)
        return saveToConfiguredDestination(
            context,
            repo,
            safeName,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes
        )
    }

    fun exportShoppingListPdf(
        context: Context,
        repo: LedgerRepository,
        list: ShoppingList,
        total: Double,
        items: List<ShoppingItem>
    ): String {
        val pdfBytes = buildArabicReportPdf(
            reportTitle = "قائمة وفاتورة المشتريات: ${list.title} - Mg Reg 0.13.0",
            summaryLines = listOf(
                "التاريخ: ${list.dateText}  |  عدد الأصناف: ${items.size}",
                "إجمالي المبلغ: ${repo.formatNumber(total)}"
            ),
            tableHeaders = listOf("م", "الصنف / المشتريات", "المبلغ", "الحالة"),
            tableRows = items.mapIndexed { idx, item ->
                listOf(
                    (idx + 1).toString(),
                    item.name.ifBlank { (idx + 1).toString() },
                    repo.formatNumber(item.amount),
                    if (item.isPurchased) "تم الشراء ✓" else "مطلوب"
                )
            }
        )
        val safeName = buildCleanFileName("Shopping", "pdf", list.title)
        return saveToConfiguredDestination(context, repo, safeName, "application/pdf", pdfBytes)
    }

    fun exportExpenseGroupExcel(
        context: Context,
        repo: LedgerRepository,
        group: ExpenseGroup,
        total: Double,
        entries: List<ExpenseEntry>
    ): String {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تقرير المصروفات - Mg Reg 0.13.0", "", "", "", ""))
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
        val xlsxBytes = buildXlsxBytes("Expenses_Report", rows)
        val safeName = buildCleanFileName("Expenses", "xlsx", group.title)
        return saveToConfiguredDestination(
            context,
            repo,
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
            reportTitle = "فاتورة وتقرير المصروفات: ${group.title} - Mg Reg 0.13.0",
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
        val safeName = buildCleanFileName("Expenses", "pdf", group.title)
        return saveToConfiguredDestination(context, repo, safeName, "application/pdf", pdfBytes)
    }

    fun exportDebtPersonXlsx(
        context: Context,
        repo: LedgerRepository,
        personName: String,
        records: List<DebtRecord>
    ): String {
        val totalOrig = records.sumOf { it.originalAmount }
        val totalPaid = records.sumOf { it.paidAmount }
        val totalRem = records.sumOf { it.remainingAmount }

        val rows = mutableListOf<List<String>>()
        rows.add(listOf("كشف حساب وسجل سداد: $personName", "", "", "", "", ""))
        rows.add(
            listOf(
                "إجمالي الأصلي", repo.formatNumber(totalOrig),
                "إجمالي المسدد", repo.formatNumber(totalPaid),
                "إجمالي المتبقي", repo.formatNumber(totalRem)
            )
        )
        rows.add(listOf("", "", "", "", "", ""))
        rows.add(listOf("الفئة", "الأصلي", "المسدد", "المتبقي", "التاريخ", "الملاحظات وسجل السداد"))

        records.forEach { r ->
            val catLabel = if (r.category == "LENT") "لنا" else "علينا"
            val details = buildList {
                if (r.note.isNotBlank()) add("ملاحظة: ${r.note}")
                if (r.editHistory.isNotBlank()) add(r.editHistory.replace("\n", " | "))
            }.joinToString(" // ")

            rows.add(
                listOf(
                    catLabel,
                    repo.formatNumber(r.originalAmount),
                    repo.formatNumber(r.paidAmount),
                    repo.formatNumber(r.remainingAmount),
                    r.dateText,
                    details
                )
            )
        }

        val bytes = buildXlsxBytes("Debts_${sanitizeFileToken(personName)}", rows)
        val safeName = buildCleanFileName("Debt", "xlsx", personName)
        return saveToConfiguredDestination(
            context,
            repo,
            safeName,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            bytes
        )
    }

    fun exportDebtPersonPdf(
        context: Context,
        repo: LedgerRepository,
        personName: String,
        records: List<DebtRecord>
    ): String {
        val totalOrig = records.sumOf { it.originalAmount }
        val totalPaid = records.sumOf { it.paidAmount }
        val totalRem = records.sumOf { it.remainingAmount }

        val summaryLines = mutableListOf(
            "الأصلي: ${repo.formatNumber(totalOrig)}  |  المسدد: ${repo.formatNumber(totalPaid)}  |  المتبقي: ${repo.formatNumber(totalRem)}"
        )
        records.forEach { r ->
            val historyLines = r.editHistory.lines().filter { it.isNotBlank() }
            if (r.note.isNotBlank()) summaryLines.add("• ملاحظة (${r.dateText}): ${r.note}")
            historyLines.takeLast(4).forEach { line -> summaryLines.add(line) }
        }

        val pdfBytes = buildArabicReportPdf(
            reportTitle = "كشف حساب وسجل سداد: $personName - Mg Reg 0.13.0",
            summaryLines = summaryLines,
            tableHeaders = listOf("الفئة", "المبلغ", "المتبقي", "التاريخ"),
            tableRows = records.map { r ->
                val catLabel = if (r.category == "LENT") "لنا" else "علينا"
                listOf(
                    catLabel,
                    repo.formatNumber(r.originalAmount),
                    repo.formatNumber(r.remainingAmount),
                    r.dateText
                )
            }
        )

        val safeName = buildCleanFileName("Debt", "pdf", personName)
        return saveToConfiguredDestination(context, repo, safeName, "application/pdf", pdfBytes)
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
        val clean = s.replace("‏", "").replace("‎", "")
        return clean.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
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
        val sharedStrings = mutableListOf<String>()
        val sharedIndexMap = HashMap<String, Int>()

        fun getSharedIndex(text: String): Int {
            val clean = text.replace("‏", "").replace("‎", "")
            return sharedIndexMap.getOrPut(clean) {
                val idx = sharedStrings.size
                sharedStrings.add(clean)
                idx
            }
        }

        val sheetRowsXml = StringBuilder()
        val numRegex = Regex("^-?\\d+(\\.\\d+)?$")
        rows.forEachIndexed { rIdx, cols ->
            val rNum = rIdx + 1
            sheetRowsXml.append("<row r=\"$rNum\">")
            cols.forEachIndexed { cIdx, rawVal ->
                val ref = "${colLetter(cIdx)}$rNum"
                val trimmed = rawVal.replace("‏", "").replace("‎", "").trim()
                val numVal = trimmed.toDoubleOrNull()
                if (numVal != null && !trimmed.contains("/") && trimmed.matches(numRegex)) {
                    sheetRowsXml.append("<c r=\"$ref\"><v>$numVal</v></c>")
                } else {
                    val sIdx = getSharedIndex(trimmed)
                    sheetRowsXml.append("<c r=\"$ref\" t=\"s\"><v>$sIdx</v></c>")
                }
            }
            sheetRowsXml.append("</row>")
        }

        val sstXml = StringBuilder()
        sstXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sstXml.append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
        sharedStrings.forEach { str ->
            sstXml.append("<si><t xml:space=\"preserve\">${xmlEsc(str)}</t></si>")
        }
        sstXml.append("</sst>")

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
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
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
  <fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>
</styleSheet>"""

        val worksheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews>
    <sheetView rightToLeft="1" tabSelected="1" workbookViewId="0"/>
  </sheetViews>
  <cols>
    <col min="1" max="1" width="12" customWidth="1"/>
    <col min="2" max="2" width="28" customWidth="1"/>
    <col min="3" max="3" width="18" customWidth="1"/>
    <col min="4" max="4" width="20" customWidth="1"/>
    <col min="5" max="5" width="20" customWidth="1"/>
    <col min="6" max="6" width="24" customWidth="1"/>
  </cols>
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
            putEntry("xl/styles.xml", stylesXml)
            putEntry("xl/sharedStrings.xml", sstXml.toString())
            putEntry("xl/worksheets/sheet1.xml", worksheetXml)
        }
        return zipOut.toByteArray()
    }

    fun saveToConfiguredDestination(
        context: Context,
        repo: LedgerRepository,
        displayName: String,
        mimeType: String,
        data: ByteArray
    ): String {
        val customTree = repo.getBackupTreeUri()
        if (customTree.isNotBlank()) {
            try {
                val treeUri = Uri.parse(customTree)
                val pickedDir = DocumentFile.fromTreeUri(context, treeUri)
                if (pickedDir != null && pickedDir.canWrite()) {
                    val uniqueName = resolveUniqueDocumentName(pickedDir, displayName)
                    val newFile = pickedDir.createFile(mimeType, uniqueName)
                    if (newFile != null) {
                        context.contentResolver.openOutputStream(newFile.uri)?.use { out ->
                            out.write(data)
                        }
                        return "المجلد المخصص/$uniqueName"
                    }
                }
            } catch (_: Exception) {
            }
        }
        return writeToDownloads(context, displayName, mimeType, data)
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
            if (!pickedDir.canWrite()) return null
            val uniqueName = resolveUniqueDocumentName(pickedDir, fileName)
            val newFile = pickedDir.createFile("application/json", uniqueName) ?: return null
            context.contentResolver.openOutputStream(newFile.uri)?.use { out ->
                out.write(jsonText.toByteArray(Charsets.UTF_8))
            }
            newFile.uri.toString()
        } catch (_: Exception) {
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
                val uniqueName = resolveUniqueMediaStoreName(context, displayName)
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, uniqueName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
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
                    "Download/$uniqueName"
                } else {
                    savePublicDownloadFile(context, uniqueName, data)
                }
            } else {
                savePublicDownloadFile(context, displayName, data)
            }
        } catch (_: Exception) {
            savePublicDownloadFile(context, displayName, data)
        }
    }

    private fun savePublicDownloadFile(
        context: Context,
        displayName: String,
        data: ByteArray
    ): String {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists() && !dir.mkdirs()) {
            throw IllegalStateException("تعذر الوصول إلى مجلد التنزيلات العام (Download)")
        }
        val outFile = resolveUniqueFile(dir, displayName)
        FileOutputStream(outFile, false).use { stream ->
            stream.write(data)
        }
        return "Download/${outFile.name}"
    }
}
