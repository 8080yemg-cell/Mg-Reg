package com.mg.reg.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.mg.reg.models.BudgetExpense
import com.mg.reg.models.BudgetFund
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object ExportHelper {

    fun exportFundCsv(
        context: Context,
        fund: BudgetFund,
        remaining: Double,
        expenses: List<BudgetExpense>
    ): String {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append("العنوان,${fund.title}\n")
        sb.append("التاريخ,${fund.dateText}\n")
        sb.append("المبلغ الإجمالي,${fund.initialAmount}\n")
        sb.append("المبلغ المتبقي,$remaining\n\n")
        sb.append("الرقم,العملية,المبلغ المخصوم,تاريخ العملية,وقت التسجيل\n")

        expenses.forEachIndexed { idx, e ->
            sb.append("${idx + 1},\"${e.title}\",-${e.amount},\"${e.dateText}\",\"${e.recordedAt}\"\n")
        }

        val safeName = "MG_Reg_${fund.title.replace(" ", "_")}_${fund.month}_${fund.year}.csv"
        return writeToDownloads(context, safeName, "text/csv", sb.toString().toByteArray(Charsets.UTF_8))
    }

    fun exportFundPdf(
        context: Context,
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
        canvas.drawText("MG Reg - ${fund.title}", 30f, y, titlePaint)
        y += 26f
        canvas.drawText("Date: ${fund.dateText} | Total: ${fund.initialAmount} | Remaining: $remaining", 30f, y, bodyPaint)
        y += 28f

        expenses.forEachIndexed { idx, e ->
            if (y > 800f) return@forEachIndexed
            canvas.drawText("${idx + 1}. ${e.title}  |  -${e.amount}  |  ${e.dateText}", 30f, y, bodyPaint)
            y += 20f
        }

        pdfDocument.finishPage(page)
        val out = ByteArrayOutputStream()
        pdfDocument.writeTo(out)
        pdfDocument.close()

        val safeName = "MG_Reg_${fund.title.replace(" ", "_")}_${fund.month}_${fund.year}.pdf"
        return writeToDownloads(context, safeName, "application/pdf", out.toByteArray())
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
