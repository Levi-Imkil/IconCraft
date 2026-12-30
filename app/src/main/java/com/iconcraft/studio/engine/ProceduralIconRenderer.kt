package com.iconcraft.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.palette.graphics.Palette
import com.iconcraft.studio.model.ColorMode
import com.iconcraft.studio.model.IconShape
import com.iconcraft.studio.model.MaterialStyle
import com.iconcraft.studio.model.ProceduralConfig

class ProceduralIconRenderer(private val context: Context) {

    fun render(
        sourceDrawable: Drawable,
        config: ProceduralConfig,
        size: Int = 256
    ): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val fullBitmap = drawableToBitmap(sourceDrawable, size)
        val extractedColor = extractDominantColor(fullBitmap)
        val resolvedColors = IconColorResolver.resolve(
            context = context,
            colorMode = config.colorMode,
            extractedColor = extractedColor,
            customPrimary = config.primaryColorArgb,
            customSecondary = config.secondaryColorArgb,
            customTint = config.foregroundTintArgb
        )

        val effectiveTintArgb: Int? = if (config.tintForeground) {
            if (config.shape == IconShape.FRAMELESS && config.colorMode == ColorMode.ORIGINAL_PALETTE) {
                config.foregroundTintArgb.toInt()
            } else {
                resolvedColors.foregroundTint
            }
        } else {
            null
        }

        val clipPath = IconColorResolver.drawBackdrop(
            canvas = canvas,
            size = size,
            shape = config.shape,
            materialStyle = config.materialStyle,
            colors = resolvedColors,
            cornerRadiusRatio = config.cornerRadiusRatio,
            strokeWidth = config.strokeWidth,
            shadowStrength = config.shadowStrength
        )

        // Step 0: On Android 13+, prefer native AdaptiveIconDrawable.monochrome when tinting
        val processedBitmap = tryRenderNativeMonochrome(sourceDrawable, config, size, effectiveTintArgb)
            ?: run {
                val baseBitmap = if (config.extractAdaptiveForeground &&
                    sourceDrawable is AdaptiveIconDrawable &&
                    sourceDrawable.foreground != null
                ) {
                    drawableToBitmap(sourceDrawable.foreground!!, size)
                } else {
                    fullBitmap
                }
                val pixels = IntArray(size * size)
                baseBitmap.getPixels(pixels, 0, size, 0, 0, size, size)
                val extracted = IconGlyphExtractor.extract(
                    pixels = pixels,
                    width = size,
                    height = size,
                    removeBackground = config.removeBackground,
                    tolerance = config.backgroundRemovalTolerance,
                    invertMask = config.invertGlyphMask,
                    tintColorArgb = effectiveTintArgb
                )
                Bitmap.createBitmap(extracted.pixels, size, size, Bitmap.Config.ARGB_8888)
            }

        val trimmed = trimTransparentPadding(processedBitmap)
        val targetExtent = size * config.foregroundScale.coerceIn(0.32f, 0.96f)
        val ratio = minOf(targetExtent / trimmed.width.toFloat(), targetExtent / trimmed.height.toFloat())
        val drawW = trimmed.width * ratio
        val drawH = trimmed.height * ratio
        val left = (size - drawW) / 2f
        val top = (size - drawH) / 2f
        val dst = RectF(left, top, left + drawW, top + drawH)

        if (clipPath != null) {
            canvas.save()
            canvas.clipPath(clipPath)
        }

        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (config.shape == IconShape.FRAMELESS && config.shadowStrength > 0.05f) {
            fgPaint.setShadowLayer(
                size * 0.03f,
                0f,
                size * 0.015f,
                Color.argb((config.shadowStrength * 110).toInt().coerceIn(0, 120), 0, 0, 0)
            )
        }

        canvas.drawBitmap(trimmed, null, dst, fgPaint)

        if (clipPath != null) {
            canvas.restore()
        }

        return output
    }

    private fun tryRenderNativeMonochrome(
        sourceDrawable: Drawable,
        config: ProceduralConfig,
        size: Int,
        tintColorArgb: Int?
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (!config.tintForeground || !config.extractAdaptiveForeground || config.invertGlyphMask) return null
        val adaptive = sourceDrawable as? AdaptiveIconDrawable ?: return null
        val mono = adaptive.monochrome ?: return null
        return runCatching {
            val monoBmp = drawableToBitmap(mono, size)
            val pixels = IntArray(size * size)
            monoBmp.getPixels(pixels, 0, size, 0, 0, size, size)
            var opaque = 0
            for (p in pixels) {
                if ((p ushr 24) > 20) opaque++
            }
            val fillRatio = opaque.toFloat() / (size * size).toFloat()
            if (fillRatio in 0.02f..0.75f) {
                val tinted = IconGlyphExtractor.extract(
                    pixels = pixels,
                    width = size,
                    height = size,
                    removeBackground = false,
                    tintColorArgb = tintColorArgb
                )
                Bitmap.createBitmap(tinted.pixels, size, size, Bitmap.Config.ARGB_8888)
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Generates fallback mask assets (iconback, iconmask, iconupon) so Niagara Launcher
     * renders newly installed unadapted apps in the matching shape & style.
     */
    fun generateFallbackBack(config: ProceduralConfig, size: Int = 256): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val colors = IconColorResolver.resolve(
            context = context,
            colorMode = config.colorMode,
            extractedColor = 0xFF394254.toInt(),
            customPrimary = config.primaryColorArgb,
            customSecondary = config.secondaryColorArgb,
            customTint = config.foregroundTintArgb
        )
        IconColorResolver.drawBackdrop(
            canvas = canvas,
            size = size,
            shape = if (config.shape == IconShape.FRAMELESS) IconShape.SQUIRCLE else config.shape,
            materialStyle = config.materialStyle,
            colors = colors,
            cornerRadiusRatio = config.cornerRadiusRatio,
            strokeWidth = config.strokeWidth,
            shadowStrength = config.shadowStrength
        )
        return output
    }

    fun generateFallbackMask(config: ProceduralConfig, size: Int = 256): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val pad = size * 0.12f
        val rect = RectF(pad, pad, size - pad, size - pad)
        val shape = if (config.shape == IconShape.FRAMELESS) IconShape.SQUIRCLE else config.shape
        val path = ShapePathBuilder.build(shape, rect, config.cornerRadiusRatio)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, paint)
        return output
    }

    fun generateFallbackUpon(config: ProceduralConfig, size: Int = 256): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        if (config.materialStyle != MaterialStyle.FROSTED_GLASS) return output
        val canvas = Canvas(output)
        val pad = size * 0.085f
        val rect = RectF(pad, pad, size - pad, size - pad)
        val shape = if (config.shape == IconShape.FRAMELESS) IconShape.SQUIRCLE else config.shape
        val path = ShapePathBuilder.build(shape, rect, config.cornerRadiusRatio)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * (size / 128f)
            color = Color.argb(90, 255, 255, 255)
        }
        canvas.drawPath(path, paint)
        return output
    }

    fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bmp
    }

    private fun extractDominantColor(bitmap: Bitmap): Int? {
        return try {
            val palette = Palette.from(bitmap).maximumColorCount(8).generate()
            palette.vibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
        } catch (_: Throwable) {
            null
        }
    }

    private fun trimTransparentPadding(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        val alphaThreshold = 20

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val a = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (a > alphaThreshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < minX || maxY < minY) return source
        val cropW = (maxX - minX + 1).coerceAtLeast(1)
        val cropH = (maxY - minY + 1).coerceAtLeast(1)
        if (cropW == w && cropH == h) return source

        val out = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(source, Rect(minX, minY, maxX + 1, maxY + 1), Rect(0, 0, cropW, cropH), null)
        return out
    }
}
