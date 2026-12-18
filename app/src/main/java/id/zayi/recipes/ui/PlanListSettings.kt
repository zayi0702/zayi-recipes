package id.zayi.recipes.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import id.zayi.recipes.BuildConfig
import id.zayi.recipes.data.ApiException
import id.zayi.recipes.data.AppStore
import id.zayi.recipes.data.PlanEntry
import id.zayi.recipes.data.PlanResponse
import id.zayi.recipes.data.RecipeCard
import id.zayi.recipes.data.ShopGroup
import id.zayi.recipes.data.ThemeChoice
import id.zayi.recipes.data.UpdateInfo
import id.zayi.recipes.data.mondayOf
import id.zayi.recipes.data.parseChangelog
import id.zayi.recipes.data.shopGroup
import id.zayi.recipes.data.shoppingShareText
import id.zayi.recipes.data.updateBadgeVersion
import id.zayi.recipes.data.updateButtonLabel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Shopping list: groups, cross off offline, share as text. */
@Composable
fun ShoppingScreen(
    store: AppStore,
    onOpenRecipe: (RecipeCard) -> Unit,
) {
    var newItem by remember { mutableStateOf("") }
    var clearAsk by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shopping = store.shopping

    LaunchedEffect(Unit) { store.refreshShopping() }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            Text("Shopping list",
                style = MaterialTheme.typography.headlineSmall)
            Text(
                if (store.offline) {
                    "Offline. Changes save on this phone and sync later."
                } else {
                    "Tap a row to cross it out. Crossed rows sink."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newItem,
                    onValueChange = { newItem = it },
                    label = { Text("Add an item, for example tisu dapur") },
                    singleLine = true,
                    shape = FieldShape, colors = zayiFieldColors(),
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = "Add",
                    icon = Icons.Filled.Add, loading = busy,
                    enabled = newItem.isNotBlank(),
                    onClick = {
                        val note = newItem.trim()
                        if (note.isBlank()) return@PrimaryButton
                        busy = true
                        scope.launch {
                            try {
                                store.saveShopping(
                                    store.api.addShoppingItem(note))
                                newItem = ""
                            } catch (e: ApiException) {
                                if (e.signedOut) store.onSignedOut()
                                else {
                                    store.offline = true
                                    store.local.queueWrite(
                                        id.zayi.recipes.data.QueuedWrite(
                                            key = "shop-item:" +
                                                System.currentTimeMillis(),
                                            kind = "shopping-item",
                                            note = note,
                                            at = System
                                                .currentTimeMillis()))
                                    id.zayi.recipes.data
                                        .enqueueWriteSync(
                                            store.appContext)
                                    newItem = ""
                                    store.notice = "Saved on this " +
                                        "phone. It will sync later."
                                }
                            } finally {
                                busy = false
                            }
                        }
                    })
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BorderedButton(
                    text = "Share list",
                    icon = Icons.Filled.Share,
                    enabled = shopping?.items?.isNotEmpty() == true,
                    onClick = {
                        val text = shoppingShareText(
                            shopping?.items.orEmpty())
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(
                            intent, "Share shopping list"))
                    },
                    modifier = Modifier.weight(1f))
                BorderedButton(
                    text = "Clear crossed",
                    icon = Icons.Filled.Check,
                    enabled = shopping?.items?.any { it.checked } == true,
                    onClick = { clearAsk = true },
                    modifier = Modifier.weight(1f))
                IconActionButton(
                    icon = Icons.Filled.Refresh,
                    label = "Refresh list",
                    onClick = { store.refreshShopping() })
            }
        }
        when {
            shopping == null -> LoadingState("Loading list")
            shopping.items.isEmpty() -> EmptyState(
                "The list is empty. Open a recipe and tap " +
                    "Add to shopping list.")
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val open = shopping.items.filter { !it.checked }
                for (group in ShopGroup.entries) {
                    val inGroup = open.filter { shopGroup(it) == group }
                    if (inGroup.isEmpty()) continue
                    item { SectionTitle(group.label) }
                    items(inGroup, key = { it.id }) { item ->
                        ShoppingRow(
                            display = item.display,
                            checked = false,
                            onToggle = {
                                store.setShoppingChecked(item, true)
                            },
                            onDelete = {
                                scope.launch {
                                    try {
                                        store.saveShopping(store.api
                                            .deleteShoppingItem(item.id))
                                    } catch (e: ApiException) {
                                        if (e.signedOut) {
                                            store.onSignedOut()
                                        } else {
                                            store.notice =
                                                "No connection. Try again."
                                        }
                                    }
                                }
                            })
                    }
                }
                val done = shopping.items.filter { it.checked }
                if (done.isNotEmpty()) {
                    item { SectionTitle("Crossed out") }
                    items(done, key = { it.id }) { item ->
                        ShoppingRow(
                            display = item.display,
                            checked = true,
                            onToggle = {
                                store.setShoppingChecked(item, false)
                            },
                            onDelete = {
                                scope.launch {
                                    try {
                                        store.saveShopping(store.api
                                            .deleteShoppingItem(item.id))
                                    } catch (e: ApiException) {
                                        if (e.signedOut) {
                                            store.onSignedOut()
                                        }
                                    }
                                }
                            })
                    }
                }
            }
        }
    }

    if (clearAsk) {
        AlertDialog(
            onDismissRequest = { clearAsk = false },
            title = { Text("Clear crossed items?") },
            text = {
                Text("Crossed items leave the list. " +
                    "Open items stay.")
            },
            confirmButton = {
                PrimaryButton(
                    text = "Clear crossed",
                    onClick = {
                        clearAsk = false
                        scope.launch {
                            try {
                                store.saveShopping(
                                    store.api.clearChecked())
                            } catch (e: ApiException) {
                                if (e.signedOut) store.onSignedOut()
                                else store.notice =
                                    "No connection. Try again later."
                            }
                        }
                    })
            },
            dismissButton = {
                BorderedButton(text = "Keep them",
                    onClick = { clearAsk = false })
            },
        )
    }
}

@Composable
private fun ShoppingRow(
    display: String,
    checked: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(House.Radius))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(House.Radius))
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(start = 12.dp, end = 4.dp,
                top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(
            display,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (checked) {
                TextDecoration.LineThrough
            } else {
                null
            },
            color = if (checked) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f))
        IconActionButton(icon = Icons.Filled.Close,
            label = "Remove item", onClick = onDelete)
    }
}

/** Meal plan: week view, dinner by default, lunch by toggle. */
@Composable
fun PlanScreen(
    store: AppStore,
    onOpenRecipe: (RecipeCard) -> Unit,
    onPickRecipe: (dateIso: String, entryType: String) -> Unit,
    onOpenList: () -> Unit,
) {
    val settings by store.settingsStore.settings.collectAsState()
    var weekStart by remember {
        mutableStateOf(mondayOf(LocalDate.now()))
    }
    var plan by remember { mutableStateOf<PlanResponse?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dayFormatter = DateTimeFormatter.ofPattern("EEE d MMM")
    val rangeFormatter = DateTimeFormatter.ofPattern("d MMM")

    fun load() {
        scope.launch {
            // Cache first for this week, then refresh.
            store.local.cachedJson("plan:$weekStart")?.let { raw ->
                runCatching {
                    plan = store.api.json.decodeFromString(raw)
                }
            }
            try {
                val fresh = store.api.plan(weekStart.toString())
                plan = fresh
                error = null
                store.offline = false
                store.local.cacheJson(
                    "plan:$weekStart",
                    store.api.json.encodeToString(fresh))
            } catch (e: ApiException) {
                if (e.signedOut) store.onSignedOut()
                else {
                    store.offline = true
                    if (plan == null) error = e.message
                }
            }
        }
    }
    LaunchedEffect(weekStart) { load() }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            Text("Meal plan",
                style = MaterialTheme.typography.headlineSmall)
            Text(
                "Week of ${weekStart.format(rangeFormatter)} to " +
                    weekStart.plusDays(6).format(rangeFormatter) +
                    if (store.offline) " · Offline" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BorderedButton(text = "Last week",
                    onClick = { weekStart = weekStart.minusWeeks(1) },
                    modifier = Modifier.weight(1f))
                BorderedButton(text = "This week",
                    onClick = { weekStart = mondayOf(LocalDate.now()) },
                    modifier = Modifier.weight(1f))
                BorderedButton(text = "Next week",
                    onClick = { weekStart = weekStart.plusWeeks(1) },
                    modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = "Shopping list from this week",
                    loading = busy, tall = true,
                    enabled =
                        plan?.entries?.any { it.slug.isNotBlank() } == true,
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                val fresh = store.api
                                    .planShopping(weekStart.toString())
                                store.saveShopping(fresh)
                                store.notice =
                                    "${fresh.recipes_added} recipes " +
                                        "added to the shopping list."
                                onOpenList()
                            } catch (e: ApiException) {
                                if (e.signedOut) store.onSignedOut()
                                else store.notice =
                                    "No connection. Try again later."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f))
                BorderedButton(
                    text = "Copy last week",
                    loading = busy, tall = true,
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                val fresh = store.api.planCopyLastWeek(
                                    weekStart.toString())
                                plan = fresh
                                store.notice =
                                    if (fresh.copied > 0) {
                                        "Copied ${fresh.copied} meals " +
                                            "from last week."
                                    } else {
                                        "Last week has no meals to copy."
                                    }
                            } catch (e: ApiException) {
                                if (e.signedOut) store.onSignedOut()
                                else store.notice =
                                    "No connection. Try again later."
                            } finally {
                                busy = false
                            }
                        }
                    })
            }
        }
        when {
            plan == null && error != null -> ErrorState(error!!) { load() }
            plan == null -> LoadingState("Loading plan")
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(7) { offset ->
                    val date = weekStart.plusDays(offset.toLong())
                    val dateIso = date.toString()
                    val isToday = date == LocalDate.now()
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(House.CardRadius))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                if (isToday) 2.dp else 1.dp,
                                if (isToday) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme
                                        .outlineVariant
                                },
                                RoundedCornerShape(House.CardRadius))
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment =
                                Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)) {
                            Text(date.format(dayFormatter),
                                style = MaterialTheme.typography
                                    .titleMedium)
                            if (isToday) MetaChip("Today")
                        }
                        val slots = if (settings.showLunchInPlan) {
                            listOf("lunch", "dinner")
                        } else {
                            listOf("dinner")
                        }
                        for (slot in slots) {
                            Spacer(Modifier.height(8.dp))
                            val entry = plan!!.entries.firstOrNull {
                                it.date == dateIso &&
                                    it.entry_type == slot
                            }
                            PlanSlot(
                                store = store,
                                slotLabel = slot.replaceFirstChar {
                                    it.uppercase()
                                },
                                entry = entry,
                                onOpen = {
                                    if (entry != null &&
                                        entry.slug.isNotBlank()) {
                                        onOpenRecipe(RecipeCard(
                                            slug = entry.slug,
                                            title = entry.title,
                                            has_image = entry.has_image))
                                    }
                                },
                                onPick = { onPickRecipe(dateIso, slot) },
                                onShuffle = {
                                    scope.launch {
                                        try {
                                            store.api.planShuffle(
                                                dateIso, slot)
                                            load()
                                        } catch (e: ApiException) {
                                            if (e.signedOut) {
                                                store.onSignedOut()
                                            } else {
                                                store.notice =
                                                    "No connection."
                                            }
                                        }
                                    }
                                },
                                onRemove = {
                                    val id = entry?.id
                                    if (id != null) {
                                        scope.launch {
                                            try {
                                                store.api.planDelete(id)
                                                load()
                                            } catch (e: ApiException) {
                                                if (e.signedOut) {
                                                    store.onSignedOut()
                                                }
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
}

@Composable
private fun PlanSlot(
    store: AppStore,
    slotLabel: String,
    entry: PlanEntry?,
    onOpen: () -> Unit,
    onPick: () -> Unit,
    onShuffle: () -> Unit,
    onRemove: () -> Unit,
) {
    Column {
        Text(slotLabel, style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        if (entry == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BorderedButton(text = "Pick a recipe", onClick = onPick,
                    modifier = Modifier.weight(1f))
                BorderedButton(text = "Shuffle", icon = Icons.Filled.Shuffle,
                    onClick = onShuffle)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecipePhoto(
                    hasImage = entry.has_image,
                    imageUrl = store.api.imageUrl(entry.slug),
                    authHeader = store.api.authHeader(),
                    title = entry.title,
                    corner = 14.dp,
                    modifier = Modifier.size(64.dp))
                Text(entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BorderedButton(text = "Open recipe", onClick = onOpen,
                    modifier = Modifier.weight(1f))
                BorderedButton(text = "Remove", onClick = onRemove)
            }
        }
    }
}

/** Settings: toggles, language, theme, version, updates. */
@Composable
fun SettingsScreen(store: AppStore, onShowUpdate: () -> Unit) {
    val settings by store.settingsStore.settings.collectAsState()
    var signOutAsk by remember { mutableStateOf(false) }
    var changelogAsk by remember { mutableStateOf(false) }
    val badge = updateBadgeVersion(
        settings.updateAvailableVersion, BuildConfig.VERSION_NAME)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Signed in as ${store.secrets.username.ifBlank { "you" }}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        SectionTitle("Language first")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionChip(
                text = "Indonesian first",
                selected = settings.indonesianFirst,
                onClick = {
                    store.settingsStore.update {
                        it.copy(indonesianFirst = true)
                    }
                })
            ActionChip(
                text = "English first",
                selected = !settings.indonesianFirst,
                onClick = {
                    store.settingsStore.update {
                        it.copy(indonesianFirst = false)
                    }
                })
        }
        Text(
            "Both languages always show. This picks which comes first.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        SectionTitle("Theme")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (choice in ThemeChoice.entries) {
                ActionChip(
                    text = choice.label,
                    selected = settings.theme == choice,
                    onClick = {
                        store.settingsStore.update {
                            it.copy(theme = choice)
                        }
                    })
            }
        }

        ToggleRow(
            title = "Keep screen on in cooking mode",
            note = "No dimming while you cook.",
            checked = settings.keepScreenOnCooking,
            onCheckedChange = { value ->
                store.settingsStore.update {
                    it.copy(keepScreenOnCooking = value)
                }
            })
        ToggleRow(
            title = "Timer sound",
            note = "Sound and vibration when a timer ends.",
            checked = settings.timerSound,
            onCheckedChange = { value ->
                store.settingsStore.update { it.copy(timerSound = value) }
            })
        ToggleRow(
            title = "Download favourites for offline",
            note = "Saved recipes: " + formatBytes(store.local.cacheBytes()),
            checked = settings.downloadFavouritesOffline,
            onCheckedChange = { value ->
                store.settingsStore.update {
                    it.copy(downloadFavouritesOffline = value)
                }
                if (value) store.refreshHome()
            })
        ToggleRow(
            title = "Continue cooking button",
            note = "Floating button when cooking is unfinished.",
            checked = settings.floatingContinue,
            onCheckedChange = { value ->
                store.settingsStore.update {
                    it.copy(floatingContinue = value)
                }
            })
        ToggleRow(
            title = "Lunch in meal plan",
            note = "Dinner is always shown. Lunch is extra.",
            checked = settings.showLunchInPlan,
            onCheckedChange = { value ->
                store.settingsStore.update {
                    it.copy(showLunchInPlan = value)
                }
            })

        SectionTitle("App")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.weight(1f))
            if (badge != null) {
                Box(Modifier.size(12.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary))
                Text("Update $badge waits",
                    color = MaterialTheme.colorScheme.primary)
            }
        }
        if (badge != null) {
            PrimaryButton(
                text = "Update to $badge",
                onClick = onShowUpdate, tall = true,
                modifier = Modifier.fillMaxWidth())
        } else {
            BorderedButton(
                text = "Check for updates",
                onClick = onShowUpdate,
                modifier = Modifier.fillMaxWidth())
        }
        BorderedButton(
            text = "Changelog",
            onClick = { changelogAsk = true },
            modifier = Modifier.fillMaxWidth())
        BorderedButton(
            text = "Sign out", danger = true,
            onClick = { signOutAsk = true },
            modifier = Modifier.fillMaxWidth())
    }

    if (signOutAsk) {
        AlertDialog(
            onDismissRequest = { signOutAsk = false },
            title = { Text("Sign out?") },
            text = {
                Text("Saved recipes stay on this phone. " +
                    "You sign in again with your ID and password.")
            },
            confirmButton = {
                PrimaryButton(text = "Sign out", onClick = {
                    signOutAsk = false
                    store.signOut()
                })
            },
            dismissButton = {
                BorderedButton(text = "Stay signed in",
                    onClick = { signOutAsk = false })
            },
        )
    }
    if (changelogAsk) {
        ChangelogDialog(onDismiss = { changelogAsk = false })
    }
}

@Composable
fun ChangelogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val releases = remember {
        runCatching {
            val text = context.assets.open("CHANGELOG.md")
                .bufferedReader().readText()
            parseChangelog(text)
        }.getOrDefault(emptyList())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What changed") },
        text = {
            LazyColumn(Modifier.height(440.dp)) {
                items(releases) { release ->
                    Text(
                        "Version ${release.version}" +
                            if (release.date.isNotBlank()) {
                                " · ${release.date}"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.titleMedium)
                    for (block in release.blocks) {
                        Text(block,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(16.dp))
                }
                if (releases.isEmpty()) {
                    item { Text("No changelog in this build.") }
                }
            }
        },
        confirmButton = {
            BorderedButton(text = "Close", onClick = onDismiss)
        },
    )
}

/**
 * Update dialog: check, read the changelog, download with
 * progress, then install. Download and Install are separate
 * states. The file is hash-checked before install.
 */
@Composable
fun UpdateDialog(store: AppStore, onDismiss: () -> Unit) {
    var checking by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf<UpdateInfo?>(store.updateInfo) }
    var message by remember { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var downloadedVersion by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        checking = true
        try {
            val fresh = store.updates.check(
                AppStore.UPDATE_REPO, store.secrets.serverUrl)
            info = fresh
            store.updateInfo = fresh
            store.settingsStore.update {
                it.copy(
                    updateAvailableVersion = fresh?.version ?: "",
                    lastUpdateCheckMs = System.currentTimeMillis())
            }
            val ready = store.updates.downloadedUpdate(fresh?.version)
            downloadedVersion = ready?.version
            message = if (fresh == null) {
                "You have the newest version."
            } else {
                null
            }
        } catch (e: Exception) {
            message = e.message ?: "Could not check for updates."
        } finally {
            checking = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = { Text("App update") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Installed version ${BuildConfig.VERSION_NAME}")
                Spacer(Modifier.height(8.dp))
                when {
                    checking -> Row(
                        verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Checking…")
                    }
                    info != null -> {
                        Text("Version ${info!!.version} is ready.",
                            style = MaterialTheme.typography.titleMedium)
                        if (info!!.changelog.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(info!!.changelog,
                                style = MaterialTheme.typography
                                    .bodyMedium)
                        }
                    }
                }
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme
                            .surfaceVariant)
                    Text("Downloading… ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message!!,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            val current = info
            if (current != null && !checking) {
                PrimaryButton(
                    text = updateButtonLabel(
                        current.version, checking, downloading,
                        downloadedVersion),
                    loading = downloading,
                    onClick = {
                        if (downloadedVersion == current.version) {
                            scope.launch {
                                val ready = store.updates
                                    .downloadedUpdate(current.version)
                                if (ready == null) {
                                    message = "The saved file is gone. " +
                                        "Download again."
                                    downloadedVersion = null
                                } else if (!store.updates.canInstall()) {
                                    context.startActivity(
                                        store.updates
                                            .installPermissionIntent())
                                    message = "Allow installs for " +
                                        "Zayi Recipes, then tap " +
                                        "Install again."
                                } else if (!store.updates
                                        .install(ready.file)) {
                                    message = "The installer did not " +
                                        "open. Try again."
                                }
                            }
                        } else {
                            downloading = true
                            progress = 0f
                            message = null
                            scope.launch {
                                try {
                                    store.updates.download(current) {
                                            done, total ->
                                        progress = if (total > 0) {
                                            done.toFloat() / total
                                        } else {
                                            0f
                                        }
                                    }
                                    downloadedVersion = current.version
                                    message = "Downloaded and checked. " +
                                        "Tap Install."
                                } catch (e: Exception) {
                                    message = e.message
                                        ?: "Download failed. Try again."
                                } finally {
                                    downloading = false
                                }
                            }
                        }
                    })
            }
        },
        dismissButton = {
            BorderedButton(text = "Close", enabled = !downloading,
                onClick = onDismiss)
        },
    )
}
