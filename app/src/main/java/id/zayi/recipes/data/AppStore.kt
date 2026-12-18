package id.zayi.recipes.data

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/** One place for app state. Screens read it. Actions change it. */
class AppStore(context: Context) {
    val appContext: Context = context.applicationContext
    val secrets = SecretStore(appContext)
    val api = Api(secrets)
    val settingsStore = SettingsStore(appContext)
    val local = LocalStore(appContext)
    val updates = UpdateChecker(appContext)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var loggedIn by mutableStateOf(secrets.isLoggedIn)
        private set
    var home by mutableStateOf<HomeResponse?>(null)
    var homeError by mutableStateOf<String?>(null)
    var homeLoading by mutableStateOf(false)
    var offline by mutableStateOf(false)
    var filters by mutableStateOf<FiltersResponse?>(null)
    var shopping by mutableStateOf<ShoppingResponse?>(null)
    var updateInfo by mutableStateOf<UpdateInfo?>(null)
    var notice by mutableStateOf<String?>(null)
    var cookingPlace by mutableStateOf(local.cookingPlace())

    init {
        // Cache first: the last answers show at once, then refresh.
        local.cachedJson("home")?.let { raw ->
            runCatching { home = api.json.decodeFromString(raw) }
        }
        local.cachedJson("shopping")?.let { raw ->
            runCatching { shopping = api.json.decodeFromString(raw) }
        }
        local.cachedJson("filters")?.let { raw ->
            runCatching { filters = api.json.decodeFromString(raw) }
        }
    }

    fun deviceName(): String =
        listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { !it.isNullOrBlank() }.joinToString(" ")
            .ifBlank { "Android" }

    suspend fun login(username: String, password: String) {
        // ID and password only. The server address is set inside
        // the app and is never shown.
        val result = api.login(
            secrets.serverUrl, username.trim(), password, deviceName())
        secrets.token = result.token
        secrets.username = result.username.ifBlank { username.trim() }
        loggedIn = true
        offline = false
        refreshHome()
        loadFilters()
        refreshShopping()
        flushWriteQueue()
    }

    fun signOut() {
        scope.launch { api.logout() }
        secrets.clearLogin()
        loggedIn = false
        home = null
        filters = null
        shopping = null
    }

    fun onSignedOut() {
        secrets.clearLogin()
        loggedIn = false
        notice = MSG_SIGNED_OUT
    }

    private fun handleError(e: ApiException) {
        if (e.signedOut) onSignedOut() else offline = true
    }

    fun refreshHome() {
        if (!loggedIn) return
        scope.launch {
            homeLoading = true
            try {
                val fresh = api.home()
                home = fresh
                homeError = null
                offline = false
                local.cacheJson("home", api.json.encodeToString(fresh))
                cacheFavouritesOffline(fresh)
                prefetchHomeImages(fresh)
            } catch (e: ApiException) {
                handleError(e)
                if (home == null && !e.signedOut) homeError = e.message
            } finally {
                homeLoading = false
            }
        }
    }

    /** Favourites download for offline first, when the toggle is on. */
    private fun cacheFavouritesOffline(home: HomeResponse) {
        if (!settingsStore.settings.value.downloadFavouritesOffline) return
        scope.launch {
            for (card in home.favourites) {
                if (local.cachedDetail(card.slug) == null) {
                    runCatching {
                        local.cacheDetail(api.detail(card.slug))
                    }
                }
                // Photo too, so a favourite opens whole offline.
                if (card.has_image) {
                    runCatching {
                        val loader = coil.Coil.imageLoader(appContext)
                        val request = coil.request.ImageRequest
                            .Builder(appContext)
                            .data(api.imageUrl(card.slug))
                            .addHeader(api.authHeader().first,
                                api.authHeader().second)
                            .build()
                        loader.execute(request)
                    }
                }
            }
        }
    }

    /** Warm photo cache for home rails, deduped, first 30 cards. */
    private fun prefetchHomeImages(home: HomeResponse) {
        val loader = coil.Coil.imageLoader(appContext)
        home.rows.values.flatten()
            .filter { it.has_image }
            .distinctBy { it.slug }
            .take(30)
            .forEach { card ->
                loader.enqueue(
                    coil.request.ImageRequest.Builder(appContext)
                        .data(api.imageUrl(card.slug))
                        .addHeader(api.authHeader().first,
                            api.authHeader().second)
                        .size(480, 360)
                        .build())
            }
    }

    fun loadFilters() {
        if (!loggedIn) return
        scope.launch {
            try {
                val fresh = api.filters()
                filters = fresh
                local.cacheJson("filters", api.json.encodeToString(fresh))
            } catch (e: ApiException) {
                handleError(e)
            }
        }
    }

    fun refreshShopping() {
        if (!loggedIn) return
        scope.launch {
            try {
                val fresh = api.shopping()
                shopping = fresh
                offline = false
                local.cacheJson("shopping", api.json.encodeToString(fresh))
            } catch (e: ApiException) {
                handleError(e)
            }
        }
    }

    fun saveShopping(fresh: ShoppingResponse) {
        shopping = fresh
        offline = false
        local.cacheJson("shopping", api.json.encodeToString(fresh))
    }

    /**
     * Heart tap: change at once, sync now, queue when offline.
     * Favourites sync to Mealie, so the web page agrees.
     */
    fun setFavourite(slug: String, favourite: Boolean) {
        home = home?.let { current ->
            fun flip(cards: List<RecipeCard>) = cards.map {
                if (it.slug == slug) it.copy(favourite = favourite) else it
            }
            val rows = current.rows.mapValues { flip(it.value) }
                .toMutableMap()
            if (!favourite) {
                rows["favourites"] = rows["favourites"].orEmpty()
                    .filter { it.slug != slug }
            }
            current.copy(rows = rows)
        }
        scope.launch {
            try {
                api.setFavourite(slug, favourite)
                offline = false
                refreshHome()
            } catch (e: ApiException) {
                if (e.signedOut) {
                    onSignedOut()
                } else {
                    offline = true
                    local.queueWrite(QueuedWrite(
                        key = "fav:$slug", kind = "favourite", slug = slug,
                        value = favourite, at = System.currentTimeMillis()))
                    enqueueWriteSync(appContext)
                    notice = "Saved on this phone. It will sync later."
                }
            }
        }
    }

    fun markCooked(slug: String, note: String = "") {
        scope.launch {
            try {
                api.markCooked(slug, note)
                offline = false
                refreshHome()
            } catch (e: ApiException) {
                if (e.signedOut) {
                    onSignedOut()
                } else {
                    offline = true
                    local.queueWrite(QueuedWrite(
                        key = "cooked:$slug:${System.currentTimeMillis()}",
                        kind = "cooked", slug = slug, note = note,
                        at = System.currentTimeMillis()))
                    enqueueWriteSync(appContext)
                }
            }
        }
    }

    fun setShoppingChecked(item: ShoppingItem, checked: Boolean) {
        // Cross at once. Crossed rows sink. Sync now or queue.
        shopping = shopping?.let { current ->
            current.copy(items = current.items.map {
                if (it.id == item.id) it.copy(checked = checked) else it
            }.sortedWith(compareBy({ it.checked }, { it.position })))
        }
        shopping?.let {
            local.cacheJson("shopping", api.json.encodeToString(it))
        }
        scope.launch {
            try {
                saveShopping(api.setShoppingChecked(item.id, checked))
            } catch (e: ApiException) {
                if (e.signedOut) {
                    onSignedOut()
                } else {
                    offline = true
                    local.queueWrite(QueuedWrite(
                        key = "checked:${item.id}", kind = "checked",
                        itemId = item.id, value = checked,
                        at = System.currentTimeMillis()))
                    enqueueWriteSync(appContext)
                }
            }
        }
    }

    fun saveCookingPlace(place: CookingPlace?) {
        cookingPlace = place
        local.saveCookingPlace(place)
    }

    fun flushWriteQueue() {
        if (local.queuedWrites().isNotEmpty()) {
            enqueueWriteSync(appContext)
        }
    }

    /** Quiet update check when due. Sets the red dot version. */
    fun checkUpdatesQuiet() {
        val settings = settingsStore.settings.value
        if (!updateCheckDue(
                settings.lastUpdateCheckMs, System.currentTimeMillis())) {
            return
        }
        scope.launch {
            runCatching {
                val info = updates.check(UPDATE_REPO, secrets.serverUrl)
                updateInfo = info
                settingsStore.update {
                    it.copy(
                        updateAvailableVersion = info?.version ?: "",
                        lastUpdateCheckMs = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    companion object {
        const val UPDATE_REPO = "zayi0702/zayi-recipes"
    }
}
