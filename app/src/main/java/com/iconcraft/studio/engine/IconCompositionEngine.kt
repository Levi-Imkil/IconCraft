package com.iconcraft.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import com.iconcraft.studio.data.InstalledAppsScanner
import com.iconcraft.studio.model.IconEngineType
import com.iconcraft.studio.model.IconShape
import com.iconcraft.studio.model.IconThemeProject
import com.iconcraft.studio.model.InstalledAppInfo
import java.io.ByteArrayOutputStream
import java.io.File

class IconCompositionEngine(
    private val context: Context,
    private val appsScanner: InstalledAppsScanner
) {
    private val proceduralRenderer = ProceduralIconRenderer(context)
    private val textRenderer = TextSymbolIconRenderer(context)

    private val cache = object : LruCache<String, Bitmap>(256) {}

    fun clearCache() {
        cache.evictAll()
    }

    fun render(
        app: InstalledAppInfo,
        project: IconThemeProject,
        size: Int = 256
    ): Bitmap {
        val override = project.overrides[app.componentName]
        val cacheKey = buildString {
            append(project.id).append('|')
            append(project.updatedAt).append('|')
            append(app.componentName).append('|')
            append(override?.updatedAt ?: 0L).append('|')
            append(override?.cachedAiImagePath ?: "").append('|')
            append(size)
        }
        cache.get(cacheKey)?.let { return it }

        val effectiveEngine = override?.engineType ?: project.defaultEngine
        val bitmap = when (effectiveEngine) {
            IconEngineType.AI_REDRAW -> {
                val aiPath = override?.cachedAiImagePath
                val aiBitmap = if (!aiPath.isNullOrBlank() && File(aiPath).exists()) {
                    BitmapFactory.decodeFile(aiPath)?.let { raw ->
                        postProcessAiBitmap(raw, project.proceduralConfig.shape, project.proceduralConfig.cornerRadiusRatio, size)
                    }
                } else {
                    null
                }
                aiBitmap ?: renderFallbackProcedural(app, project, size)
            }
            IconEngineType.TEXT_SYMBOL -> {
                val cfg = override?.textSymbolConfig ?: project.textSymbolConfig
                textRenderer.render(
                    appLabel = app.label,
                    config = cfg,
                    customText = override?.customLabelText,
                    size = size
                )
            }
            IconEngineType.PROCEDURAL -> {
                val cfg = override?.proceduralConfig ?: project.proceduralConfig
                val drawable = appsScanner.loadIconDrawable(app.packageName)
                if (drawable != null) {
                    proceduralRenderer.render(drawable, cfg, size)
                } else {
                    textRenderer.render(app.label, project.textSymbolConfig, override?.customLabelText, size = size)
                }
            }
        }

        cache.put(cacheKey, bitmap)
        return bitmap
    }

    fun renderToPngBytes(app: InstalledAppInfo, project: IconThemeProject, size: Int = 256): ByteArray {
        val bmp = render(app, project, size)
        return bitmapToPng(bmp)
    }

    fun generateFallbackBackPng(project: IconThemeProject, size: Int = 256): ByteArray =
        bitmapToPng(proceduralRenderer.generateFallbackBack(project.proceduralConfig, size))

    fun generateFallbackMaskPng(project: IconThemeProject, size: Int = 256): ByteArray =
        bitmapToPng(proceduralRenderer.generateFallbackMask(project.proceduralConfig, size))

    fun generateFallbackUponPng(project: IconThemeProject, size: Int = 256): ByteArray =
        bitmapToPng(proceduralRenderer.generateFallbackUpon(project.proceduralConfig, size))

    fun renderPackLauncherIconPng(project: IconThemeProject, size: Int = 256): ByteArray {
        val bmp = textRenderer.render(
            appLabel = project.exportAppName.ifBlank { "IC" },
            config = project.textSymbolConfig.copy(
                shape = if (project.proceduralConfig.shape == IconShape.FRAMELESS) IconShape.SQUIRCLE else project.proceduralConfig.shape
            ),
            size = size
        )
        return bitmapToPng(bmp)
    }

    fun renderPresetPreview(
        sampleApp: InstalledAppInfo?,
        preset: StylePreset,
        size: Int = 128
    ): Bitmap {
        return when (preset.engineType) {
            IconEngineType.TEXT_SYMBOL -> textRenderer.render(
                appLabel = sampleApp?.label ?: "IconCraft",
                config = preset.textSymbolConfig,
                size = size
            )
            else -> {
                val drawable = sampleApp?.let { appsScanner.loadIconDrawable(it.packageName) }
                if (drawable != null) {
                    proceduralRenderer.render(drawable, preset.proceduralConfig, size)
                } else {
                    textRenderer.render("IC", preset.textSymbolConfig, size = size)
                }
            }
        }
    }

    private fun renderFallbackProcedural(app: InstalledAppInfo, project: IconThemeProject, size: Int): Bitmap {
        val drawable = appsScanner.loadIconDrawable(app.packageName)
        return if (drawable != null) {
            proceduralRenderer.render(drawable, project.proceduralConfig, size)
        } else {
            textRenderer.render(app.label, project.textSymbolConfig, size = size)
        }
    }

    private fun postProcessAiBitmap(raw: Bitmap, shape: IconShape, cornerRadiusRatio: Float, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val pad = if (shape == IconShape.FRAMELESS) 0f else size * 0.06f
        val rect = RectF(pad, pad, size - pad, size - pad)

        if (shape != IconShape.FRAMELESS) {
            val clip = ShapePathBuilder.build(shape, rect, cornerRadiusRatio)
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(raw, null, rect, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(raw, null, rect, paint)
        }
        return out
    }

    companion object {
        fun bitmapToPng(bitmap: Bitmap): ByteArray {
            val bos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
            return bos.toByteArray()
        }
    }
}
