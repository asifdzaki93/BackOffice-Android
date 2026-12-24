package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.tokens.GlobalTokens

enum class InfoBarSeverity { INFO, SUCCESS, WARNING, ERROR }

/**
 * InfoBar inline ala WinUI 3 BackOffice untuk validasi form, peringatan harga di bawah modal,
 * atau notifikasi status langsung di dalam modal/sheet.
 */
@Composable
fun FluentInfoBar(
    message: String,
    severity: InfoBarSeverity,
    modifier: Modifier = Modifier,
    title: String? = null,
    onDismiss: (() -> Unit)? = null
) {
    val alias = FluentTheme.alias
    val (bg, fg, border, icon) = when (severity) {
        InfoBarSeverity.ERROR -> Quad(alias.statusDangerBg, alias.statusDangerFg, alias.statusDangerBorder, FluentIcons.ErrorCircleFilled)
        InfoBarSeverity.WARNING -> Quad(alias.statusWarningBg, alias.statusWarningFg, alias.statusWarningFg.copy(alpha = 0.4f), FluentIcons.WarningFilled)
        InfoBarSeverity.SUCCESS -> Quad(alias.statusSuccessBg, alias.statusSuccessFg, alias.statusSuccessBorder, FluentIcons.CheckmarkCircleFilled)
        InfoBarSeverity.INFO -> Quad(alias.brandBackground2.copy(alpha = if (alias.isHighContrast) 1f else 0.55f), alias.brandForeground1, alias.brandForeground1.copy(alpha = 0.35f), FluentIcons.InfoFilled)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
        color = bg,
        border = BorderStroke(if (alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else GlobalTokens.StrokeWidth.Thin, border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = if (onDismiss != null) 2.dp else 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FluentIcon(resId = icon, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (alias.isHighContrast) alias.neutralForeground1 else fg
                )
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Tutup pemberitahuan",
                        tint = fg,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

/**
 * Panel pengelompokan field form lembut (adaptasi CardSubtleBrush dari repo BackOffice).
 * Tetap menggunakan palet biru & netral Fluent 2 aktif serta patuh Kontras Tinggi.
 */
@Composable
fun FluentFormSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val alias = FluentTheme.alias
    val subtleBg = if (alias.isHighContrast) {
        alias.neutralBackground1
    } else if (alias.isDark) {
        alias.neutralBackground3.copy(alpha = 0.72f)
    } else {
        alias.neutralForeground1.copy(alpha = 0.035f)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = subtleBg,
        border = BorderStroke(
            width = if (alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else GlobalTokens.StrokeWidth.Thin,
            color = alias.neutralStroke1.copy(alpha = if (alias.isHighContrast) 1f else 0.7f)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = alias.neutralForeground2,
                    letterSpacing = 0.4.sp
                )
            }
            content()
        }
    }
}

@Composable
fun FluentFieldLabel(
    text: String,
    required: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = FluentTheme.alias.neutralForeground2
        )
        if (required) {
            Text(
                text = " *",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = FluentTheme.alias.statusDangerFg
            )
        }
    }
}

/**
 * Input kode dengan tombol generator [Auto] khas form BackOffice.
 */
@Composable
fun FluentCodeFieldWithAuto(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onGenerateAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FluentFieldLabel(text = label, required = true)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentTextBox(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                modifier = Modifier.weight(1f)
            )
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(FluentTheme.controls.button.height)
                    .clip(RoundedCornerShape(GlobalTokens.CornerRadius.Large))
                    .clickable(role = Role.Button, onClick = onGenerateAuto)
                    .semantics { contentDescription = "Buat kode otomatis" },
                shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
                color = FluentTheme.alias.brandBackground2.copy(alpha = if (FluentTheme.alias.isHighContrast) 1f else 0.72f),
                border = BorderStroke(FluentTheme.alias.strokeWidthDefault, FluentTheme.alias.brandForeground1.copy(alpha = 0.35f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FluentIcon(
                        resId = FluentIcons.ArrowReset,
                        tint = FluentTheme.alias.brandForeground1,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FluentPhotoPlaceholder(
    label: String = "Foto",
    @DrawableRes iconRes: Int = FluentIcons.Image,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier.size(72.dp),
        shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
        color = alias.neutralBackground1,
        border = BorderStroke(alias.strokeWidthDefault, alias.neutralStroke1)
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FluentIcon(
                resId = iconRes,
                tint = alias.neutralForeground2.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = alias.neutralForeground2.copy(alpha = 0.75f),
                maxLines = 1
            )
        }
    }
}

/**
 * Baris selektif berbasis checkbox untuk BulkAttributes, CustomerBulkOptions, dan Komisi.
 */
@Composable
fun FluentCheckboxGatedRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    control: @Composable (enabled: Boolean) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .width(128.dp)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FluentCheckBox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                contentDesc = "Ubah $label"
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                color = if (checked) FluentTheme.alias.neutralForeground1 else FluentTheme.alias.neutralForeground2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .alpha(if (checked) 1f else 0.45f)
        ) {
            control(checked)
        }
    }
}

/**
 * Kartu KPI ringkas bergaya dashboard Beranda (permukaan kartu netral, ikon berwarna lembut,
 * nilai utama tegas) untuk strip horizontal di Katalog & Master.
 * Saat dipakai sebagai filter cepat aktif, hanya menampilkan garis aksen tipis 2.5.dp
 * dan indikator kecil — tidak berubah menjadi tombol biru penuh.
 */
@Composable
fun FluentKpiQuickCard(
    title: String,
    value: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    subtitleDotColor: Color? = null,
    isActive: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    val borderColor = if (isActive && alias.isHighContrast) alias.brandForeground1 else FluentTheme.controls.card.border
    val shape = RoundedCornerShape(10.dp)

    Surface(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .semantics {
                            role = Role.Button
                            selected = isActive
                            stateDescription = if (isActive) "Filter aktif" else "Ketuk untuk filter"
                        }
                        .clip(shape)
                        .clickable(onClick = onClick)
                } else Modifier
            ),
        shape = shape,
        color = FluentTheme.controls.card.background,
        border = BorderStroke(
            width = if (isActive && alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else FluentTheme.controls.card.borderWidth,
            color = borderColor
        ),
        shadowElevation = FluentTheme.controls.card.elevation,
        tonalElevation = 0.dp
    ) {
        Box {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentIcon(
                            resId = iconRes,
                            tint = iconTint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = alias.neutralForeground1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(alias.brandBackground1)
                        )
                        Text(
                            text = "Filter aktif",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.brandForeground1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        if (subtitleDotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(subtitleDotColor)
                            )
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            color = alias.neutralForeground2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(alias.brandBackground1)
                )
            }
        }
    }
}

/**
 * Avatar/ikon pemicu multi-pilih kontekstual di sisi kiri kartu Master.
 * Menjaga ikon asli tetap utuh; saat terpilih, menampilkan bulatan centang kecil (18.dp)
 * di sebelah kiri ikon dengan animasi halus dan area sentuh minimal 48.dp.
 */
@Composable
fun FluentSelectableAvatar(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    isSelected: Boolean,
    isSelectionMode: Boolean = false,
    contentDesc: String,
    onToggleSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggleSelect)
            .semantics {
                role = Role.Checkbox
                selected = isSelected
                contentDescription = contentDesc
                stateDescription = if (isSelected) "Dipilih" else "Tidak dipilih"
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AnimatedVisibility(
            visible = isSelected,
            enter = fadeIn(animationSpec = tween(160)) + expandHorizontally(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(140)) + shrinkHorizontally(animationSpec = tween(160))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(alias.brandBackground1),
                    contentAlignment = Alignment.Center
                ) {
                    FluentIcon(
                        resId = FluentIcons.Checkmark,
                        tint = alias.brandForegroundOnBrand,
                        modifier = Modifier.size(11.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            FluentIcon(
                resId = iconRes,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Bilah header kontekstual saat mode multi-pilih aktif di tab Master.
 */
@Composable
fun FluentSelectionHeaderBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onViewSelected: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (alias.isHighContrast) alias.neutralBackground1 else alias.brandBackground2.copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else GlobalTokens.StrokeWidth.Thin,
            color = alias.brandForeground1.copy(alpha = if (alias.isHighContrast) 1f else 0.35f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                        .clip(CircleShape)
                        .background(alias.brandBackground1)
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = selectedCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForegroundOnBrand,
                        maxLines = 1
                    )
                }
                Text(
                    text = "dipilih",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = alias.neutralForeground1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onViewSelected != null) {
                    TextButton(
                        onClick = onViewSelected,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("selection_view_selected_button")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.Eye,
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Lihat",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.brandForeground1,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                TextButton(
                    onClick = onToggleSelectAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (allVisibleSelected) "Batal Semua" else "Pilih Semua",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = alias.brandForeground1,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                IconButton(onClick = onClearSelection) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Keluar mode pilih",
                        tint = alias.neutralForeground1,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Hasil partisi daftar multi-pilih agar kartu terpilih berkumpul di atas
 * tanpa mengubah urutan sortir asli di dalam masing-masing kelompok.
 */
data class SelectedPartition<T>(
    val selected: List<T>,
    val unselected: List<T>
)

fun <T> List<T>.partitionSelectedFirst(
    selectedIds: Set<String>,
    idSelector: (T) -> String
): SelectedPartition<T> {
    if (selectedIds.isEmpty()) return SelectedPartition(emptyList(), this)
    val (sel, unsel) = partition { idSelector(it) in selectedIds }
    return SelectedPartition(sel, unsel)
}

@Composable
fun fluentSelectableCardBorder(isSelected: Boolean): Color {
    val alias = FluentTheme.alias
    return if (isSelected) {
        if (alias.isHighContrast) alias.brandForeground1 else alias.brandBackground1.copy(alpha = 0.85f)
    } else {
        FluentTheme.controls.card.border
    }
}

@Composable
fun fluentSelectableCardBackground(isSelected: Boolean): Color {
    return FluentTheme.controls.card.background
}

/**
 * Pembatas bagian ringkas bergaya Fluent 2 untuk memisahkan kelompok kartu "Terpilih"
 * di bagian atas daftar dari kartu "Lainnya" di bawahnya.
 */
@Composable
fun FluentSelectionGroupHeader(
    title: String,
    count: Int,
    isSelectedGroup: Boolean,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    val colors = FluentTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (isSelectedGroup) 2.dp else 4.dp, bottom = 0.dp)
            .testTag(if (isSelectedGroup) "selection_group_selected" else "selection_group_others"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isSelectedGroup) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(alias.brandBackground1)
            )
        }
        Text(
            text = "$title ($count)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isSelectedGroup) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = if (isSelectedGroup) alias.brandForeground1.copy(alpha = 0.25f) else colors.dividerColor
        )
    }
}

/**
 * Header pencarian, tombol filter, dan bilah mode pilih kontekstual yang didesain khusus
 * untuk `stickyHeader` di dalam `LazyColumn` full-bleed (Master, Penjualan, Pembelian).
 * Menggunakan latar permukaan padat Fluent 2 + garis pemisah tipis di bawah agar kartu
 * yang di-scroll di belakangnya tidak tembus pandang.
 */
@Composable
fun FluentStickySearchHeader(
    searchValue: String,
    onSearchChange: (String) -> Unit,
    searchPlaceholder: String,
    activeFilterCount: Int,
    onOpenFilterDrawer: () -> Unit,
    isSelectionMode: Boolean,
    selectedCount: Int,
    allVisibleSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onViewSelected: (() -> Unit)? = null,
    countSubtitle: String? = null,
    onScanBarcode: (() -> Unit)? = null,
    scanButtonTestTag: String? = null,
    searchTestTag: String? = null,
    filterButtonTestTag: String? = null,
    selectionHeaderTestTag: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    horizontalPadding: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentSearchField(
                    value = searchValue,
                    onValueChange = onSearchChange,
                    placeholder = searchPlaceholder,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (searchTestTag != null) Modifier.testTag(searchTestTag) else Modifier)
                )
                if (onScanBarcode != null) {
                    FluentCompactIconButton(
                        iconRes = FluentIcons.BarcodeScanner,
                        contentDesc = "Pindai barcode",
                        onClick = onScanBarcode,
                        modifier = if (scanButtonTestTag != null) Modifier.testTag(scanButtonTestTag) else Modifier
                    )
                }
                FluentAdvancedFilterButton(
                    activeCount = activeFilterCount,
                    onClick = onOpenFilterDrawer,
                    modifier = if (filterButtonTestTag != null) Modifier.testTag(filterButtonTestTag) else Modifier
                )
                trailingAction?.invoke()
            }

            AnimatedVisibility(visible = isSelectionMode) {
                FluentSelectionHeaderBar(
                    selectedCount = selectedCount,
                    allVisibleSelected = allVisibleSelected,
                    onToggleSelectAll = onToggleSelectAll,
                    onClearSelection = onClearSelection,
                    onViewSelected = onViewSelected,
                    modifier = if (selectionHeaderTestTag != null) Modifier.testTag(selectionHeaderTestTag) else Modifier
                )
            }

            if (!isSelectionMode && !countSubtitle.isNullOrBlank()) {
                Text(
                    text = countSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(
            thickness = 0.75.dp,
            color = colors.dividerColor.copy(alpha = 0.75f)
        )
    }
}

/**
 * Helper LazyListScope standar untuk seluruh daftar kartu multi-pilih.
 * Kartu yang terpilih diambil dari [allItems] sehingga SELALU tetap berkumpul di blok
 * "Terpilih" paling atas meskipun pengguna mengetik pencarian atau mengganti filter,
 * sementara hasil pencarian/filter yang belum dipilih tampil di bawah blok "Lainnya"
 * tanpa duplikasi.
 */
fun <T> LazyListScope.selectableGroupedItems(
    allItems: List<T>,
    filteredItems: List<T>,
    selectedIds: Set<String>,
    idSelector: (T) -> String,
    keyPrefix: String = "",
    emptyMessage: String = "Tidak ada data ditemukan.",
    emptyFilteredHint: String = "Tidak ada data lain yang cocok dengan pencarian/filter.",
    horizontalPadding: Dp = 14.dp,
    itemContent: @Composable LazyItemScope.(item: T, isSelected: Boolean) -> Unit
) {
    val selectedList: List<T> = if (selectedIds.isEmpty()) {
        emptyList()
    } else {
        val seen = HashSet<String>(selectedIds.size)
        buildList {
            for (item in filteredItems) {
                val id = idSelector(item)
                if (id in selectedIds && seen.add(id)) add(item)
            }
            for (item in allItems) {
                val id = idSelector(item)
                if (id in selectedIds && seen.add(id)) add(item)
            }
        }
    }

    val selectedIdSet = if (selectedList.isEmpty()) {
        emptySet()
    } else {
        selectedList.mapTo(HashSet(selectedList.size)) { idSelector(it) }
    }
    val unselectedList: List<T> = if (selectedIdSet.isEmpty()) {
        filteredItems
    } else {
        filteredItems.filter { idSelector(it) !in selectedIdSet }
    }

    if (selectedList.isEmpty() && unselectedList.isEmpty()) {
        item(key = "${keyPrefix}_empty") {
            Box(modifier = Modifier.padding(horizontal = horizontalPadding)) {
                FluentEmptyState(emptyMessage)
            }
        }
        return
    }

    if (selectedList.isNotEmpty()) {
        item(key = "${keyPrefix}_selected_group_header") {
            FluentSelectionGroupHeader(
                title = "Terpilih",
                count = selectedList.size,
                isSelectedGroup = true,
                modifier = Modifier
                    .padding(horizontal = horizontalPadding)
                    .animateItem()
            )
        }
        items(
            items = selectedList,
            key = { "$keyPrefix${idSelector(it)}" }
        ) { item ->
            itemContent(item, true)
        }
    }

    if (selectedList.isNotEmpty()) {
        item(key = "${keyPrefix}_unselected_group_header") {
            FluentSelectionGroupHeader(
                title = "Lainnya",
                count = unselectedList.size,
                isSelectedGroup = false,
                modifier = Modifier
                    .padding(horizontal = horizontalPadding)
                    .animateItem()
            )
        }
        if (unselectedList.isEmpty()) {
            item(key = "${keyPrefix}_unselected_empty_hint") {
                Text(
                    text = emptyFilteredHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = 10.dp)
                        .animateItem()
                )
            }
        }
    }

    items(
        items = unselectedList,
        key = { "$keyPrefix${idSelector(it)}" }
    ) { item ->
        itemContent(item, false)
    }
}

/**
 * Chip filter ringkas & profesional untuk drawer filter bawah.
 * Tetap memenuhi target sentuh 48.dp lewat padding interaktif dengan visual pill 34.dp rapi.
 */
@Composable
fun FluentFilterChipGroup(
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { opt ->
            val isSelected = opt == selectedOption
            val bg = when {
                isSelected && alias.isHighContrast -> alias.brandBackground1
                isSelected -> alias.brandBackground2.copy(alpha = 0.78f)
                else -> alias.neutralBackground1
            }
            val fg = when {
                isSelected && alias.isHighContrast -> alias.brandForegroundOnBrand
                isSelected -> alias.brandForeground1
                else -> alias.neutralForeground2
            }
            val border = when {
                isSelected -> alias.brandForeground1.copy(alpha = if (alias.isHighContrast) 1f else 0.7f)
                else -> alias.neutralStroke1
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(FluentTheme.controls.pill.chipHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .border(
                        width = if (isSelected || alias.isHighContrast) 1.dp else 0.75.dp,
                        color = border,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelect(opt) }
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                        stateDescription = if (isSelected) "Dipilih" else "Tidak dipilih"
                    }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = opt,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Tombol ikon Reset Filter 48.dp untuk bilah filter datatable.
 */
@Composable
fun FluentFilterResetButton(
    hasActiveFilter: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(FluentTheme.controls.button.height)
            .clip(RoundedCornerShape(GlobalTokens.CornerRadius.Large))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Reset semua filter" },
        shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
        color = if (hasActiveFilter) alias.brandBackground2.copy(alpha = if (alias.isHighContrast) 1f else 0.7f) else alias.neutralBackground1,
        border = BorderStroke(
            alias.strokeWidthDefault,
            if (hasActiveFilter) alias.brandForeground1 else alias.neutralStroke1
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            FluentIcon(
                resId = FluentIcons.FilterDismiss,
                tint = if (hasActiveFilter) alias.brandForeground1 else alias.neutralForeground2,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Tombol pemicu Filter Drawer dengan badge angka jumlah filter aktif.
 */
@Composable
fun FluentAdvancedFilterButton(
    activeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Filter"
) {
    val alias = FluentTheme.alias
    val hasActive = activeCount > 0
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(FluentTheme.controls.button.height)
            .clip(RoundedCornerShape(GlobalTokens.CornerRadius.Large))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = if (hasActive) "$label ($activeCount aktif)" else label
            },
        shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
        color = if (hasActive) alias.brandBackground2.copy(alpha = if (alias.isHighContrast) 1f else 0.78f) else alias.neutralBackground1,
        border = BorderStroke(
            width = if (hasActive || alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else GlobalTokens.StrokeWidth.Thin,
            color = if (hasActive) alias.brandForeground1 else alias.neutralStroke1
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentIcon(
                resId = FluentIcons.Filter,
                tint = if (hasActive) alias.brandForeground1 else alias.neutralForeground1,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (hasActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (hasActive) alias.brandForeground1 else alias.neutralForeground1,
                maxLines = 1
            )
            if (hasActive) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(alias.brandBackground1),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForegroundOnBrand
                    )
                }
            }
        }
    }
}

/**
 * Tombol ikon kompak seragam dengan [FluentAdvancedFilterButton] (tinggi, radius, border,
 * permukaan, serta target sentuh minimal 48.dp) untuk pemicu Scan Barcode & aksi ringkas.
 */
@Composable
fun FluentCompactIconButton(
    @DrawableRes iconRes: Int,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    enabled: Boolean = true
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(FluentTheme.controls.button.height)
            .clip(RoundedCornerShape(GlobalTokens.CornerRadius.Large))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = contentDesc },
        shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
        color = if (isHighlighted) alias.brandBackground2.copy(alpha = if (alias.isHighContrast) 1f else 0.78f) else alias.neutralBackground1,
        border = BorderStroke(
            width = if (isHighlighted || alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else GlobalTokens.StrokeWidth.Thin,
            color = if (isHighlighted) alias.brandForeground1 else alias.neutralStroke1
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            FluentIcon(
                resId = iconRes,
                tint = when {
                    !enabled -> alias.neutralForeground2.copy(alpha = 0.45f)
                    isHighlighted -> alias.brandForeground1
                    else -> alias.neutralForeground1
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Bagian formulir opsional yang dapat dilipat agar form transaksi tetap ringkas & profesional.
 */
@Composable
fun FluentCollapsibleSection(
    title: String,
    summaryBadge: String? = null,
    subtitle: String? = null,
    badgeText: String? = null,
    toggleTestTag: String? = null,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val alias = FluentTheme.alias
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val resolvedBadge = badgeText?.takeIf { it.isNotBlank() } ?: summaryBadge?.takeIf { it.isNotBlank() }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
        color = alias.neutralBackground2,
        border = BorderStroke(GlobalTokens.StrokeWidth.Thin, alias.neutralStroke2)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .then(if (!toggleTestTag.isNullOrBlank()) Modifier.testTag(toggleTestTag) else Modifier)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.neutralForeground1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!resolvedBadge.isNullOrBlank()) {
                            StatusBadge(
                                text = resolvedBadge,
                                textColor = alias.brandForeground1,
                                backgroundColor = alias.brandBackground2.copy(alpha = 0.7f)
                            )
                        }
                    }
                    if (!subtitle.isNullOrBlank() && !expanded) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = alias.neutralForeground2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                FluentIcon(
                    resId = FluentIcons.ChevronDown,
                    tint = alias.neutralForeground2,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(if (expanded) 180f else 0f)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * Stepper jumlah copy barcode dengan target sentuh aman 48.dp.
 */
@Composable
fun FluentStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    min: Int = 1,
    max: Int = 500,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier.height(FluentTheme.controls.button.height),
        shape = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
        color = alias.neutralBackground1,
        border = BorderStroke(alias.strokeWidthDefault, alias.neutralStroke1)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { if (value > min) onValueChange(value - 1) },
                enabled = value > min
            ) {
                FluentIcon(
                    resId = FluentIcons.SubtractSmall,
                    contentDescription = "Kurangi",
                    tint = if (value > min) alias.neutralForeground1 else alias.neutralForeground2.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = alias.neutralForeground1
            )
            IconButton(
                onClick = { if (value < max) onValueChange(value + 1) },
                enabled = value < max
            ) {
                FluentIcon(
                    resId = FluentIcons.AddSmall,
                    contentDescription = "Tambah",
                    tint = if (value < max) alias.neutralForeground1 else alias.neutralForeground2.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
