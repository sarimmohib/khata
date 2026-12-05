package com.sarim.khata.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Guards the colour system.
 *
 * The one rule that must never drift: money coming to you is green, money you owe is
 * red. Everything else here is the machinery that keeps twelve hues harmonious.
 */
class PaletteTest {

    private fun rgb(c: Color) = Triple(c.red, c.green, c.blue)

    private fun hueOf(c: Color): Float {
        val (r, g, b) = rgb(c)
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        if (d == 0f) return 0f
        val h = when (max) {
            r -> ((g - b) / d) % 6f
            g -> ((b - r) / d) + 2f
            else -> ((r - g) / d) + 4f
        }
        return ((h * 60f) + 360f) % 360f
    }

    private fun saturationOf(c: Color): Float {
        val (r, g, b) = rgb(c)
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        if (max == 0f) return 0f
        return (max - min) / max
    }

    private fun luminanceOf(c: Color): Float =
        0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

    @Test
    fun `owed is red and gave is green in light mode`() {
        val gave = Hues.of(Hues.GREEN, dark = false)
        val owed = Hues.of(Hues.RED, dark = false)

        val gaveHue = hueOf(gave.strong)
        val owedHue = hueOf(owed.strong)

        // Green sits in the 110..170 band, red in the 335..15 band.
        assertTrue("gave hue was $gaveHue", gaveHue in 110f..170f)
        assertTrue("owed hue was $owedHue", owedHue >= 335f || owedHue <= 15f)
    }

    @Test
    fun `the two directions are far apart on the wheel`() {
        val gaveHue = hueOf(Hues.of(Hues.GREEN, false).strong)
        val owedHue = hueOf(Hues.of(Hues.RED, false).strong)
        val gap = abs(gaveHue - owedHue)
        val shortest = minOf(gap, 360f - gap)
        // Near-complementary: the strongest contrast the wheel offers, which is why
        // the two directions use it.
        assertTrue("directions only $shortest degrees apart", shortest >= 120f)
    }

    @Test
    fun `owed is red and gave is green in dark mode too`() {
        val gaveHue = hueOf(Hues.of(Hues.GREEN, dark = true).strong)
        val owedHue = hueOf(Hues.of(Hues.RED, dark = true).strong)
        assertTrue("gave hue was $gaveHue", gaveHue in 110f..170f)
        assertTrue("owed hue was $owedHue", owedHue >= 335f || owedHue <= 15f)
    }

    @Test
    fun `every hue in the rotation is distinct`() {
        val hues = Hues.rotation.map { Hues.of(it, false).strong }
        val distinct = hues.map { hueOf(it).roundToInt() }.distinct()
        assertEquals("two hues collapsed to the same angle", Hues.rotation.size, distinct.size)
    }

    @Test
    fun `all hues share one loudness at each tone`() {
        val strong = Hues.rotation.map { Hues.of(it, false).strong }
        val saturations = strong.map { saturationOf(it) }
        val spread = saturations.max() - saturations.min()
        // Generated from the same HSL, so saturation is identical by construction;
        // this catches a future hand-picked colour sneaking in.
        assertTrue("saturation spread was $spread", spread <= 0.06f)
    }

    @Test
    fun `text tone is darker than strong tone in light mode`() {
        Hues.rotation.forEach { degrees ->
            val hue = Hues.of(degrees, dark = false)
            assertTrue(
                "text not darker at $degrees",
                luminanceOf(hue.text) < luminanceOf(hue.strong),
            )
        }
    }

    @Test
    fun `text tone is lighter than strong tone in dark mode`() {
        Hues.rotation.forEach { degrees ->
            val hue = Hues.of(degrees, dark = true)
            assertTrue(
                "text not lighter at $degrees",
                luminanceOf(hue.text) > luminanceOf(hue.strong),
            )
        }
    }

    @Test
    fun `wash is always the lightest tone in light mode`() {
        Hues.rotation.forEach { degrees ->
            val hue = Hues.of(degrees, dark = false)
            assertTrue(
                "wash not lightest at $degrees",
                luminanceOf(hue.wash) > luminanceOf(hue.deep) &&
                    luminanceOf(hue.deep) > luminanceOf(hue.strong),
            )
        }
    }

    @Test
    fun `strong tone is readable against its own wash`() {
        Hues.rotation.forEach { degrees ->
            val hue = Hues.of(degrees, dark = false)
            val contrast = contrastRatio(hue.strong, hue.wash)
            assertTrue("contrast $contrast too low at $degrees", contrast >= 3.0f)
        }
    }

    @Test
    fun `text tone is readable against its own wash`() {
        Hues.rotation.forEach { degrees ->
            val hue = Hues.of(degrees, dark = false)
            val contrast = contrastRatio(hue.text, hue.wash)
            assertTrue("contrast $contrast too low at $degrees", contrast >= 4.5f)
        }
    }

    @Test
    fun `every built-in category has its own hue`() {
        val hues = com.sarim.khata.domain.Categories.BUILT_IN.map { it.hueDegrees }
        assertEquals("two categories share a hue", hues.size, hues.distinct().size)
    }

    @Test
    fun `no category uses the reserved direction hues`() {
        // Red and green mean "you owe" and "they owe", so no category may borrow them.
        com.sarim.khata.domain.Categories.BUILT_IN.forEach { category ->
            val hue = category.hueDegrees
            val nearRed = hue >= 340f || hue <= 15f
            val nearGreen = hue in 135f..170f
            assertTrue("${category.key} sits on a reserved hue ($hue)", !nearRed && !nearGreen)
        }
    }

    @Test
    fun `a custom category always gets a stable hue`() {
        val first = com.sarim.khata.domain.Categories.hueFor("KIRAYA")
        val second = com.sarim.khata.domain.Categories.hueFor("KIRAYA")
        assertEquals(first, second, 0.001f)
        assertTrue(first in 0f..360f)
    }

    /** WCAG contrast ratio between two opaque colours. */
    private fun contrastRatio(a: Color, b: Color): Float {
        fun channel(v: Float): Float =
            if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        val la = 0.2126f * channel(a.red) + 0.7152f * channel(a.green) + 0.0722f * channel(a.blue)
        val lb = 0.2126f * channel(b.red) + 0.7152f * channel(b.green) + 0.0722f * channel(b.blue)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun Float.roundToInt(): Int = Math.round(this)
}
