package com.iconcraft.studio.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

interface PackExporter {
    val supportsDirectInstall: Boolean

    fun installApk(context: Context, apkFile: File): ExportActionResult

    fun shareApk(context: Context, apkFile: File): ExportActionResult {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, apkFile.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ExportActionResult.Success
        } catch (t: Throwable) {
            ExportActionResult.Error(t.message ?: "Share failed")
        }
    }

    fun copyApkToUri(context: Context, apkFile: File, targetUri: Uri): ExportActionResult {
        return try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                apkFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return ExportActionResult.Error("Unable to open destination file")
            ExportActionResult.Success
        } catch (t: Throwable) {
            ExportActionResult.Error(t.message ?: "Save failed")
        }
    }

    fun saveSingleIconPng(context: Context, fileName: String, pngBytes: ByteArray): ExportActionResult {
        return try {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$safeName.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/IconCraft")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return ExportActionResult.Error("Unable to create image entry")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(pngBytes)
            } ?: return ExportActionResult.Error("Unable to write PNG")
            ExportActionResult.Success
        } catch (t: Throwable) {
            ExportActionResult.Error(t.message ?: "PNG export failed")
        }
    }
}

sealed interface ExportActionResult {
    data object Success : ExportActionResult
    data object NeedsInstallPermission : ExportActionResult
    data class Error(val message: String) : ExportActionResult
}
