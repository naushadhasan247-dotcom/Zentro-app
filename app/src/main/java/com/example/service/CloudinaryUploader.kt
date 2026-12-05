package com.example.service

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** What Cloudinary returned for one successful upload. */
data class CloudinaryResult(
    val secureUrl: String,
    val publicId: String,
    val resourceType: String, // "image" or "video"
    val bytes: Long
)

/**
 * Real Cloudinary uploads (REST, no SDK).
 *
 * Uses an UNSIGNED upload preset, so no API secret is ever put inside the APK.
 * Setup (one time, in the Cloudinary console):
 *   Settings -> Upload -> Upload presets -> Add preset -> Signing mode = "Unsigned".
 * Then provide CLOUDINARY_CLOUD_NAME and CLOUDINARY_UPLOAD_PRESET (GitHub secrets / .env).
 * If either is empty, [isConfigured] is false and nothing is uploaded.
 */
class CloudinaryUploader(private val context: Context) {

    private val tag = "ZentroCloudinary"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.MINUTES)   // large 4K videos
        .readTimeout(5, TimeUnit.MINUTES)
        .build()

    val cloudName: String get() = com.example.config.AppConfig.cloudinaryCloudName
    val uploadPreset: String get() = com.example.config.AppConfig.cloudinaryUploadPreset

    val isConfigured: Boolean
        get() = cloudName.isNotBlank() && uploadPreset.isNotBlank()

    /**
     * Upload a gallery/camera Uri (content:// or file://). [folder] is optional, e.g. "zentro/chat".
     * [onProgress] gets 0..100 while the bytes are being sent.
     */
    suspend fun upload(
        uri: Uri,
        folder: String = "zentro",
        onProgress: (Int) -> Unit = {}
    ): Result<CloudinaryResult> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("upload unavailable")
            )
        }
        try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            val name = displayName(uri) ?: "upload_${System.currentTimeMillis()}"
            val size = querySize(uri)

            val fileBody = object : RequestBody() {
                override fun contentType(): MediaType? = mime.toMediaTypeOrNull()
                override fun contentLength(): Long = size
                override fun writeTo(sink: BufferedSink) {
                    val input = resolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open $uri")
                    val source = input.source()
                    try {
                        var sent = 0L
                        val buf = okio.Buffer()
                        while (true) {
                            val n = source.read(buf, 64 * 1024L)
                            if (n == -1L) break
                            sink.write(buf, n)
                            sent += n
                            if (size > 0) onProgress(((sent * 100) / size).toInt().coerceIn(0, 100))
                        }
                    } finally {
                        runCatching { source.close() }
                    }
                }
            }
            send(fileBody, name, folder)
        } catch (e: Throwable) {
            Log.e(tag, "Upload failed", e)
            Result.failure(e)
        }
    }

    /** Upload a file that the app wrote itself (e.g. the camera's cache file). */
    suspend fun upload(
        file: File,
        folder: String = "zentro",
        onProgress: (Int) -> Unit = {}
    ): Result<CloudinaryResult> = upload(Uri.fromFile(file), folder, onProgress)

    private fun send(fileBody: RequestBody, fileName: String, folder: String): Result<CloudinaryResult> {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("upload_preset", uploadPreset)
            .addFormDataPart("folder", folder)
            .addFormDataPart("file", fileName, fileBody)
            .build()

        // resource_type "auto" lets Cloudinary decide between image / video
        val request = Request.Builder()
            .url("https://api.cloudinary.com/v1_1/$cloudName/auto/upload")
            .post(multipart)
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = runCatching { JSONObject(body).getJSONObject("error").getString("message") }
                    .getOrDefault("HTTP ${response.code}")
                Log.e(tag, "Cloudinary error ${response.code}: $body")
                return Result.failure(Exception("Cloudinary: $msg"))
            }
            val json = JSONObject(body)
            return Result.success(
                CloudinaryResult(
                    secureUrl = json.getString("secure_url"),
                    publicId = json.optString("public_id"),
                    resourceType = json.optString("resource_type", "image"),
                    bytes = json.optLong("bytes")
                )
            )
        }
    }

    private fun displayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun querySize(uri: Uri): Long {
        if (uri.scheme == "file") return uri.path?.let { File(it).length() } ?: -1L
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
            }
        }.getOrNull() ?: -1L
    }
}
