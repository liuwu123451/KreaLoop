package com.krealoop.loopsmith.data.download

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Saves generated work media into the public gallery through MediaStore, and remembers the
 * resulting item so the same work cannot be downloaded twice while that item still exists.
 */
object WorkDownloader {

    private const val PREFS = "krea_saved_works"

    fun needsLegacyStoragePermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
    }

    /** True only while this specific media item is still present in the gallery. */
    fun hasSavedCopy(context: Context, orderId: String, mediaUrl: String): Boolean {
        if (orderId.isBlank() || mediaUrl.isBlank()) return false
        val key = savedKey(orderId, mediaUrl)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString(key, null) ?: return false
        val exists = if (saved.startsWith("content://", ignoreCase = true)) {
            runCatching {
                context.contentResolver.query(
                    Uri.parse(saved),
                    arrayOf(MediaStore.MediaColumns._ID),
                    null,
                    null,
                    null,
                )?.use { cursor -> cursor.count > 0 } ?: false
            }.getOrDefault(false)
        } else {
            File(saved).exists()
        }
        if (!exists) prefs.edit().remove(key).apply()
        return exists
    }

    private fun savedKey(orderId: String, mediaUrl: String): String =
        "$orderId|${mediaUrl.hashCode()}"

    suspend fun save(
        context: Context,
        orderId: String,
        url: String,
        title: String,
        video: Boolean,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            if (url.isBlank()) error("Media URL is empty")
            val extension = extensionOf(url, video)
            val mime = mimeOf(extension)
            val cleanTitle = title
                .replace(Regex("[^A-Za-z0-9 _-]"), "")
                .trim()
                .ifBlank { "KreaLoop" }
                .take(48)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val baseName = "${cleanTitle}_$stamp"
            val fileName = "$baseName.$extension"
            val isVideo = mime.startsWith("video/")
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveScoped(context, url, fileName, mime, isVideo)
            } else {
                saveLegacy(context, url, baseName, extension, mime, isVideo)
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(savedKey(orderId, url), uri.toString())
                .apply()
            uri
        }
    }

    private fun saveScoped(
        context: Context,
        url: String,
        fileName: String,
        mime: String,
        video: Boolean,
    ): Uri {
        val resolver = context.contentResolver
        val collection = if (video) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                if (video) "Movies/KreaLoop" else "Pictures/KreaLoop",
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: error("Cannot create gallery item")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                download(url, output)
            } ?: error("Cannot open gallery output")
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null,
            )
            return uri
        } catch (error: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    private fun saveLegacy(
        context: Context,
        url: String,
        baseName: String,
        extension: String,
        mime: String,
        video: Boolean,
    ): Uri {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(
                if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES,
            ),
            "KreaLoop",
        )
        if (!directory.exists() && !directory.mkdirs()) {
            error("Cannot create gallery folder")
        }
        var file = File(directory, "$baseName.$extension")
        var index = 2
        while (file.exists()) {
            file = File(directory, "${baseName}_$index.$extension")
            index += 1
        }
        FileOutputStream(file).use { output ->
            download(url, output)
        }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(file.absolutePath),
            arrayOf(mime),
            null,
        )
        return Uri.fromFile(file)
    }

    private fun download(url: String, output: OutputStream) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "KreaLoop")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("Download failed ($code)")
            connection.inputStream.use { input -> input.copyTo(output) }
        } finally {
            connection.disconnect()
        }
    }

    private fun extensionOf(url: String, video: Boolean): String {
        val path = Uri.parse(url).path.orEmpty().lowercase(Locale.US)
        return when {
            path.endsWith(".mp4") -> "mp4"
            path.endsWith(".webm") -> "webm"
            path.endsWith(".mov") -> "mov"
            path.endsWith(".m4v") -> "m4v"
            path.endsWith(".png") -> "png"
            path.endsWith(".webp") -> "webp"
            path.endsWith(".jpeg") -> "jpeg"
            path.endsWith(".jpg") -> "jpg"
            video -> "mp4"
            else -> "jpg"
        }
    }

    private fun mimeOf(extension: String): String {
        return when (extension) {
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "m4v" -> "video/x-m4v"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "jpeg", "jpg" -> "image/jpeg"
            else -> "application/octet-stream"
        }
    }
}
