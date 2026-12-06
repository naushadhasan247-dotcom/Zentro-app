package com.example.service

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * System-Level Panic Lockdown Service (DevicePolicyManager / Screen Masking)
 */
class DevicePolicyLockManager(private val context: Context) {
    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    fun triggerLockdown() {
        try {
            // Instant hardware lock via Android DevicePolicyManager
            dpm?.lockNow()
        } catch (e: Exception) {
            // Hardware fallback: Broadcast panic lockdown event
            val intent = Intent("com.example.ACTION_PANIC_LOCK").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.sendBroadcast(intent)
        }
    }
}

/**
 * Direct Media Downloader: Asynchronously downloads video URL, shows progress,
 * saves directly to device's public storage (Gallery/Movies), and triggers MediaScanner.
 */
class DirectMediaDownloader(private val context: Context) {

    suspend fun downloadVideoToGallery(
        videoUrl: String,
        fileName: String,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val url = URL(videoUrl)
        require(url.protocol == "https" || url.protocol == "http") { "Video URL must use HTTP or HTTPS" }

        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.', '_')
            .ifBlank { "zentro_video" }
        val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val zentroDir = File(publicDir, "Zentro")
        if (!zentroDir.exists() && !zentroDir.mkdirs()) {
            throw IOException("Could not create the Movies/Zentro directory")
        }
        val targetFile = File(zentroDir, "$safeName.mp4").let { desired ->
            if (desired.exists()) File(zentroDir, "${safeName}_${System.currentTimeMillis()}.mp4") else desired
        }
        val temporaryFile = File.createTempFile("zentro_", ".part", zentroDir)
        val connection = url.openConnection().apply {
            connectTimeout = 8000
            readTimeout = 15000
        }
        var completed = false
        try {
            connection.connect()
            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            connection.getInputStream().use { input ->
                FileOutputStream(temporaryFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val bytesRead = input.read(buffer)
                        if (bytesRead == -1) break
                        output.write(buffer, 0, bytesRead)
                        downloaded += bytesRead
                        if (totalBytes > 0) {
                            onProgress(((downloaded * 100) / totalBytes).toInt().coerceAtMost(99))
                        }
                    }
                }
            }
            if (downloaded == 0L || (totalBytes > 0 && downloaded != totalBytes)) {
                throw IOException("Video download was incomplete")
            }
            if (!temporaryFile.renameTo(targetFile)) {
                throw IOException("Could not save the downloaded video")
            }
            completed = true
            onProgress(100)
            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf("video/mp4"),
                null
            )
            targetFile
        } finally {
            if (!completed) temporaryFile.delete()
            if (connection is HttpURLConnection) connection.disconnect()
        }
    }

    fun openNativeShareSheet(videoTitle: String, caption: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, videoTitle)
            putExtra(Intent.EXTRA_TEXT, "$caption\n\nWatch in Ultra 4K 60FPS on Zentro Studio!")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share 4K Reel via").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        })
    }
}
