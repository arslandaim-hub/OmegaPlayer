/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arslandaim.omegaplayer.R
import com.arslandaim.omegaplayer.data.AppTheme
import com.arslandaim.omegaplayer.ui.theme.OmegaPlayerTheme

data class OmegaTopBarAction(
    val icon: ImageVector,
    val label: String,
    val highlighted: Boolean = false,
    val tint: Color? = null,
    val onClick: () -> Unit
)

sealed interface OmegaTopBarLeading {
    data object BrandMark : OmegaTopBarLeading
    data class Back(val onClick: () -> Unit) : OmegaTopBarLeading
    data class BadgeIcon(
        val icon: ImageVector,
        val containerColor: Color? = null,
        val iconTint: Color? = null
    ) : OmegaTopBarLeading
    data object None : OmegaTopBarLeading
}

/**
 * Unified, responsive Obsidian Cinema top bar used across all top-level and detail screens.
 * Automatically adapts to screen width, display zoom, and font scaling by collapsing
 * secondary actions into an overflow menu so titles and icons never overlap.
 */
@Composable
fun OmegaTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: OmegaTopBarLeading = OmegaTopBarLeading.BrandMark,
    actions: List<OmegaTopBarAction> = emptyList(),
    trailingBadgeText: String? = null,
    searchActive: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    onCloseSearch: (() -> Unit)? = null
) {
    val fontScale = LocalDensity.current.fontScale

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = searchActive && onSearchQueryChange != null && onCloseSearch != null,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "top_bar_mode"
            ) { isSearching ->
                if (isSearching) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { onSearchQueryChange?.invoke(it) },
                            placeholder = {
                                Text(
                                    text = searchPlaceholder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { onCloseSearch?.invoke() }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.action_close)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        val barMaxWidth = maxWidth
                        val isCompactWidth = barMaxWidth < 340.dp
                        val buttonSize = if (isCompactWidth) 36.dp else 38.dp
                        val actionGap = if (isCompactWidth) 4.dp else 6.dp
                        val slotWidth = buttonSize + actionGap

                        val leadingReserve = when (leading) {
                            OmegaTopBarLeading.None -> 0.dp
                            else -> 44.dp
                        }
                        val badgeReserve = if (!trailingBadgeText.isNullOrBlank() && barMaxWidth >= 340.dp) 68.dp else 0.dp
                        val minTitleZone = (138f * fontScale.coerceIn(1f, 1.5f)).dp
                            .coerceAtMost((barMaxWidth - leadingReserve - slotWidth).coerceAtLeast(88.dp))

                        val availableForActions = (barMaxWidth - leadingReserve - badgeReserve - minTitleZone)
                            .coerceAtLeast(if (actions.isNotEmpty()) slotWidth else 0.dp)
                        val maxSlots = if (actions.isEmpty()) 0 else (availableForActions / slotWidth).toInt().coerceAtLeast(1)

                        val needsOverflow = actions.size > maxSlots
                        val visibleCount = when {
                            actions.isEmpty() -> 0
                            !needsOverflow -> actions.size
                            maxSlots >= 2 -> maxSlots - 1
                            else -> 0
                        }
                        val visibleActions = actions.take(visibleCount)
                        val overflowActions = if (needsOverflow) actions.drop(visibleCount) else emptyList()

                        var overflowExpanded by remember(overflowActions.size) { mutableStateOf(false) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (leading) {
                                OmegaTopBarLeading.BrandMark -> {
                                    OmegaBrandBadge(size = if (isCompactWidth) 32.dp else 36.dp)
                                }
                                is OmegaTopBarLeading.Back -> {
                                    TopBarIconPill(
                                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back),
                                        size = buttonSize,
                                        onClick = leading.onClick
                                    )
                                }
                                is OmegaTopBarLeading.BadgeIcon -> {
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = leading.containerColor
                                            ?: MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                        border = BorderStroke(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier.size(if (isCompactWidth) 32.dp else 36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = leading.icon,
                                                contentDescription = null,
                                                tint = leading.iconTint ?: MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                                OmegaTopBarLeading.None -> Unit
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = if (isCompactWidth || fontScale > 1.35f) {
                                        MaterialTheme.typography.titleMedium
                                    } else {
                                        MaterialTheme.typography.titleLarge
                                    },
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (!trailingBadgeText.isNullOrBlank() && barMaxWidth >= 320.dp) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        0.5.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier.widthIn(max = 96.dp)
                                ) {
                                    Text(
                                        text = trailingBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            if (actions.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(actionGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    visibleActions.forEach { action ->
                                        TopBarIconPill(
                                            icon = action.icon,
                                            contentDescription = action.label,
                                            size = buttonSize,
                                            highlighted = action.highlighted,
                                            iconTint = action.tint,
                                            onClick = action.onClick
                                        )
                                    }
                                    if (overflowActions.isNotEmpty()) {
                                        Box {
                                            TopBarIconPill(
                                                icon = Icons.Default.MoreVert,
                                                contentDescription = stringResource(R.string.action_more),
                                                size = buttonSize,
                                                onClick = { overflowExpanded = true }
                                            )
                                            DropdownMenu(
                                                expanded = overflowExpanded,
                                                onDismissRequest = { overflowExpanded = false }
                                            ) {
                                                overflowActions.forEach { action ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = action.label,
                                                                color = action.tint
                                                                    ?: if (action.highlighted) MaterialTheme.colorScheme.primary
                                                                    else MaterialTheme.colorScheme.onSurface
                                                            )
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = action.icon,
                                                                contentDescription = null,
                                                                tint = action.tint
                                                                    ?: if (action.highlighted) MaterialTheme.colorScheme.primary
                                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        },
                                                        onClick = {
                                                            overflowExpanded = false
                                                            action.onClick()
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
fun TopBarIconPill(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    highlighted: Boolean = false,
    iconTint: Color? = null
) {
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (highlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    val resolvedTint = iconTint ?: if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(0.5.dp, borderColor),
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = resolvedTint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Obsidian Cinema Omega Brand Mark matching the redesigned adaptive launcher icon.
 */
@Composable
fun OmegaBrandBadge(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 11.dp
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B0D14), Color(0xFF1A2033))
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55FF5E1A), Color(0x18F59E0B), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * 0.5f
                ),
                radius = w * 0.5f,
                center = Offset(w * 0.5f, h * 0.5f)
            )

            val cx = w * 0.5f
            val cy = h * 0.48f
            val r = w * 0.27f
            val strokeW = w * 0.08f

            val omegaPath = Path().apply {
                val footY = cy + r * 0.84f
                moveTo(cx - r * 1.12f, footY)
                lineTo(cx - r * 0.67f, footY)
                arcTo(
                    rect = Rect(Offset(cx - r, cy - r), Size(r * 2f, r * 2f)),
                    startAngleDegrees = 128f,
                    sweepAngleDegrees = 284f,
                    forceMoveTo = false
                )
                lineTo(cx + r * 0.67f, footY)
                lineTo(cx + r * 1.12f, footY)
            }

            drawPath(
                path = omegaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, Color(0xFFCBD5E1)),
                    startY = h * 0.16f,
                    endY = h * 0.82f
                ),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            val playPath = Path().apply {
                val px = cx + w * 0.02f
                val py = cy
                val pr = r * 0.46f
                moveTo(px - pr * 0.65f, py - pr * 0.82f)
                lineTo(px + pr * 0.92f, py)
                lineTo(px - pr * 0.65f, py + pr * 0.82f)
                close()
            }
            val playBrush = Brush.linearGradient(
                colors = listOf(Color(0xFFFF7433), Color(0xFFF59E0B)),
                start = Offset(cx - r * 0.4f, cy - r * 0.4f),
                end = Offset(cx + r * 0.5f, cy + r * 0.5f)
            )
            drawPath(path = playPath, brush = playBrush)
            drawPath(
                path = playPath,
                brush = playBrush,
                style = Stroke(width = w * 0.03f, join = StrokeJoin.Round)
            )
        }
    }
}

@Preview(name = "OmegaTopBar — Phone (393dp)", widthDp = 393)
@Composable
private fun OmegaTopBarPhonePreview() {
    OmegaPlayerTheme(appTheme = AppTheme.DARK) {
        OmegaTopBar(
            title = "OmegaPlayer",
            subtitle = "24 videos · 4 folders",
            actions = listOf(
                OmegaTopBarAction(Icons.Default.Search, "Search") {},
                OmegaTopBarAction(Icons.AutoMirrored.Filled.Sort, "Sort") {},
                OmegaTopBarAction(Icons.Default.GridView, "Grid view") {},
                OmegaTopBarAction(Icons.Default.Refresh, "Refresh") {}
            )
        )
    }
}

@Preview(name = "OmegaTopBar — Narrow Enlarged (320dp, 1.5x)", widthDp = 320, fontScale = 1.5f)
@Composable
private fun OmegaTopBarNarrowEnlargedPreview() {
    OmegaPlayerTheme(appTheme = AppTheme.DARK) {
        OmegaTopBar(
            title = "OmegaPlayer",
            subtitle = "24 videos · 4 folders",
            actions = listOf(
                OmegaTopBarAction(Icons.Default.Search, "Search") {},
                OmegaTopBarAction(Icons.AutoMirrored.Filled.Sort, "Sort") {},
                OmegaTopBarAction(Icons.Default.GridView, "Grid view") {},
                OmegaTopBarAction(Icons.Default.Refresh, "Refresh") {}
            )
        )
    }
}

@Preview(name = "OmegaTopBar — Sub-Screen Extreme Zoom (300dp, 1.8x)", widthDp = 300, fontScale = 1.8f)
@Composable
private fun OmegaTopBarExtremeZoomPreview() {
    OmegaPlayerTheme(appTheme = AppTheme.DARK) {
        OmegaTopBar(
            title = "Camera Recordings 2026",
            subtitle = "128 videos",
            leading = OmegaTopBarLeading.Back {},
            actions = listOf(
                OmegaTopBarAction(Icons.Default.Search, "Search") {},
                OmegaTopBarAction(Icons.AutoMirrored.Filled.Sort, "Sort") {},
                OmegaTopBarAction(Icons.Default.GridView, "Grid view") {},
                OmegaTopBarAction(Icons.Default.Refresh, "Refresh") {}
            )
        )
    }
}
