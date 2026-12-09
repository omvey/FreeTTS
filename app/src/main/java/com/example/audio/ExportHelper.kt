package com.example.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object ExportHelper {

    fun writeFileToUri(context: Context, sourceFile: File, targetUri: Uri): Result<Unit> {
        return runCatching {
            require(sourceFile.exists()) { "File sumber tidak ditemukan." }
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: error("Tidak dapat membuka lokasi tujuan penyimpanan.")
        }
    }

    fun writeTextToUri(context: Context, text: String, targetUri: Uri): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Tidak dapat membuka lokasi tujuan penyimpanan.")
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun readAudioUri(context: Context, uri: Uri): Triple<ByteArray, String, String> {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "audio/mpeg"
        var fileName = "audio_terpilih"
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                fileName = cursor.getString(nameIdx) ?: fileName
            }
        }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Gagal membaca file audio yang dipilih.")
        return Triple(bytes, mimeType, fileName)
    }
}
