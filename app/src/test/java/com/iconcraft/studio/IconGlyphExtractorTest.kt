package com.iconcraft.studio

import com.iconcraft.studio.engine.GlyphExtractionResult
import com.iconcraft.studio.engine.IconGlyphExtractor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconGlyphExtractorTest {
    private val size = 64
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun removesCyanCornersAndKeepsWhiteSquare() {
        val result = extract(cyanSquare())

        assertTrue(result.removedBackground)
        for (y in listOf(0, size - 1)) {
            for (x in listOf(0, size - 1)) {
                assertEquals("Corner ($x, $y) alpha", 0, result.pixels[y * size + x] ushr 24)
            }
        }
        val center = result.pixels[(size / 2) * size + size / 2]
        assertTrue("Square center alpha must exceed 220", (center ushr 24) > 220)
        assertEquals("Square center RGB", 0xFFFFFF, center and 0xFFFFFF)
    }

    @Test
    fun clearsTealBackgroundBothOutsideAndInsideWhiteRing() {
        val pixels = icon { x, y ->
            val dx = x - 32
            val dy = y - 32
            val radiusSquared = dx * dx + dy * dy
            if (radiusSquared in 14 * 14..22 * 22) white else 0xFF009C99.toInt()
        }

        assertWhiteMask(pixels, extract(pixels)) { it == white }
    }

    @Test
    fun clearsDiagonalGreenGradientOnBothSidesOfWhiteFrame() {
        val pixels = icon { x, y ->
            val outer = x in 10..53 && y in 14..49
            val inner = x in 14..49 && y in 18..45
            val green = 225 - (x + y)
            val blue = 170 - (x + y)
            if (outer && !inner) white else 0xFF10_0000.toInt() or (green shl 8) or blue
        }

        assertWhiteMask(pixels, extract(pixels)) { it == white }
    }

    @Test
    fun preservesWhiteGlyphAndAntialiasedEdgesOnTransparentCanvas() {
        val pixels = icon { x, y ->
            when {
                x !in 8..55 || y !in 8..55 -> 0
                x in 28..35 || y in 28..35 -> white
                x in 27..36 || y in 27..36 -> 0x80FFFFFF.toInt()
                else -> 0
            }
        }
        val result = extract(pixels)

        assertFalse(result.removedBackground)
        assertArrayEquals(pixels, result.pixels)
    }

    @Test
    fun clearsRoundedWhiteCardAndTintsRedAndBlueLogoWhite() {
        val red = 0xFFEA2030.toInt()
        val blue = 0xFF1050E0.toInt()
        val pixels = icon { x, y ->
            val dx = x - x.coerceIn(12, 51)
            val dy = y - y.coerceIn(12, 51)
            when {
                dx * dx + dy * dy > 12 * 12 -> 0
                x in 16..31 && y in 20..43 -> red
                x in 32..47 && y in 20..43 -> blue
                else -> white
            }
        }

        assertWhiteMask(pixels, extract(pixels)) { it == red || it == blue }
    }

    @Test
    fun fallsBackToLuminanceStencilWhenCheckerboardWouldBeFullyOpaque() {
        // Balanced color samples keep all four colors far from the estimated background.
        val black = 0xFF000000.toInt()
        val blue = 0xFF0000FF.toInt()
        val yellow = 0xFFFFFF00.toInt()
        val tile = intArrayOf(black, white, yellow, blue)
        val pixels = icon { x, y -> tile[2 * (y % 2) + x % 2] }

        val untinted = extract(pixels, tintColorArgb = null)
        assertTrue(untinted.removedBackground)
        assertArrayEquals("Without tint every tile stays opaque", pixels, untinted.pixels)

        val tinted = extract(pixels)
        assertTrue(tinted.removedBackground)
        for (i in pixels.indices) {
            val color = tinted.pixels[i]
            val alpha = color ushr 24
            if (pixels[i] == white || pixels[i] == yellow) {
                assertTrue("Bright tile at $i has alpha $alpha", alpha > 220)
                assertEquals("Bright tile RGB at $i", 0xFFFFFF, color and 0xFFFFFF)
            } else {
                assertTrue("Dark tile at $i has alpha $alpha", alpha < 35)
            }
        }
    }

    @Test
    fun invertedMaskKeepsCyanBackgroundAndClearsWhiteSquare() {
        val pixels = cyanSquare()

        assertWhiteMask(pixels, extract(pixels, invertMask = true)) { it != white }
    }

    private fun cyanSquare() = icon { x, y ->
        if (x in 16..47 && y in 16..47) white else 0xFF00BCD4.toInt()
    }

    private fun icon(colorAt: (Int, Int) -> Int) =
        IntArray(size * size) { colorAt(it % size, it / size) }

    private fun extract(pixels: IntArray, invertMask: Boolean = false, tintColorArgb: Int? = white) =
        IconGlyphExtractor.extract(
            pixels = pixels.copyOf(),
            width = size,
            height = size,
            removeBackground = true,
            invertMask = invertMask,
            tintColorArgb = tintColorArgb
        )

    private fun assertWhiteMask(
        source: IntArray,
        result: GlyphExtractionResult,
        isForeground: (Int) -> Boolean
    ) {
        assertTrue(result.removedBackground)
        for (i in source.indices) {
            val point = "(${i % size}, ${i / size})"
            val color = result.pixels[i]
            if (isForeground(source[i])) {
                assertEquals("Opaque white foreground at $point", white, color)
            } else {
                assertEquals("Background alpha at $point", 0, color ushr 24)
            }
        }
    }
}
