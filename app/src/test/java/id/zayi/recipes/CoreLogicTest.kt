package id.zayi.recipes

import id.zayi.recipes.data.FilterOption
import id.zayi.recipes.data.Ingredient
import id.zayi.recipes.data.ShopGroup
import id.zayi.recipes.data.ShoppingItem
import id.zayi.recipes.data.foodLabel
import id.zayi.recipes.data.formatQuantity
import id.zayi.recipes.data.formatTimer
import id.zayi.recipes.data.ingredientHeading
import id.zayi.recipes.data.ingredientLine
import id.zayi.recipes.data.isNewerVersion
import id.zayi.recipes.data.mirrorUpdateInfo
import id.zayi.recipes.data.MirrorManifest
import id.zayi.recipes.data.parseChangelog
import id.zayi.recipes.data.shopGroup
import id.zayi.recipes.data.shoppingShareText
import id.zayi.recipes.data.timersInStep
import id.zayi.recipes.data.updateBadgeVersion
import id.zayi.recipes.data.weekDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {

    @Test
    fun quantitiesUseReadableFractions() {
        assertEquals("1½", formatQuantity(1.5))
        assertEquals("¼", formatQuantity(0.25))
        assertEquals("250", formatQuantity(250.0))
        assertEquals("", formatQuantity(0.0))
        assertEquals("2⅔", formatQuantity(2.67))
    }

    @Test
    fun foodLabelShowsChosenLanguageFirst() {
        assertEquals("ayam (chicken)",
            foodLabel("ayam (chicken)", indonesianFirst = true))
        assertEquals("chicken (ayam)",
            foodLabel("ayam (chicken)", indonesianFirst = false))
        assertEquals("garam", foodLabel("garam", indonesianFirst = false))
    }

    @Test
    fun ingredientLineScalesAmounts() {
        val ingredient = Ingredient(
            quantity = 250.0, unit = "gr", food = "ayam (chicken)")
        assertEquals("250 gr ayam (chicken)",
            ingredientLine(ingredient, 1.0, indonesianFirst = true))
        assertEquals("500 gr chicken (ayam)",
            ingredientLine(ingredient, 2.0, indonesianFirst = false))
        val half = Ingredient(
            quantity = 1.0, unit = "sdt", food = "garam (salt)")
        assertEquals("½ sdt garam (salt)",
            ingredientLine(half, 0.5, indonesianFirst = true))
        // Display-only rows (quantity field empty) must scale too.
        val displayOnly = Ingredient(display = "350 gr paha ayam giling")
        assertEquals("700 gr paha ayam giling",
            ingredientLine(displayOnly, 2.0, indonesianFirst = true))
        assertEquals("175 gr paha ayam giling",
            ingredientLine(displayOnly, 0.5, indonesianFirst = true))
        val range = Ingredient(display = "1/2-1 sdt rosemary")
        assertEquals("1-2 sdt rosemary",
            ingredientLine(range, 2.0, indonesianFirst = true))
        // Unit touching the amount, mixed numbers, fractions.
        assertEquals("700-800g ayam", ingredientLine(
            Ingredient(display = "350-400g ayam"),
            2.0, indonesianFirst = true))
        assertEquals("175-200g ayam", ingredientLine(
            Ingredient(display = "350-400g ayam"),
            0.5, indonesianFirst = true))
        assertEquals("10-12 bawang putih", ingredientLine(
            Ingredient(display = "5-6 bawang putih"),
            2.0, indonesianFirst = true))
        assertEquals("1 sdm gula cokelat", ingredientLine(
            Ingredient(display = "1/2 sdm gula cokelat"),
            2.0, indonesianFirst = true))
        assertEquals("3 sdm tepung", ingredientLine(
            Ingredient(display = "1 1/2 sdm tepung"),
            2.0, indonesianFirst = true))
        assertEquals("1000ml santan", ingredientLine(
            Ingredient(display = "500ml santan"),
            2.0, indonesianFirst = true))
        val noAmount = Ingredient(
            food = "air (water)", display = "air (water) secukupnya")
        assertEquals("air (water) secukupnya",
            ingredientLine(noAmount, 2.0, indonesianFirst = true))
    }

    @Test
    fun ingredientHeadingsHaveNoCheckbox() {
        assertEquals("Bahan Isi", ingredientHeading(
            Ingredient(display = "Bahan Isi:", food = "Bahan Isi:")))
        assertEquals("Bahan Bumbu", ingredientHeading(
            Ingredient(display = "Bahan Bumbu:")))
        assertEquals("Saus", ingredientHeading(
            Ingredient(title = "Saus")))
        assertNull(ingredientHeading(Ingredient(
            quantity = 200.0, unit = "gr",
            food = "kacang tanah", display = "200 gr kacang tanah")))
        assertNull(ingredientHeading(Ingredient(
            food = "Romaine lettuce & Timun",
            display = "Romaine lettuce & Timun")))
    }

    @Test
    fun timersReadBothLanguages() {
        assertEquals(300L,
            timersInStep("Goreng 5 menit sampai kering")[0].seconds)
        assertEquals(1500L,
            timersInStep("Bake 25 minutes")[0].seconds)
        assertEquals(3600L, timersInStep("Diamkan 1 jam")[0].seconds)
        assertEquals(30L, timersInStep("Tunggu 30 detik")[0].seconds)
        // A range takes the longer end.
        assertEquals(600L,
            timersInStep("Masak 5-10 menit")[0].seconds)
        assertTrue(timersInStep("Aduk rata").isEmpty())
        assertEquals("04:59", formatTimer(299))
        assertEquals("1:04:59", formatTimer(3899))
    }

    @Test
    fun twinChipLabelOrdersByLanguage() {
        val chip = FilterOption(
            id_label = "ayam", en_label = "chicken",
            values = listOf("ayam", "chicken"), count = 274)
        assertEquals("ayam · chicken", chip.label(indonesianFirst = true))
        assertEquals("chicken · ayam", chip.label(indonesianFirst = false))
        assertEquals("ayam|chicken", chip.queryValue)
    }

    @Test
    fun shoppingGroupsAndShareText() {
        val chicken = ShoppingItem(
            display = "250 gr ayam (chicken)", food = "ayam (chicken)")
        val onion = ShoppingItem(
            display = "2 siung bawang putih (garlic)",
            food = "bawang putih (garlic)")
        val tissue = ShoppingItem(display = "1 tisu dapur")
        assertEquals(ShopGroup.MEAT, shopGroup(chicken))
        assertEquals(ShopGroup.VEGETABLES, shopGroup(onion))
        assertEquals(ShopGroup.OTHER, shopGroup(tissue))
        val text = shoppingShareText(
            listOf(chicken, onion, tissue.copy(checked = true)))
        assertTrue(text.contains("Meat & seafood"))
        assertTrue(text.contains("- 250 gr ayam (chicken)"))
        assertTrue(text.contains("Done"))
    }

    @Test
    fun weekStartsMonday() {
        // 2026-12-07 is a Monday.
        assertEquals("2026-12-07", weekDates("2026-12-09").first())
        assertEquals("2026-12-13", weekDates("2026-12-09").last())
    }

    @Test
    fun updaterVersionLogic() {
        assertTrue(isNewerVersion("1.0.1", "1.0.0"))
        assertFalse(isNewerVersion("1.0.0", "1.0.0"))
        assertEquals("1.0.1", updateBadgeVersion("1.0.1", "1.0.0"))
        assertNull(updateBadgeVersion("1.0.0", "1.0.0"))
        val manifest = MirrorManifest(
            version = "1.0.1", notes = "Fixes", sha256 = "a".repeat(64),
            size = 123, apk_file = "zayi-recipes-1.0.1.apk",
            github_url = "https://example.invalid/x.apk")
        val info = mirrorUpdateInfo(
            manifest, "https://recipes.example.invalid", "1.0.0")
        assertEquals("1.0.1", info?.version)
        assertEquals(
            "https://recipes.example.invalid/api/app-update/download",
            info?.apkUrl)
    }

    @Test
    fun changelogParses() {
        val releases = parseChangelog(
            "# Changelog\n\n## 1.0.0 — 2026-12-07\n\nFirst release.\n\n" +
                "- Search works.\n")
        assertEquals(1, releases.size)
        assertEquals("1.0.0", releases[0].version)
        assertTrue(releases[0].blocks.any { it.contains("Search") })
    }
}
