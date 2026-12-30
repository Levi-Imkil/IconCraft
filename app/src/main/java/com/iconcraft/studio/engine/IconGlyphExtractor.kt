package com.iconcraft.studio.engine

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class GlyphExtractionResult(
    val pixels: IntArray,
    val removedBackground: Boolean
)

object IconGlyphExtractor {
    fun extract(
        pixels: IntArray,
        width: Int,
        height: Int,
        removeBackground: Boolean,
        tolerance: Float = 0.36f,
        invertMask: Boolean = false,
        tintColorArgb: Int? = null
    ): GlyphExtractionResult {
        require(width > 0 && height > 0 && width.toLong() * height <= pixels.size)
        val size = width * height
        val output = pixels.copyOf()
        val box = opaqueBounds(pixels, width, height)
            ?: return GlyphExtractionResult(output, false)

        fun keepOriginalAlpha(): GlyphExtractionResult {
            for (i in 0 until size) {
                output[i] = argb(pixels[i] ushr 24, tintColorArgb ?: pixels[i])
            }
            return GlyphExtractionResult(output, false)
        }

        if (!removeBackground || (!invertMask && box.isSparse(pixels, width))) {
            return keepOriginalAlpha()
        }

        // The queue is scratch space until every image pixel is written below.
        val background = sampleBackground(pixels, width, height, box, queue = output)
            ?: return keepOriginalAlpha()
        val lowCut = 0.06f + tolerance.coerceIn(0.05f, 0.85f) * 0.28f
        val highCut = (lowCut + 0.14f).coerceAtMost(0.95f)
        var foregroundCount = 0
        for (y in 0 until height) {
            val v = (y - box.top).toFloat() / maxOf(1, box.bottom - box.top)
            val left = background[0].lerp(background[2], v)
            val right = background[1].lerp(background[3], v)
            for (x in 0 until width) {
                val i = y * width + x
                val color = pixels[i]
                val alpha = color ushr 24
                if (alpha <= 20) {
                    output[i] = 0
                    continue
                }
                val u = (x - box.left).toFloat() / maxOf(1, box.right - box.left)
                val dist = distance(color, left, right, u)
                val weight = smoothstep(lowCut, highCut, dist)
                val fgWeight = if (invertMask) 1f - weight else weight
                if (fgWeight > 0.5f) foregroundCount++
                output[i] = argb((alpha * fgWeight).roundToInt(), tintColorArgb ?: color)
            }
        }

        val fgRatio = foregroundCount.toFloat() / box.count
        if (fgRatio < 0.02f) return keepOriginalAlpha()
        if (fgRatio > 0.82f && tintColorArgb != null) {
            applyStencil(pixels, output, width, height, tintColorArgb, invertMask)
        }
        return GlyphExtractionResult(output, true)
    }

    private fun argb(alpha: Int, color: Int): Int =
        if (alpha <= 0) 0 else (alpha.coerceAtMost(255) shl 24) or (color and 0xffffff)

    private data class Bounds(
        val left: Int, val top: Int, val right: Int, val bottom: Int, val count: Int
    ) {
        fun isSparse(pixels: IntArray, width: Int): Boolean {
            val area = (right - left + 1) * (bottom - top + 1)
            if (count.toFloat() / area < 0.52f) return true
            val dx = ((right - left) * 0.18f).roundToInt()
            val dy = ((bottom - top) * 0.18f).roundToInt()
            var corners = 0
            for (y in intArrayOf(top + dy, bottom - dy)) {
                for (x in intArrayOf(left + dx, right - dx)) {
                    if (pixels[y * width + x] ushr 24 >= 200) corners++
                }
            }
            return corners < 3
        }
    }

    private fun opaqueBounds(pixels: IntArray, width: Int, height: Int): Bounds? {
        var left = width
        var right = 0
        var top = height
        var bottom = 0
        var count = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (pixels[y * width + x] ushr 24 <= 20) continue
                left = minOf(left, x)
                right = maxOf(right, x)
                top = minOf(top, y)
                bottom = y
                count++
            }
        }
        return if (count == 0) null else Bounds(left, top, right, bottom, count)
    }

    private inline fun neighbors(i: Int, width: Int, size: Int, visit: (Int) -> Unit) {
        val x = i % width
        if (x > 0) visit(i - 1)
        if (x < width - 1) visit(i + 1)
        if (i >= width) visit(i - width)
        if (i < size - width) visit(i + width)
    }

    private fun sampleBackground(
        pixels: IntArray, width: Int, height: Int, box: Bounds, queue: IntArray
    ): Array<Rgb>? {
        val size = width * height
        // -1 is unvisited, 0 is exterior transparency, 1..6 are inward rings.
        val depth = ByteArray(size) { -1 }
        var tail = 0
        fun enqueue(i: Int, d: Int) {
            depth[i] = d.toByte()
            queue[tail++] = i
        }

        fun visitBorder(visit: (Int) -> Unit) {
            for (x in 0 until width) {
                visit(x)
                visit(size - width + x)
            }
            for (y in 1 until height - 1) {
                visit(y * width)
                visit(y * width + width - 1)
            }
        }

        fun markExterior(i: Int) {
            if (depth[i] < 0 && pixels[i] ushr 24 < 32) enqueue(i, 0)
        }
        visitBorder(::markExterior)
        var head = 0
        while (head < tail) {
            neighbors(queue[head++], width, size, ::markExterior)
        }

        // Include opaque edges of full-bleed and partially clipped cards.
        // Enclosed transparent holes must never seed the sampling rings.
        val firstRing = tail
        fun markRing(i: Int, d: Int) {
            if (depth[i] < 0 && pixels[i] ushr 24 >= 32) enqueue(i, d)
        }
        visitBorder { markRing(it, 1) }
        for (j in 0 until firstRing) {
            neighbors(queue[j], width, size) { markRing(it, 1) }
        }
        var cleanCount = 0
        while (head < tail) {
            val i = queue[head++]
            val d = depth[i].toInt()
            if (d >= 3 && pixels[i] ushr 24 >= 220) cleanCount++
            if (d < 6) neighbors(i, width, size) { markRing(it, d + 1) }
        }

        val minDepth = if (cleanCount >= 4 * 8) 3 else 1
        val global = Samples()
        val quadrants = Array(4) { Samples() }
        val midX = box.left + (box.right - box.left) / 2
        val midY = box.top + (box.bottom - box.top) / 2
        for (j in firstRing until tail) {
            val i = queue[j]
            val color = pixels[i]
            if (depth[i] < minDepth || color ushr 24 < 220) continue
            val column = if (i % width > midX) 1 else 0
            val row = if (i / width > midY) 2 else 0
            quadrants[row + column].add(color)
            global.add(color)
        }
        if (global.count == 0) return null
        val fallback = global.median()
        return Array(4) { if (quadrants[it].count < 8) fallback else quadrants[it].median() }
    }

    private class Samples {
        private val red = IntArray(256)
        private val green = IntArray(256)
        private val blue = IntArray(256)
        var count = 0
            private set

        fun add(color: Int) {
            red[color ushr 16 and 255]++
            green[color ushr 8 and 255]++
            blue[color and 255]++
            count++
        }

        fun median() = Rgb(median(red), median(green), median(blue))

        private fun median(bins: IntArray): Float {
            var total = 0
            var lower = -1
            for (value in bins.indices) {
                total += bins[value]
                if (lower < 0 && total > (count - 1) / 2) lower = value
                if (total > count / 2) return (lower + value) * 0.5f
            }
            error("Empty sample")
        }
    }

    private data class Rgb(val r: Float, val g: Float, val b: Float) {
        fun lerp(other: Rgb, t: Float) = Rgb(
            r + (other.r - r) * t, g + (other.g - g) * t, b + (other.b - b) * t
        )
    }

    private fun distance(color: Int, left: Rgb, right: Rgb, u: Float): Float {
        val r = (color ushr 16 and 255).toFloat()
        val g = (color ushr 8 and 255).toFloat()
        val b = (color and 255).toFloat()
        val br = left.r + (right.r - left.r) * u
        val bg = left.g + (right.g - left.g) * u
        val bb = left.b + (right.b - left.b) * u
        val dr = r - br
        val dg = g - bg
        val db = b - bb
        val meanRed = (r + br) / 510f
        val redmean = sqrt((2f + meanRed) * dr * dr + 4f * dg * dg +
            (3f - meanRed) * db * db) / 765f
        // Approximate linear light with gamma 2 to emphasize differences near white.
        val contrast = abs(luminance(r, g, b) - luminance(br, bg, bb))
        return maxOf(redmean, 0.75f * redmean + 0.65f * contrast).coerceAtMost(1f)
    }

    private fun luminance(r: Float, g: Float, b: Float): Float =
        (0.2126f * r * r + 0.7152f * g * g + 0.0722f * b * b) / (255f * 255f)

    private fun smoothstep(low: Float, high: Float, value: Float): Float {
        val t = ((value - low) / (high - low)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun applyStencil(
        pixels: IntArray, output: IntArray, width: Int, height: Int, tint: Int, invert: Boolean
    ) {
        val light = FloatArray(width * height)
        var sum = 0.0
        var squares = 0.0
        var count = 0
        for (i in light.indices) {
            val color = pixels[i]
            if (color ushr 24 <= 20) continue
            val l = luminance(
                (color ushr 16 and 255).toFloat(), (color ushr 8 and 255).toFloat(),
                (color and 255).toFloat()
            )
            light[i] = l
            sum += l
            squares += l * l
            count++
        }
        val mean = (sum / count).toFloat()
        val spread = sqrt(maxOf(0.0, squares / count - mean * mean)).toFloat()
        val range = maxOf(0.04f, 1.4f * spread)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val i = y * width + x
                val alpha = pixels[i] ushr 24
                if (alpha <= 20) continue
                // Exclude transparent neighbors so the silhouette gets no artificial rim.
                var local = 0f
                var samples = 0
                for (ny in maxOf(0, y - 1)..minOf(height - 1, y + 1)) {
                    for (nx in maxOf(0, x - 1)..minOf(width - 1, x + 1)) {
                        val j = ny * width + nx
                        if (pixels[j] ushr 24 <= 20) continue
                        local += light[j]
                        samples++
                    }
                }
                val highPass = light[i] - local / samples
                val weight = smoothstep(-range, range, light[i] - mean + 1.5f * highPass)
                val mask = if (invert) 1f - weight else weight
                output[i] = argb((alpha * mask).roundToInt(), tint)
            }
        }
    }
}
