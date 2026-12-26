package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.FlexibleJson
import com.example.data.api.PromoBonusRequest
import com.example.data.api.PromoCategory
import com.example.data.api.PromoGroupItemRequest
import com.example.data.api.PromoGroupRequest
import com.example.data.api.PromoQtyRequest
import com.example.data.api.PromoQtyRow
import com.example.data.api.VoucherRequest
import com.example.data.api.VoucherRow
import com.example.ui.FilterDateUtils
import com.example.ui.components.FluentCollapsibleSection
import com.example.ui.components.FluentContentDialog
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.theme.FluentRose

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromoGroupEditorSheet(
    category: PromoCategory,
    existing: PromoQtyRow?,
    catalogItems: List<MasterItemEntity>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmitGroup: (editKode: String?, PromoGroupRequest) -> Unit,
    onSubmitBonus: (editKode: String?, PromoBonusRequest) -> Unit
) {
    val isEdit = existing != null
    var namaPromo by remember(existing) { mutableStateOf(existing?.namaBarang.orEmpty()) }
    var kodeBarang by remember(existing) {
        mutableStateOf(existing?.kodeBarang?.takeIf { it != "-" && it != "TOTAL BELANJA" } ?: catalogItems.firstOrNull()?.id.orEmpty())
    }
    var itemSearch by remember { mutableStateOf("") }
    var minQtyOrTotalText by remember(existing) {
        mutableStateOf(
            when {
                category == PromoCategory.TOTAL && existing != null && existing.minTotal > 0.0 ->
                    existing.minTotal.toLong().toString()
                existing != null && existing.jumlah > 0.0 ->
                    existing.jumlah.toString().removeSuffix(".0")
                category == PromoCategory.TOTAL -> "100000"
                else -> "1"
            }
        )
    }
    var jenisDiskon by remember(existing) {
        mutableStateOf(
            when {
                (existing?.hargaSatuan ?: 0.0) > 0.0 -> "HARGA_SATUAN"
                existing?.potonganPersen?.isNotBlank() == true && (existing.potonganPersen.toDoubleOrNull() ?: 0.0) > 0.0 -> "POTONGAN_PERSEN"
                else -> "POTONGAN_RP"
            }
        )
    }
    var nilaiText by remember(existing) {
        mutableStateOf(
            when {
                existing == null -> "5000"
                existing.potonganRp > 0.0 -> existing.potonganRp.toLong().toString()
                existing.hargaSatuan > 0.0 -> existing.hargaSatuan.toLong().toString()
                existing.potonganPersen.isNotBlank() -> existing.potonganPersen
                else -> "5000"
            }
        )
    }
    var kodeBonus by remember(existing) { mutableStateOf(existing?.kodeBonus.orEmpty()) }
    var jmlBonusText by remember(existing) {
        mutableStateOf(existing?.jmlBonus?.takeIf { it > 0.0 }?.toString()?.removeSuffix(".0") ?: "1")
    }
    var dariTgl by remember(existing) { mutableStateOf(existing?.dariTgl.orEmpty()) }
    var sampaiTgl by remember(existing) { mutableStateOf(existing?.sampaiTgl.orEmpty()) }
    var keterangan by remember(existing) { mutableStateOf(existing?.keterangan.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
            Text(
                text = if (isEdit) "Edit ${category.label}" else "Tambah ${category.label}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }
            FluentFormSection(title = "Aturan ${category.label}") {
                if (category != PromoCategory.BONUS) {
                    FluentFieldLabel("Nama Promo", required = true)
                    FluentTextBox(
                        value = namaPromo,
                        onValueChange = { namaPromo = it },
                        placeholder = "Contoh: Promo Akhir Pekan",
                        modifier = Modifier.testTag("promo_group_name_input")
                    )
                }

                if (category != PromoCategory.TOTAL || catalogItems.isNotEmpty()) {
                    if (catalogItems.isNotEmpty()) {
                        FluentFieldLabel(if (category == PromoCategory.TOTAL) "Filter Item (Opsional)" else "Cari & Pilih Barang")
                        FluentTextBox(
                            value = itemSearch,
                            onValueChange = { itemSearch = it },
                            placeholder = "Cari nama / kode / barcode...",
                            leadingIcon = FluentIcons.Search
                        )
                        if (itemChoices.isNotEmpty()) {
                            FluentDropdownChip(
                                selectedLabel = itemChoices.firstOrNull { it.startsWith("$kodeBarang ") } ?: itemChoices.first(),
                                options = itemChoices,
                                onSelect = { label -> kodeBarang = label.substringBefore(" - ").trim() },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    FluentFieldLabel(
                        text = if (category == PromoCategory.TOTAL) "Kode Barang Syarat (Opsional)" else "Kode Barang",
                        required = category != PromoCategory.TOTAL
                    )
                    FluentTextBox(
                        value = kodeBarang,
                        onValueChange = { kodeBarang = it },
                        placeholder = "B0001",
                        modifier = Modifier.testTag("promo_group_item_code_input")
                    )
                }

                if (category == PromoCategory.BONUS) {
                    FluentFieldLabel("Syarat Qty Beli", required = true)
                    FluentTextBox(
                        value = minQtyOrTotalText,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) minQtyOrTotalText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.testTag("promo_bonus_qty_input")
                    )
                    FluentFieldLabel("Kode Barang Bonus", required = true)
                    FluentTextBox(
                        value = kodeBonus,
                        onValueChange = { kodeBonus = it },
                        placeholder = "B0002",
                        modifier = Modifier.testTag("promo_bonus_code_input")
                    )
                    FluentFieldLabel("Qty Bonus", required = true)
                    FluentTextBox(
                        value = jmlBonusText,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) jmlBonusText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.testTag("promo_bonus_gift_qty_input")
                    )
                } else {
                    FluentFieldLabel(
                        text = if (category == PromoCategory.TOTAL) "Minimal Belanja (Rp)" else "Syarat Qty",
                        required = true
                    )
                    FluentTextBox(
                        value = minQtyOrTotalText,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) minQtyOrTotalText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.testTag("promo_group_threshold_input")
                    )
                    FluentFieldLabel("Jenis Potongan")
                    FluentDropdownChip(
                        selectedLabel = jenisDiskon,
                        options = listOf("POTONGAN_RP", "POTONGAN_PERSEN", "HARGA_SATUAN"),
                        onSelect = { jenisDiskon = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FluentFieldLabel("Nilai Potongan / Harga", required = true)
                    FluentTextBox(
                        value = nilaiText,
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) nilaiText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.testTag("promo_group_value_input")
                    )
                }

                FluentFieldLabel("Keterangan (Opsional)")
                FluentTextBox(value = keterangan, onValueChange = { keterangan = it }, placeholder = "Catatan promo...")
            }

            FluentCollapsibleSection(
                title = "Periode Berlaku (Opsional)",
                subtitle = "Kosongkan bila promo berlaku terus"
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
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else if (isEdit) "Simpan Perubahan" else "Simpan Promo",
                    enabled = !isSubmitting,
                    onClick = {
                        val startIso = FlexibleJson.toIsoDateTimeOrNull(dariTgl)
                            ?: "${FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00"
                        val endIso = FlexibleJson.toIsoDateTimeOrNull(sampaiTgl)
                            ?: "2099-12-31T23:59:59"
                        val editKey = existing?.endpointKey?.takeIf { it.isNotBlank() && it != "-" }

                        if (category == PromoCategory.BONUS) {
                            val buyQty = minQtyOrTotalText.toDoubleOrNull() ?: 0.0
                            val giftQty = jmlBonusText.toDoubleOrNull() ?: 0.0
                            when {
                                kodeBarang.isBlank() -> errorMsg = "Kode barang wajib diisi."
                                kodeBonus.isBlank() -> errorMsg = "Kode barang bonus wajib diisi."
                                buyQty <= 0.0 || giftQty <= 0.0 -> errorMsg = "Qty syarat dan qty bonus harus > 0."
                                else -> onSubmitBonus(
                                    editKey,
                                    PromoBonusRequest(
                                        kodeBarang = kodeBarang.trim(),
                                        jumlah = buyQty,
                                        kodeBonus = kodeBonus.trim(),
                                        jmlBonus = giftQty,
                                        jenisPeriode = if (dariTgl.isNotBlank() && sampaiTgl.isNotBlank()) "PERIODE" else "SELALU",
                                        dariTgl = startIso,
                                        sampaiTgl = endIso,
                                        keterangan = keterangan.trim().ifBlank { null }
                                    )
                                )
                            }
                        } else {
                            val threshold = minQtyOrTotalText.toDoubleOrNull() ?: 0.0
                            val nilai = nilaiText.toDoubleOrNull() ?: 0.0
                            when {
                                namaPromo.isBlank() -> errorMsg = "Nama promo wajib diisi."
                                category == PromoCategory.PROMO && kodeBarang.isBlank() -> errorMsg = "Kode barang wajib diisi."
                                threshold <= 0.0 || nilai <= 0.0 -> errorMsg = "Syarat dan nilai potongan harus > 0."
                                else -> {
                                    val items = if (kodeBarang.isNotBlank()) {
                                        listOf(
                                            PromoGroupItemRequest(
                                                kodeBarang = kodeBarang.trim(),
                                                jumlah = if (category == PromoCategory.TOTAL) 1.0 else threshold,
                                                potonganRp = if (jenisDiskon == "POTONGAN_RP") nilai else 0.0,
                                                potonganPersen = if (jenisDiskon == "POTONGAN_PERSEN") nilai.toString().removeSuffix(".0") else null,
                                                hargaSatuan = if (jenisDiskon == "HARGA_SATUAN") nilai else 0.0
                                            )
                                        )
                                    } else emptyList()
                                    onSubmitGroup(
                                        editKey,
                                        PromoGroupRequest(
                                            kodePromo = editKey,
                                            namaPromo = namaPromo.trim(),
                                            minTotal = if (category == PromoCategory.TOTAL) threshold else 0.0,
                                            jenisDiskon = jenisDiskon,
                                            potonganRp = if (jenisDiskon == "POTONGAN_RP") nilai else 0.0,
                                            potonganPersen = if (jenisDiskon == "POTONGAN_PERSEN") nilai.toString().removeSuffix(".0") else null,
                                            hargaSatuan = if (jenisDiskon == "HARGA_SATUAN") nilai else 0.0,
                                            jenisPeriode = if (dariTgl.isNotBlank() && sampaiTgl.isNotBlank()) "PERIODE" else "SELALU",
                                            dariTgl = startIso,
                                            sampaiTgl = endIso,
                                            keterangan = keterangan.trim().ifBlank { null },
                                            items = items
                                        )
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1.2f).testTag("promo_group_save_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditVoucherSheet(
    existing: VoucherRow,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (VoucherRequest) -> Unit
) {
    var nilaiText by remember(existing) { mutableStateOf(existing.nilai.toString()) }
    var kuotaText by remember(existing) { mutableStateOf(existing.kuota.toString()) }
    var tglMulai by remember(existing) { mutableStateOf(existing.tglMulai.takeUnless { it == "-" }.orEmpty()) }
    var tglAkhir by remember(existing) { mutableStateOf(existing.tglAkhir.takeUnless { it == "-" }.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Edit Voucher ${existing.kodeVoucher}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }
            FluentFormSection(title = "Detail Voucher") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1.2f)) {
                        FluentFieldLabel("Nominal (Rp)", required = true)
                        FluentTextBox(
                            value = nilaiText,
                            onValueChange = { if (it.all(Char::isDigit)) nilaiText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("voucher_edit_nilai_input")
                        )
                    }
                    Column(Modifier.weight(0.8f)) {
                        FluentFieldLabel("Kuota", required = true)
                        FluentTextBox(
                            value = kuotaText,
                            onValueChange = { if (it.all(Char::isDigit)) kuotaText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("voucher_edit_kuota_input")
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
                        if (nilai <= 0.0 || jml <= 0) {
                            errorMsg = "Nominal dan kuota harus lebih dari 0."
                        } else {
                            onSubmit(
                                VoucherRequest(
                                    kodeVoucher = existing.kodeVoucher,
                                    nilai = nilai,
                                    tglMulai = FlexibleJson.toIsoDateTimeOrNull(tglMulai)
                                        ?: "${FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                                    tglAkhir = FlexibleJson.toIsoDateTimeOrNull(tglAkhir)
                                        ?: "2099-12-31T23:59:59",
                                    jml = jml,
                                    status = if (existing.isActive) 1 else 0
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f).testTag("voucher_edit_save_button")
                )
            }
        }
    }
}

@Composable
fun FluentConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    FluentContentDialog(
        title = title,
        message = message,
        confirmText = "Hapus",
        confirmIcon = FluentIcons.Delete,
        confirmContainerColor = FluentRose,
        confirmModifier = Modifier.testTag("confirm_delete_button"),
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}
