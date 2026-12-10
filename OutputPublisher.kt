package com.boloor.compressor.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

data class SavedOutput(
    val contentUri: String,
    val displayPath: String,
    val sizeBytes: Long
)

object OutputPublisher {
    fun saveToDownloads(context: Context, tempFile: File, originalName: String): SavedOutput {
        val baseName = originalName.substringBeforeLast(".").replace(Regex("[^a-zA-Z0-9\u0600-\u06FF _.-]"), "").take(40).ifBlank { "video" }
        val finalName = "${baseName}_boloor_${System.currentTimeMillis() % 10000}.mp4"
        val sizeBytes = tempFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, finalName)
                put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Boloor")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("خطا در ذخیره فایل نهایی")
            resolver.openOutputStream(uri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return SavedOutput(
                contentUri = uri.toString(),
                displayPath = "Download/Boloor/$finalName",
                sizeBytes = sizeBytes
            )
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Boloor")
            if (!dir.exists()) dir.mkdirs()
            val dest = File(dir, finalName)
            tempFile.copyTo(dest, overwrite = true)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
            return SavedOutput(
                contentUri = uri.toString(),
                displayPath = "Download/Boloor/$finalName",
                sizeBytes = sizeBytes
            )
        }
    }
}
