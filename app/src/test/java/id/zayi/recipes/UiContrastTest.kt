package id.zayi.recipes

import androidx.compose.ui.graphics.Color
import id.zayi.recipes.ui.House
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Measured contrast lock for the herb-and-chili tokens. */
class UiContrastTest {

    private fun luminance(c: Color): Double {
        fun f(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92
            else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * f(c.red) + 0.7152 * f(c.green) +
            0.0722 * f(c.blue)
    }

    private fun ratio(a: Color, b: Color): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    @Test
    fun darkTextPairsPassWcag() {
        assertTrue(ratio(House.Text, House.Bg) >= 4.5)
        assertTrue(ratio(House.Text, House.Panel) >= 4.5)
        assertTrue(ratio(House.Muted, House.Bg) >= 4.5)
        assertTrue(ratio(House.Muted, House.Panel) >= 4.5)
        assertTrue(ratio(House.OnHerb, House.Herb) >= 4.5)
        assertTrue(ratio(House.Herb, House.Bg) >= 4.5)
        assertTrue(ratio(House.Chili, House.Bg) >= 4.5)
        assertTrue(ratio(House.OnChili, House.Chili) >= 4.5)
        assertTrue(ratio(House.OnHerbContainer,
            House.HerbContainer) >= 4.5)
        assertTrue(ratio(House.OnChiliContainer,
            House.ChiliContainer) >= 4.5)
        assertTrue(ratio(House.Outline, House.Bg) >= 3.0)
    }

    @Test
    fun lightTextPairsPassWcag() {
        assertTrue(ratio(House.LightText, House.LightBg) >= 4.5)
        assertTrue(ratio(House.LightText, House.LightPanel) >= 4.5)
        assertTrue(ratio(House.LightMuted, House.LightBg) >= 4.5)
        assertTrue(ratio(House.LightMuted, House.LightPanel) >= 4.5)
        assertTrue(ratio(Color.White, House.LightHerb) >= 4.5)
        assertTrue(ratio(House.LightHerb, House.LightBg) >= 4.5)
        assertTrue(ratio(House.LightChili, House.LightBg) >= 4.5)
        assertTrue(ratio(Color.White, House.LightChili) >= 4.5)
        assertTrue(ratio(House.LightOnHerbContainer,
            House.LightHerbContainer) >= 4.5)
        assertTrue(ratio(House.LightOnChiliContainer,
            House.LightChiliContainer) >= 4.5)
        assertTrue(ratio(House.LightOutline, House.LightBg) >= 3.0)
    }
}
