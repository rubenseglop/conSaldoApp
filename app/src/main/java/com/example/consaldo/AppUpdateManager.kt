package com.example.consaldo

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdate(
    val versionName: String,
    val releaseNotes: String,
    val apkUrl: String
)

object AppUpdateManager {
    private const val RELEASE_URL =
        "https://api.github.com/repos/rubenseglop/conSaldoApp/releases/latest"

    suspend fun checkForUpdate(context: Context): AppUpdate? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "conSaldo-Android")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null

            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return@withContext null
            }

            val latestVersion = json.optString("tag_name", "").removePrefix("v")
            if (latestVersion.isBlank()) return@withContext null

            val currentVersion = context.packageManager
                .getPackageInfo(context.packageName, 0).versionName ?: "0"
            if (compareVersions(latestVersion, currentVersion) <= 0) return@withContext null

            val assets = json.optJSONArray("assets") ?: return@withContext null
            var apkUrl: String? = null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    if (!apkUrl.isNullOrBlank()) break
                }
            }

            if (apkUrl.isNullOrBlank()) return@withContext null
            AppUpdate(latestVersion, json.optString("body", "").take(1200), apkUrl)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadUpdate(
        context: Context,
        update: AppUpdate,
        onProgress: (Long, Long) -> Unit
    ) {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(update.apkUrl)).apply {
            setTitle("conSaldo ${update.versionName}")
            setDescription("Descargando actualización…")
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(false)
            setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                "conSaldo-${update.versionName}.apk"
            )
        }
        val downloadId = manager.enqueue(request)
        val apkUri = withContext(Dispatchers.IO) {
            while (true) {
                val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
                cursor.use {
                    if (!it.moveToFirst()) error("No se encuentra la descarga.")
                    val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    withContext(Dispatchers.Main) { onProgress(downloaded, total) }
                    when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                        DownloadManager.STATUS_SUCCESSFUL -> return@withContext manager.getUriForDownloadedFile(downloadId)
                            ?: error("No se pudo abrir el APK descargado.")
                        DownloadManager.STATUS_FAILED -> error("Android no ha podido descargar la actualización.")
                        else -> Unit
                    }
                }
                delay(300)
            }
            @Suppress("UNREACHABLE_CODE")
            Uri.EMPTY
        }
        val installIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    private fun compareVersions(first: String, second: String): Int {
        val a = first.split(".", "-", "_").map { it.toIntOrNull() ?: 0 }
        val b = second.split(".", "-", "_").map { it.toIntOrNull() ?: 0 }
        for (index in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(index) { 0 }
            val right = b.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }
}
