package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.PromoCategory
import com.example.data.api.PromoQtyRequest
import com.example.data.api.VoucherRequest
import com.example.ui.FormatUtils
import com.example.ui.OperationalUiState
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentCollapsibleSection
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

private enum class PromoVoucherTab(val label: String) {
    PROMOS("Promo & Diskon"),
    VOUCHERS("Kode Voucher")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromoVoucherScreen(
    state: OperationalUiState,
    catalogItems: List<MasterItemEntity>,
    onLoadPromos: () -> Unit,
    onSavePromo: (PromoQtyRequest, () -> Unit) -> Unit,
    onLoadVouchers: () -> Unit,
    onSaveVoucher: (VoucherRequest, () -> Unit) -> Unit,
    onOpenGlobalLoyaltySettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    var activeTab by remember { mutableStateOf(PromoVoucherTab.PROMOS) }
    var selectedPromoCategory by remember { mutableStateOf(PromoCategory.QTY) }
    var showAddPromo by remember { mutableStateOf(false) }
    var showAddVoucher by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            PromoVoucherTab.PROMOS -> onLoadPromos()
            PromoVoucherTab.VOUCHERS -> onLoadVouchers()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PromoVoucherTab.entries.forEach { tab ->
                        FluentPillButton(
                            text = tab.label,
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            modifier = Modifier.weight(1f).testTag("promo_tab_${tab.name.lowercase()}")
                        )
                    }
                }
                FluentSecondaryButton(
                    text = "Atur Sakelar Global Poin & Voucher (Pengaturan)",
                    leadingIcon = FluentIcons.Settings,
                    onClick = onOpenGlobalLoyaltySettings,
                    modifier = Modifier.fillMaxWidth().testTag("promo_open_loyalty_settings_button")
                )
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        when (activeTab) {
            PromoVoucherTab.PROMOS -> {
                val filteredPromos = remember(state.promos, selectedPromoCategory) {
                    state.promos.filter { it.category == selectedPromoCategory }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PromoCategory.entries.forEach { cat ->
                                val count = state.promos.count { it.category == cat }
                                FluentPillButton(
                                    text = "${cat.label} ($count)",
                                    selected = selectedPromoCategory == cat,
                                    onClick = { selectedPromoCategory = cat },
                                    modifier = Modifier.testTag("promo_cat_${cat.name.lowercase()}")
                                )
                            }
                        }
                    }
                    if (selectedPromoCategory == PromoCategory.QTY) {
                        item {
                            FluentPrimaryButton(
                                text = "Tambah Promo Diskon Qty",
                                leadingIcon = FluentIcons.Add,
                                onClick = { showAddPromo = true },
                                modifier = Modifier.fillMaxWidth().testTag("promo_add_button")
                            )
                        }
                    }
                    if (state.isPromoLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (filteredPromos.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Belum ada data ${selectedPromoCategory.label.lowercase()} aktif di server.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(filteredPromos) { p ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = p.namaBarang.ifBlank { p.kodeBarang },
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val syaratText = when (p.category) {
                                            PromoCategory.QTY -> "${p.kodeBarang} • Syarat Qty ${p.operator} ${p.jumlah.toInt()} • ${p.periodeLabel}"
                                            PromoCategory.TOTAL -> "Min Belanja ${FormatUtils.formatRupiah(p.jumlah.toLong())} • ${p.periodeLabel}"
                                            PromoCategory.BONUS -> "${p.kodeBarang} • Beli ≥ ${p.jumlah.toInt()} • ${p.periodeLabel}"
                                            PromoCategory.PROMO -> "${p.kodeBarang} • ${p.periodeLabel}"
                                        }
                                        Text(
                                            text = syaratText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(p.nilaiLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                                        StatusBadge(
                                            text = if (p.isActive) "Aktif" else "Nonaktif",
                                            textColor = if (p.isActive) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            backgroundColor = if (p.isActive) colors.emeraldBg else colors.inputBackground
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PromoVoucherTab.VOUCHERS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FluentPrimaryButton(
                            text = "Buat Kode Voucher Baru",
                            leadingIcon = FluentIcons.Add,
                            onClick = { showAddVoucher = true },
                            modifier = Modifier.fillMaxWidth().testTag("voucher_add_button")
                        )
                    }
                    if (state.isVoucherLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.vouchers.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Belum ada kode voucher terdaftar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(state.vouchers, key = { it.kodeVoucher }) { v ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(v.kodeVoucher, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Berlaku ${v.tglMulai} s/d ${v.tglAkhir} • Kuota ${v.kuota}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(FormatUtils.formatRupiah(v.nilai), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldText)
                                        StatusBadge(
                                            text = if (v.isActive) "Aktif" else "Nonaktif",
                                            textColor = if (v.isActive) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            backgroundColor = if (v.isActive) colors.emeraldBg else colors.inputBackground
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

    if (showAddPromo) {
        AddPromoQtySheet(
            catalogItems = catalogItems,
            isSubmitting = state.isSubmitting,
            onDismiss = { showAddPromo = false },
            onSubmit = { req -> onSavePromo(req) { showAddPromo = false } }
        )
    }

    if (showAddVoucher) {
        AddVoucherSheet(
            isSubmitting = state.isSubmitting,
            onDismiss = { showAddVoucher = false },
            onSubmit = { req -> onSaveVoucher(req) { showAddVoucher = false } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPromoQtySheet(
    catalogItems: List<MasterItemEntity>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PromoQtyRequest) -> Unit
) {
    var itemSearch by remember { mutableStateOf("") }
    val filteredItems = remember(catalogItems, itemSearch) {
        val q = itemSearch.trim().lowercase()
        if (q.isEmpty()) catalogItems
        else catalogItems.filter {
            it.name.lowercase().contains(q) || it.id.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }
    val itemChoices = remember(filteredItems) {
        filteredItems.take(40).map { "${it.id} - ${it.name}" }
    }
    var selectedItemLabel by remember(itemChoices) {
        mutableStateOf(itemChoices.firstOrNull().orEmpty())
    }
    var kodeBarang by remember { mutableStateOf(catalogItems.firstOrNull()?.id.orEmpty()) }
    var operator by remember { mutableStateOf(">=") }
    var jumlahText by remember { mutableStateOf("5") }
    var jenisDiskon by remember { mutableStateOf("POTONGAN_RP") }
    var nilaiText by remember { mutableStateOf("1000") }
    var dariTgl by remember { mutableStateOf("") }
    var sampaiTgl by remember { mutableStateOf("") }
    var dariJam by remember { mutableStateOf("") }
    var sampaiJam by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val scheduleFilledCount = listOf(dariTgl, sampaiTgl, dariJam, sampaiJam).count { it.isNotBlank() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Tambah Promo Diskon Qty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection(title = "Aturan Promo") {
                if (catalogItems.isNotEmpty()) {
                    FluentFieldLabel("Cari & Pilih Barang")
                    FluentTextBox(
                        value = itemSearch,
                        onValueChange = { itemSearch = it },
                        placeholder = "Cari nama / kode / barcode...",
                        leadingIcon = FluentIcons.Search
                    )
                    if (itemChoices.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = selectedItemLabel.ifBlank { itemChoices.first() },
                            options = itemChoices,
                            onSelect = { label ->
                                selectedItemLabel = label
                                kodeBarang = label.substringBefore(" - ").trim()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                FluentFieldLabel("Kode Barang", required = true)
                FluentTextBox(value = kodeBarang, onValueChange = { kodeBarang = it }, placeholder = "B0001")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(0.9f)) {
                        FluentFieldLabel("Operator")
                        FluentDropdownChip(operator, listOf(">=", "=", ">"), { operator = it }, Modifier.fillMaxWidth())
                    }
                    Column(Modifier.weight(1.1f)) {
                        FluentFieldLabel("Syarat Qty", required = true)
                        FluentTextBox(
                            value = jumlahText,
                            onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) jumlahText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                }
                FluentFieldLabel("Jenis Potongan")
                FluentDropdownChip(jenisDiskon, listOf("POTONGAN_RP", "POTONGAN_PERSEN", "HARGA_SATUAN"), { jenisDiskon = it }, Modifier.fillMaxWidth())
                FluentFieldLabel("Nilai Potongan / Harga", required = true)
                FluentTextBox(
                    value = nilaiText,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) nilaiText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }

            FluentCollapsibleSection(
                title = "Periode & Jam Berlaku (Opsional)",
                subtitle = "Kosongkan bila promo berlaku sepanjang waktu",
                badgeText = if (scheduleFilledCount > 0) "$scheduleFilledCount terisi" else null,
                toggleTestTag = "promo_qty_schedule_toggle"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Dari Tanggal")
                        FluentTextBox(value = dariTgl, onValueChange = { dariTgl = it }, placeholder = "YYYY-MM-DD")
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Sampai Tanggal")
                        FluentTextBox(value = sampaiTgl, onValueChange = { sampaiTgl = it }, placeholder = "YYYY-MM-DD")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Dari Jam")
                        FluentTextBox(
                            value = dariJam,
                            onValueChange = { dariJam = it },
                            placeholder = "08:00",
                            modifier = Modifier.testTag("promo_qty_dari_jam_input")
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Sampai Jam")
                        FluentTextBox(
                            value = sampaiJam,
                            onValueChange = { sampaiJam = it },
                            placeholder = "21:00",
                            modifier = Modifier.testTag("promo_qty_sampai_jam_input")
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Promo",
                    enabled = !isSubmitting,
                    onClick = {
                        val qty = jumlahText.toDoubleOrNull() ?: 0.0
                        val nilai = nilaiText.toDoubleOrNull() ?: 0.0
                        when {
                            kodeBarang.isBlank() -> errorMsg = "Kode barang wajib diisi."
                            qty <= 0.0 || nilai <= 0.0 -> errorMsg = "Syarat qty dan nilai promo harus lebih dari 0."
                            else -> onSubmit(
                                PromoQtyRequest(
                                    kodeBarang = kodeBarang.trim(),
                                    operator = operator,
                                    jumlah = qty,
                                    jenisDiskon = jenisDiskon,
                                    potonganRp = if (jenisDiskon == "POTONGAN_RP") nilai else 0.0,
                                    potonganPersen = if (jenisDiskon == "POTONGAN_PERSEN") {
                                        nilai.toString().removeSuffix(".0")
                                    } else null,
                                    hargaSatuan = if (jenisDiskon == "HARGA_SATUAN") nilai else 0.0,
                                    jenisPeriode = if (dariTgl.isNotBlank() && sampaiTgl.isNotBlank()) "PERIODE" else "SELALU",
                                    dariTgl = com.example.data.api.FlexibleJson.toIsoDateTimeOrNull(dariTgl)
                                        ?: "${com.example.ui.FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                                    sampaiTgl = com.example.data.api.FlexibleJson.toIsoDateTimeOrNull(sampaiTgl)
                                        ?: "2099-12-31T23:59:59",
                                    dariJam = dariJam.trim().ifBlank { null },
                                    sampaiJam = sampaiJam.trim().ifBlank { null }
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddVoucherSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (VoucherRequest) -> Unit
) {
    var kode by remember { mutableStateOf("") }
    var nilaiText by remember { mutableStateOf("10000") }
    var kuotaText by remember { mutableStateOf("50") }
    var tglMulai by remember { mutableStateOf(com.example.ui.FilterDateUtils.REFERENCE_TODAY_ISO) }
    var tglAkhir by remember { mutableStateOf(com.example.ui.FilterDateUtils.plusMonthsIso(months = 1)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Buat Kode Voucher", style = MaterialTheme.typography.titleMedium)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection(title = "Detail Voucher") {
                FluentFieldLabel("Kode Voucher", required = true)
                FluentTextBox(value = kode, onValueChange = { kode = it.uppercase() }, placeholder = "HEMAT10K")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1.2f)) {
                        FluentFieldLabel("Nominal (Rp)", required = true)
                        FluentTextBox(
                            value = nilaiText,
                            onValueChange = { if (it.all(Char::isDigit)) nilaiText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Column(Modifier.weight(0.8f)) {
                        FluentFieldLabel("Kuota", required = true)
                        FluentTextBox(
                            value = kuotaText,
                            onValueChange = { if (it.all(Char::isDigit)) kuotaText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        FluentFieldLabel("Tgl Mulai", required = true)
                        FluentTextBox(value = tglMulai, onValueChange = { tglMulai = it }, placeholder = "YYYY-MM-DD")
                    }
                    Column(Modifier.weight(1f)) {
                        FluentFieldLabel("Tgl Akhir", required = true)
                        FluentTextBox(value = tglAkhir, onValueChange = { tglAkhir = it }, placeholder = "YYYY-MM-DD")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Voucher",
                    enabled = !isSubmitting,
                    onClick = {
                        val nilai = nilaiText.toDoubleOrNull() ?: 0.0
                        val jml = kuotaText.toIntOrNull() ?: 0
                        when {
                            kode.isBlank() -> errorMsg = "Kode voucher wajib diisi."
                            nilai <= 0.0 || jml <= 0 -> errorMsg = "Nominal dan kuota harus lebih dari 0."
                            else -> onSubmit(
                                VoucherRequest(
                                    kodeVoucher = kode.trim(),
                                    nilai = nilai,
                                    tglMulai = com.example.data.api.FlexibleJson.toIsoDateTimeOrNull(tglMulai)
                                        ?: "${com.example.ui.FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                                    tglAkhir = com.example.data.api.FlexibleJson.toIsoDateTimeOrNull(tglAkhir)
                                        ?: "2099-12-31T23:59:59",
                                    jml = jml
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}
