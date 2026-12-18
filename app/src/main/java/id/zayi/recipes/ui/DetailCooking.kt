package id.zayi.recipes.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.zayi.recipes.data.ApiException
import id.zayi.recipes.data.AppStore
import id.zayi.recipes.data.CookingPlace
import id.zayi.recipes.data.RecipeCard
import id.zayi.recipes.data.RecipeDetail
import id.zayi.recipes.data.TimerService
import id.zayi.recipes.data.TimerStore
import id.zayi.recipes.data.formatQuantity
import id.zayi.recipes.data.formatTimer
import id.zayi.recipes.data.ingredientHeading
import id.zayi.recipes.data.ingredientLine
import id.zayi.recipes.data.timersInStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DetailScreen(
    store: AppStore,
    card: RecipeCard,
    onBack: () -> Unit,
    onCook: (RecipeDetail, Double) -> Unit,
    onSearchFilter: (kind: String, value: String, label: String) -> Unit,
    onOpenList: () -> Unit,
) {
    val settings by store.settingsStore.settings.collectAsState()
    var detail by remember(card.slug) {
        mutableStateOf(store.local.cachedDetail(card.slug))
    }
    var error by remember { mutableStateOf<String?>(null) }
    var servings by remember(card.slug) {
        mutableStateOf(detail?.servings ?: card.servings ?: 1.0)
    }
    var crossed by remember(card.slug) {
        mutableStateOf(store.local.crossedIngredients(card.slug))
    }
    var planAsk by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(card.slug) {
        try {
            val fresh = store.api.detail(card.slug)
            detail = fresh
            if (servings == 1.0 && fresh.servings != null) {
                servings = fresh.servings
            }
            store.local.cacheDetail(fresh)
            store.offline = false
        } catch (e: ApiException) {
            if (e.signedOut) store.onSignedOut()
            else {
                store.offline = true
                if (detail == null) error = e.message
            }
        }
    }

    val current = detail
    Column(Modifier.fillMaxSize()) {
        BackBar("Recipe", onBack)
        when {
            current == null && error != null ->
                ErrorState(error!!) { onBack() }
            current == null -> LoadingState("Loading recipe")
            else -> {
                val baseServings = current.servings ?: 1.0
                val scale = if (baseServings > 0) {
                    servings / baseServings
                } else {
                    1.0
                }
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Box {
                            RecipePhoto(
                                hasImage = current.has_image,
                                imageUrl = store.api
                                    .imageUrl(current.slug),
                                authHeader = store.api.authHeader(),
                                title = current.title,
                                corner = House.CardRadius,
                                modifier = Modifier.fillMaxWidth()
                                    .aspectRatio(16f / 10f),
                            )
                            FavouriteButton(
                                favourite = current.favourite,
                                onClick = {
                                    val next = !current.favourite
                                    detail = current.copy(
                                        favourite = next)
                                    store.setFavourite(
                                        current.slug, next)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp))
                        }
                    }
                    item {
                        Column {
                            Text(current.title,
                                style = MaterialTheme.typography
                                    .headlineMedium)
                            val metaChips = listOfNotNull(
                                current.minutes?.let {
                                    "$it minutes" to
                                        Icons.Filled.Schedule
                                },
                                current.yield_text
                                    .takeIf { it.isNotBlank() }
                                    ?.let { it to null },
                                current.last_cooked
                                    .takeIf { it.isNotBlank() }
                                    ?.let {
                                        "Last cooked " +
                                            it.substringBefore("T") to
                                            null
                                    },
                            )
                            if (metaChips.isNotEmpty() ||
                                store.offline) {
                                Spacer(Modifier.height(10.dp))
                                LazyRow(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp)) {
                                    items(metaChips) { (label, icon) ->
                                        MetaChip(label, icon)
                                    }
                                    if (store.offline) {
                                        item {
                                            MetaChip(
                                                "Offline · saved copy")
                                        }
                                    }
                                }
                            }
                            if (current.description.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(current.description,
                                    style = MaterialTheme.typography
                                        .bodyLarge)
                            }
                        }
                    }
                    item {
                        Column(
                            verticalArrangement =
                                Arrangement.spacedBy(10.dp)) {
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(10.dp)) {
                                BorderedButton(
                                    text = if (busy) "Adding…"
                                    else "Add to shopping list",
                                    onClick = {
                                        if (busy) return@BorderedButton
                                        busy = true
                                        scope.launch {
                                            try {
                                                val fresh = store.api
                                                    .addRecipeToShopping(
                                                        current.slug, scale)
                                                store.saveShopping(fresh)
                                                store.notice =
                                                    "Added to the " +
                                                        "shopping list."
                                                onOpenList()
                                            } catch (e: ApiException) {
                                                if (e.signedOut) {
                                                    store.onSignedOut()
                                                } else {
                                                    store.notice =
                                                        "No connection. " +
                                                            "Try again " +
                                                            "in the shop " +
                                                            "or at home."
                                                }
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    },
                                    icon = Icons.Filled.ShoppingCart,
                                    modifier = Modifier.weight(1f),
                                    loading = busy)
                            }
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(10.dp)) {
                                BorderedButton(
                                    text = "Add to meal plan",
                                    onClick = { planAsk = true },
                                    icon = Icons.Filled.CalendarMonth,
                                    modifier = Modifier.weight(1f))
                                BorderedButton(
                                    text = "Share",
                                    onClick = {
                                        val text = buildString {
                                            append(current.title)
                                            if (current.source_url
                                                    .isNotBlank()) {
                                                append("\n")
                                                append(current.source_url)
                                            }
                                        }
                                        val intent = Intent(
                                            Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(
                                                intent, "Share recipe"))
                                    },
                                    icon = Icons.Filled.Share,
                                    modifier = Modifier.weight(1f))
                            }
                            if (current.source_url.isNotBlank()) {
                                BorderedButton(
                                    text = "Open source video or page",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(
                                                    current.source_url)))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    item {
                        Column {
                            SectionTitle("Ingredients")
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(
                                        House.Radius))
                                    .background(MaterialTheme
                                        .colorScheme.surface)
                                    .border(1.dp, MaterialTheme
                                        .colorScheme.outlineVariant,
                                        RoundedCornerShape(
                                            House.Radius))
                                    .padding(horizontal = 8.dp,
                                        vertical = 6.dp),
                                verticalAlignment =
                                    Alignment.CenterVertically,
                            ) {
                                IconActionButton(
                                    icon = Icons.Filled.Remove,
                                    label = "Less servings",
                                    onClick = {
                                        servings = if (servings > 1.0) {
                                            servings - 1
                                        } else {
                                            0.5
                                        }
                                    })
                                Column(
                                    Modifier.weight(1f),
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        formatQuantity(servings),
                                        style = MaterialTheme
                                            .typography.titleLarge)
                                    Text(
                                        if (scale == 1.0) "servings"
                                        else "servings · " +
                                            formatQuantity(scale) +
                                            "× amounts",
                                        style = MaterialTheme
                                            .typography.bodySmall,
                                        color = MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant)
                                }
                                IconActionButton(
                                    icon = Icons.Filled.Add,
                                    label = "More servings",
                                    onClick = {
                                        servings +=
                                            if (servings < 1.0) 0.5
                                            else 1.0
                                    })
                            }
                            if (current.servings == null) {
                                Text(
                                    "Servings are not in the data. " +
                                        "Amounts scale from 1.",
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                        }
                    }
                    items(current.ingredients.size) { index ->
                        val ingredient = current.ingredients[index]
                        val heading = ingredientHeading(ingredient)
                        if (heading != null) {
                            Text(heading,
                                style = MaterialTheme.typography
                                    .titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(
                                    top = 10.dp, bottom = 2.dp))
                        } else {
                            val isCrossed = index in crossed
                            Column {
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Checkbox) {
                                        crossed = if (isCrossed) {
                                            crossed - index
                                        } else {
                                            crossed + index
                                        }
                                        store.local
                                            .saveCrossedIngredients(
                                                current.slug, crossed)
                                    }
                                    .padding(horizontal = 12.dp,
                                        vertical = 6.dp),
                                verticalAlignment =
                                    Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isCrossed,
                                    onCheckedChange = { checked ->
                                        crossed = if (checked) {
                                            crossed + index
                                        } else {
                                            crossed - index
                                        }
                                        store.local
                                            .saveCrossedIngredients(
                                                current.slug, crossed)
                                    })
                                Text(
                                    ingredientLine(
                                        ingredient, scale,
                                        settings.indonesianFirst),
                                    style = MaterialTheme.typography
                                        .bodyLarge,
                                    textDecoration = if (isCrossed) {
                                        TextDecoration.LineThrough
                                    } else {
                                        null
                                    },
                                    color = if (isCrossed) {
                                        MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f))
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme
                                    .outlineVariant)
                            }
                        }
                    }
                    item { SectionTitle("Steps") }
                    items(current.steps.size) { index ->
                        val step = current.steps[index]
                        Column {
                            Row(
                                Modifier.fillMaxWidth()
                                    .padding(vertical = 4.dp),
                            ) {
                                Box(
                                    Modifier.size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme
                                            .colorScheme
                                            .primaryContainer),
                                    contentAlignment =
                                        Alignment.Center,
                                ) {
                                    Text("${index + 1}",
                                        color = MaterialTheme
                                            .colorScheme
                                            .onPrimaryContainer,
                                        style = MaterialTheme
                                            .typography.labelLarge)
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(step.text,
                                    style = MaterialTheme.typography
                                        .bodyLarge,
                                    modifier = Modifier.weight(1f)
                                        .padding(top = 8.dp))
                            }
                            if (index < current.steps.size - 1) {
                                HorizontalDivider(
                                    modifier = Modifier
                                        .padding(start = 54.dp),
                                    color = MaterialTheme.colorScheme
                                        .outlineVariant)
                            }
                        }
                    }
                    if (current.notes.isNotEmpty()) {
                        item { SectionTitle("Notes") }
                        items(current.notes) { note ->
                            Text(
                                listOf(note.title, note.text)
                                    .filter { it.isNotBlank() }
                                    .joinToString(": "),
                                style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    val chips = mutableListOf<Triple<String, String, String>>()
                    current.categories.forEach {
                        chips.add(Triple("category", it, it))
                    }
                    current.tags.forEach { chips.add(Triple("tag", it, it)) }
                    current.tools.forEach {
                        chips.add(Triple("tool", it, it))
                    }
                    if (chips.isNotEmpty()) {
                        item {
                            Column {
                                SectionTitle("Tags, tools, categories")
                                Spacer(Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp)) {
                                    items(chips) { (kind, value, label) ->
                                        ActionChip(
                                            text = label,
                                            onClick = {
                                                onSearchFilter(
                                                    kind, value, label)
                                            })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        current?.let { cur ->
            val baseServings = cur.servings ?: 1.0
            val scale = if (baseServings > 0) {
                servings / baseServings
            } else {
                1.0
            }
            Column(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme
                        .outlineVariant)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                PrimaryButton(
                    text = "Start cooking",
                    onClick = { onCook(cur, scale) },
                    icon = Icons.Filled.PlayArrow,
                    modifier = Modifier.fillMaxWidth(),
                    tall = true,
                    enabled = cur.steps.isNotEmpty())
            }
        }
    }

    if (planAsk && current != null) {
        PlanDayDialog(
            title = "Add to meal plan",
            showLunch = settings.showLunchInPlan,
            onDismiss = { planAsk = false },
            onPick = { date, entryType ->
                planAsk = false
                scope.launch {
                    try {
                        store.api.planAdd(date, entryType, current.slug)
                        store.notice = "Added to the meal plan."
                    } catch (e: ApiException) {
                        if (e.signedOut) store.onSignedOut()
                        else store.notice =
                            "No connection. Try again later."
                    }
                }
            })
    }
}

/** Pick a day in the next two weeks, dinner or lunch. */
@Composable
fun PlanDayDialog(
    title: String,
    showLunch: Boolean,
    onDismiss: () -> Unit,
    onPick: (dateIso: String, entryType: String) -> Unit,
) {
    var entryType by remember { mutableStateOf("dinner") }
    val today = LocalDate.now()
    val formatter = DateTimeFormatter.ofPattern("EEE d MMM")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (showLunch) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionChip(text = "Dinner",
                            selected = entryType == "dinner",
                            onClick = { entryType = "dinner" })
                        ActionChip(text = "Lunch",
                            selected = entryType == "lunch",
                            onClick = { entryType = "lunch" })
                    }
                    Spacer(Modifier.height(12.dp))
                }
                LazyColumn(Modifier.height(420.dp)) {
                    items(14) { offset ->
                        val date = today.plusDays(offset.toLong())
                        BorderedButton(
                            text = when (offset) {
                                0 -> "Today · " + date.format(formatter)
                                1 -> "Tomorrow · " + date.format(formatter)
                                else -> date.format(formatter)
                            },
                            onClick = { onPick(date.toString(), entryType) },
                            modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        },
        confirmButton = {
            BorderedButton(text = "Close", onClick = onDismiss)
        },
    )
}

/**
 * Cooking mode: one step per screen, big text, big buttons.
 * Screen stays on. Timers read from step text, one tap.
 * Leaving keeps the place. Done marks the recipe cooked.
 */
@Composable
fun CookingScreen(
    store: AppStore,
    detail: RecipeDetail,
    startStep: Int,
    scale: Double = 1.0,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val settings by store.settingsStore.settings.collectAsState()
    val timers by TimerStore.timers.collectAsState()
    var stepIndex by remember(detail.slug) {
        mutableIntStateOf(
            startStep.coerceIn(0, (detail.steps.size - 1).coerceAtLeast(0)))
    }
    var showDone by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var manualMinutes by remember { mutableStateOf("") }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Timer notifications need one permission on new Android.
    // Ask here, where the reason is clear.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(
                Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Screen stays on while cooking mode is open, when the
    // toggle is on. No dimming with wet hands.
    DisposableEffect(settings.keepScreenOnCooking) {
        val activity = context as? ComponentActivity
        if (settings.keepScreenOnCooking) {
            activity?.window?.addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            nowMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(stepIndex) {
        store.saveCookingPlace(CookingPlace(
            slug = detail.slug, title = detail.title,
            stepIndex = stepIndex, stepCount = detail.steps.size,
            at = System.currentTimeMillis()))
    }

    val step = detail.steps.getOrNull(stepIndex)
    Column(Modifier.fillMaxSize()) {
        BackBar("Cooking", onBack)
        if (step == null) {
            EmptyState("This recipe has no steps in the data.")
            return@Column
        }
        Column(
            Modifier.fillMaxSize().padding(16.dp)
                .pointerInput(stepIndex) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (total < -120 &&
                                stepIndex < detail.steps.size - 1) {
                                stepIndex++
                            } else if (total > 120 && stepIndex > 0) {
                                stepIndex--
                            }
                            total = 0f
                        },
                        onHorizontalDrag = { _, drag -> total += drag },
                    )
                },
        ) {
            Text(detail.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetaChip(
                    "Step ${stepIndex + 1} of ${detail.steps.size}")
                if (scale != 1.0) {
                    MetaChip(formatQuantity(scale) + "× amounts")
                }
            }
            Spacer(Modifier.height(12.dp))
            if (detail.steps.size <= 24) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (i in detail.steps.indices) {
                        Box(
                            Modifier.weight(1f).height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (i <= stepIndex) {
                                        MaterialTheme.colorScheme
                                            .primary
                                    } else {
                                        MaterialTheme.colorScheme
                                            .surfaceVariant
                                    }))
                    }
                }
            } else {
                LinearProgressIndicator(
                    progress = {
                        (stepIndex + 1).toFloat() /
                            detail.steps.size.coerceAtLeast(1)
                    },
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme
                        .surfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            // Ingredients stay pinned at the top in small text.
            if (detail.ingredients.isNotEmpty()) {
                Box(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(House.Radius))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(House.Radius))
                        .padding(14.dp),
                ) {
                    Column {
                    Text("Ingredients",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        detail.ingredients.filter { ingredientHeading(it) == null }.take(12).joinToString(" · ") {
                            ingredientLine(it, scale,
                                settings.indonesianFirst)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 4,
                    )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Box(Modifier.weight(1f)) {
                Text(step.text, fontSize = 27.sp, lineHeight = 38.sp,
                    fontWeight = androidx.compose.ui.text.font
                        .FontWeight.Medium)
            }
            // One-tap timers read from the step text.
            val stepTimers = timersInStep(step.text)
            if (stepTimers.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(stepTimers) { timer ->
                        BorderedButton(
                            text = "Timer ${formatTimer(timer.seconds)}",
                            onClick = {
                                TimerService.startTimer(
                                    context,
                                    "Step ${stepIndex + 1}: ${timer.label}",
                                    timer.seconds)
                                store.notice = "Timer started."
                            },
                            icon = Icons.Filled.Timer,
                            selected = true)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = manualMinutes,
                    onValueChange = {
                        manualMinutes = it.filter { c -> c.isDigit() }
                    },
                    label = { Text("Minutes") },
                    singleLine = true,
                    shape = FieldShape, colors = zayiFieldColors(),
                    modifier = Modifier.width(130.dp),
                )
                BorderedButton(
                    text = "Set timer",
                    onClick = {
                        val minutes = manualMinutes.toLongOrNull()
                        if (minutes != null && minutes > 0) {
                            TimerService.startTimer(
                                context, "Step ${stepIndex + 1}",
                                minutes * 60)
                            manualMinutes = ""
                            store.notice = "Timer started."
                        }
                    },
                    icon = Icons.Filled.Timer)
            }
            if (timers.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                for (timer in timers) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(House.Radius))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(House.Radius))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${timer.label} · " +
                                if (timer.done) "done"
                                else formatTimer(
                                    timer.remainingSeconds(nowMs)),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge)
                        BorderedButton(
                            text = if (timer.done) "Clear" else "Cancel",
                            onClick = {
                                TimerService.cancelTimer(context, timer.id)
                            })
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BorderedButton(
                    text = "Back",
                    onClick = { if (stepIndex > 0) stepIndex-- },
                    enabled = stepIndex > 0, tall = true,
                    modifier = Modifier.weight(1f))
                if (stepIndex < detail.steps.size - 1) {
                    PrimaryButton(
                        text = "Next step",
                        onClick = { stepIndex++ }, tall = true,
                        modifier = Modifier.weight(2f))
                } else {
                    PrimaryButton(
                        text = "Done",
                        onClick = { showDone = true },
                        icon = Icons.Filled.Check, tall = true,
                        modifier = Modifier.weight(2f))
                }
            }
        }
    }

    if (showDone) {
        AlertDialog(
            onDismissRequest = { showDone = false },
            title = { Text("Finished cooking?") },
            text = {
                Column {
                    Text(detail.title)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Add a note (optional)") },
                        shape = FieldShape, colors = zayiFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Mark as cooked",
                    onClick = {
                        store.markCooked(detail.slug, note.trim())
                        store.saveCookingPlace(null)
                        showDone = false
                        store.notice = "Marked as cooked. Enjoy."
                        onDone()
                    })
            },
            dismissButton = {
                BorderedButton(
                    text = "Cook again later",
                    onClick = {
                        showDone = false
                        onBack()
                    })
            },
        )
    }
}
