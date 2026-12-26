package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.theme.FluentBluePrintAccent
import com.example.ui.theme.FluentLabelDivider
import com.example.ui.theme.FluentLabelInkMuted
import com.example.ui.theme.FluentLabelInkPrimary
import com.example.ui.theme.FluentLabelInkSecondary
import com.example.ui.theme.FluentLabelInkStrike
import com.example.ui.theme.FluentLabelPaperBorder
import com.example.ui.theme.FluentReceiptInk
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BarcodeLabelProfile
import com.example.data.formatMm
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme

enum class SettingsTab(val label: String, @DrawableRes val iconRes: Int) {
    APPEARANCE("Tampilan", FluentIcons.Layer),
    PRINTER("Printer & Label", FluentIcons.Print),
    SYSTEM("Aturan Toko", FluentIcons.Settings)
}

@Composable
fun SettingsMiniTabBar(
    selectedTab: SettingsTab,
    onSelect: (SettingsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val shape = RoundedCornerShape(10.dp)
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(44.dp)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                        stateDescription = if (isSelected) "Aktif" else "Tidak aktif"
                    }
                    .clip(shape)
                    .clickable { onSelect(tab) }
                    .testTag("settings_tab_${tab.name.lowercase()}"),
                shape = shape,
                color = if (isSelected) {
                    if (alias.isHighContrast) alias.brandBackground1 else colors.navPillActiveBg
                } else {
                    colors.cardBackground
                },
                border = BorderStroke(
                    width = if (isSelected || alias.isHighContrast) 1.5.dp else 1.dp,
                    color = if (isSelected) colors.accentBlue else colors.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val fg = if (isSelected) {
                        if (alias.isHighContrast) alias.brandForegroundOnBrand else colors.accentBlue
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FluentIcon(resId = tab.iconRes, tint = fg, modifier = Modifier.size(16.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsRowTile(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit
) {
    val colors = FluentTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.inputBackground),
                contentAlignment = Alignment.Center
            ) {
                FluentIcon(resId = iconRes, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(17.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

@Composable
fun SettingsAccordionCard(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = FluentTheme.colors
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "accordionChevron"
    )

    FluentCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.navPillActiveBg.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    FluentIcon(resId = iconRes, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!badgeText.isNullOrBlank()) {
                    StatusBadge(
                        text = badgeText,
                        textColor = colors.accentBlue,
                        backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f)
                    )
                }
                FluentIcon(
                    resId = FluentIcons.ChevronDown,
                    contentDescription = if (expanded) "Tutup bagian" else "Buka bagian",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(150)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(180))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = colors.dividerColor)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun LivePriceTagPreview(
    storeName: String,
    profile: BarcodeLabelProfile,
    modifier: Modifier = Modifier
) {
    val isPromo = profile.template == "pricetag_promo"
    val isCompact = profile.template == "pricetag_compact"
    val accent = if (isPromo) FluentRose else FluentBlue
    val displayStore = storeName.ifBlank { "TOKO SENTOSA MAKMUR" }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PRATINJAU LANGSUNG PRICE TAG",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${formatMm(profile.labelWidthMm)}×${formatMm(profile.labelHeightMm)} mm • ${profile.columns} kol",
                style = MaterialTheme.typography.labelSmall,
                color = FluentTheme.colors.accentBlue,
                fontWeight = FontWeight.SemiBold
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(if (isPromo) 1.5.dp else 1.dp, accent.copy(alpha = 0.7f)),
            shadowElevation = 1.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (profile.showStoreName) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(accent)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isPromo) "PROMO • $displayStore" else displayStore,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = if (isCompact) 7.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Kopi Kapal Api Special 165g",
                        color = FluentLabelInkPrimary,
                        style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Rp 18.500",
                            color = accent,
                            fontSize = if (isCompact) 18.sp else 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "/ PCS",
                            color = FluentLabelInkMuted,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                        if (isPromo) {
                            Text(
                                text = "Rp 21.000",
                                color = FluentLabelInkStrike,
                                style = MaterialTheme.typography.labelSmall,
                                textDecoration = TextDecoration.LineThrough,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                    if (profile.showWholesalePrice && !isCompact) {
                        Text(
                            text = "Grosir ≥ 6 pcs: Rp 17.500  •  ≥ 12 pcs: Rp 16.900",
                            color = FluentLabelInkSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (profile.showPlu || profile.showRackCode) {
                        HorizontalDivider(color = FluentLabelDivider, modifier = Modifier.padding(top = 3.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (profile.showPlu) "PLU BRG-0001 • 8992761136024" else "",
                                color = FluentLabelInkMuted,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (profile.showRackCode) {
                                val previewRack = com.example.data.api.MasterLookupStore.current.racks.allNames()
                                    .firstOrNull()?.takeIf { it.isNotBlank() }?.let { "RAK $it" } ?: "RAK"
                                Text(
                                    text = previewRack,
                                    color = FluentReceiptInk,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveBarcodeLabelPreview(
    profile: BarcodeLabelProfile,
    modifier: Modifier = Modifier
) {
    val topLabel = when (profile.labelTopInfo) {
        "alias" -> "KOPI KAPAL API"
        "nama" -> "Kopi Kapal Api Special 165g"
        "barcode2" -> "8992761136024"
        else -> ""
    }
    val codeText = if (profile.codeSource == "plu") "BRG-0001" else "8992761136024"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PRATINJAU LANGSUNG LABEL BARCODE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${formatMm(profile.labelWidthMm)}×${formatMm(profile.labelHeightMm)} mm • ${profile.columns} kol",
                style = MaterialTheme.typography.labelSmall,
                color = FluentTheme.colors.accentBlue,
                fontWeight = FontWeight.SemiBold
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, FluentLabelPaperBorder),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (profile.showName && topLabel.isNotBlank()) {
                    Text(
                        text = topLabel,
                        color = FluentLabelInkPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val priceLine = buildString {
                    if (profile.showPrice) append("Rp 18.500")
                    if (profile.showUnit) {
                        if (isNotEmpty()) append(" / ")
                        append("PCS")
                    }
                }
                if (priceLine.isNotBlank()) {
                    Text(
                        text = priceLine,
                        color = FluentBluePrintAccent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(34.dp)
                        .padding(vertical = 2.dp)
                ) {
                    val bars = intArrayOf(2, 1, 1, 2, 1, 3, 1, 1, 2, 1, 2, 2, 1, 1, 3, 1, 2, 1, 1, 2, 1, 2)
                    val total = bars.sum() + bars.size
                    val unitW = size.width / total
                    var x = 0f
                    bars.forEach { w ->
                        drawRect(
                            color = FluentLabelInkPrimary,
                            topLeft = Offset(x, 0f),
                            size = Size(w * unitW, size.height)
                        )
                        x += (w + 1) * unitW
                    }
                }
                if (profile.showPlu) {
                    Text(
                        text = codeText,
                        color = FluentLabelInkSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        }
    }
}

@Composable
fun DimensionGridEditor(
    profile: BarcodeLabelProfile,
    onUpdate: (BarcodeLabelProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FluentFieldLabel(text = "Dimensi & Jarak Kertas (mm)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericMmField(
                label = "Lebar (mm)",
                value = formatMm(profile.labelWidthMm),
                onValueChange = { raw ->
                    raw.toFloatOrNull()?.let { v ->
                        onUpdate(profile.copy(preset = "custom", labelWidthMm = v.coerceIn(15f, 210f)))
                    }
                },
                modifier = Modifier.weight(1f)
            )
            NumericMmField(
                label = "Tinggi (mm)",
                value = formatMm(profile.labelHeightMm),
                onValueChange = { raw ->
                    raw.toFloatOrNull()?.let { v ->
                        onUpdate(profile.copy(preset = "custom", labelHeightMm = v.coerceIn(10f, 297f)))
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericMmField(
                label = "Jumlah Kolom (1–6)",
                value = profile.columns.toString(),
                isDecimal = false,
                onValueChange = { raw ->
                    raw.toIntOrNull()?.let { v ->
                        onUpdate(profile.copy(preset = "custom", columns = v.coerceIn(1, 6)))
                    }
                },
                modifier = Modifier.weight(1f)
            )
            NumericMmField(
                label = "Gap Horizontal (mm)",
                value = formatMm(profile.horizontalGapMm),
                onValueChange = { raw ->
                    raw.toFloatOrNull()?.let { v ->
                        onUpdate(profile.copy(preset = "custom", horizontalGapMm = v.coerceIn(0f, 20f)))
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericMmField(
                label = "Margin Kiri (mm)",
                value = formatMm(profile.pageMarginLeftMm),
                onValueChange = { raw ->
                    raw.toFloatOrNull()?.let { v ->
                        onUpdate(profile.copy(preset = "custom", pageMarginLeftMm = v.coerceIn(0f, 30f)))
                    }
                },
                modifier = Modifier.weight(1f)
            )
            NumericMmField(
                label = "Margin Atas (mm)",
                value = formatMm(profile.pageMarginTopMm),
                onValueChange = { raw ->
                    raw.toFloatOrNull()?.let { v ->
                        onUpdate(profile.copy(preset = "custom", pageMarginTopMm = v.coerceIn(0f, 30f)))
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NumericMmField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isDecimal: Boolean = true
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        FluentTextBox(
            value = value,
            onValueChange = { text ->
                val filtered = if (isDecimal) {
                    text.filter { it.isDigit() || it == '.' }
                } else {
                    text.filter { it.isDigit() }
                }
                onValueChange(filtered)
            },
            placeholder = "0",
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number
            )
        )
    }
}

data class ElementToggleSpec(
    val label: String,
    val checked: Boolean,
    val onToggle: (Boolean) -> Unit
)

@Composable
fun ElementToggleGrid(
    title: String,
    items: List<ElementToggleSpec>,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FluentFieldLabel(text = title)
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { spec ->
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(shape)
                            .clickable(role = Role.Checkbox) { spec.onToggle(!spec.checked) },
                        shape = shape,
                        color = if (spec.checked) {
                            colors.navPillActiveBg.copy(alpha = if (alias.isHighContrast) 1f else 0.55f)
                        } else {
                            colors.inputBackground
                        },
                        border = BorderStroke(
                            width = if (spec.checked || alias.isHighContrast) 1.25.dp else 1.dp,
                            color = if (spec.checked) colors.accentBlue else colors.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (spec.checked) colors.accentBlue else Color.Transparent)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (spec.checked) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        shape = RoundedCornerShape(4.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (spec.checked) {
                                    FluentIcon(
                                        resId = FluentIcons.Checkmark,
                                        tint = alias.brandForegroundOnBrand,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Text(
                                text = spec.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (spec.checked) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (spec.checked) colors.accentBlue else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
