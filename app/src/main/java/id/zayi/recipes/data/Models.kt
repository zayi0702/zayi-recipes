package id.zayi.recipes.data

import kotlinx.serialization.Serializable

/** One recipe card from the bridge. JSON keys are snake_case. */
@Serializable
data class RecipeCard(
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    val has_image: Boolean = false,
    val yield_text: String = "",
    val servings: Double? = null,
    val minutes: Int? = null,
    val tags: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
    val favourite: Boolean = false,
    val last_cooked: String = "",
    val added_at: String = "",
    val source_url: String = "",
    /** Fridge mode: picked ingredients this recipe lacks. */
    val missing: List<String> = emptyList(),
) {
    val metaLine: String
        get() = listOf(
            minutes?.let { "$it min" }.orEmpty(),
            yield_text,
        ).filter { it.isNotBlank() }.joinToString(" · ")
}

@Serializable
data class Ingredient(
    val quantity: Double = 0.0,
    val unit: String = "",
    val food: String = "",
    val note: String = "",
    val display: String = "",
    val title: String = "",
)

@Serializable
data class RecipeStep(
    val title: String = "",
    val text: String = "",
)

@Serializable
data class RecipeNote(
    val title: String = "",
    val text: String = "",
)

@Serializable
data class RecipeDetail(
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    val has_image: Boolean = false,
    val yield_text: String = "",
    val servings: Double? = null,
    val minutes: Int? = null,
    val tags: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
    val favourite: Boolean = false,
    val last_cooked: String = "",
    val added_at: String = "",
    val source_url: String = "",
    val ingredients: List<Ingredient> = emptyList(),
    val steps: List<RecipeStep> = emptyList(),
    val notes: List<RecipeNote> = emptyList(),
) {
    fun toCard(): RecipeCard = RecipeCard(
        slug, title, description, has_image, yield_text, servings,
        minutes, tags, categories, tools, favourite, last_cooked,
        added_at, source_url,
    )
}

@Serializable
data class HomeResponse(
    val total: Int = 0,
    val rows: Map<String, List<RecipeCard>> = emptyMap(),
) {
    val favourites: List<RecipeCard> get() = rows["favourites"].orEmpty()
    val recent: List<RecipeCard> get() = rows["recent"].orEmpty()
    val random: List<RecipeCard> get() = rows["random"].orEmpty()
    val cookAgain: List<RecipeCard> get() = rows["cook_again"].orEmpty()
}

@Serializable
data class RecipesPage(
    val items: List<RecipeCard> = emptyList(),
    val page: Int = 1,
    val pages: Int = 1,
    val total: Int = 0,
)

/** One filter chip. Twin names share one chip, both languages. */
@Serializable
data class FilterOption(
    val id_label: String = "",
    val en_label: String = "",
    val values: List<String> = emptyList(),
    val count: Int = 0,
) {
    fun label(indonesianFirst: Boolean): String {
        val first = if (indonesianFirst) id_label else en_label
        val second = if (indonesianFirst) en_label else id_label
        return listOf(first, second).filter { it.isNotBlank() }
            .distinct().joinToString(" · ")
    }

    /** Value sent to the server: both twins, so either matches. */
    val queryValue: String get() = values.joinToString("|")
}

@Serializable
data class FiltersResponse(
    val tags: List<FilterOption> = emptyList(),
    val categories: List<FilterOption> = emptyList(),
    val tools: List<FilterOption> = emptyList(),
    val ingredients: List<FilterOption> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class ShoppingItem(
    val id: String = "",
    val display: String = "",
    val note: String = "",
    val food: String = "",
    val unit: String = "",
    val quantity: Double = 0.0,
    val checked: Boolean = false,
    val label: String = "",
    val position: Int = 0,
)

@Serializable
data class ShoppingResponse(
    val list_id: String = "",
    val name: String = "Shopping List",
    val items: List<ShoppingItem> = emptyList(),
    val items_added: Int = 0,
    val recipes_added: Int = 0,
)

@Serializable
data class PlanEntry(
    val id: Int? = null,
    val date: String = "",
    val entry_type: String = "dinner",
    val title: String = "",
    val slug: String = "",
    val has_image: Boolean = false,
)

@Serializable
data class PlanResponse(
    val start: String = "",
    val entries: List<PlanEntry> = emptyList(),
    val copied: Int = 0,
)

@Serializable
data class LoginResponse(val token: String = "", val username: String = "")

@Serializable
data class MeResponse(val username: String = "", val device: String = "")

@Serializable
data class ImportResponse(
    val ok: Boolean = false,
    val link_only: Boolean = false,
    val slug: String = "",
    val title: String = "",
)

/** A write waiting for a connection. Newest per key wins. */
@Serializable
data class QueuedWrite(
    val key: String,
    /** favourite, checked, cooked */
    val kind: String,
    val slug: String = "",
    val itemId: String = "",
    val value: Boolean = false,
    val note: String = "",
    val at: Long = 0,
)

/** Where cooking stopped, so Continue can offer the place. */
@Serializable
data class CookingPlace(
    val slug: String = "",
    val title: String = "",
    val stepIndex: Int = 0,
    val stepCount: Int = 0,
    val at: Long = 0,
)
