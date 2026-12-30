package com.iconcraft.studio.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.iconcraft.studio.model.ColorMode
import com.iconcraft.studio.model.IconShape
import com.iconcraft.studio.model.MaterialStyle
import kotlin.math.cos
import kotlin.math.sin

object ShapePathBuilder {
    fun build(shape: IconShape, rect: RectF, cornerRadiusRatio: Float = 0.28f): Path {
        val path = Path()
        val w = rect.width()
        val h = rect.height()
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = minOf(w, h) / 2f

        when (shape) {
            IconShape.CIRCLE -> {
                path.addCircle(cx, cy, r, Path.Direction.CW)
            }
            IconShape.ROUNDED_SQUARE -> {
                val radius = minOf(w, h) * cornerRadiusRatio.coerceIn(0.05f, 0.48f)
                path.addRoundRect(rect, radius, radius, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                // Smooth cubic Bezier superellipse approximation
                val c = r * 0.88f
                path.moveTo(cx, cy - r)
                path.cubicTo(cx + c, cy - r, cx + r, cy - c, cx + r, cy)
                path.cubicTo(cx + r, cy + c, cx + c, cy + r, cx, cy + r)
                path.cubicTo(cx - c, cy + r, cx - r, cy + c, cx - r, cy)
                path.cubicTo(cx - r, cy - c, cx - c, cy - r, cx, cy - r)
                path.close()
            }
            IconShape.TEARDROP -> {
                val bigR = r * 0.96f
                val smallR = r * 0.26f
                val radii = floatArrayOf(
                    bigR, bigR,
                    bigR, bigR,
                    smallR, smallR,
                    bigR, bigR
                )
                path.addRoundRect(rect, radii, Path.Direction.CW)
            }
            IconShape.HEXAGON -> {
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60 * i - 30).toDouble())
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            IconShape.FRAMELESS -> {
                path.addRect(rect, Path.Direction.CW)
            }
        }
        return path
    }
}

data class ResolvedBackdropColors(
    val primary: Int,
    val secondary: Int,
    val foregroundTint: Int
)

object IconColorResolver {
    fun resolve(
        context: Context,
        colorMode: ColorMode,
        extractedColor: Int?,
        customPrimary: Long,
        customSecondary: Long,
        customTint: Long
    ): ResolvedBackdropColors {
        return when (colorMode) {
            ColorMode.ORIGINAL_PALETTE -> {
                val base = extractedColor ?: 0xFF3E4C63.toInt()
                ResolvedBackdropColors(
                    primary = shiftLightness(base, -0.04f),
                    secondary = shiftLightness(base, 0.14f),
                    foregroundTint = if (isLight(base)) 0xFF1A1E26.toInt() else 0xFFFFFFFF.toInt()
                )
            }
            ColorMode.MATERIAL_YOU -> {
                val bg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getColor(android.R.color.system_accent1_100)
                } else {
                    0xFFDDE5FF.toInt()
                }
                val bg2 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getColor(android.R.color.system_accent2_200)
                } else {
                    0xFFC5D2F5.toInt()
                }
                val fg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getColor(android.R.color.system_accent1_800)
                } else {
                    0xFF1E325C.toInt()
                }
                ResolvedBackdropColors(bg, bg2, fg)
            }
            ColorMode.MONOCHROME_LIGHT -> {
                ResolvedBackdropColors(
                    primary = 0xFFF0F2F7.toInt(),
                    secondary = 0xFFDCE1EC.toInt(),
                    foregroundTint = 0xFF232936.toInt()
                )
            }
            ColorMode.MONOCHROME_DARK -> {
                ResolvedBackdropColors(
                    primary = 0xFF1B1F29.toInt(),
                    secondary = 0xFF282F3E.toInt(),
                    foregroundTint = 0xFFF3F5FA.toInt()
                )
            }
            ColorMode.CUSTOM_SOLID -> {
                val p = customPrimary.toInt()
                ResolvedBackdropColors(
                    primary = p,
                    secondary = p,
                    foregroundTint = customTint.toInt()
                )
            }
            ColorMode.CUSTOM_GRADIENT -> {
                ResolvedBackdropColors(
                    primary = customPrimary.toInt(),
                    secondary = customSecondary.toInt(),
                    foregroundTint = customTint.toInt()
                )
            }
        }
    }

    fun drawBackdrop(
        canvas: Canvas,
        size: Int,
        shape: IconShape,
        materialStyle: MaterialStyle,
        colors: ResolvedBackdropColors,
        cornerRadiusRatio: Float,
        strokeWidth: Float,
        shadowStrength: Float
    ): Path? {
        if (shape == IconShape.FRAMELESS) return null

        val pad = size * 0.085f
        val rect = RectF(pad, pad, size - pad, size - pad)
        val path = ShapePathBuilder.build(shape, rect, cornerRadiusRatio)

        // Outer drop shadow
        if (shadowStrength > 0.01f && materialStyle != MaterialStyle.LINE_OUTLINE) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.TRANSPARENT
                setShadowLayer(
                    size * 0.045f * (0.4f + shadowStrength),
                    0f,
                    size * 0.02f * (0.4f + shadowStrength),
                    Color.argb((shadowStrength.coerceIn(0f, 1f) * 140).toInt(), 0, 0, 0)
                )
            }
            canvas.drawPath(path, shadowPaint)
        }

        // Fill
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        when (materialStyle) {
            MaterialStyle.FLAT, MaterialStyle.MINIMAL_GLYPH -> {
                fillPaint.shader = if (colors.primary != colors.secondary) {
                    LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        colors.primary, colors.secondary, Shader.TileMode.CLAMP
                    )
                } else {
                    null
                }
                if (fillPaint.shader == null) fillPaint.color = colors.primary
                canvas.drawPath(path, fillPaint)
            }
            MaterialStyle.FROSTED_GLASS -> {
                val topColor = applyAlpha(lighten(colors.primary, 0.22f), 215)
                val bottomColor = applyAlpha(colors.secondary, 185)
                fillPaint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    topColor, bottomColor, Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, fillPaint)

                // Soft diagonal specular sheen
                canvas.save()
                canvas.clipPath(path)
                val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        rect.left, rect.top, rect.right * 0.65f, rect.bottom * 0.65f,
                        Color.argb(95, 255, 255, 255),
                        Color.argb(0, 255, 255, 255),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, sheenPaint)
                canvas.restore()
            }
            MaterialStyle.NEUMORPHIC -> {
                val top = lighten(colors.primary, 0.08f)
                val bot = shiftLightness(colors.primary, -0.08f)
                fillPaint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    top, bot, Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, fillPaint)

                // Highlight edge top-left
                val hiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = size * 0.014f
                    shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        Color.argb(135, 255, 255, 255),
                        Color.argb(55, 0, 0, 0),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawPath(path, hiPaint)
            }
            MaterialStyle.LINE_OUTLINE -> {
                fillPaint.color = applyAlpha(colors.primary, 190)
                canvas.drawPath(path, fillPaint)
            }
        }

        // Stroke / Rim
        val effectiveStroke = when {
            strokeWidth > 0.05f -> strokeWidth * (size / 128f)
            materialStyle == MaterialStyle.FROSTED_GLASS -> 2.2f * (size / 128f)
            materialStyle == MaterialStyle.LINE_OUTLINE -> 3.0f * (size / 128f)
            else -> 0f
        }
        if (effectiveStroke > 0.05f) {
            val strokeColor = when (materialStyle) {
                MaterialStyle.FROSTED_GLASS -> Color.argb(120, 255, 255, 255)
                MaterialStyle.LINE_OUTLINE -> applyAlpha(colors.foregroundTint, 220)
                else -> Color.argb(75, 255, 255, 255)
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = effectiveStroke
                color = strokeColor
            }
            canvas.drawPath(path, strokePaint)
        }

        return path
    }

    fun isLight(color: Int): Boolean {
        val luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
        return luminance > 0.62
    }

    fun applyAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    fun lighten(color: Int, amount: Float): Int = shiftLightness(color, amount)

    fun shiftLightness(color: Int, delta: Float): Int {
        val hsl = FloatArray(3)
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        var h = 0f
        var s = 0f
        var l = (max + min) / 2f

        if (max != min) {
            val d = max - min
            s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
            h = when (max) {
                r -> (g - b) / d + (if (g < b) 6f else 0f)
                g -> (b - r) / d + 2f
                else -> (r - g) / d + 4f
            }
            h /= 6f
        }

        l = (l + delta).coerceIn(0.06f, 0.94f)
        hsl[0] = h * 360f
        hsl[1] = s.coerceIn(0f, 0.9f)
        hsl[2] = l
        return Color.HSVToColor(Color.alpha(color), floatArrayOf(hsl[0], hsl[1] * (1f - kotlin.math.abs(2f * l - 1f) * 0.15f), l.coerceIn(0.1f, 0.96f)))
    }
}
