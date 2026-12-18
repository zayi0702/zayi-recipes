package id.zayi.recipes

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.zayi.recipes.data.ApiException
import id.zayi.recipes.data.AppStore
import id.zayi.recipes.data.RecipeCard
import id.zayi.recipes.data.RecipeDetail
import id.zayi.recipes.data.ThemeChoice
import id.zayi.recipes.data.updateBadgeVersion
import id.zayi.recipes.ui.BackBar
import id.zayi.recipes.ui.BrandMark
import id.zayi.recipes.ui.IconActionButton
import id.zayi.recipes.ui.BorderedButton
import id.zayi.recipes.ui.ContinueCookingButton
import id.zayi.recipes.ui.CookingScreen
import id.zayi.recipes.ui.DetailScreen
import id.zayi.recipes.ui.HomeScreen
import id.zayi.recipes.ui.LoginScreen
import id.zayi.recipes.ui.PlanScreen
import id.zayi.recipes.ui.SearchScreen
import id.zayi.recipes.ui.SearchSeed
import id.zayi.recipes.ui.SettingsScreen
import id.zayi.recipes.ui.ShoppingScreen
import id.zayi.recipes.ui.UpdateDialog
import id.zayi.recipes.ui.ZayiRecipesTheme
import kotlinx.coroutines.launch

class ZayiApp : Application(), coil.ImageLoaderFactory {
    // One shared loader: big disk cache so recipe photos load once,
    // then paint from phone storage. Server images are private, so
    // cache stays on device only (never shared/CDN).
    override fun newImageLoader(): coil.ImageLoader =
        coil.ImageLoader.Builder(this)
            .memoryCache {
                coil.memory.MemoryCache.Builder(this)
                    .maxSizePercent(0.25).build()
            }
            .diskCache {
                coil.disk.DiskCache.Builder()
                    .directory(cacheDir.resolve("recipe_images"))
                    .maxSizeBytes(256L * 1024 * 1024).build()
            }
            .respectCacheHeaders(false)
            .build()
}

private enum class Tab(val label: String) {
    HOME("Home"), SEARCH("Search"), PLAN("Plan"), LIST("List")
}

private sealed interface Destination {
    data class Detail(val card: RecipeCard) : Destination
    data class Cook(val detail: RecipeDetail, val startStep: Int,
        val scale: Double = 1.0) :
        Destination
    data object Settings : Destination
    data class PickForPlan(val dateIso: String, val entryType: String) :
        Destination
}

class MainActivity : ComponentActivity() {
    private lateinit var store: AppStore
    private var sharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AppStore(applicationContext)
        store.flushWriteQueue()
        store.checkUpdatesQuiet()
        sharedText = sharedTextFrom(intent)
        setContent {
            val settings by store.settingsStore.settings.collectAsState()
            val light = when (settings.theme) {
                ThemeChoice.DARK -> false
                ThemeChoice.LIGHT -> true
                ThemeChoice.FOLLOW -> !isSystemInDarkTheme()
            }
            ZayiRecipesTheme(light = light) {
                RecipesRoot(
                    store = store,
                    sharedText = sharedText,
                    onSharedHandled = { sharedText = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedText = sharedTextFrom(intent)
    }

    /** A link shared from YouTube, Instagram, TikTok, or a browser. */
    private fun sharedTextFrom(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)
            ?.takeIf { it.contains("http") }
    }
}

@Composable
private fun RecipesRoot(
    store: AppStore,
    sharedText: String?,
    onSharedHandled: () -> Unit,
) {
    val settings by store.settingsStore.settings.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.HOME) }
    var destination by remember { mutableStateOf<Destination?>(null) }
    var searchSeed by remember { mutableStateOf(SearchSeed()) }
    var searchSeedCount by remember { mutableStateOf(0) }
    var showUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(store.notice) {
        store.notice?.let { text ->
            snackbar.showSnackbar(text)
            store.notice = null
        }
    }

    // Share-sheet import: link in, recipe saved, honest result.
    LaunchedEffect(sharedText, store.loggedIn) {
        val text = sharedText ?: return@LaunchedEffect
        if (!store.loggedIn) {
            // Keep the link. It saves right after sign-in.
            return@LaunchedEffect
        }
        val url = Regex("""https?://\S+""").find(text)?.value
        onSharedHandled()
        if (url == null) return@LaunchedEffect
        store.notice = "Saving the shared link…"
        try {
            val result = store.api.importUrl(url)
            store.notice = if (result.link_only) {
                "Could not read this link. Saved as a link only: " +
                    result.title
            } else {
                "Saved: ${result.title}"
            }
            store.refreshHome()
            if (result.slug.isNotBlank()) {
                destination = Destination.Detail(RecipeCard(
                    slug = result.slug, title = result.title))
            }
        } catch (e: ApiException) {
            if (e.signedOut) store.onSignedOut()
            else store.notice = "Could not save this link. Try again."
        }
    }

    if (!store.loggedIn) {
        Scaffold(snackbarHost = { SnackbarHost(snackbar) { data ->
                androidx.compose.material3.Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            } }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                LoginScreen(store)
            }
        }
        return
    }

    val badge = updateBadgeVersion(
        settings.updateAvailableVersion, BuildConfig.VERSION_NAME)
    val place = store.cookingPlace
    val showFloating = settings.floatingContinue && place != null &&
        destination !is Destination.Cook

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) { data ->
                androidx.compose.material3.Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            } },
        topBar = {
            if (destination == null) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandMark(size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Zayi Recipes",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f))
                    if (store.offline) {
                        Text("Offline",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(6.dp))
                    }
                    IconActionButton(
                        icon = Icons.Filled.Settings,
                        label = "Settings",
                        showDot = badge != null,
                        onClick = {
                            destination = Destination.Settings
                        })
                }
            }
        },
        bottomBar = {
            if (destination == null) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    for (item in Tab.entries) {
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            colors = androidx.compose.material3
                                .NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme
                                        .colorScheme
                                        .onPrimaryContainer,
                                    selectedTextColor = MaterialTheme
                                        .colorScheme.primary,
                                    indicatorColor = MaterialTheme
                                        .colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme
                                        .colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme
                                        .colorScheme.onSurfaceVariant,
                                ),
                            icon = {
                                val icon = when (item) {
                                    Tab.HOME -> Icons.Filled.Home
                                    Tab.SEARCH -> Icons.Filled.Search
                                    Tab.PLAN -> Icons.Filled.CalendarMonth
                                    Tab.LIST -> Icons.Filled.ShoppingCart
                                }
                                if (item == Tab.LIST &&
                                    store.shopping?.items
                                        ?.any { !it.checked } == true) {
                                    BadgedBox(badge = {
                                        Badge(
                                            containerColor =
                                                MaterialTheme.colorScheme
                                                    .secondary,
                                            contentColor =
                                                MaterialTheme.colorScheme
                                                    .onSecondary) {
                                            Text(store.shopping!!.items
                                                .count { !it.checked }
                                                .toString())
                                        }
                                    }) {
                                        Icon(icon,
                                            contentDescription = item.label)
                                    }
                                } else {
                                    Icon(icon,
                                        contentDescription = item.label)
                                }
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFloating && place != null) {
                ContinueCookingButton(
                    title = place.title,
                    onClick = {
                        scope.launch {
                            val detail = store.local
                                .cachedDetail(place.slug)
                                ?: runCatching {
                                    store.api.detail(place.slug)
                                }.getOrNull()
                            if (detail != null) {
                                destination = Destination.Cook(
                                    detail, place.stepIndex)
                            } else {
                                store.notice =
                                    "That recipe is not saved on " +
                                        "this phone yet."
                            }
                        }
                    })
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val dest = destination) {
                null -> when (tab) {
                    Tab.HOME -> HomeScreen(
                        store = store,
                        onOpenRecipe = {
                            destination = Destination.Detail(it)
                        },
                        onSearch = { tab = Tab.SEARCH },
                    )
                    Tab.SEARCH -> key(searchSeedCount) {
                        SearchScreen(
                            store = store,
                            seed = searchSeed,
                            onOpenRecipe = {
                                destination = Destination.Detail(it)
                            })
                    }
                    Tab.PLAN -> PlanScreen(
                        store = store,
                        onOpenRecipe = {
                            destination = Destination.Detail(it)
                        },
                        onPickRecipe = { date, entryType ->
                            destination =
                                Destination.PickForPlan(date, entryType)
                        },
                        onOpenList = { tab = Tab.LIST },
                    )
                    Tab.LIST -> ShoppingScreen(
                        store = store,
                        onOpenRecipe = {
                            destination = Destination.Detail(it)
                        })
                }
                is Destination.Detail -> {
                    BackHandler { destination = null }
                    DetailScreen(
                        store = store,
                        card = dest.card,
                        onBack = { destination = null },
                        onCook = { detail, scale ->
                            val start = store.cookingPlace
                                ?.takeIf { it.slug == detail.slug }
                                ?.stepIndex ?: 0
                            destination =
                                Destination.Cook(detail, start, scale)
                        },
                        onSearchFilter = { kind, value, label ->
                            searchSeed = SearchSeed(
                                kind = kind, value = value, label = label)
                            searchSeedCount++
                            destination = null
                            tab = Tab.SEARCH
                        },
                        onOpenList = {
                            destination = null
                            tab = Tab.LIST
                        },
                    )
                }
                is Destination.Cook -> {
                    BackHandler {
                        destination =
                            Destination.Detail(dest.detail.toCard())
                    }
                    CookingScreen(
                        store = store,
                        detail = dest.detail,
                        startStep = dest.startStep,
                        scale = dest.scale,
                        onBack = {
                            destination =
                                Destination.Detail(dest.detail.toCard())
                        },
                        onDone = {
                            destination = null
                            tab = Tab.HOME
                        },
                    )
                }
                is Destination.Settings -> {
                    BackHandler { destination = null }
                    Column {
                        BackBar("Settings") { destination = null }
                        Box(Modifier.weight(1f)) {
                        SettingsScreen(
                            store = store,
                            onShowUpdate = { showUpdate = true })
                        }
                    }
                }
                is Destination.PickForPlan -> {
                    BackHandler { destination = null }
                    Column {
                        BackBar("Pick for the plan") { destination = null }
                        Box(Modifier.weight(1f)) {
                        SearchScreen(
                            store = store,
                            seed = SearchSeed(),
                            onOpenRecipe = { card ->
                                scope.launch {
                                    try {
                                        store.api.planAdd(
                                            dest.dateIso, dest.entryType,
                                            card.slug)
                                        store.notice =
                                            "Added to the meal plan."
                                        destination = null
                                        tab = Tab.PLAN
                                    } catch (e: ApiException) {
                                        if (e.signedOut) {
                                            store.onSignedOut()
                                        } else {
                                            store.notice =
                                                "No connection. " +
                                                    "Try again later."
                                        }
                                    }
                                }
                            })
                        }
                    }
                }
            }
        }
    }

    if (showUpdate) {
        UpdateDialog(store = store, onDismiss = { showUpdate = false })
    }
}
