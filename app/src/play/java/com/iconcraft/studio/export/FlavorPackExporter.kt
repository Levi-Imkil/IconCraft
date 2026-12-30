package com.iconcraft.studio.export

import android.content.Context
import java.io.File

/**
 * Google Play compliant exporter: never requests REQUEST_INSTALL_PACKAGES
 * and delegates APK delivery to SAF save or the system Share Sheet.
 */
class FlavorPackExporter : PackExporter {
    override val supportsDirectInstall: Boolean = false

    override fun installApk(context: Context, apkFile: File): ExportActionResult {
        return shareApk(context, apkFile)
    }
}
