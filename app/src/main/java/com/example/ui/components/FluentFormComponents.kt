package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
                    .size(48.dp)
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
 * Kartu KPI bergaya dashboard Beranda (permukaan kartu netral, ikon berwarna lembut,
 * nilai utama tegas) untuk strip horizontal di Katalog & Master.
 * Saat dipakai sebagai filter cepat aktif, hanya menampilkan garis aksen tipis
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
    val shape = RoundedCornerShape(12.dp)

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
                    .padding(horizontal = 13.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = alias.neutralForeground2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentIcon(
                            resId = iconRes,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = alias.neutralForeground1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(alias.brandBackground1)
                        )
                        Text(
                            text = "Filter aktif",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.brandForeground1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        if (subtitleDotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(subtitleDotColor)
                            )
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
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
                        .height(3.dp)
                        .background(alias.brandBackground1)
                )
            }
        }
    }
}

/**
 * Kontrol segmented pill kompak untuk drawer filter bawah.
 * Tetap mempertahankan target sentuh aman 48.dp secara eksternal dengan visual ramping.
 */
@Composable
fun FluentCompactSegmentedRow(
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(9.dp),
        color = if (alias.isDark) alias.neutralBackground3.copy(alpha = 0.85f) else alias.neutralForeground1.copy(alpha = 0.055f),
        border = BorderStroke(
            width = if (alias.isHighContrast) GlobalTokens.StrokeWidth.Thick else GlobalTokens.StrokeWidth.Thin,
            color = alias.neutralStroke2
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { opt ->
                val isSelected = opt == selectedOption
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (isSelected) {
                                if (alias.isHighContrast) alias.brandBackground1 else alias.neutralBackground1
                            } else Color.Transparent
                        )
                        .border(
                            width = if (isSelected && !alias.isHighContrast) 0.75.dp else 0.dp,
                            color = if (isSelected && !alias.isHighContrast) alias.neutralStroke1 else Color.Transparent,
                            shape = RoundedCornerShape(7.dp)
                        )
                        .clickable { onSelect(opt) }
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            stateDescription = if (isSelected) "Dipilih" else "Tidak dipilih"
                        }
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) {
                            if (alias.isHighContrast) alias.brandForegroundOnBrand else alias.brandForeground1
                        } else alias.neutralForeground2,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
            .size(48.dp)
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
            .height(48.dp)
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
        modifier = modifier,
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
