package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BackdropSurface
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentBlueDark
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.tokens.GlobalTokens

@Composable
fun FluentBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val alias = FluentTheme.alias
    val mode = FluentTheme.colors.surfaceMode

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (alias.isHighContrast) {
                    // Kontras Tinggi: latar solid murni tanpa efek gradien/transparansi
                    drawRect(alias.neutralBackground2)
                } else if (mode == BackdropSurface.MICA) {
                    val colors = listOf(
                        alias.neutralBackgroundMicaStart,
                        alias.neutralBackgroundMicaMid,
                        alias.neutralBackgroundMicaEnd
                    )
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = colors,
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                } else {
                    drawRect(alias.neutralBackground2)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                alias.brandBackground1.copy(alpha = if (alias.isDark) 0.24f else 0.15f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.12f, size.height * 0.10f),
                            radius = size.maxDimension * 0.56f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                alias.brandTeal.copy(alpha = if (alias.isDark) 0.16f else 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.82f),
                            radius = size.maxDimension * 0.58f
                        )
                    )
                }
            },
        content = content
    )
}

@Composable
fun FluentLogoBadge(
    size: Dp = 32.dp,
    cornerRadius: Dp = 8.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(FluentBlue, FluentBlueDark),
                    start = Offset.Zero,
                    end = Offset(0f, 100f)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        FluentIcon(
            resId = FluentIcons.GridFilled,
            tint = Color.White,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun FluentPersonaAvatar(
    initials: String,
    size: Dp = 34.dp,
    showPresence: Boolean = true
) {
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(FluentBlue, Color(0xFF0EA5E9))))
                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (showPresence) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(size * 0.34f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(FluentEmerald)
            )
        }
    }
}

/**
 * Kartu khas Fluent 2 / WinUI 3 dengan sudut tegas 12.dp, garis tepi dual-elevation,
 * dan bayangan lembut.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FluentCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = FluentTheme.controls.card.cornerRadius,
    borderColor: Color = FluentTheme.controls.card.border,
    backgroundColor: Color = FluentTheme.controls.card.background,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardTokens = FluentTheme.controls.card
    val alias = FluentTheme.alias
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier.then(
            if (onClick != null || onLongClick != null) {
                Modifier
                    .clip(shape)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = alias.brandBackground1.copy(alpha = 0.14f)),
                        role = Role.Button,
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick
                    )
            } else {
                Modifier
            }
        ),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(cardTokens.borderWidth, borderColor),
        shadowElevation = cardTokens.elevation,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun StatusBadge(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .border(0.75.dp, textColor.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * TextBox asli WinUI 3 / Fluent 2 dengan garis fokus biru 2.dp di bagian bawah kotak.
 */
@Composable
fun FluentTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val tokens = FluentTheme.controls.textBox
    val alias = FluentTheme.alias
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val bottomBarColor by animateColorAsState(
        targetValue = if (isFocused) tokens.focusIndicator else tokens.unfocusedIndicator,
        animationSpec = tween(150),
        label = "focusBar"
    )
    val bottomBarHeight = if (isFocused) 2.dp else 1.dp
    val shape = RoundedCornerShape(tokens.cornerRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.height)
            .clip(shape)
            .background(if (isFocused) tokens.focusedBackground else tokens.background)
            .border(tokens.borderWidth, tokens.border, shape)
            .drawWithContent {
                drawContent()
                val h = bottomBarHeight.toPx()
                drawRect(
                    color = bottomBarColor,
                    topLeft = Offset(0f, size.height - h),
                    size = androidx.compose.ui.geometry.Size(size.width, h)
                )
            }
            .padding(
                start = 12.dp,
                end = if (trailingContent != null) 0.dp else 12.dp,
                top = if (singleLine) 0.dp else 12.dp,
                bottom = if (singleLine) 0.dp else 12.dp
            ),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
        ) {
            if (leadingIcon != null) {
                FluentIcon(
                    resId = leadingIcon,
                    tint = if (isFocused) alias.brandForeground1 else alias.neutralForeground2,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    interactionSource = interactionSource,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(alias.brandForeground1),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}

@Composable
fun FluentSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    FluentTextBox(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        leadingIcon = FluentIcons.Search,
        trailingContent = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Hapus pencarian",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else null,
        modifier = modifier
    )
}

@Composable
fun FluentFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = FluentTheme.controls.pill
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(tokens.chipHeight)
            .semantics {
                this.role = Role.Tab
                this.selected = selected
                this.stateDescription = if (selected) "Aktif" else "Tidak aktif"
            }
            .clip(shape)
            .background(if (selected) tokens.selectedBg else tokens.unselectedBg)
            .border(
                width = tokens.borderWidth,
                color = if (selected) tokens.selectedBorder else tokens.unselectedBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) tokens.selectedFg else tokens.unselectedFg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * ComboBox khas Fluent 2 dengan ikon chevron down resmi Fluent.
 */
@Composable
fun FluentDropdownChip(
    selectedLabel: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isHighlighted: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val textBoxTokens = FluentTheme.controls.textBox
    val shape = RoundedCornerShape(textBoxTokens.cornerRadius)
    val activeBg = if (isHighlighted && !alias.isHighContrast) {
        alias.brandBackground2.copy(alpha = 0.42f)
    } else {
        colors.cardBackground
    }
    val activeBorder = if (isHighlighted) {
        alias.brandForeground1.copy(alpha = if (alias.isHighContrast) 1f else 0.55f)
    } else {
        colors.cardBorder
    }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = textBoxTokens.height)
                .clip(shape)
                .background(activeBg)
                .border(
                    width = if (isHighlighted || alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else alias.strokeWidthDefault,
                    color = activeBorder,
                    shape = shape
                )
                .drawWithContent {
                    drawContent()
                    if (!alias.isHighContrast && !isHighlighted) {
                        drawRect(
                            color = if (colors.isDark) Color(0x38FFFFFF) else Color(0x28000000),
                            topLeft = Offset(0f, size.height - 1.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())
                        )
                    }
                }
                .clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = selectedLabel,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    isHighlighted -> alias.brandForeground1
                    else -> MaterialTheme.colorScheme.onSurface
                },
                fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            FluentIcon(
                resId = FluentIcons.ChevronDown,
                tint = if (isHighlighted) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            options.forEach { option ->
                val isSelected = option == selectedLabel
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) FluentBlue else Color.Transparent)
                            )
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) colors.accentBlue else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

/**
 * ToggleSwitch asli Fluent 2 / WinUI 3 (40x20.dp visual pill di dalam touch target 48.dp).
 */
@Composable
fun FluentToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDesc: String? = null
) {
    val tokens = FluentTheme.controls.toggleSwitch
    val trackColor by animateColorAsState(
        targetValue = if (checked) tokens.checkedTrack else Color.Transparent,
        animationSpec = tween(160),
        label = "switchTrack"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) tokens.checkedTrack else tokens.uncheckedBorder,
        animationSpec = tween(160),
        label = "switchBorder"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 4.dp,
        animationSpec = tween(160),
        label = "switchThumb"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) tokens.checkedThumb else tokens.uncheckedThumb,
        animationSpec = tween(160),
        label = "switchThumbColor"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                stateDescription = if (checked) "Aktif" else "Nonaktif"
                if (contentDesc != null) contentDescription = contentDesc
            }
            .width(42.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.5.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(if (checked) 14.dp else 12.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

/**
 * Checkbox asli Fluent 2 (kotak sudut 4.dp dengan ikon checkmark resmi Fluent).
 */
@Composable
fun FluentCheckBox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDesc: String? = null
) {
    val alias = FluentTheme.alias
    val bgColor by animateColorAsState(
        targetValue = if (checked) alias.brandBackground1 else Color.Transparent,
        animationSpec = tween(120),
        label = "cbBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) alias.brandBackground1 else alias.neutralStroke1,
        animationSpec = tween(120),
        label = "cbBorder"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Checkbox
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                stateDescription = if (checked) "Dipilih" else "Belum dipilih"
                if (contentDesc != null) contentDescription = contentDesc
            }
            .size(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 20.dp),
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(bgColor)
                .border(1.5.dp, borderColor, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                FluentIcon(
                    resId = FluentIcons.Checkmark,
                    tint = alias.brandForegroundOnBrand,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun FluentToastBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        val isDark = FluentTheme.colors.isDark
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isDark) Color(0xFFF3F2F1) else Color(0xFF1F1F1F),
            border = BorderStroke(1.dp, if (isDark) Color(0x18000000) else Color(0x24FFFFFF)),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentIcon(
                    resId = FluentIcons.CheckmarkCircleFilled,
                    tint = if (isDark) FluentEmerald else Color(0xFF34D399),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = message.orEmpty(),
                    color = if (isDark) Color(0xFF171717) else Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
fun FluentEmptyState(
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FluentIcon(
            resId = FluentIcons.Search,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * AccentButton asli WinUI 3 / Fluent 2 dengan sudut 8.dp dan bevel bawah halus.
 */
@Composable
fun FluentPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
    containerColor: Color = FluentTheme.controls.button.primaryBg,
    contentColor: Color = FluentTheme.controls.button.primaryFg
) {
    val tokens = FluentTheme.controls.button
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val bevelColor = if (enabled) tokens.primaryBevel else Color.Transparent
    Surface(
        modifier = modifier
            .height(tokens.height)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .drawWithContent {
                drawContent()
                if (enabled && bevelColor != Color.Transparent) {
                    drawRect(
                        color = bevelColor,
                        topLeft = Offset(0f, size.height - 2.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())
                    )
                }
            },
        shape = shape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.4f),
        border = BorderStroke(tokens.borderWidth, if (enabled) tokens.primaryBorder else Color.Transparent),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                FluentIcon(resId = leadingIcon, tint = contentColor, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Standard Button asli WinUI 3 / Fluent 2 dengan border bevel bawah.
 */
@Composable
fun FluentSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null
) {
    val tokens = FluentTheme.controls.button
    val alias = FluentTheme.alias
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val contentColor = if (enabled) tokens.secondaryFg else tokens.secondaryFg.copy(alpha = 0.42f)
    Surface(
        modifier = modifier
            .height(tokens.height)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .drawWithContent {
                drawContent()
                if (enabled && !alias.isHighContrast) {
                    drawRect(
                        color = if (alias.isDark) Color(0x38FFFFFF) else Color(0x28000000),
                        topLeft = Offset(0f, size.height - 1.5.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, 1.5.dp.toPx())
                    )
                }
            },
        shape = shape,
        color = if (enabled) tokens.secondaryBg else tokens.secondaryBg.copy(alpha = 0.55f),
        border = BorderStroke(
            tokens.borderWidth,
            if (enabled) tokens.secondaryBorder else tokens.secondaryBorder.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                FluentIcon(
                    resId = leadingIcon,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun FluentSheetHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
        )
    }
}
