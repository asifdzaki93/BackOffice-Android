package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.SnackbarState
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.tokens.GlobalTokens
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shimmer resmi ala microsoft/fluentui-android untuk state pemuatan/sinkronisasi.
 */
@Composable
fun FluentShimmerBlock(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    cornerRadius: Dp = FluentTheme.controls.shimmer.cornerRadius
) {
    val tokens = FluentTheme.controls.shimmer
    val isHighContrast = FluentTheme.alias.isHighContrast

    if (isHighContrast) {
        Box(
            modifier = modifier
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .background(tokens.baseColor)
                .border(GlobalTokens.StrokeWidth.Thin, FluentTheme.alias.neutralStroke1, RoundedCornerShape(cornerRadius))
        )
    } else {
        val transition = rememberInfiniteTransition(label = "fluent_shimmer")
        val shift by transition.animateFloat(
            initialValue = -300f,
            targetValue = 900f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_shift"
        )
        Box(
            modifier = modifier
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    Brush.linearGradient(
                        colors = listOf(tokens.baseColor, tokens.highlightColor, tokens.baseColor),
                        start = Offset(shift, 0f),
                        end = Offset(shift + 320f, 120f)
                    )
                )
        )
    }
}

@Composable
fun FluentHomeShimmer() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Sedang menyinkronkan data Beranda" },
        verticalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.Large)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.MediumLarge)
        ) {
            repeat(2) {
                FluentCard(modifier = Modifier.weight(1f)) {
                    FluentShimmerBlock(modifier = Modifier.fillMaxWidth(0.6f), height = 12.dp)
                    Spacer(modifier = Modifier.height(GlobalTokens.Spacing.MediumLarge))
                    FluentShimmerBlock(modifier = Modifier.fillMaxWidth(0.85f), height = 22.dp)
                    Spacer(modifier = Modifier.height(GlobalTokens.Spacing.Small))
                    FluentShimmerBlock(modifier = Modifier.fillMaxWidth(0.5f), height = 10.dp)
                }
            }
        }
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            FluentShimmerBlock(modifier = Modifier.fillMaxWidth(0.5f), height = 14.dp)
            Spacer(modifier = Modifier.height(GlobalTokens.Spacing.Large))
            FluentShimmerBlock(modifier = Modifier.fillMaxWidth(), height = 110.dp)
        }
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            FluentShimmerBlock(modifier = Modifier.fillMaxWidth(0.45f), height = 14.dp)
            Spacer(modifier = Modifier.height(GlobalTokens.Spacing.Large))
            FluentShimmerBlock(modifier = Modifier.fillMaxWidth(), height = 92.dp)
        }
    }
}

@Composable
fun FluentListShimmer(count: Int = 4) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Sedang memuat daftar data" },
        verticalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.MediumLarge)
    ) {
        repeat(count) {
            FluentCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.Small)
                    ) {
                        FluentShimmerBlock(modifier = Modifier.fillMaxWidth(0.7f), height = 14.dp)
                        FluentShimmerBlock(modifier = Modifier.fillMaxWidth(0.48f), height = 11.dp)
                    }
                    Spacer(modifier = Modifier.width(GlobalTokens.Spacing.Large))
                    FluentShimmerBlock(modifier = Modifier.width(68.dp), height = 22.dp)
                }
            }
        }
    }
}

/**
 * Snackbar bawah resmi ala microsoft/fluentui-android dengan dukungan swipe-to-dismiss
 * dan tombol aksi cepat.
 */
@Composable
fun FluentSnackbarHost(
    snackbar: SnackbarState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragOffsetX by remember(snackbar?.id) { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = snackbar != null,
        enter = fadeIn(tween(180)) + slideInVertically { it },
        exit = fadeOut(tween(160)) + slideOutVertically { it },
        modifier = modifier
    ) {
        val current = snackbar ?: return@AnimatedVisibility
        val tokens = FluentTheme.controls.snackbar
        val alias = FluentTheme.alias

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                .pointerInput(current.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (abs(dragOffsetX) > 120f) {
                                onDismiss()
                            } else {
                                dragOffsetX = 0f
                            }
                        },
                        onDragCancel = { dragOffsetX = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetX += dragAmount
                        }
                    )
                },
            shape = RoundedCornerShape(tokens.cornerRadius),
            color = tokens.background,
            border = BorderStroke(tokens.borderWidth, tokens.border),
            shadowElevation = GlobalTokens.Elevation.Shadow16
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.MediumLarge)
            ) {
                FluentIcon(
                    resId = if (current.isWarning) FluentIcons.WarningFilled else FluentIcons.CheckmarkCircleFilled,
                    tint = if (current.isWarning) alias.statusWarningFg else alias.statusSuccessFg,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = current.message,
                    color = tokens.foreground,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (current.actionLabel != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(GlobalTokens.CornerRadius.Large))
                            .clickable(role = Role.Button, onClick = onDismiss)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = current.actionLabel,
                            color = tokens.actionColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * PillButton resmi Fluent 2 Android dengan sudut membulat penuh, ControlTokens,
 * serta semantik aksesibilitas (Role.Tab / selected / stateDescription).
 */
@Composable
fun FluentPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null
) {
    val tokens = FluentTheme.controls.pill
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val bg = if (selected) tokens.selectedBg else tokens.unselectedBg
    val fg = if (selected) tokens.selectedFg else tokens.unselectedFg
    val border = if (selected) tokens.selectedBorder else tokens.unselectedBorder

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics {
                this.role = Role.Tab
                this.selected = selected
                this.stateDescription = if (selected) "Aktif" else "Tidak aktif"
            }
            .clip(shape)
            .background(bg)
            .border(tokens.borderWidth, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = GlobalTokens.Spacing.Large + 2.dp, vertical = GlobalTokens.Spacing.Medium),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.Small)
        ) {
            if (leadingIcon != null) {
                FluentIcon(resId = leadingIcon, tint = fg, modifier = Modifier.size(15.dp))
            }
            Text(
                text = text,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * ListItem resmi ala Microsoft 365 / fluentui-android dengan slot ikon utama,
 * teks primer/sekunder/tersier rapi, dan slot trailing.
 */
@Composable
fun FluentListItem(
    primaryText: String,
    modifier: Modifier = Modifier,
    secondaryText: String? = null,
    tertiaryText: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val tokens = FluentTheme.controls.listItem
    FluentCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = GlobalTokens.Spacing.Large + 2.dp, vertical = GlobalTokens.Spacing.Large)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.Large)
        ) {
            if (leadingContent != null) {
                leadingContent()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(GlobalTokens.Spacing.XXSmall)
            ) {
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!secondaryText.isNullOrBlank()) {
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!tertiaryText.isNullOrBlank()) {
                    Text(
                        text = tertiaryText,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}
