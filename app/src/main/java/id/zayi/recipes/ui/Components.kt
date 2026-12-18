package id.zayi.recipes.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import id.zayi.recipes.data.RecipeCard

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.1f GB".format(mb / 1024)
    else "%.1f MB".format(mb)
}

/** Pressed scale for every tappable surface. Subtle, 120 ms. */
@Composable
private fun pressedScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(120), label = "pressScale")
    return scale
}

/**
 * Primary action: herb fill, soft shadow, clear states.
 * Pressed scales and drops shadow. Hover lifts. Focus gets a
 * 2dp ring. Disabled stays readable. Loading shows a spinner
 * beside the label and blocks the tap.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    tall: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val scale = pressedScale(source)
    Button(
        onClick = { if (!loading) onClick() },
        enabled = enabled,
        interactionSource = source,
        modifier = modifier
            .height(if (tall) 56.dp else 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(House.ButtonRadius),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 3.dp, pressedElevation = 0.dp,
            hoveredElevation = 5.dp, focusedElevation = 4.dp,
            disabledElevation = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor =
                MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor =
                MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = androidx.compose.foundation.BorderStroke(
            if (focused) 2.dp else 1.dp,
            if (focused) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.primary),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null,
                modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Second action: panel fill, visible border, same state design.
 * Compact looks 40dp but keeps a 48dp hit area.
 */
@Composable
fun BorderedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    compact: Boolean = false,
    loading: Boolean = false,
    danger: Boolean = false,
    tall: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val hovered by source.collectIsHoveredAsState()
    val scale = pressedScale(source)
    val content = when {
        danger -> MaterialTheme.colorScheme.secondary
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    // Material 3 minimum interactive size expands the hit
    // area to 48dp even when compact looks 40dp.
    OutlinedButton(
            onClick = { if (!loading) onClick() },
            enabled = enabled,
            interactionSource = source,
            modifier = modifier
                .height(if (compact) 40.dp else if (tall) 56.dp else 48.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
            contentPadding =
                androidx.compose.foundation.layout.PaddingValues(
                    horizontal = if (compact) 12.dp else 16.dp,
                    vertical = 0.dp),
            shape = RoundedCornerShape(House.ButtonRadius),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = if (hovered) 2.dp else 0.dp,
                pressedElevation = 0.dp, disabledElevation = 0.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = content,
                disabledContainerColor =
                    MaterialTheme.colorScheme.surface,
                disabledContentColor =
                    MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            border = androidx.compose.foundation.BorderStroke(
                when {
                    focused -> 2.dp
                    selected -> 1.5.dp
                    else -> 1.dp
                },
                when {
                    focused -> MaterialTheme.colorScheme.primary
                    selected -> MaterialTheme.colorScheme.primary
                    danger -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.outline
                },
            ),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = content, strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
            } else if (icon != null) {
                Icon(icon, contentDescription = null,
                    modifier = Modifier.size(
                        if (compact) 18.dp else 20.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = if (compact) {
                MaterialTheme.typography.labelMedium
            } else {
                MaterialTheme.typography.labelLarge
            }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
}

/**
 * Compact filter chip. Looks 32dp, hit area 48dp.
 * Selected is herb fill with a check, never colour alone.
 */
@Composable
fun ActionChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val scale = pressedScale(source)
    Box(modifier.height(48.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .height(32.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(if (selected) 2.dp else 0.dp,
                    RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface)
                .border(
                    if (focused) 2.dp else 1.dp,
                    when {
                        focused -> MaterialTheme.colorScheme.onSurface
                        selected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outline
                    },
                    RoundedCornerShape(999.dp),
                )
                .clickable(interactionSource = source,
                    indication = null, role = Role.Button,
                    onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

/** Round icon action: 48dp hit, 44dp visual, shadow, label for a11y. */
@Composable
fun IconActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    showDot: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val scale = pressedScale(source)
    Box(
        modifier.size(48.dp)
            .semantics { contentDescription = label; role = Role.Button }
            .clickable(interactionSource = source, indication = null,
                onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(44.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(if (focused) 2.dp else 1.dp,
                    if (focused) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null,
                tint = tint ?: MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp))
        }
        if (showDot) {
            Box(Modifier.size(12.dp)
                .align(Alignment.TopEnd)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondary)
                .border(2.dp, MaterialTheme.colorScheme.background,
                    CircleShape))
        }
    }
}

/** Brand mark: herb tile with the restaurant glyph. */
@Composable
fun BrandMark(size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size)
            .shadow(3.dp, RoundedCornerShape(size / 3))
            .clip(RoundedCornerShape(size / 3))
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Restaurant, contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size * 0.55f))
    }
}

/** Search entry that looks like a search field, acts as a button. */
@Composable
fun SearchBarButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val scale = pressedScale(source)
    Row(
        modifier.fillMaxWidth().height(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(2.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(999.dp))
            .clickable(interactionSource = source, indication = null,
                role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text("Search ayam, chicken, santan…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Shared text-field colours and shape for every field. */
@Composable
fun zayiFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary,
)

val FieldShape = RoundedCornerShape(16.dp)

@Composable
fun SectionTitle(
    title: String,
    note: String = "",
    inset: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = if (inset) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (note.isNotBlank()) {
                Text(note, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        action?.invoke()
    }
}

/** Loading that matches the final layout: skeleton cards, not spinner only. */
@Composable
fun LoadingState(text: String = "Loading") {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        repeat(3) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(House.CardRadius))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(House.CardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(120.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant))
                Box(Modifier.fillMaxWidth(0.7f).height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant))
                Box(Modifier.fillMaxWidth(0.4f).height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant))
            }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.CloudOff, contentDescription = null,
                    tint = MaterialTheme.colorScheme
                        .onSecondaryContainer,
                    modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("Something went wrong",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(message, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Try again", onRetry)
        }
    }
}

@Composable
fun EmptyState(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Restaurant,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme
                        .onPrimaryContainer,
                    modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                BorderedButton(actionLabel, onAction)
            }
        }
    }
}

/**
 * Recipe photo with a placeholder below it, never over it.
 * One retry on error before the placeholder stays.
 */
@Composable
fun RecipePhoto(
    hasImage: Boolean,
    imageUrl: String,
    authHeader: Pair<String, String>,
    title: String,
    modifier: Modifier = Modifier,
    corner: Dp = House.Radius,
) {
    var retry by remember(imageUrl) { mutableIntStateOf(0) }
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Restaurant,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        if (hasImage) {
            val context = LocalContext.current
            key(retry) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageUrl)
                        .addHeader(authHeader.first, authHeader.second)
                        .crossfade(120)
                        .size(640, 480)
                        .memoryCacheKey(imageUrl + "#" + retry)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onError = { if (retry == 0) retry = 1 },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** Heart: 48dp hit, 40dp visual, chili when favourite. */
@Composable
fun FavouriteButton(
    favourite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressedScale(source)
    Box(
        modifier.size(48.dp)
            .semantics {
                contentDescription =
                    if (favourite) "Remove from favourites"
                    else "Add to favourites"
                role = Role.Button
            }
            .clickable(interactionSource = source, indication = null,
                onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (favourite) Icons.Filled.Favorite
                else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = if (favourite) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * One recipe card: photo forward, full-bleed top, serif title,
 * time meta, heart over the photo. Soft shadow, 20dp radius.
 */
@Composable
fun RecipeCardView(
    card: RecipeCard,
    imageUrl: String,
    authHeader: Pair<String, String>,
    onClick: () -> Unit,
    onFavourite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressedScale(source)
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(3.dp, RoundedCornerShape(House.CardRadius))
            .clip(RoundedCornerShape(House.CardRadius))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(House.CardRadius))
            .clickable(interactionSource = source, indication = null,
                role = Role.Button, onClick = onClick),
    ) {
        Box {
            RecipePhoto(
                hasImage = card.has_image,
                imageUrl = imageUrl,
                authHeader = authHeader,
                title = card.title,
                corner = 0.dp,
                modifier = Modifier.fillMaxWidth()
                    .aspectRatio(4f / 3f),
            )
            FavouriteButton(
                favourite = card.favourite,
                onClick = onFavourite,
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(4.dp),
            )
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                card.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = MaterialTheme.typography.titleMedium
                        .fontSize),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 44.dp),
            )
            if (card.metaLine.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        card.metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (card.missing.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    "Missing: " + card.missing.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Floating continue-cooking pill, 56dp, herb fill, shadow. */
@Composable
fun ContinueCookingButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val scale = pressedScale(source)
    Row(
        modifier
            .height(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(6.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(interactionSource = source, indication = null,
                role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                "Continue cooking",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
            )
            if (title.isNotBlank()) {
                Text(title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(160.dp))
            }
        }
    }
}

/** Settings toggle row. Toggles hide, they do not remove. */
@Composable
fun ToggleRow(
    title: String,
    note: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(House.Radius))
            .clip(RoundedCornerShape(House.Radius))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(House.Radius))
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (note.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(note, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor =
                    MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor =
                    MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor =
                    MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor =
                    MaterialTheme.colorScheme.outline,
            ))
    }
}

/** Small tonal fact chip. Not tappable. */
@Composable
fun MetaChip(text: String, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1)
    }
}
