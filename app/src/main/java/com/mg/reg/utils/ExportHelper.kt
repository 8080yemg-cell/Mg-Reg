package com.mg.reg.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object ExportHelper {

    fun exportFundCsv(
        context: Context,
        repo: LedgerRepository,
        fund: BudgetFund,
        remaining: Double,
        expenses: List<BudgetExpense>
    ): String {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append("العنوان,${fund.title}\n")
        sb.append("التاريخ,${repo.normalizeDateToDMY(fund.dateText)}\n")
        sb.append("المبلغ المخصص,${repo.formatNumber(fund.initialAmount)}\n")
        sb.append("المبلغ المتبقي,${repo.formatNumber(remaining)}\n\n")
        sb.append("الرقم,العملية,النوع,المبلغ,تاريخ العملية,وقت التسجيل\n")

        expenses.forEachIndexed { idx, e ->
            val typeStr = if (e.isAddition) "إضافة" else "خصم"
            val sign = if (e.isAddition) "+" else "-"
            sb.append("${idx + 1},\"${e.title}\",$typeStr,$sign${repo.formatNumber(e.amount)},\"${repo.normalizeDateToDMY(e.dateText)}\",\"${e.recordedAt}\"\n")
        }

        val safeName = "MG_Reg_Budget_${fund.title.replace(" ", "_")}.csv"
        return writeToDownloads(context, safeName, "text/csv", sb.toString().toByteArray(Charsets.UTF_8))
    }

    fun exportFundPdf(
        context: Context,
        repo: LedgerRepository,
        fund: BudgetFund,
        remaining: Double,
        expenses: List<BudgetExpense>
    ): String {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 12f }

        var y = 40f
        canvas.drawText("MG Reg v0.5 - ${fund.title}", 30f, y, titlePaint)
        y += 26f
        canvas.drawText(
            "Date: ${repo.normalizeDateToDMY(fund.dateText)} | Base: ${repo.formatNumber(fund.initialAmount)} | Remaining: ${repo.formatNumber(remaining)}",
            30f,
            y,
            bodyPaint
        )
        y += 28f

        expenses.forEachIndexed { idx, e ->
            if (y > 800f) return@forEachIndexed
            val sign = if (e.isAddition) "+" else "-"
            canvas.drawText("${idx + 1}. ${e.title}  |  $sign${repo.formatNumber(e.amount)}  |  ${repo.normalizeDateToDMY(e.dateText)}", 30f, y, bodyPaint)
            y += 20f
        }

        pdfDocument.finishPage(page)
        val out = ByteArrayOutputStream()
        pdfDocument.writeTo(out)
        pdfDocument.close()

        val safeName = "MG_Reg_Budget_${fund.title.replace(" ", "_")}.pdf"
        return writeToDownloads(context, safeName, "application/pdf", out.toByteArray())
    }

    fun exportExpenseGroupCsv(
        context: Context,
        repo: LedgerRepository,
        group: ExpenseGroup,
        total: Double,
        entries: List<ExpenseEntry>
    ): String {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append("البند,${group.title}\n")
        sb.append("إجمالي المصروفات,${repo.formatNumber(total)}\n\n")
        sb.append("الرقم,العملية,المبلغ,التاريخ,وقت التسجيل\n")

        entries.forEachIndexed { idx, e ->
            sb.append("${idx + 1},\"${e.title}\",${repo.formatNumber(e.amount)},\"${repo.normalizeDateToDMY(e.dateText)}\",\"${e.recordedAt}\"\n")
        }

        val safeName = "MG_Reg_Expenses_${group.title.replace(" ", "_")}.csv"
        return writeToDownloads(context, safeName, "text/csv", sb.toString().toByteArray(Charsets.UTF_8))
    }

    fun exportExpenseGroupPdf(
        context: Context,
        repo: LedgerRepository,
        group: ExpenseGroup,
        total: Double,
        entries: List<ExpenseEntry>
    ): String {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 12f }

        var y = 40f
        canvas.drawText("MG Reg v0.5 - Expenses: ${group.title}", 30f, y, titlePaint)
        y += 26f
        canvas.drawText("Total Accumulated: ${repo.formatNumber(total)}", 30f, y, bodyPaint)
        y += 28f

        entries.forEachIndexed { idx, e ->
            if (y > 800f) return@forEachIndexed
            canvas.drawText("${idx + 1}. ${e.title}  |  ${repo.formatNumber(e.amount)}  |  ${repo.normalizeDateToDMY(e.dateText)}", 30f, y, bodyPaint)
            y += 20f
        }

        pdfDocument.finishPage(page)
        val out = ByteArrayOutputStream()
        pdfDocument.writeTo(out)
        pdfDocument.close()

        val safeName = "MG_Reg_Expenses_${group.title.replace(" ", "_")}.pdf"
        return writeToDownloads(context, safeName, "application/pdf", out.toByteArray())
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
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Cannot create download entry")
            resolver.openOutputStream(uri)?.use { stream: OutputStream ->
                stream.write(data)
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/$displayName"
        } else {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, displayName)
            FileOutputStream(file).use { it.write(data) }
            file.absolutePath
        }
    }
}
