package id.zayi.recipes.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

enum class ThemeChoice(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    FOLLOW("Follow phone"),
}

/**
 * Every choice. Toggles hide, they do not remove.
 * No server fields. No token fields. No advanced section.
 */
data class Settings(
    val theme: ThemeChoice = ThemeChoice.DARK,
    /** True shows Indonesian first, English in brackets. */
    val indonesianFirst: Boolean = true,
    val keepScreenOnCooking: Boolean = true,
    val timerSound: Boolean = true,
    val downloadFavouritesOffline: Boolean = true,
    val floatingContinue: Boolean = true,
    val showLunchInPlan: Boolean = false,
    val updateAvailableVersion: String = "",
    val lastUpdateCheckMs: Long = 0,
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zayi_recipes_settings",
            Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun load(): Settings = Settings(
        theme = runCatching {
            ThemeChoice.valueOf(prefs.getString("theme", "DARK") ?: "DARK")
        }.getOrDefault(ThemeChoice.DARK),
        indonesianFirst = prefs.getBoolean("indonesian_first", true),
        keepScreenOnCooking = prefs.getBoolean("keep_screen_on", true),
        timerSound = prefs.getBoolean("timer_sound", true),
        downloadFavouritesOffline =
            prefs.getBoolean("offline_favourites", true),
        floatingContinue = prefs.getBoolean("floating_continue", true),
        showLunchInPlan = prefs.getBoolean("plan_lunch", false),
        updateAvailableVersion = prefs.getString("update_version", "") ?: "",
        lastUpdateCheckMs = prefs.getLong("last_update_check", 0),
    )

    fun update(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString("theme", next.theme.name)
            .putBoolean("indonesian_first", next.indonesianFirst)
            .putBoolean("keep_screen_on", next.keepScreenOnCooking)
            .putBoolean("timer_sound", next.timerSound)
            .putBoolean("offline_favourites",
                next.downloadFavouritesOffline)
            .putBoolean("floating_continue", next.floatingContinue)
            .putBoolean("plan_lunch", next.showLunchInPlan)
            .putString("update_version", next.updateAvailableVersion)
            .putLong("last_update_check", next.lastUpdateCheckMs)
            .apply()
    }
}

/**
 * Offline cache and the write queue, kept as small JSON files.
 * Favourites and recent recipes cache fully. Shopping list
 * and meal plan cache fully. Writes made offline queue and
 * sync on reconnect. Latest change wins.
 */
class LocalStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zayi_recipes_local",
            Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val detailDir = File(context.filesDir, "recipe-cache")
        .apply { mkdirs() }

    // --- JSON response cache (home, shopping, plan, filters) ---
    fun cacheJson(key: String, raw: String) {
        prefs.edit().putString("cache_$key", raw)
            .putLong("cache_${key}_at", System.currentTimeMillis())
            .apply()
    }

    fun cachedJson(key: String): String? =
        prefs.getString("cache_$key", null)

    // --- recipe detail cache (favourites + recently viewed) ---
    private fun detailFile(slug: String): File =
        File(detailDir, slug.replace(Regex("[^a-z0-9-]"), "_") + ".json")

    fun cacheDetail(detail: RecipeDetail) {
        runCatching {
            detailFile(detail.slug)
                .writeText(json.encodeToString(detail))
        }
        // Keep the cache generous but bounded: newest 300 files.
        runCatching {
            val files = detailDir.listFiles()?.sortedByDescending {
                it.lastModified()
            }.orEmpty()
            files.drop(300).forEach { it.delete() }
        }
    }

    fun cachedDetail(slug: String): RecipeDetail? = runCatching {
        val file = detailFile(slug)
        if (!file.isFile) null
        else json.decodeFromString<RecipeDetail>(file.readText())
    }.getOrNull()

    fun cachedSlugs(): List<String> =
        detailDir.listFiles()?.map { it.name.removeSuffix(".json") }
            .orEmpty()

    fun cacheBytes(): Long =
        detailDir.listFiles()?.sumOf { it.length() } ?: 0L

    // --- offline write queue ---
    @Synchronized
    fun queueWrite(write: QueuedWrite) {
        val list = queuedWrites().filter { it.key != write.key } + write
        prefs.edit().putString("write_queue", json.encodeToString(list))
            .apply()
    }

    fun queuedWrites(): List<QueuedWrite> = runCatching {
        json.decodeFromString<List<QueuedWrite>>(
            prefs.getString("write_queue", "[]") ?: "[]")
    }.getOrDefault(emptyList())

    @Synchronized
    fun clearQueued(key: String, at: Long) {
        val list = queuedWrites().filter { !(it.key == key && it.at <= at) }
        prefs.edit().putString("write_queue", json.encodeToString(list))
            .apply()
    }

    // --- cooking place ---
    fun saveCookingPlace(place: CookingPlace?) {
        if (place == null) {
            prefs.edit().remove("cooking_place").apply()
        } else {
            prefs.edit()
                .putString("cooking_place", json.encodeToString(place))
                .apply()
        }
    }

    fun cookingPlace(): CookingPlace? = runCatching {
        prefs.getString("cooking_place", null)?.let {
            json.decodeFromString<CookingPlace>(it)
        }
    }.getOrNull()

    // --- crossed ingredients per recipe (device only) ---
    fun crossedIngredients(slug: String): Set<Int> = runCatching {
        json.decodeFromString<List<Int>>(
            prefs.getString("crossed_$slug", "[]") ?: "[]").toSet()
    }.getOrDefault(emptySet())

    fun saveCrossedIngredients(slug: String, crossed: Set<Int>) {
        prefs.edit().putString(
            "crossed_$slug", json.encodeToString(crossed.toList()))
            .apply()
    }
}
