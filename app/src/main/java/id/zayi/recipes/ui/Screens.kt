package id.zayi.recipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import id.zayi.recipes.data.ApiException
import id.zayi.recipes.data.AppStore
import id.zayi.recipes.data.FilterOption
import id.zayi.recipes.data.RecipeCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Sign-in asks for an ID and password only. Nothing technical. */
@Composable
fun LoginScreen(store: AppStore) {
    var username by remember { mutableStateOf(store.secrets.username) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun signIn() {
        if (busy || username.isBlank() || password.isBlank()) return
        busy = true
        error = null
        scope.launch {
            try {
                store.login(username, password)
            } catch (e: ApiException) {
                error = e.message
            } catch (e: Exception) {
                error = "Could not sign in. Try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        BrandMark(size = 64.dp)
        Spacer(Modifier.height(20.dp))
        Text("Zayi Recipes",
            style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Sign in with the same ID and password as the sites.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("ID") },
            singleLine = true,
            shape = FieldShape, colors = zayiFieldColors(),
            modifier = Modifier.fillMaxWidth().height(60.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            shape = FieldShape, colors = zayiFieldColors(),
            modifier = Modifier.fillMaxWidth().height(60.dp),
            visualTransformation = if (showPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { signIn() }),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Filled.VisibilityOff
                        else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) {
                            "Hide password"
                        } else {
                            "Show password"
                        })
                }
            },
        )
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = if (busy) "Signing in…" else "Sign in",
            onClick = { signIn() },
            modifier = Modifier.fillMaxWidth(),
            loading = busy, tall = true,
            enabled = username.isNotBlank() &&
                password.isNotBlank(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    store: AppStore,
    onOpenRecipe: (RecipeCard) -> Unit,
    onSearch: () -> Unit,
) {
    val home = store.home
    LaunchedEffect(Unit) {
        store.refreshHome()
        store.loadFilters()
        store.refreshShopping()
    }
    PullToRefreshBox(
        isRefreshing = store.homeLoading && home != null,
        onRefresh = { store.refreshHome() },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            home == null && store.homeLoading ->
                LoadingState("Loading recipes")
            home == null && store.homeError != null ->
                ErrorState(store.homeError!!) { store.refreshHome() }
            home == null -> EmptyState("No recipes yet.")
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Text("What will you cook?",
                            style = MaterialTheme.typography
                                .headlineSmall)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment =
                                Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${home.total} recipes · " +
                                    "English and Indonesian",
                                style = MaterialTheme.typography
                                    .bodyMedium,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                            if (store.offline) {
                                MetaChip("Offline")
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        SearchBarButton(onClick = onSearch)
                    }
                }
                val rows = listOf(
                    "Favourites" to home.favourites,
                    "Recently Added" to home.recent,
                    "Random Picks" to home.random,
                    "Cook Again" to home.cookAgain,
                )
                for ((title, cards) in rows) {
                    if (cards.isEmpty()) continue
                    item {
                        Column {
                            SectionTitle(
                                title, inset = true,
                                action = if (title == "Random Picks") {
                                    {
                                        BorderedButton(
                                            text = "Shuffle",
                                            onClick = {
                                                store.refreshHome()
                                            },
                                            compact = true,
                                            icon = Icons.Filled.Shuffle)
                                    }
                                } else {
                                    null
                                })
                            Spacer(Modifier.height(12.dp))
                            LazyRow(
                                contentPadding = PaddingValues(
                                    horizontal = 16.dp),
                                horizontalArrangement =
                                    Arrangement.spacedBy(12.dp),
                            ) {
                                items(cards, key = { it.slug }) { card ->
                                    RecipeCardView(
                                        card = card,
                                        imageUrl = store.api
                                            .imageUrl(card.slug),
                                        authHeader = store.api.authHeader(),
                                        onClick = { onOpenRecipe(card) },
                                        onFavourite = {
                                            store.setFavourite(
                                                card.slug, !card.favourite)
                                        },
                                        modifier = Modifier.width(192.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center) {
                        BorderedButton(
                            text = "Refresh",
                            onClick = { store.refreshHome() },
                            icon = Icons.Filled.Refresh)
                    }
                }
            }
        }
    }
}

/** How Search opens: plain, or with one filter already on. */
data class SearchSeed(
    val query: String = "",
    val kind: String = "", // tag, category, tool, ingredient
    val value: String = "",
    val label: String = "",
)

@Composable
fun SearchScreen(
    store: AppStore,
    seed: SearchSeed,
    onOpenRecipe: (RecipeCard) -> Unit,
) {
    val settings by store.settingsStore.settings.collectAsState()
    var query by remember(seed) { mutableStateOf(seed.query) }
    var tag by remember(seed) {
        mutableStateOf(if (seed.kind == "tag") seed.value else "")
    }
    var category by remember(seed) {
        mutableStateOf(if (seed.kind == "category") seed.value else "")
    }
    var tool by remember(seed) {
        mutableStateOf(if (seed.kind == "tool") seed.value else "")
    }
    var ingredient by remember(seed) {
        mutableStateOf(if (seed.kind == "ingredient") seed.value else "")
    }
    var maxMinutes by remember { mutableStateOf<Int?>(null) }
    var favouritesOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("match") }
    val fridge = remember { mutableStateListOf<String>() }
    var fridgeMode by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<RecipeCard>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var page by remember { mutableStateOf(1) }
    var pages by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pickerKind by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load(reset: Boolean) {
        if (loading) return
        loading = true
        error = null
        val nextPage = if (reset) 1 else page + 1
        scope.launch {
            try {
                val fresh = store.api.recipes(
                    query = query.trim(),
                    tag = tag, category = category, tool = tool,
                    ingredient = ingredient,
                    fridge = if (fridgeMode) fridge.toList()
                    else emptyList(),
                    maxMinutes = maxMinutes,
                    favouritesOnly = favouritesOnly,
                    sort = sort, page = nextPage, perPage = 60,
                )
                results = if (reset) fresh.items
                else results + fresh.items
                total = fresh.total
                page = fresh.page
                pages = fresh.pages
                store.offline = false
            } catch (e: ApiException) {
                if (e.signedOut) store.onSignedOut()
                else {
                    store.offline = true
                    error = e.message
                }
            } finally {
                loading = false
            }
        }
    }

    // Search as you type, with a short pause. Both languages work.
    LaunchedEffect(query, tag, category, tool, ingredient, maxMinutes,
        favouritesOnly, sort, fridgeMode, fridge.toList()) {
        delay(350)
        load(reset = true)
    }
    LaunchedEffect(Unit) { store.loadFilters() }

    val filters = store.filters
    fun chipLabel(kind: String, value: String, fallback: String): String {
        val options = when (kind) {
            "tag" -> filters?.tags
            "category" -> filters?.categories
            "tool" -> filters?.tools
            else -> filters?.ingredients
        }.orEmpty()
        val found = options.firstOrNull { it.queryValue == value }
        return found?.label(settings.indonesianFirst)
            ?: fallback.ifBlank { value.replace("|", " · ") }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Search",
                style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Ayam, chicken, santan…") },
                singleLine = true,
                shape = FieldShape, colors = zayiFieldColors(),
                modifier = Modifier.fillMaxWidth().height(60.dp),
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close,
                                contentDescription = "Clear search")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search),
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    ActionChip(
                        text = if (tag.isBlank()) "Tag"
                        else "Tag: " + chipLabel("tag", tag, seed.label),
                        selected = tag.isNotBlank(),
                        onClick = {
                            if (tag.isNotBlank()) tag = ""
                            else pickerKind = "tag"
                        })
                }
                item {
                    ActionChip(
                        text = if (category.isBlank()) "Category"
                        else "Category: " +
                            chipLabel("category", category, seed.label),
                        selected = category.isNotBlank(),
                        onClick = {
                            if (category.isNotBlank()) category = ""
                            else pickerKind = "category"
                        })
                }
                item {
                    ActionChip(
                        text = if (tool.isBlank()) "Tool"
                        else "Tool: " + chipLabel("tool", tool, seed.label),
                        selected = tool.isNotBlank(),
                        onClick = {
                            if (tool.isNotBlank()) tool = ""
                            else pickerKind = "tool"
                        })
                }
                item {
                    ActionChip(
                        text = if (ingredient.isBlank()) "Ingredient"
                        else "Ingredient: " + chipLabel(
                            "ingredient", ingredient, seed.label),
                        selected = ingredient.isNotBlank(),
                        onClick = {
                            if (ingredient.isNotBlank()) ingredient = ""
                            else pickerKind = "ingredient"
                        })
                }
                item {
                    ActionChip(
                        text = "Fridge",
                        selected = fridgeMode,
                        onClick = { fridgeMode = !fridgeMode })
                }
                item {
                    ActionChip(
                        text = "Favourites only",
                        selected = favouritesOnly,
                        onClick = { favouritesOnly = !favouritesOnly })
                }
                for (limit in listOf(15, 30, 60)) {
                    item {
                        ActionChip(
                            text = "Under $limit min",
                            selected = maxMinutes == limit,
                            onClick = {
                                maxMinutes =
                                    if (maxMinutes == limit) null else limit
                            })
                    }
                }
            }
            if (fridgeMode) {
                Spacer(Modifier.height(8.dp))
                Text("What is in my fridge?",
                    style = MaterialTheme.typography.titleSmall)
                Text(
                    "Pick two or three ingredients. Recipes that use " +
                        "all of them come first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(fridge.toList()) { item ->
                        ActionChip(text = "$item  ×", selected = true,
                            onClick = { fridge.remove(item) })
                    }
                    item {
                        ActionChip(text = "Add ingredient",
                            onClick = { pickerKind = "fridge" })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    loading && results.isEmpty() -> "Searching…"
                    store.offline -> "Offline"
                    else -> "$total recipes"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false)
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Sort",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant)
                for ((value, label) in listOf(
                    "match" to "Best match",
                    "fastest" to "Fastest",
                    "newest" to "Newest",
                )) {
                    ActionChip(text = label, selected = sort == value,
                        onClick = { sort = value })
                }
            }
            if (maxMinutes != null) {
                Text(
                    "Time is known for few recipes. Recipes with no " +
                        "known time are hidden by this filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when {
            loading && results.isEmpty() -> LoadingState("Searching")
            error != null && results.isEmpty() ->
                ErrorState(error!!) { load(reset = true) }
            results.isEmpty() ->
                EmptyState("No recipes match. Try the other language, " +
                    "or clear a filter.")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(results, key = { it.slug }) { card ->
                    RecipeCardView(
                        card = card,
                        imageUrl = store.api.imageUrl(card.slug),
                        authHeader = store.api.authHeader(),
                        onClick = { onOpenRecipe(card) },
                        onFavourite = {
                            store.setFavourite(card.slug, !card.favourite)
                            results = results.map {
                                if (it.slug == card.slug) {
                                    it.copy(favourite = !card.favourite)
                                } else {
                                    it
                                }
                            }
                        },
                    )
                }
                if (page < pages) {
                    item {
                        BorderedButton(
                            text = if (loading) "Loading…"
                            else "Show more",
                            onClick = { load(reset = false) },
                            loading = loading,
                            modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    val kind = pickerKind
    if (kind != null) {
        val options = when (kind) {
            "tag" -> filters?.tags
            "category" -> filters?.categories
            "tool" -> filters?.tools
            else -> filters?.ingredients
        }.orEmpty()
        FilterPickerDialog(
            title = when (kind) {
                "tag" -> "Pick a tag"
                "category" -> "Pick a category"
                "tool" -> "Pick a tool"
                "fridge" -> "Pick an ingredient you have"
                else -> "Pick an ingredient"
            },
            options = options,
            indonesianFirst = settings.indonesianFirst,
            onDismiss = { pickerKind = null },
            onPick = { option ->
                when (kind) {
                    "tag" -> tag = option.queryValue
                    "category" -> category = option.queryValue
                    "tool" -> tool = option.queryValue
                    "fridge" -> {
                        val name = option.values.firstOrNull()
                            ?.substringBefore(" (")?.trim().orEmpty()
                        if (name.isNotBlank() && name !in fridge) {
                            fridge.add(name)
                        }
                    }
                    else -> ingredient = option.queryValue
                }
                pickerKind = null
            },
        )
    }
}

/** Searchable filter list. One chip per twin pair, with counts. */
@Composable
fun FilterPickerDialog(
    title: String,
    options: List<FilterOption>,
    indonesianFirst: Boolean,
    onDismiss: () -> Unit,
    onPick: (FilterOption) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val shown = options.filter {
        filter.isBlank() ||
            it.label(indonesianFirst).contains(filter, ignoreCase = true) ||
            it.values.any { v -> v.contains(filter, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text("Filter") },
                    singleLine = true,
                    shape = FieldShape, colors = zayiFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.height(420.dp)) {
                    items(shown, key = { it.queryValue }) { option ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(House.Radius))
                                .background(
                                    MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BorderedButton(
                                text = option.label(indonesianFirst),
                                onClick = { onPick(option) },
                                modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            MetaChip("${option.count}")
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (shown.isEmpty()) {
                        item { EmptyState("Nothing matches.") }
                    }
                }
            }
        },
        confirmButton = {
            BorderedButton(text = "Close", onClick = onDismiss)
        },
    )
}

/** Simple top bar with a back button that looks tappable. */
@Composable
fun BackBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BorderedButton(
            text = "Back",
            compact = true,
            onClick = onBack,
            icon = Icons.AutoMirrored.Filled.ArrowBack)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge,
            maxLines = 1)
    }
}
