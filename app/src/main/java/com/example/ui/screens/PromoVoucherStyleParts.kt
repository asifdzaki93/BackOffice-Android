package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.theme.FluentTheme

/**
 * Header huruf kapital di dalam kartu grup, mengikuti gaya SettingsScreen.
 */
@Composable
internal fun PromoSectionHeaderLabel(
    text: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Kotak ikon membulat di sisi kiri setiap baris, mengikuti gaya SettingsRowTile.
 */
@Composable
internal fun PromoIconBox(
    @DrawableRes iconRes: Int,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = FluentTheme.colors.inputBackground,
    boxSize: Dp = 32.dp,
    iconSize: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        FluentIcon(
            resId = iconRes,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Mini-tab bar berikon identik dengan SettingsMiniTabBar di halaman Pengaturan.
 */
@Composable
internal fun PromoMiniTabBar(
    tabs: List<PromoVoucherTab>,
    selectedTab: PromoVoucherTab,
    onSelect: (PromoVoucherTab) -> Unit,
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
        tabs.forEach { tab ->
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
                    .testTag("promo_tab_${tab.name.lowercase()}"),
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

/**
 * Pemilih segmen internal di dalam kartu, identik dengan kontrol Tema di halaman Pengaturan.
 */
@Composable
internal fun <T> PromoInnerSegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelProvider: (T) -> String,
    testTagProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.inputBackground)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(option) }
                    .testTag(testTagProvider(option)),
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) {
                    if (alias.isHighContrast) alias.brandBackground1 else colors.cardBackground
                } else {
                    Color.Transparent
                },
                border = if (isSelected) {
                    BorderStroke(1.dp, colors.accentBlue.copy(alpha = if (alias.isHighContrast) 1f else 0.6f))
                } else null
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = labelProvider(option),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) {
                            if (alias.isHighContrast) alias.brandForegroundOnBrand else colors.accentBlue
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Kartu ringkasan KPI bergaya kartu grup Pengaturan (dipindah ke dalam konten, bukan strip atas).
 */
@Composable
internal fun PromoSummaryCard(
    activePromos: Int,
    totalPromos: Int,
    activeVouchers: Int,
    totalVouchers: Int,
    promoEnabled: Boolean,
    pointsEnabled: Boolean,
    onClickPromos: () -> Unit,
    onClickVouchers: () -> Unit,
    onClickStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val statusText = when {
        promoEnabled && pointsEnabled -> "Promo & Poin"
        promoEnabled -> "Promo On"
        pointsEnabled -> "Poin On"
        else -> "Nonaktif"
    }
    val statusColor = if (promoEnabled || pointsEnabled) colors.emeraldText else colors.amberText
    val statusBg = if (promoEnabled || pointsEnabled) colors.emeraldBg else colors.amberBg

    FluentCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("promo_kpi_strip"),
        contentPadding = PaddingValues(0.dp)
    ) {
        PromoSectionHeaderLabel(text = "RINGKASAN PROMOSI")
        HorizontalDivider(color = colors.dividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryMetricCell(
                iconRes = FluentIcons.Tag,
                iconTint = colors.accentBlue,
                iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                label = "Promo Aktif",
                value = if (totalPromos > 0) "$activePromos/$totalPromos" else "$activePromos",
                valueColor = colors.accentBlue,
                onClick = onClickPromos,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(30.dp)
                    .background(colors.dividerColor)
            )
            SummaryMetricCell(
                iconRes = FluentIcons.Money,
                iconTint = colors.emeraldText,
                iconBg = colors.emeraldBg,
                label = "Voucher Aktif",
                value = if (totalVouchers > 0) "$activeVouchers/$totalVouchers" else "$activeVouchers",
                valueColor = colors.emeraldText,
                onClick = onClickVouchers,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(30.dp)
                    .background(colors.dividerColor)
            )
            SummaryMetricCell(
                iconRes = FluentIcons.Settings,
                iconTint = statusColor,
                iconBg = statusBg,
                label = "Aturan Global",
                value = statusText,
                valueColor = statusColor,
                onClick = onClickStatus,
                modifier = Modifier.weight(1.15f)
            )
        }
    }
}

@Composable
private fun SummaryMetricCell(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    label: String,
    value: String,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PromoIconBox(
            iconRes = iconRes,
            tint = iconTint,
            containerColor = iconBg,
            boxSize = 30.dp,
            iconSize = 15.dp
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
