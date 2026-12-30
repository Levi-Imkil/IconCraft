package com.iconcraft.studio.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Sideload exporter: supports direct in-place package installer launch.
 */
class FlavorPackExporter : PackExporter {
    override val supportsDirectInstall: Boolean = true

    override fun installApk(context: Context, apkFile: File): ExportActionResult {
        return try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                return ExportActionResult.NeedsInstallPermission
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExportActionResult.Success
        } catch (t: Throwable) {
            ExportActionResult.Error(t.message ?: "Install launch failed")
        }
    }
}
