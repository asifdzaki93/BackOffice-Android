package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.api.ServerStoreSettings
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.FluentToggleSwitch
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.SettingsAccordionCard
import com.example.ui.theme.FluentTheme

private data class LabeledOption(val code: String, val label: String)

private val FIELD_NAMA_STRUK_CHOICES = listOf(
    LabeledOption("NAMA_BARANG", "Nama Lengkap"),
    LabeledOption("ALIAS", "Nama Pendek"),
    LabeledOption("KODE_BARANG", "Kode Barang")
)
private val PAPER_SIZE_OPTIONS = listOf("58", "80", "A4")
private val ROUNDING_MODE_CHOICES = listOf(
    LabeledOption("KEATAS", "Ke Atas"),
    LabeledOption("KEBAWAH", "Ke Bawah"),
    LabeledOption("TERDEKAT", "Terdekat")
)

private fun fieldNamaStrukLabel(code: String): String =
    FIELD_NAMA_STRUK_CHOICES.firstOrNull { it.code.equals(code, true) }?.label ?: code

private fun roundingModeLabel(code: String): String =
    ROUNDING_MODE_CHOICES.firstOrNull { it.code.equals(code, true) }?.label ?: code

/**
 * Tab khusus Pengaturan Toko berisi seluruh opsi operasional server
 * dalam 5 kelompok rapi yang disimpan sekaligus.
 */
@Composable
fun SystemSetingTab(
    settings: ServerStoreSettings,
    isLoading: Boolean,
    isSaving: Boolean,
    canEdit: Boolean,
    onLoad: () -> Unit,
    onSave: (ServerStoreSettings) -> Unit
) {
    val colors = FluentTheme.colors
    var draft by remember(settings) { mutableStateOf(settings) }
    var expandProfile by remember { mutableStateOf(true) }
    var expandReceipt by remember { mutableStateOf(false) }
    var expandDefaults by remember { mutableStateOf(false) }
    var expandFlags by remember { mutableStateOf(false) }
    var expandRounding by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { onLoad() }

    Box(modifier = Modifier.fillMaxSize().testTag("settings_system_tab")) {
        if (isLoading) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Text(
                    text = "  Memuat pengaturan toko...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FluentInfoBar(
                        message = if (canEdit) {
                            "Semua perubahan disimpan bersamaan agar aturan toko tetap sinkron."
                        } else {
                            "Hanya lihat. Hubungi Admin jika Anda perlu mengubah pengaturan toko."
                        },
                        severity = if (canEdit) InfoBarSeverity.INFO else InfoBarSeverity.WARNING
                    )
                }

                if (!validationError.isNullOrBlank()) {
                    item {
                        FluentInfoBar(
                            message = validationError.orEmpty(),
                            severity = InfoBarSeverity.ERROR,
                            onDismiss = { validationError = null }
                        )
                    }
                }

                // 1. Identitas Toko
                item {
                    SettingsAccordionCard(
                        iconRes = FluentIcons.BuildingShop,
                        title = "Identitas Toko",
                        subtitle = draft.namaPerusahaan.ifBlank { "Nama, alamat, kontak & info pemilik" },
                        badgeText = "9 isian",
                        expanded = expandProfile,
                        onToggle = { expandProfile = !expandProfile },
                        modifier = Modifier.testTag("seting_group_profile")
                    ) {
                        FluentFieldLabel("Nama Toko / Usaha", required = true)
                        FluentTextBox(
                            value = draft.namaPerusahaan,
                            onValueChange = { if (canEdit) draft = draft.copy(namaPerusahaan = it) },
                            placeholder = "Toko Serba Ada",
                            modifier = Modifier.testTag("seting_nama_perusahaan_input")
                        )
                        FluentFieldLabel("Alamat")
                        FluentTextBox(
                            value = draft.alamat,
                            onValueChange = { if (canEdit) draft = draft.copy(alamat = it) },
                            placeholder = "Jl. Pandanaran No. 1..."
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Kota")
                                FluentTextBox(
                                    value = draft.kota,
                                    onValueChange = { if (canEdit) draft = draft.copy(kota = it) },
                                    placeholder = "Semarang"
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Telepon")
                                FluentTextBox(
                                    value = draft.telp,
                                    onValueChange = { if (canEdit) draft = draft.copy(telp = it) },
                                    placeholder = "024-..."
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Fax")
                                FluentTextBox(
                                    value = draft.fax,
                                    onValueChange = { if (canEdit) draft = draft.copy(fax = it) },
                                    placeholder = "-"
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Nama Pemilik")
                                FluentTextBox(
                                    value = draft.pemilik,
                                    onValueChange = { if (canEdit) draft = draft.copy(pemilik = it) },
                                    placeholder = "-"
                                )
                            }
                        }
                        FluentFieldLabel("Email")
                        FluentTextBox(
                            value = draft.email,
                            onValueChange = { if (canEdit) draft = draft.copy(email = it) },
                            placeholder = "toko@domain.com"
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Website")
                                FluentTextBox(
                                    value = draft.website,
                                    onValueChange = { if (canEdit) draft = draft.copy(website = it) },
                                    placeholder = "www.toko.id"
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("NPWP")
                                FluentTextBox(
                                    value = draft.npwp,
                                    onValueChange = { if (canEdit) draft = draft.copy(npwp = it) },
                                    placeholder = "-"
                                )
                            }
                        }
                    }
                }

                // 2. Tampilan Struk
                item {
                    SettingsAccordionCard(
                        iconRes = FluentIcons.ReceiptRegular,
                        title = "Tampilan Struk",
                        subtitle = "Nama barang: ${fieldNamaStrukLabel(draft.fieldNamaStruk)} • Kertas ${draft.ukuranKertasStruk}mm",
                        badgeText = "10 isian",
                        expanded = expandReceipt,
                        onToggle = { expandReceipt = !expandReceipt },
                        modifier = Modifier.testTag("seting_group_receipt")
                    ) {
                        FluentFieldLabel("Tulisan Atas Struk (1)")
                        FluentTextBox(value = draft.headerStruk1, onValueChange = { if (canEdit) draft = draft.copy(headerStruk1 = it) }, placeholder = "Selamat Datang")
                        FluentFieldLabel("Tulisan Atas Struk (2)")
                        FluentTextBox(value = draft.headerStruk2, onValueChange = { if (canEdit) draft = draft.copy(headerStruk2 = it) }, placeholder = "Melayani Grosir & Eceran")
                        FluentFieldLabel("Tulisan Atas Struk (3)")
                        FluentTextBox(value = draft.headerStruk3, onValueChange = { if (canEdit) draft = draft.copy(headerStruk3 = it) }, placeholder = "-")
                        FluentFieldLabel("Tulisan Bawah Struk (1)")
                        FluentTextBox(value = draft.footerStruk1, onValueChange = { if (canEdit) draft = draft.copy(footerStruk1 = it) }, placeholder = "Terima kasih sudah berbelanja")
                        FluentFieldLabel("Tulisan Bawah Struk (2)")
                        FluentTextBox(value = draft.footerStruk2, onValueChange = { if (canEdit) draft = draft.copy(footerStruk2 = it) }, placeholder = "Barang yang sudah dibeli tidak dapat ditukar")
                        FluentFieldLabel("Tulisan Bawah Struk (3)")
                        FluentTextBox(value = draft.footerStruk3, onValueChange = { if (canEdit) draft = draft.copy(footerStruk3 = it) }, placeholder = "-")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Nama Barang di Struk")
                                FluentDropdownChip(
                                    selectedLabel = fieldNamaStrukLabel(draft.fieldNamaStruk),
                                    options = FIELD_NAMA_STRUK_CHOICES.map { it.label },
                                    onSelect = { picked ->
                                        if (canEdit) {
                                            val code = FIELD_NAMA_STRUK_CHOICES.firstOrNull { it.label == picked }?.code ?: picked
                                            draft = draft.copy(fieldNamaStruk = code)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("seting_field_nama_struk_dropdown")
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Lebar Kertas (mm)")
                                FluentDropdownChip(
                                    selectedLabel = draft.ukuranKertasStruk,
                                    options = PAPER_SIZE_OPTIONS,
                                    onSelect = { if (canEdit) draft = draft.copy(ukuranKertasStruk = it) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        SetingSwitchRow(
                            title = "Cetak Logo Toko",
                            subtitle = "Tampilkan logo toko di bagian atas struk.",
                            checked = draft.cetakLogoStruk,
                            enabled = canEdit,
                            onCheckedChange = { draft = draft.copy(cetakLogoStruk = it) }
                        )
                        SetingSwitchRow(
                            title = "Cetak Struk Otomatis",
                            subtitle = "Struk langsung tercetak setelah pembayaran selesai.",
                            checked = draft.autoCetakStruk,
                            enabled = canEdit,
                            onCheckedChange = { draft = draft.copy(autoCetakStruk = it) }
                        )
                    }
                }

                // 3. Pilihan Bawaan Transaksi
                item {
                    SettingsAccordionCard(
                        iconRes = FluentIcons.BoxRegular,
                        title = "Pilihan Bawaan Transaksi",
                        subtitle = "Gudang: ${draft.gudangDefault} • Pelanggan: ${draft.pelangganDefault}",
                        badgeText = "6 isian",
                        expanded = expandDefaults,
                        onToggle = { expandDefaults = !expandDefaults },
                        modifier = Modifier.testTag("seting_group_defaults")
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Gudang Utama")
                                FluentTextBox(value = draft.gudangDefault, onValueChange = { if (canEdit) draft = draft.copy(gudangDefault = it) }, placeholder = "GD01")
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Satuan Bawaan")
                                FluentTextBox(value = draft.satuanDefault, onValueChange = { if (canEdit) draft = draft.copy(satuanDefault = it) }, placeholder = "PCS")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Pelanggan Umum")
                                FluentTextBox(value = draft.pelangganDefault, onValueChange = { if (canEdit) draft = draft.copy(pelangganDefault = it) }, placeholder = "Tunai")
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Supplier Utama")
                                FluentTextBox(value = draft.pemasokDefault, onValueChange = { if (canEdit) draft = draft.copy(pemasokDefault = it) }, placeholder = "-")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Cabang Utama")
                                FluentTextBox(value = draft.cabangDefault, onValueChange = { if (canEdit) draft = draft.copy(cabangDefault = it) }, placeholder = "-")
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Printer Utama")
                                FluentTextBox(value = draft.printerDefault, onValueChange = { if (canEdit) draft = draft.copy(printerDefault = it) }, placeholder = "-")
                            }
                        }
                    }
                }

                // 4. Aturan Jual & Harga
                item {
                    SettingsAccordionCard(
                        iconRes = FluentIcons.Settings,
                        title = "Aturan Jual & Harga",
                        subtitle = "Harga jual, stok habis, cegah jual rugi, multi-satuan & pajak",
                        badgeText = "6 isian",
                        expanded = expandFlags,
                        onToggle = { expandFlags = !expandFlags },
                        modifier = Modifier.testTag("seting_group_flags")
                    ) {
                        SetingSwitchRow(
                            title = "Sesuaikan Harga Jual Saat Kulakan",
                            subtitle = "Otomatis ubah harga jual jika harga beli berubah.",
                            checked = draft.updateHrgJual,
                            enabled = canEdit,
                            onCheckedChange = { draft = draft.copy(updateHrgJual = it) }
                        )
                        SetingSwitchRow(
                            title = "Boleh Jual Saat Stok Habis",
                            subtitle = "Tetap izinkan transaksi meski stok tercatat nol atau kurang.",
                            checked = draft.ijinStokMin,
                            enabled = canEdit,
                            onCheckedChange = { draft = draft.copy(ijinStokMin = it) }
                        )
                        SetingSwitchRow(
                            title = "Cegah Jual Rugi",
                            subtitle = "Tolak transaksi jika harga jual lebih rendah dari harga modal.",
                            checked = draft.blockBelowCost,
                            enabled = canEdit,
                            onCheckedChange = { draft = draft.copy(blockBelowCost = it) }
                        )
                        SetingSwitchRow(
                            title = "Gunakan Banyak Satuan",
                            subtitle = "Bisa jual dan beli dalam dus, pak, atau satuan eceran sekaligus.",
                            checked = draft.aktifMultiSatuan,
                            enabled = canEdit,
                            onCheckedChange = { draft = draft.copy(aktifMultiSatuan = it) }
                        )
                        SetingSwitchRow(
                            title = "Tampilkan Harga Grosir",
                            subtitle = "Munculkan daftar harga bertingkat sesuai jumlah beli.",
                            checked = draft.tampilHrgGrosir,
                            enabled = canEdit,
                            onCheckedChange = { draft = draft.copy(tampilHrgGrosir = it) }
                        )
                        FluentFieldLabel("Pajak PPN Bawaan (%)")
                        FluentTextBox(
                            value = draft.ppnPersen,
                            onValueChange = { s -> if (canEdit && s.all { it.isDigit() || it == '.' }) draft = draft.copy(ppnPersen = s) },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                }

                // 5. Pembulatan Transaksi (aturan promo/poin/voucher/member dipusatkan di Promo & Voucher)
                item {
                    SettingsAccordionCard(
                        iconRes = FluentIcons.Calculator,
                        title = "Pembulatan Transaksi",
                        subtitle = "Pembulatan: Rp${draft.pembulatan} (${roundingModeLabel(draft.modePembulatan)})",
                        badgeText = "2 isian",
                        expanded = expandRounding,
                        onToggle = { expandRounding = !expandRounding },
                        modifier = Modifier.testTag("seting_group_rounding")
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Kelipatan Pembulatan (Rp)")
                                FluentTextBox(
                                    value = draft.pembulatan,
                                    onValueChange = { s -> if (canEdit && s.all(Char::isDigit)) draft = draft.copy(pembulatan = s) },
                                    placeholder = "0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.testTag("seting_pembulatan_input")
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Arah Pembulatan")
                                FluentDropdownChip(
                                    selectedLabel = roundingModeLabel(draft.modePembulatan),
                                    options = ROUNDING_MODE_CHOICES.map { it.label },
                                    onSelect = { picked ->
                                        if (canEdit) {
                                            val code = ROUNDING_MODE_CHOICES.firstOrNull { it.label == picked }?.code ?: picked
                                            draft = draft.copy(modePembulatan = code)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(6.dp)) }
            }

            if (canEdit) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentSecondaryButton(
                            text = "Muat Ulang",
                            onClick = { onLoad() },
                            enabled = !isSaving,
                            modifier = Modifier.weight(0.9f)
                        )
                        FluentPrimaryButton(
                            text = if (isSaving) "Menyimpan..." else "Simpan Semua",
                            leadingIcon = FluentIcons.Save,
                            enabled = !isSaving,
                            onClick = {
                                val roundVal = draft.pembulatan.toLongOrNull() ?: 0L
                                when {
                                    draft.namaPerusahaan.isBlank() -> {
                                        validationError = "Nama toko wajib diisi."
                                        expandProfile = true
                                    }
                                    roundVal < 0L -> {
                                        validationError = "Kelipatan pembulatan tidak boleh minus."
                                        expandRounding = true
                                    }
                                    else -> {
                                        validationError = null
                                        onSave(draft)
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.6f)
                                .testTag("seting_save_atomic_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FluentToggleSwitch(
            checked = checked,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            contentDesc = title
        )
    }
}
