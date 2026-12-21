package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppPreferences
import com.example.data.MasterItemEntity
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentListItem
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentToggleSwitch
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BackdropSurface
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTealDark
import com.example.ui.theme.FluentTheme

@Composable
fun InventoryScreen(
    items: List<MasterItemEntity>,
    onSaveOpname: (Map<String, Int>) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    val stockDraft = remember(items) {
        mutableStateMapOf<String, String>().apply {
            items.forEach { put(it.id, it.stock.toString()) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            FluentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Stok Opname Cepat", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Inventori • Gudang Utama", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val parsed = stockDraft.mapNotNull { (id, txt) ->
                                    txt.toIntOrNull()?.let { id to it }
                                }.toMap()
                                onSaveOpname(parsed)
                            }
                            .testTag("save_opname_button"),
                        shape = RoundedCornerShape(8.dp),
                        color = FluentBlue
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FluentIcon(resId = FluentIcons.Save, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("Simpan", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        items(items, key = { it.id }) { item ->
            FluentCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Sistem: ${item.stock} pcs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        modifier = Modifier.width(72.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = colors.inputBackground,
                        border = BorderStroke(1.dp, colors.cardBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicTextField(
                                value = stockDraft[item.id] ?: item.stock.toString(),
                                onValueChange = { raw ->
                                    if (raw.all { it.isDigit() } && raw.length <= 5) {
                                        stockDraft[item.id] = raw
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(FluentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FinanceScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(FluentEmerald, FluentTealDark)))
                    .padding(18.dp)
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(resId = FluentIcons.Wallet, tint = Color(0xFFD1FAE5), modifier = Modifier.size(16.dp))
                        Text("SALDO KAS & BANK", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD1FAE5))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(FormatUtils.formatRupiah(142_650_000), style = MaterialTheme.typography.displaySmall, color = Color.White)
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pemasukan", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD1FAE5))
                            Text("+ Rp 48,2 Jt", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pengeluaran", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD1FAE5))
                            Text("- Rp 19,4 Jt", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            FluentCard {
                Text(
                    "MUTASI TERAKHIR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(10.dp))
                MutationRow("Setoran Penjualan Harian", "+ Rp 14.800.000", colors.emeraldText)
                HorizontalDivider(color = colors.dividerColor, modifier = Modifier.padding(vertical = 8.dp))
                MutationRow("Pembayaran PO #PO-2026-091", "- Rp 6.200.000", colors.roseText)
                HorizontalDivider(color = colors.dividerColor, modifier = Modifier.padding(vertical = 8.dp))
                MutationRow("Biaya Listrik & Internet Toko", "- Rp 1.450.000", colors.roseText)
            }
        }
    }
}

@Composable
private fun MutationRow(label: String, amount: String, amountColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Text(text = amount, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = amountColor)
    }
}

@Composable
fun ReportsScreen(
    selectedPeriod: String,
    onSelectPeriod: (String) -> Unit,
    onOpenPdfReports: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Bulan Ini", "Kuartal 4", "Tahun 2026").forEach { period ->
                    FluentPillButton(
                        text = period,
                        selected = selectedPeriod == period,
                        onClick = { onSelectPeriod(period) }
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FluentCard(modifier = Modifier.weight(1f)) {
                    Text("Laba Kotor", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Rp 32,4 Jt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.emeraldText)
                }
                FluentCard(modifier = Modifier.weight(1f)) {
                    Text("Margin Rata-rata", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("24,8%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                }
            }
        }

        item {
            FluentCard {
                Text("Produk Terlaris", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(10.dp))
                TopProductRow("1. Beras Pandan Wangi 5kg", "412 terjual")
                HorizontalDivider(color = colors.dividerColor, modifier = Modifier.padding(vertical = 8.dp))
                TopProductRow("2. Minyak Goreng 2L", "380 terjual")
                HorizontalDivider(color = colors.dividerColor, modifier = Modifier.padding(vertical = 8.dp))
                TopProductRow("3. Kopi Susu Gula Aren 1L", "215 terjual")
            }
        }

        item {
            FluentPrimaryButton(
                text = "Buka Pusat Ekspor PDF",
                leadingIcon = FluentIcons.DocumentPdf,
                onClick = onOpenPdfReports,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TopProductRow(name: String, qty: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(text = qty, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun PdfReportsScreen(
    onDownload: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    val reports = listOf(
        Triple("Laporan Penjualan Bulanan", "Laporan PDF • Desember 2026", "Laporan_Penjualan_Des2026.pdf"),
        Triple("Laporan Valuasi Stok Gudang", "Laporan Inventori • 6 kategori aktif", "Valuasi_Stok_Des2026.pdf"),
        Triple("Rekap Pajak & Laba Rugi", "Laporan Keuangan • PPN 11%", "Rekap_Pajak_Des2026.pdf")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(reports) { (title, sub, file) ->
            FluentListItem(
                primaryText = title,
                secondaryText = sub,
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.amberBg),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentIcon(resId = FluentIcons.DocumentPdf, tint = colors.amberText, modifier = Modifier.size(20.dp))
                    }
                },
                trailingContent = {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDownload(file) },
                        shape = RoundedCornerShape(8.dp),
                        color = FluentTheme.controls.button.primaryBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Download,
                                tint = FluentTheme.controls.button.primaryFg,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                "PDF",
                                color = FluentTheme.controls.button.primaryFg,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun AdminScreen(
    onRequestResetCache: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { RoleCard("Super Administrator", "Akses penuh semua modul", "1 User", colors.accentBlue, colors.navPillActiveBg.copy(alpha = 0.7f)) }
        item { RoleCard("Manager Toko", "Master, Penjualan, Pembelian, Laporan", "2 User", colors.emeraldText, colors.emeraldBg) }
        item { RoleCard("Kasir / Operator", "Transaksi & Cek Stok saja", "5 User", colors.amberText, colors.amberBg) }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.roseBg.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, colors.roseBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(resId = FluentIcons.WarningFilled, tint = colors.roseText, modifier = Modifier.size(17.dp))
                        Text("Zona Berbahaya", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.roseText)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FluentPrimaryButton(
                        text = "Reset Cache Lokal",
                        onClick = onRequestResetCache,
                        containerColor = FluentRose,
                        modifier = Modifier.fillMaxWidth().testTag("admin_reset_cache_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleCard(title: String, desc: String, badge: String, badgeText: Color, badgeBg: Color) {
    FluentListItem(
        primaryText = title,
        secondaryText = desc,
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                FluentIcon(resId = FluentIcons.ShieldKeyhole, tint = badgeText, modifier = Modifier.size(18.dp))
            }
        },
        trailingContent = {
            StatusBadge(text = badge, textColor = badgeText, backgroundColor = badgeBg)
        }
    )
}

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    onToggleTheme: () -> Unit,
    onToggleHighContrast: () -> Unit,
    onToggleSurface: () -> Unit,
    onSelectLabelSize: (String) -> Unit,
    onSelectDpi: (String) -> Unit,
    onTestPrint: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FluentCard(contentPadding = PaddingValues(0.dp)) {
                Text(
                    text = "TAMPILAN, AKSESIBILITAS & BAHASA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .semantics { heading() }
                )
                HorizontalDivider(color = colors.dividerColor)
                // Mode Gelap with authentic Fluent 2 ToggleSwitch
                SettingsIconRow(
                    iconRes = if (prefs.isDarkMode) FluentIcons.Sunny else FluentIcons.Moon,
                    title = "Mode Gelap",
                    subtitle = if (prefs.isDarkMode) "Tema Gelap aktif" else "Tema Terang aktif",
                    trailing = {
                        FluentToggleSwitch(
                            checked = prefs.isDarkMode,
                            onCheckedChange = { onToggleTheme() },
                            contentDesc = "Mode Gelap",
                            modifier = Modifier.testTag("settings_toggle_theme")
                        )
                    }
                )
                HorizontalDivider(color = colors.dividerColor)
                // Mode Kontras Tinggi (Fluent 2 Accessibility)
                SettingsIconRow(
                    iconRes = FluentIcons.Accessibility,
                    title = "Mode Kontras Tinggi",
                    subtitle = if (prefs.isHighContrast) "Border tegas & warna kontras aktif" else "Gunakan palet Fluent standar",
                    trailing = {
                        FluentToggleSwitch(
                            checked = prefs.isHighContrast,
                            onCheckedChange = { onToggleHighContrast() },
                            contentDesc = "Mode Kontras Tinggi",
                            modifier = Modifier.testTag("settings_toggle_high_contrast")
                        )
                    }
                )
                HorizontalDivider(color = colors.dividerColor)
                // Backdrop Surface with Fluent Segmented Switcher
                SettingsIconRow(
                    iconRes = FluentIcons.Layer,
                    title = "Backdrop Surface",
                    subtitle = "Gaya latar Mica / Acrylic",
                    trailing = {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.inputBackground)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            listOf(BackdropSurface.MICA to "Mica", BackdropSurface.ACRYLIC to "Acrylic").forEach { (mode, label) ->
                                val selected = prefs.surfaceMode == mode
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { if (!selected) onToggleSurface() }
                                        .then(if (mode == BackdropSurface.ACRYLIC) Modifier.testTag("settings_toggle_surface") else Modifier),
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (selected) colors.cardBackground else Color.Transparent,
                                    border = if (selected) BorderStroke(0.75.dp, colors.cardBorder) else null
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                )
                HorizontalDivider(color = colors.dividerColor)
                SettingsIconRow(
                    iconRes = FluentIcons.LocalLanguage,
                    title = "Bahasa Aplikasi",
                    subtitle = "Lokalisasi antarmuka",
                    trailing = {
                        StatusBadge(
                            text = "Bahasa Indonesia",
                            textColor = colors.accentBlue,
                            backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f)
                        )
                    }
                )
            }
        }

        item {
            FluentCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentIcon(resId = FluentIcons.BarcodeScanner, tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                    Column {
                        Text("Pengaturan Printer Barcode", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Konfigurasi cetak label thermal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ukuran Label", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        FluentDropdownChip(
                            selectedLabel = prefs.labelSize,
                            options = listOf("33 x 15 mm (3 Kolom)", "40 x 30 mm (1 Kolom)", "50 x 30 mm (Standar)"),
                            onSelect = onSelectLabelSize,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(modifier = Modifier.weight(0.72f)) {
                        Text("Resolusi (DPI)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        FluentDropdownChip(
                            selectedLabel = prefs.printerDpi,
                            options = listOf("203 DPI", "300 DPI"),
                            onSelect = onSelectDpi,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                FluentPrimaryButton(
                    text = "Tes Cetak Label",
                    leadingIcon = FluentIcons.Print,
                    onClick = onTestPrint,
                    modifier = Modifier.fillMaxWidth().testTag("settings_test_print_button")
                )
            }
        }
    }
}

@Composable
private fun SettingsIconRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    val colors = FluentTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(7.dp))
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
