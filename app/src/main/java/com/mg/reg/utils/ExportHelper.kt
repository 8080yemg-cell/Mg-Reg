package com.mg.reg.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.mg.reg.models.Transaction
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object ExportHelper {

    fun exportCsv(
        context: Context,
        fileName: String,
        budget: Double,
        remaining: Double,
        withdrawn: Double,
        transactions: List<Transaction>
    ): String {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append("المبلغ الإجمالي,$budget\n")
        sb.append("المبلغ المتبقي,$remaining\n")
        sb.append("المبلغ المسحوب,$withdrawn\n\n")
        sb.append("نوع العملية,من,إلى,المبلغ,تاريخ العملية,وقت التسجيل\n")

        for (t in transactions) {
            sb.append(
                "\"${t.opType.replace("\"", "\"\"")}\"," +
                    "\"${t.fromParty.replace("\"", "\"\"")}\"," +
                    "\"${t.toParty.replace("\"", "\"\"")}\"," +
                    "${t.amount}," +
                    "\"${t.operationDate.replace("\"", "\"\"")}\"," +
                    "\"${t.recordedAt.replace("\"", "\"\"")}\"\n"
            )
        }

        val bytes = sb.toString().toByteArray(Charsets.UTF_8)
        return writeToDownloads(context, "$fileName.csv", "text/csv", bytes)
    }

    fun exportPdf(
        context: Context,
        fileName: String,
        budget: Double,
        remaining: Double,
        withdrawn: Double,
        transactions: List<Transaction>
    ): String {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            textSize = 16f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            textSize = 11f
        }

        var y = 40f
        canvas.drawText("MG Reg - Financial Summary", 30f, y, titlePaint)
        y += 28f
        canvas.drawText("Total Budget: $budget", 30f, y, bodyPaint)
        y += 18f
        canvas.drawText("Remaining Balance: $remaining", 30f, y, bodyPaint)
        y += 18f
        canvas.drawText("Withdrawn Amount: $withdrawn", 30f, y, bodyPaint)
        y += 28f

        for (t in transactions) {
            if (y > 800f) break
            val line = "${t.opType} | From: ${t.fromParty} | To: ${t.toParty} | Amt: ${t.amount} | Date: ${t.operationDate}"
            canvas.drawText(line, 30f, y, bodyPaint)
            y += 18f
        }

        pdfDocument.finishPage(page)

        val out = java.io.ByteArrayOutputStream()
        pdfDocument.writeTo(out)
        pdfDocument.close()

        return writeToDownloads(context, "$fileName.pdf", "application/pdf", out.toByteArray())
    }

    private fun writeToDownloads(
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
