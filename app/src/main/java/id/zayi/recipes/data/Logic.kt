package id.zayi.recipes.data

import kotlin.math.abs
import kotlin.math.round

/**
 * Pure logic, unit-tested: amount scaling with readable
 * fractions, timer reading from step text in both languages,
 * bilingual food names, shopping groups, share text.
 */

private val FRACTIONS = listOf(
    0.125 to "⅛", 0.25 to "¼", 1.0 / 3 to "⅓", 0.5 to "½",
    2.0 / 3 to "⅔", 0.75 to "¾",
)

/** 1.5 -> "1½", 0.25 -> "¼", 250.0 -> "250", 1.2 -> "1.2". */
fun formatQuantity(value: Double): String {
    if (value <= 0.0) return ""
    val whole = value.toInt()
    val rest = value - whole
    if (rest < 0.02) return whole.toString()
    for ((fraction, glyph) in FRACTIONS) {
        if (abs(rest - fraction) < 0.04) {
            return if (whole > 0) "$whole$glyph" else glyph
        }
    }
    val rounded = round(value * 10) / 10
    return if (rounded == rounded.toInt().toDouble()) {
        rounded.toInt().toString()
    } else {
        rounded.toString()
    }
}

/**
 * Food names hold both languages: "ayam (chicken)".
 * Show the chosen language first, the other in brackets.
 * Nothing is hidden.
 */
fun foodLabel(food: String, indonesianFirst: Boolean): String {
    val match = Regex("""^(.*?)\s*\((.*?)\)\s*$""").find(food.trim())
        ?: return food
    val id = match.groupValues[1].trim()
    val en = match.groupValues[2].trim()
    if (id.isBlank() || en.isBlank()) return food
    return if (indonesianFirst) "$id ($en)" else "$en ($id)"
}

/** One ingredient line at a scale, in the chosen language. */
fun ingredientLine(
    ingredient: Ingredient,
    scale: Double,
    indonesianFirst: Boolean,
): String {
    val food = foodLabel(ingredient.food, indonesianFirst)
    val parts = listOf(
        formatQuantity(ingredient.quantity * scale),
        ingredient.unit,
        food,
        ingredient.note,
    ).filter { it.isNotBlank() }
    return if (parts.isNotEmpty() && food.isNotBlank()) {
        parts.joinToString(" ")
    } else {
        ingredient.display.ifBlank { parts.joinToString(" ") }
    }
}

data class StepTimer(val seconds: Long, val label: String)

private val TIMER_PATTERN = Regex(
    """(\d+(?:[.,]\d+)?)\s*(?:-|–|sampai|to)?\s*(\d+(?:[.,]\d+)?)?\s*""" +
        """(jam|hours?|hrs?|menit|minutes?|mins?|detik|seconds?|secs?)\b""",
    RegexOption.IGNORE_CASE,
)

/**
 * Read times from step text: "goreng 5 menit", "bake 25
 * minutes", "1 jam", "30 detik", "5-10 menit" (takes the
 * longer end, so food is not undercooked by the timer).
 * A wrong guess costs one tap to fix. Manual timers exist too.
 */
fun timersInStep(text: String): List<StepTimer> {
    val out = mutableListOf<StepTimer>()
    for (match in TIMER_PATTERN.findAll(text)) {
        val first = match.groupValues[1].replace(",", ".")
            .toDoubleOrNull() ?: continue
        val second = match.groupValues[2].replace(",", ".")
            .toDoubleOrNull()
        val amount = maxOf(first, second ?: first)
        val unit = match.groupValues[3].lowercase()
        val factor = when {
            unit.startsWith("jam") || unit.startsWith("hour") ||
                unit.startsWith("hr") -> 3600
            unit.startsWith("detik") || unit.startsWith("sec") -> 1
            else -> 60
        }
        val seconds = (amount * factor).toLong()
        if (seconds in 5..(6 * 3600)) {
            out.add(StepTimer(seconds, match.value.trim()))
        }
    }
    return out.distinctBy { it.seconds }
}

/** "04:59" under an hour, "1:04:59" over. */
fun formatTimer(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}

enum class ShopGroup(val label: String) {
    VEGETABLES("Vegetables & fruit"),
    MEAT("Meat & seafood"),
    DRY("Dry goods & spices"),
    OTHER("Other"),
}

private val MEAT_WORDS = listOf(
    "ayam", "chicken", "sapi", "beef", "ikan", "fish", "udang",
    "shrimp", "cumi", "squid", "kambing", "goat", "babi", "pork",
    "telur", "egg", "daging", "meat", "sosis", "sausage", "bakso",
)
private val VEG_WORDS = listOf(
    "sayur", "vegetable", "bawang", "onion", "garlic", "cabai",
    "cabe", "chili", "wortel", "carrot", "kentang", "potato",
    "tomat", "tomato", "daun", "leaf", "jahe", "ginger", "jeruk",
    "lime", "lemon", "pisang", "banana", "mangga", "mango",
    "jagung", "corn", "bayam", "spinach", "kangkung", "terong",
    "eggplant", "labu", "pumpkin", "singkong", "cassava", "ubi",
    "sweet potato", "nanas", "pineapple", "apel", "apple",
)
private val DRY_WORDS = listOf(
    "tepung", "flour", "gula", "sugar", "garam", "salt", "beras",
    "rice", "minyak", "oil", "kecap", "soy sauce", "santan",
    "coconut milk", "bumbu", "spice", "merica", "pepper", "ketumbar",
    "coriander", "kunyit", "turmeric", "mie", "noodle", "pasta",
    "keju", "cheese", "susu", "milk", "mentega", "butter",
)

/** Group by kind where the name allows. Unknown goes to Other. */
fun shopGroup(item: ShoppingItem): ShopGroup {
    val label = item.label.lowercase()
    val hay = (item.food + " " + item.display + " " + label).lowercase()
    return when {
        MEAT_WORDS.any { it in hay } -> ShopGroup.MEAT
        VEG_WORDS.any { it in hay } -> ShopGroup.VEGETABLES
        DRY_WORDS.any { it in hay } -> ShopGroup.DRY
        else -> ShopGroup.OTHER
    }
}

/** Plain text for sharing the list in chat. */
fun shoppingShareText(items: List<ShoppingItem>): String {
    val open = items.filter { !it.checked }
    val done = items.filter { it.checked }
    val lines = mutableListOf("Shopping list")
    for (group in ShopGroup.entries) {
        val inGroup = open.filter { shopGroup(it) == group }
        if (inGroup.isEmpty()) continue
        lines.add("")
        lines.add(group.label)
        inGroup.forEach { lines.add("- " + it.display) }
    }
    if (done.isNotEmpty()) {
        lines.add("")
        lines.add("Done")
        done.forEach { lines.add("- " + it.display) }
    }
    return lines.joinToString("\n")
}

/** Week dates Monday first, as ISO strings. */
fun weekDates(startIso: String): List<String> {
    val start = java.time.LocalDate.parse(startIso)
    val monday = start.minusDays((start.dayOfWeek.value - 1).toLong())
    return (0..6).map { monday.plusDays(it.toLong()).toString() }
}

fun mondayOf(date: java.time.LocalDate): java.time.LocalDate =
    date.minusDays((date.dayOfWeek.value - 1).toLong())
