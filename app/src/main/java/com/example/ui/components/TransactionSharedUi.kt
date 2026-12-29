package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme

data class TxSubTabSpec<T>(
    val key: T,
    val label: String,
    val badgeCount: Int? = null,
    @DrawableRes val iconRes: Int? = null
)

data class TxKpiCardSpec(
    val title: String,
    val value: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val iconTint: Color,
    val iconBg: Color,
    val subtitleDotColor: Color? = null,
    val isActive: Boolean = false,
    val testTag: String? = null,
    val onClick: (() -> Unit)? = null
)

/**
 * Fluent 2 Pivot / Segmented Control identik dengan bilah tab Master
 * ("Barang | Pelanggan | Pemasok | Karyawan").
 */
@Composable
fun <T> TransactionSubTabBar(
    tabs: List<TxSubTabSpec<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (colors.isDark) colors.cardBackground.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        tabs.forEach { tab ->
            val isSelected = tab.key == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        this.role = Role.Tab
                        this.selected = isSelected
                        this.stateDescription = if (isSelected) "Aktif" else "Tidak aktif"
                    }
                    .clip(RoundedCornerShape(7.dp))
                    .clickable { onSelect(tab.key) }
                    .testTag("${tagPrefix}_tab_${tab.key.toString().lowercase()}"),
                shape = RoundedCornerShape(7.dp),
                color = if (isSelected) colors.cardBackground else Color.Transparent,
                border = if (isSelected) BorderStroke(0.75.dp, colors.cardBorder) else null,
                shadowElevation = if (isSelected) 1.dp else 0.dp
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(vertical = 6.dp, horizontal = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val fgColor = if (isSelected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                    val badgeValue = tab.badgeCount?.takeIf { it > 0 }
                    val badgeText = badgeValue?.let { if (it > 99) "99+" else it.toString() }
                    val badgeBg = if (isSelected) {
                        colors.navPillActiveBg
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    }
                    if (tab.iconRes != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FluentIcon(
                                resId = tab.iconRes,
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = fgColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (badgeText != null) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = fgColor,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(badgeBg)
                                            .padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = fgColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (badgeText != null) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = fgColor,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgeBg)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Baris geser horizontal 4 kartu KPI menggunakan komponen [FluentKpiQuickCard]
 * identik dengan halaman Katalog & Master (lebar kompak 136.dp, permukaan netral,
 * ikon berwarna lembut, nilai utama tegas, titik indikator, serta filter cepat aktif).
 */
@Composable
fun HorizontalKpiStrip(
    cards: List<TxKpiCardSpec>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cards.forEach { card ->
            FluentKpiQuickCard(
                title = card.title,
                value = card.value,
                subtitle = card.subtitle,
                iconRes = card.iconRes,
                iconTint = card.iconTint,
                iconBg = card.iconBg,
                subtitleDotColor = card.subtitleDotColor,
                isActive = card.isActive,
                onClick = card.onClick,
                modifier = Modifier
                    .width(136.dp)
                    .then(if (card.testTag != null) Modifier.testTag(card.testTag) else Modifier)
            )
        }
    }
}

/**
 * Indikator multi-pilih netral khas Master (bulatan centang biru kecil di kiri hanya saat terpilih).
 */
@Composable
fun SelectionCheckDot(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(FluentBlue),
        contentAlignment = Alignment.Center
    ) {
        FluentIcon(
            resId = FluentIcons.Checkmark,
            contentDescription = "Terpilih",
            tint = Color.White,
            modifier = Modifier.size(11.dp)
        )
    }
}
