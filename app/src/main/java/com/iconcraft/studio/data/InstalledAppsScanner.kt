package com.iconcraft.studio.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import com.iconcraft.studio.model.AppDiffUtils
import com.iconcraft.studio.model.InstalledAppInfo
import java.io.ByteArrayOutputStream

class InstalledAppsScanner(private val context: Context) {

    fun scanLauncherApps(
        adaptedComponents: Set<String>,
        excludePackages: Set<String> = emptySet()
    ): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val excluded = excludePackages
        val seen = HashSet<String>()

        val apps = resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val activity = info.activityInfo?.name ?: return@mapNotNull null
            if (pkg in excluded) return@mapNotNull null
            val component = "$pkg/$activity"
            if (!seen.add(component)) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: pkg
            InstalledAppInfo(
                packageName = pkg,
                activityName = activity,
                componentName = component,
                label = label
            )
        }.sortedBy { it.label.lowercase() }

        return AppDiffUtils.markNewlyInstalled(apps, adaptedComponents)
    }

    fun loadIconDrawable(packageName: String): Drawable? {
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Throwable) {
            null
        }
    }

    fun loadOriginalIconPngBytes(packageName: String, size: Int = 256): ByteArray? {
        val drawable = loadIconDrawable(packageName) ?: return null
        return try {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            bos.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }
}
