package com.mg.reg.utils

import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

object GoogleDriveSyncHelper {

    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val BACKUP_FILE_NAME = "MG_Reg_Cloud_Backup.json"

    private fun getAccessToken(context: Context, account: GoogleSignInAccount): String {
        val androidAccount = account.account
            ?: throw IllegalStateException("لا يوجد حساب Google نشط")
        val scopeString = "oauth2:$DRIVE_APPDATA_SCOPE"
        return GoogleAuthUtil.getToken(context, androidAccount, scopeString)
    }

    private fun findExistingBackupFileId(token: String): String? {
        val query = "name='$BACKUP_FILE_NAME' and trashed=false"
        val url = URL("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=${java.net.URLEncoder.encode(query, "UTF-8")}&fields=files(id,name)")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
        }
        val code = conn.responseCode
        val body = BufferedReader(InputStreamReader(if (code in 200..299) conn.inputStream else conn.errorStream)).use { it.readText() }
        if (code !in 200..299) throw IllegalStateException("خطأ البحث في Drive ($code): $body")

        val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
        return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }

    fun uploadBackup(context: Context, account: GoogleSignInAccount, jsonContent: String): String {
        val token = getAccessToken(context, account)
        val existingId = findExistingBackupFileId(token)

        if (existingId != null) {
            val url = URL("https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { it.write(jsonContent.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = BufferedReader(InputStreamReader(conn.errorStream)).use { it.readText() }
                throw IllegalStateException("فشل تحديث النسخة ($code): $err")
            }
            return "تم تحديث النسخة السحابية بنجاح"
        } else {
            val boundary = "mg_reg_boundary_${System.currentTimeMillis()}"
            val url = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            }

            val metadata = JSONObject().apply {
                put("name", BACKUP_FILE_NAME)
                put("parents", JSONArray().put("appDataFolder"))
            }.toString()

            val multipartBody = buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadata)
                append("\r\n--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(jsonContent)
                append("\r\n--$boundary--\r\n")
            }

            conn.outputStream.use { it.write(multipartBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = BufferedReader(InputStreamReader(conn.errorStream)).use { it.readText() }
                throw IllegalStateException("فشل رفع النسخة ($code): $err")
            }
            return "تم رفع النسخة السحابية إلى Google Drive بنجاح"
        }
    }

    fun downloadBackup(context: Context, account: GoogleSignInAccount): String {
        val token = getAccessToken(context, account)
        val fileId = findExistingBackupFileId(token)
            ?: throw IllegalStateException("لا توجد نسخة احتياطية محفوظة في حساب Google هذا")

        val url = URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
        }
        val code = conn.responseCode
        val body = BufferedReader(InputStreamReader(if (code in 200..299) conn.inputStream else conn.errorStream)).use { it.readText() }
        if (code !in 200..299) throw IllegalStateException("فشل تحميل النسخة ($code): $body")
        return body
    }
}
