package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.api.CashDepositRow
import com.example.data.api.CashDepositSummary
import com.example.data.api.SetoranDenomItem
import com.example.data.api.SetoranKasirRequest
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCollapsibleSection
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentStepper
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

private val DEPOSIT_IDR_DENOMS = listOf(
    Triple("KERTAS", 100_000L, "Rp 100.000"),
    Triple("KERTAS", 50_000L, "Rp 50.000"),
    Triple("KERTAS", 20_000L, "Rp 20.000"),
    Triple("KERTAS", 10_000L, "Rp 10.000"),
    Triple("KERTAS", 5_000L, "Rp 5.000"),
    Triple("KERTAS", 2_000L, "Rp 2.000"),
    Triple("KERTAS", 1_000L, "Rp 1.000"),
    Triple("LOGAM", 500L, "Rp 500")
)

private data class DepositDetailEntry(
    val id: Int,
    val jenis: String, // "Tunai" | "Keluar"
    val nominalText: String = "",
    val keterangan: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OpenDepositSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (saldoAwal: Double, keterangan: String) -> Unit
) {
    var saldoAwalText by remember { mutableStateOf("") }
    var catatan by remember { mutableStateOf("Buka setoran kasir") }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
                .testTag("open_deposit_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Buka Sesi Setoran Kasir",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Membuat sesi setoran berstatus Terbuka (1) untuk menandai transaksi kasir otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FluentFieldLabel("Modal Awal / Saldo Awal (Rp)")
            FluentTextBox(
                value = saldoAwalText,
                onValueChange = { if (it.all(Char::isDigit)) saldoAwalText = it },
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("open_deposit_saldo_input")
            )
            FluentFieldLabel("Keterangan")
            FluentTextBox(
                value = catatan,
                onValueChange = { catatan = it },
                placeholder = "Setoran shift pagi...",
                modifier = Modifier.testTag("open_deposit_note_input")
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Membuka..." else "Buka Setoran",
                    enabled = !isSubmitting,
                    onClick = {
                        val saldo = saldoAwalText.toDoubleOrNull() ?: 0.0
                        onSubmit(saldo, catatan.trim())
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("open_deposit_submit_btn")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DepositDetailSheet(
    targetDeposit: CashDepositRow? = null,
    summary: CashDepositSummary? = null,
    isSummaryLoading: Boolean = false,
    summaryError: String? = null,
    isSubmitting: Boolean,
    onLoadSummary: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (SetoranKasirRequest) -> Unit
) {
    val colors = FluentTheme.colors
    val isClosing = targetDeposit != null && targetDeposit.noTrans.isNotBlank()
    val denomQty = remember { mutableStateMapOf<Long, Int>() }
    val customEntries = remember { mutableStateListOf<DepositDetailEntry>() }
    var nextEntryId by remember { mutableIntStateOf(1) }

    var saldoAwalText by remember(targetDeposit?.noTrans) {
        mutableStateOf(
            targetDeposit?.saldoAwal?.takeIf { it > 0L }?.toString().orEmpty()
        )
    }
    var jmlTransTunaiText by remember(targetDeposit?.noTrans) { mutableStateOf("") }
    var catatan by remember(targetDeposit?.noTrans) {
        mutableStateOf(
            if (isClosing) {
                targetDeposit?.catatan?.takeIf { it.isNotBlank() && it != "-" }
                    ?: "Penutupan setoran ${targetDeposit?.noTrans}"
            } else {
                "Setoran kasir harian"
            }
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetDeposit?.noTrans) {
        targetDeposit?.noTrans?.takeIf { isClosing }?.let { onLoadSummary(it) }
    }

    LaunchedEffect(summary) {
        if (summary != null) {
            if (summary.saldoAwal > 0L && saldoAwalText.isBlank()) {
                saldoAwalText = summary.saldoAwal.toString()
            }
            if (summary.totalTunai > 0L) {
                jmlTransTunaiText = summary.totalTunai.toString()
            }
        }
    }

    val denomTotal = DEPOSIT_IDR_DENOMS.sumOf { (_, nom, _) -> nom * (denomQty[nom] ?: 0) }
    val extraTunaiTotal = customEntries
        .filter { it.jenis.equals("Tunai", true) }
        .sumOf { it.nominalText.toLongOrNull() ?: 0L }
    val extraKeluarTotal = customEntries
        .filter { it.jenis.equals("Keluar", true) }
        .sumOf { it.nominalText.toLongOrNull() ?: 0L }
    val grossCashIn = denomTotal + extraTunaiTotal
    val netSetor = grossCashIn - extraKeluarTotal

    val saldoAwalVal = saldoAwalText.toLongOrNull() ?: summary?.saldoAwal ?: 0L
    val transTunaiVal = jmlTransTunaiText.toLongOrNull() ?: summary?.totalTunai ?: 0L
    val hasComparison = saldoAwalVal > 0L || transTunaiVal > 0L || summary != null
    val expectedCash = (saldoAwalVal + transTunaiVal - (summary?.totalKeluar ?: 0L)).coerceAtLeast(0L)
    val selisih = netSetor - expectedCash
    val compareFilledCount = listOf(saldoAwalVal > 0L, transTunaiVal > 0L).count { it }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp)
                .testTag("deposit_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isClosing) "Ringkasan & Tutup Setoran" else "Setoran Kasir & Rincian",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (targetDeposit != null) {
                    Text(
                        text = "${targetDeposit.noTrans} • Kasir ${targetDeposit.usrId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }

            if (isClosing) {
                DepositServerSummaryCard(
                    summary = summary,
                    isLoading = isSummaryLoading,
                    error = summaryError
                )
            }

            FluentFormSection(title = "Rincian Pecahan Uang") {
                DEPOSIT_IDR_DENOMS.forEach { (_, nom, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        FluentStepper(
                            value = denomQty[nom] ?: 0,
                            min = 0,
                            max = 9_999,
                            onValueChange = { denomQty[nom] = it }
                        )
                    }
                }
            }

            // Rincian Tunai & Keluar dengan Keterangan (SETORAN_KASIR_DETIL)
            FluentFormSection(title = "Rincian Tunai & Keluar (Berketerangan)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentSecondaryButton(
                        text = "+ Tunai",
                        onClick = {
                            customEntries.add(DepositDetailEntry(id = nextEntryId++, jenis = "Tunai"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deposit_add_tunai_btn")
                    )
                    FluentSecondaryButton(
                        text = "+ Keluar",
                        onClick = {
                            customEntries.add(DepositDetailEntry(id = nextEntryId++, jenis = "Keluar"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deposit_add_keluar_btn")
                    )
                }

                if (customEntries.isEmpty()) {
                    Text(
                        text = "Tambahkan baris bila ada penerimaan tunai non-pecahan atau pengeluaran kecil kasir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    customEntries.forEachIndexed { idx, entry ->
                        val isOut = entry.jenis.equals("Keluar", true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isOut) colors.roseBg.copy(alpha = 0.55f) else colors.emeraldBg.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(
                                        text = if (isOut) "Keluar" else "Tunai",
                                        textColor = if (isOut) colors.roseText else colors.emeraldText,
                                        backgroundColor = MaterialTheme.colorScheme.surface
                                    )
                                    IconButton(
                                        onClick = { customEntries.removeAt(idx) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        FluentIcon(
                                            resId = FluentIcons.Delete,
                                            contentDescription = "Hapus baris ${entry.jenis}",
                                            tint = colors.roseText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                FluentTextBox(
                                    value = entry.nominalText,
                                    onValueChange = { raw ->
                                        if (raw.all(Char::isDigit)) {
                                            customEntries[idx] = entry.copy(nominalText = raw)
                                        }
                                    },
                                    placeholder = "Nominal (Rp)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.testTag("deposit_entry_nominal_${entry.id}")
                                )
                                FluentTextBox(
                                    value = entry.keterangan,
                                    onValueChange = { customEntries[idx] = entry.copy(keterangan = it) },
                                    placeholder = if (isOut) "Keterangan (mis. beli es batu / parkir)" else "Keterangan penerimaan tunai",
                                    modifier = Modifier.testTag("deposit_entry_note_${entry.id}")
                                )
                            }
                        }
                    }
                }
            }

            FluentCollapsibleSection(
                title = "Pembanding Kas (Opsional)",
                subtitle = "Bandingkan modal awal + transaksi tunai terhadap setoran bersih",
                badgeText = if (compareFilledCount > 0) "$compareFilledCount terisi" else null,
                toggleTestTag = "deposit_compare_toggle"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Saldo Awal (Rp)")
                        FluentTextBox(
                            value = saldoAwalText,
                            onValueChange = { if (it.all(Char::isDigit)) saldoAwalText = it },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("deposit_saldo_awal_input")
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Trans. Tunai (Rp)")
                        FluentTextBox(
                            value = jmlTransTunaiText,
                            onValueChange = { if (it.all(Char::isDigit)) jmlTransTunaiText = it },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("deposit_trans_tunai_input")
                        )
                    }
                }
            }

            // Ringkasan kalkulasi real-time
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.inputBackground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SummaryMoneyLine("Pecahan + Tunai", grossCashIn, colors.emeraldText)
                    if (extraKeluarTotal > 0L) {
                        SummaryMoneyLine("Total Keluar", -extraKeluarTotal, colors.roseText)
                    }
                    HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Setoran Bersih",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = FormatUtils.formatRupiah(netSetor),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (netSetor >= 0L) colors.emeraldText else colors.roseText
                        )
                    }
                    if (hasComparison) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Target Kas: ${FormatUtils.formatRupiah(expectedCash)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val (label, textCol, bgCol) = when {
                                selisih == 0L -> Triple("Pas (Rp 0)", colors.emeraldText, colors.emeraldBg)
                                selisih > 0L -> Triple("Lebih +${FormatUtils.formatRupiah(selisih)}", colors.accentBlue, colors.navPillActiveBg)
                                else -> Triple("Kurang -${FormatUtils.formatRupiah(-selisih)}", colors.roseText, colors.roseBg)
                            }
                            StatusBadge(text = label, textColor = textCol, backgroundColor = bgCol)
                        }
                    }
                }
            }

            FluentFieldLabel("Catatan Setoran")
            FluentTextBox(
                value = catatan,
                onValueChange = { catatan = it },
                placeholder = "Setoran kasir shift sore..."
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = when {
                        isSubmitting -> "Menyimpan..."
                        isClosing -> "Simpan & Tutup"
                        else -> "Simpan Setoran"
                    },
                    enabled = !isSubmitting,
                    onClick = {
                        val hasEmptyCustomNote = customEntries.any {
                            (it.nominalText.toLongOrNull() ?: 0L) > 0L && it.keterangan.isBlank()
                        }
                        when {
                            hasEmptyCustomNote -> {
                                errorMsg = "Isi keterangan pada setiap baris Tunai/Keluar yang bernilai."
                            }
                            grossCashIn <= 0L && extraKeluarTotal <= 0L -> {
                                errorMsg = "Masukkan minimal satu pecahan uang atau rincian Tunai/Keluar."
                            }
                            else -> {
                                val denomItems = DEPOSIT_IDR_DENOMS.mapNotNull { (jenis, nom, _) ->
                                    val qty = denomQty[nom] ?: 0
                                    if (qty > 0) SetoranDenomItem(jenis = jenis, nominal = nom.toDouble(), jml = qty) else null
                                }
                                val customItems = customEntries.mapNotNull { entry ->
                                    val nom = entry.nominalText.toLongOrNull() ?: 0L
                                    if (nom > 0L) {
                                        SetoranDenomItem(
                                            jenis = entry.jenis,
                                            nominal = nom.toDouble(),
                                            jml = 1,
                                            keterangan = entry.keterangan.trim().ifBlank { null }
                                        )
                                    } else null
                                }
                                val cleanNote = catatan.trim().ifBlank { null }
                                onSubmit(
                                    SetoranKasirRequest(
                                        noTrans = targetDeposit?.noTrans?.takeIf { it.isNotBlank() },
                                        saldoAwal = saldoAwalVal.toDouble(),
                                        jmlSetor = netSetor.toDouble(),
                                        jmlTransTunai = transTunaiVal.toDouble(),
                                        catatan = cleanNote,
                                        keterangan = cleanNote,
                                        denominations = denomItems + customItems
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("deposit_submit_btn")
                )
            }
        }
    }
}

@Composable
private fun DepositServerSummaryCard(
    summary: CashDepositSummary?,
    isLoading: Boolean,
    error: String?
) {
    val colors = FluentTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.navPillActiveBg.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deposit_server_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Ringkasan Transaksi Server",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.accentBlue
            )
            when {
                isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Menghitung penjualan terhubung…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                !error.isNullOrBlank() -> {
                    Text(
                        text = "$error — gunakan pembanding manual bila server belum diperbarui.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.amberText
                    )
                }
                summary != null -> {
                    SummaryMoneyLine("Jumlah Transaksi", null, MaterialTheme.colorScheme.onSurface, "${summary.totalTransaksi} struk")
                    SummaryMoneyLine("Modal Awal", summary.saldoAwal, MaterialTheme.colorScheme.onSurface)
                    SummaryMoneyLine("Penjualan Tunai", summary.totalTunai, colors.emeraldText)
                    if (summary.totalKredit > 0L) SummaryMoneyLine("Kredit / Piutang", summary.totalKredit, colors.amberText)
                    if (summary.totalKartuKredit > 0L) SummaryMoneyLine("Kartu Kredit", summary.totalKartuKredit, colors.accentBlue)
                    if (summary.totalDebet > 0L) SummaryMoneyLine("Debet / EDC", summary.totalDebet, colors.accentBlue)
                    if (summary.totalVoucher > 0L) SummaryMoneyLine("Voucher", summary.totalVoucher, MaterialTheme.colorScheme.onSurfaceVariant)
                    if (summary.totalPoin > 0L) SummaryMoneyLine("Poin Member", summary.totalPoin, MaterialTheme.colorScheme.onSurfaceVariant)
                    if (summary.totalKeluar > 0L) SummaryMoneyLine("Pengeluaran Tercatat", -summary.totalKeluar, colors.roseText)
                }
            }
        }
    }
}

@Composable
private fun SummaryMoneyLine(
    label: String,
    amount: Long?,
    valueColor: androidx.compose.ui.graphics.Color,
    overrideText: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = overrideText ?: FormatUtils.formatRupiah(amount ?: 0L),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}
