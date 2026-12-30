package com.iconcraft.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import com.iconcraft.studio.model.FontStyleChoice
import com.iconcraft.studio.model.FontWeightChoice
import com.iconcraft.studio.model.IconShape
import com.iconcraft.studio.model.TextDecoration
import com.iconcraft.studio.model.TextSymbolConfig

class TextSymbolIconRenderer(private val context: Context) {

    fun render(
        appLabel: String,
        config: TextSymbolConfig,
        customText: String? = null,
        extractedColor: Int? = null,
        size: Int = 256
    ): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val resolvedColors = IconColorResolver.resolve(
            context = context,
            colorMode = config.colorMode,
            extractedColor = extractedColor ?: deterministicColorFromLabel(appLabel),
            customPrimary = config.primaryColorArgb,
            customSecondary = config.secondaryColorArgb,
            customTint = config.textColorArgb
        )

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

        if (clipPath != null) {
            canvas.save()
            canvas.clipPath(clipPath)
        }

        drawDecoration(canvas, size, config.decoration, resolvedColors.foregroundTint)

        val monogram = MonogramExtractor.extract(appLabel, customText)
        val typeface = resolveTypeface(config.fontStyle, config.fontWeight)
        val textSizeFactor = if (monogram.length >= 2) config.textScale * 0.84f else config.textScale
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = resolvedColors.foregroundTint
            textAlign = Paint.Align.CENTER
            textSize = size * textSizeFactor.coerceIn(0.24f, 0.72f)
            this.typeface = typeface
            if (config.shape == IconShape.FRAMELESS && config.shadowStrength > 0.05f) {
                setShadowLayer(
                    size * 0.03f,
                    0f,
                    size * 0.015f,
                    Color.argb((config.shadowStrength * 110).toInt().coerceIn(0, 120), 0, 0, 0)
                )
            }
        }

        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(monogram, size / 2f, baseline, textPaint)

        if (clipPath != null) {
            canvas.restore()
        }

        return output
    }

    private fun drawDecoration(canvas: Canvas, size: Int, decoration: TextDecoration, tint: Int) {
        val cx = size / 2f
        val cy = size / 2f
        when (decoration) {
            TextDecoration.NONE -> Unit
            TextDecoration.RING -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.016f
                    color = IconColorResolver.applyAlpha(tint, 65)
                }
                canvas.drawCircle(cx, cy, size * 0.34f, p)
            }
            TextDecoration.DOT_ACCENT -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = IconColorResolver.applyAlpha(tint, 175)
                }
                canvas.drawCircle(cx, size * 0.79f, size * 0.032f, p)
            }
            TextDecoration.CORNER_BADGE -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = IconColorResolver.applyAlpha(tint, 48)
                }
                canvas.drawCircle(size * 0.80f, size * 0.20f, size * 0.18f, p)
            }
            TextDecoration.GEOMETRIC_GRID -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.008f
                    color = IconColorResolver.applyAlpha(tint, 34)
                }
                val step = size / 4f
                for (i in 1..3) {
                    canvas.drawLine(step * i, 0f, step * i, size.toFloat(), p)
                    canvas.drawLine(0f, step * i, size.toFloat(), step * i, p)
                }
            }
            TextDecoration.DIAGONAL_SPLIT -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = IconColorResolver.applyAlpha(Color.WHITE, 26)
                }
                val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
                val path = android.graphics.Path().apply {
                    moveTo(rect.left, rect.bottom)
                    lineTo(rect.right, rect.top)
                    lineTo(rect.right, rect.bottom)
                    close()
                }
                canvas.drawPath(path, p)
            }
        }
    }

    private fun resolveTypeface(style: FontStyleChoice, weight: FontWeightChoice): Typeface {
        val base = when (style) {
            FontStyleChoice.SANS -> Typeface.SANS_SERIF
            FontStyleChoice.SERIF -> Typeface.SERIF
            FontStyleChoice.MONO -> Typeface.MONOSPACE
        }
        val numericWeight = when (weight) {
            FontWeightChoice.LIGHT -> 300
            FontWeightChoice.REGULAR -> 400
            FontWeightChoice.MEDIUM -> 500
            FontWeightChoice.BOLD -> 700
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, numericWeight, false)
        } else {
            val tfStyle = if (weight == FontWeightChoice.BOLD) Typeface.BOLD else Typeface.NORMAL
            Typeface.create(base, tfStyle)
        }
    }

    private fun deterministicColorFromLabel(label: String): Int {
        val palette = listOf(
            0xFF3D5A80.toInt(),
            0xFF4F6D7A.toInt(),
            0xFF5C6B73.toInt(),
            0xFF6D597A.toInt(),
            0xFF3A7CA5.toInt(),
            0xFF457B9D.toInt(),
            0xFF2A9D8F.toInt(),
            0xFF5B5F97.toInt()
        )
        val idx = (label.hashCode() and 0x7FFFFFFF) % palette.size
        return palette[idx]
    }
}
