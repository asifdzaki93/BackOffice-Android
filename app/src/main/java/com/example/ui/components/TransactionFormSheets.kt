package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackOfficeRepository
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.TransactionLineItem
import com.example.data.api.BatchPayItem
import com.example.data.api.InstallmentScheduleRow
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupStore
import com.example.data.api.ReceivablePaymentMode
import com.example.data.api.ReceivablePaymentRules
import com.example.data.api.SaleCreditSummary
import com.example.data.api.SupplierOpenPayableRow
import com.example.ui.ActivePurchaseDraftSession
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch

@Composable
fun InstallmentPaymentSheet(
    title: String,
    docNumber: String,
    partyName: String,
    remainingAmount: Long,
    onCancel: () -> Unit,
    onSubmit: (amount: Long, method: String, notes: String, potongan: Long, denda: Long) -> Unit
) {
    val alias = FluentTheme.alias
    var amountText by remember(remainingAmount) { mutableStateOf(remainingAmount.toString()) }
    var method by remember { mutableStateOf("Transfer") }
    var notes by remember { mutableStateOf("") }
    var potonganText by remember { mutableStateOf("") }
    var dendaText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val amountVal = amountText.toLongOrNull() ?: 0L
    val potonganVal = potonganText.toLongOrNull() ?: 0L
    val dendaVal = dendaText.toLongOrNull() ?: 0L
    val extraBadge = buildList {
        if (potonganVal > 0L) add("Potongan")
        if (dendaVal > 0L) add("Denda")
    }.joinToString(" + ").ifBlank { null }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("$docNumber • $partyName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        FluentInfoBar(
            message = "Sisa saldo saat ini: ${FormatUtils.formatRupiah(remainingAmount)}",
            severity = InfoBarSeverity.INFO
        )

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Rincian Pembayaran") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentFilterChip(
                    label = "Bayar Penuh",
                    selected = amountText.toLongOrNull() == remainingAmount,
                    onClick = { amountText = remainingAmount.toString() },
                    modifier = Modifier.weight(1f)
                )
                val half = (remainingAmount / 2L).coerceAtLeast(1L)
                FluentFilterChip(
                    label = "Bayar 50%",
                    selected = amountText.toLongOrNull() == half,
                    onClick = { amountText = half.toString() },
                    modifier = Modifier.weight(1f)
                )
            }

            FluentFieldLabel("Nominal Bayar (Rp)", required = true)
            FluentTextBox(
                value = amountText,
                onValueChange = { if (it.all(Char::isDigit)) amountText = it },
                placeholder = "Masukkan nominal",
                leadingIcon = FluentIcons.Money,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("installment_amount_input")
            )

            FluentFieldLabel("Metode Pembayaran")
            FluentDropdownChip(
                selectedLabel = method,
                options = listOf("Transfer", "Tunai", "QRIS", "Debit", "Giro"),
                onSelect = { method = it },
                modifier = Modifier.fillMaxWidth()
            )

            FluentFieldLabel("Catatan Pembayaran")
            FluentTextBox(
                value = notes,
                onValueChange = { notes = it },
                placeholder = "Contoh: Transfer BCA tahap 2 / kwitansi..."
            )
        }

        FluentCollapsibleSection(
            title = "Potongan & Denda (Opsional)",
            summaryBadge = extraBadge
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Potongan (Rp)")
                    FluentTextBox(
                        value = potonganText,
                        onValueChange = { if (it.all(Char::isDigit)) potonganText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("installment_discount_input")
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Denda (Rp)")
                    FluentTextBox(
                        value = dendaText,
                        onValueChange = { if (it.all(Char::isDigit)) dendaText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("installment_penalty_input")
                    )
                }
            }
            val netCash = (amountVal + dendaVal).coerceAtLeast(0L)
            val estRemaining = (remainingAmount - (amountVal + potonganVal)).coerceAtLeast(0L)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Kas (+Denda)", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                Text(FormatUtils.formatRupiah(netCash), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Est. Sisa Setelah Bayar", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                Text(FormatUtils.formatRupiah(estRemaining), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = alias.brandForeground1)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan Cicilan",
                leadingIcon = FluentIcons.Save,
                containerColor = FluentEmerald,
                onClick = {
                    when {
                        amountVal <= 0L && potonganVal <= 0L ->
                            errorMsg = "Nominal pembayaran harus lebih dari Rp 0."
                        remainingAmount > 0L && (amountVal + potonganVal) > remainingAmount ->
                            errorMsg = "Nominal + potongan melebihi sisa saldo (${FormatUtils.formatRupiah(remainingAmount)})."
                        else ->
                            onSubmit(amountVal, method, notes, potonganVal, dendaVal)
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("installment_submit_button")
            )
        }
    }
}

@Composable
fun ReceivableInstallmentPaymentSheet(
    docNumber: String,
    partyName: String,
    remainingNotaAmount: Long,
    scheduleRows: List<InstallmentScheduleRow>,
    initialSetoranKe: Int? = null,
    creditSummary: SaleCreditSummary? = null,
    onCancel: () -> Unit,
    onSubmitSingle: (
        setoranKe: Int,
        amount: Long,
        maxAllowedAmount: Long,
        method: String,
        dateIso: String,
        kodeBank: String?,
        noRef: String?,
        notes: String,
        potongan: Long,
        denda: Long
    ) -> Unit,
    onSubmitAllTermins: (
        unpaidRows: List<InstallmentScheduleRow>,
        method: String,
        dateIso: String,
        kodeBank: String?,
        noRef: String?,
        notes: String,
        potongan: Long,
        denda: Long
    ) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val unpaidRows = remember(scheduleRows) {
        scheduleRows
            .filter { !it.isPaid && it.effectiveRemaining > 0L }
            .sortedWith(compareBy<InstallmentScheduleRow> { it.setoranKe }.thenBy { it.tglJatuhTempo })
    }
    val hasSchedule = unpaidRows.isNotEmpty()
    val canPayAllTermins = unpaidRows.size > 1
    val totalUnpaidRemaining = remember(unpaidRows, remainingNotaAmount) {
        if (hasSchedule) unpaidRows.sumOf { it.effectiveRemaining } else remainingNotaAmount.coerceAtLeast(0L)
    }
    val defaultRow = remember(unpaidRows, initialSetoranKe) {
        unpaidRows.firstOrNull { it.setoranKe == initialSetoranKe } ?: unpaidRows.firstOrNull()
    }
    var selectedSetoranKe by remember(defaultRow?.setoranKe, initialSetoranKe) {
        mutableStateOf(defaultRow?.setoranKe ?: initialSetoranKe ?: 1)
    }
    val selectedRow = remember(unpaidRows, selectedSetoranKe) {
        unpaidRows.firstOrNull { it.setoranKe == selectedSetoranKe } ?: unpaidRows.firstOrNull()
    }
    var mode by remember(hasSchedule, canPayAllTermins) {
        mutableStateOf(ReceivablePaymentMode.TERMIN)
    }
    val terminRemaining = if (hasSchedule) {
        selectedRow?.effectiveRemaining ?: 0L
    } else {
        remainingNotaAmount.coerceAtLeast(0L)
    }
    val totalInstallments = creditSummary?.jmlCicilan?.takeIf { it > 0 } ?: scheduleRows.size
    val effectiveNotaRemaining = if (hasSchedule) totalUnpaidRemaining else {
        creditSummary?.sisaPiutang?.takeIf { it > 0L } ?: remainingNotaAmount.coerceAtLeast(0L)
    }
    val dueDateIso = selectedRow?.tglJatuhTempo?.ifBlank { creditSummary?.tglJatuhTempo.orEmpty() }
        ?: creditSummary?.tglJatuhTempo.orEmpty()

    var partialAmountText by remember(selectedSetoranKe, terminRemaining) {
        val half = (terminRemaining / 2L).coerceAtLeast(0L)
        mutableStateOf(if (half > 0L && half < terminRemaining) half.toString() else "")
    }
    var potonganText by remember { mutableStateOf("") }
    var dendaText by remember { mutableStateOf("") }
    val paymentMethodOptions = remember {
        MasterLookupStore.current.enums.paymentMethods
            .ifEmpty { listOf("Tunai", "Transfer", "QRIS", "Kartu", "Kredit") }
            .filterNot { it.equals("Kredit", ignoreCase = true) }
            .ifEmpty { listOf("Tunai", "Transfer", "QRIS", "Kartu") }
    }
    var method by remember(paymentMethodOptions) {
        mutableStateOf(paymentMethodOptions.firstOrNull { it.equals("Transfer", true) } ?: paymentMethodOptions.first())
    }
    var payDateIso by remember { mutableStateOf(FilterDateUtils.REFERENCE_TODAY_ISO) }
    var showDatePicker by remember { mutableStateOf(false) }

    val bankPairs = remember { MasterLookupStore.current.banks.allPairs() }
    var selectedBankLabel by remember { mutableStateOf("Tidak ada") }
    var noRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val potonganVal = potonganText.toLongOrNull() ?: 0L
    val dendaVal = dendaText.toLongOrNull() ?: 0L

    // Hitung nominal bayar efektif sesuai mode: tidak mungkin melampaui tagihan termin/nota.
    val effectiveAmountVal = when (mode) {
        ReceivablePaymentMode.TERMIN -> (terminRemaining - potonganVal).coerceAtLeast(0L)
        ReceivablePaymentMode.PARTIAL -> partialAmountText.toLongOrNull() ?: 0L
        ReceivablePaymentMode.ALL_TERMINS -> (totalUnpaidRemaining - potonganVal).coerceAtLeast(0L)
    }
    val appliedPrincipal = when (mode) {
        ReceivablePaymentMode.TERMIN -> effectiveAmountVal + potonganVal
        ReceivablePaymentMode.PARTIAL -> effectiveAmountVal + potonganVal
        ReceivablePaymentMode.ALL_TERMINS -> effectiveAmountVal + potonganVal
    }
    val validationError = when (mode) {
        ReceivablePaymentMode.TERMIN -> {
            if (potonganVal > terminRemaining) {
                "Potongan melebihi sisa ${if (hasSchedule) "Termin #$selectedSetoranKe" else "nota"} (maks. ${FormatUtils.formatRupiah(terminRemaining)})."
            } else {
                ReceivablePaymentRules.validateSingleTermin(
                    amount = effectiveAmountVal,
                    potongan = potonganVal,
                    maxAllowed = terminRemaining,
                    label = if (hasSchedule) "Termin #$selectedSetoranKe" else "nota $docNumber"
                )
            }
        }
        ReceivablePaymentMode.PARTIAL -> ReceivablePaymentRules.validateSingleTermin(
            amount = effectiveAmountVal,
            potongan = potonganVal,
            maxAllowed = terminRemaining,
            label = if (hasSchedule) "Termin #$selectedSetoranKe" else "nota $docNumber",
            requirePartialOnly = true
        )
        ReceivablePaymentMode.ALL_TERMINS -> ReceivablePaymentRules.validateAllTermins(
            unpaidRows = unpaidRows,
            potongan = potonganVal
        )
    }

    val targetLabel = if (hasSchedule) "Termin #$selectedSetoranKe" else "Sisa Nota"
    val estTerminRemaining = if (mode == ReceivablePaymentMode.ALL_TERMINS) 0L else {
        (terminRemaining - appliedPrincipal).coerceAtLeast(0L)
    }
    val estNotaRemaining = (effectiveNotaRemaining - appliedPrincipal).coerceAtLeast(0L)
    val netCashReceived = (effectiveAmountVal + dendaVal).coerceAtLeast(0L)
    val bankBadge = buildList {
        if (selectedBankLabel != "Tidak ada") add(selectedBankLabel)
        if (noRef.isNotBlank()) add("Ref")
    }.joinToString(" • ").ifBlank { null }
    val extraBadge = buildList {
        if (potonganVal > 0L) add("Potongan")
        if (dendaVal > 0L) add("Denda")
    }.joinToString(" + ").ifBlank { null }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Pelunasan Cicilan Piutang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "$partyName • $docNumber",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metaLine = buildString {
                if (hasSchedule && mode == ReceivablePaymentMode.ALL_TERMINS) {
                    append("Lunasi ${unpaidRows.size} termin tersisa")
                } else if (hasSchedule && totalInstallments > 0) {
                    append("Cicilan #$selectedSetoranKe dari $totalInstallments")
                } else if (hasSchedule) {
                    append("Cicilan #$selectedSetoranKe")
                } else {
                    append("Pelunasan nota piutang")
                }
                if (dueDateIso.isNotBlank() && mode != ReceivablePaymentMode.ALL_TERMINS) {
                    append(" • JT ")
                    append(FilterDateUtils.formatShortDate(dueDateIso))
                }
            }
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (selectedRow?.isOverdue == true && mode != ReceivablePaymentMode.ALL_TERMINS) colors.roseText else colors.amberText,
                fontWeight = FontWeight.SemiBold
            )
        }

        FluentFormSection(title = "Mode Pembayaran") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FluentFilterChip(
                    label = if (hasSchedule) "Termin #$selectedSetoranKe" else "Bayar Penuh",
                    selected = mode == ReceivablePaymentMode.TERMIN,
                    onClick = { mode = ReceivablePaymentMode.TERMIN },
                    modifier = Modifier.weight(1f).testTag("pay_mode_termin")
                )
                FluentFilterChip(
                    label = "Sebagian",
                    selected = mode == ReceivablePaymentMode.PARTIAL,
                    onClick = { mode = ReceivablePaymentMode.PARTIAL },
                    modifier = Modifier.weight(1f).testTag("pay_mode_partial")
                )
                if (canPayAllTermins) {
                    FluentFilterChip(
                        label = "Semua (${unpaidRows.size})",
                        selected = mode == ReceivablePaymentMode.ALL_TERMINS,
                        onClick = { mode = ReceivablePaymentMode.ALL_TERMINS },
                        modifier = Modifier.weight(1f).testTag("pay_mode_all")
                    )
                }
            }

            if (mode != ReceivablePaymentMode.ALL_TERMINS && unpaidRows.size > 1) {
                HorizontalDivider(color = colors.dividerColor)
                FluentFieldLabel("Pilih Termin yang Dibayar")
                if (unpaidRows.size <= 4) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        unpaidRows.forEach { row ->
                            FluentFilterChip(
                                label = "#${row.setoranKe}",
                                selected = row.setoranKe == selectedSetoranKe,
                                onClick = { selectedSetoranKe = row.setoranKe },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    val options = unpaidRows.map { row ->
                        "#${row.setoranKe} • ${FormatUtils.formatRupiah(row.effectiveRemaining)}"
                    }
                    val currentLabel = options.getOrElse(
                        unpaidRows.indexOfFirst { it.setoranKe == selectedSetoranKe }.coerceAtLeast(0)
                    ) { options.first() }
                    FluentDropdownChip(
                        selectedLabel = currentLabel,
                        options = options,
                        onSelect = { picked ->
                            val idx = options.indexOf(picked)
                            if (idx >= 0) selectedSetoranKe = unpaidRows[idx].setoranKe
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        FluentFormSection(
            title = when (mode) {
                ReceivablePaymentMode.TERMIN -> "Nominal Tetap $targetLabel"
                ReceivablePaymentMode.PARTIAL -> "Nominal Sebagian $targetLabel"
                ReceivablePaymentMode.ALL_TERMINS -> "Rincian ${unpaidRows.size} Termin Tersisa"
            }
        ) {
            when (mode) {
                ReceivablePaymentMode.TERMIN -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Sisa $targetLabel", style = MaterialTheme.typography.bodySmall, color = alias.neutralForeground2)
                        Text(
                            FormatUtils.formatRupiah(terminRemaining),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (potonganVal > 0L) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Potongan", style = MaterialTheme.typography.bodySmall, color = alias.neutralForeground2)
                            Text(
                                "- ${FormatUtils.formatRupiah(potonganVal)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.emeraldText
                            )
                        }
                    }
                    HorizontalDivider(color = colors.dividerColor)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Dibayar Sekarang", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            FormatUtils.formatRupiah(effectiveAmountVal),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.emeraldText
                        )
                    }
                    Text(
                        text = if (hasSchedule) {
                            "Terkunci tepat sesuai sisa Termin #$selectedSetoranKe agar tidak kelebihan bayar."
                        } else {
                            "Terkunci tepat sesuai sisa piutang nota agar tidak kelebihan bayar."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ReceivablePaymentMode.PARTIAL -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Maksimal $targetLabel", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                        Text(
                            FormatUtils.formatRupiah(terminRemaining),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.amberText
                        )
                    }
                    val half = (terminRemaining / 2L).coerceAtLeast(1L)
                    if (half < terminRemaining) {
                        FluentFilterChip(
                            label = "50% (${FormatUtils.formatRupiah(half)})",
                            selected = partialAmountText.toLongOrNull() == half,
                            onClick = { partialAmountText = half.toString() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FluentFieldLabel("Nominal Bayar Sebagian (Rp)", required = true)
                    FluentTextBox(
                        value = partialAmountText,
                        onValueChange = { if (it.all(Char::isDigit)) partialAmountText = it },
                        placeholder = "Kurang dari ${FormatUtils.formatRupiah(terminRemaining)}",
                        leadingIcon = FluentIcons.Money,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("installment_amount_input")
                    )
                }

                ReceivablePaymentMode.ALL_TERMINS -> {
                    unpaidRows.forEachIndexed { idx, row ->
                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Cicilan #${row.setoranKe} • JT ${FilterDateUtils.formatShortDate(row.tglJatuhTempo)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = alias.neutralForeground1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = FormatUtils.formatRupiah(row.effectiveRemaining),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    HorizontalDivider(color = colors.dividerColor)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Tagihan Tersisa", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            FormatUtils.formatRupiah(totalUnpaidRemaining),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.emeraldText
                        )
                    }
                    Text(
                        text = "Setiap termin akan dikirim terpisah lewat batch-pay tepat sesuai sisa masing-masing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (validationError != null) {
            FluentInfoBar(validationError, InfoBarSeverity.ERROR)
        }

        FluentFormSection(title = "Metode & Tanggal") {
            FluentFieldLabel("Metode Pembayaran")
            FluentDropdownChip(
                selectedLabel = method,
                options = paymentMethodOptions,
                onSelect = { method = it },
                modifier = Modifier.fillMaxWidth()
            )

            FluentFieldLabel("Tanggal Bayar")
            Surface(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(10.dp),
                color = alias.neutralBackground3,
                border = BorderStroke(1.dp, colors.dividerColor),
                modifier = Modifier.fillMaxWidth().testTag("installment_date_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = FilterDateUtils.formatShortDate(payDateIso),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = alias.neutralForeground1
                    )
                    FluentIcon(
                        resId = FluentIcons.Calendar,
                        contentDescription = "Pilih tanggal bayar",
                        tint = colors.accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            FluentFieldLabel("Catatan Pembayaran")
            FluentTextBox(
                value = notes,
                onValueChange = { notes = it },
                placeholder = if (mode == ReceivablePaymentMode.ALL_TERMINS) {
                    "Contoh: Pelunasan sekaligus semua termin..."
                } else {
                    "Contoh: Pembayaran termin $selectedSetoranKe / kwitansi..."
                }
            )
        }

        FluentCollapsibleSection(
            title = "Bank & No. Referensi (Opsional)",
            summaryBadge = bankBadge
        ) {
            if (bankPairs.isNotEmpty()) {
                val bankLabels = remember(bankPairs) {
                    listOf("Tidak ada") + bankPairs.map { (code, name) ->
                        if (name.isNotBlank() && name != code) "$name ($code)" else code
                    }
                }
                FluentFieldLabel("Bank Penerima")
                FluentDropdownChip(
                    selectedLabel = selectedBankLabel,
                    options = bankLabels,
                    onSelect = { selectedBankLabel = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FluentFieldLabel("No. Referensi / Bukti Transfer")
            FluentTextBox(
                value = noRef,
                onValueChange = { noRef = it },
                placeholder = "Contoh: TRF-20261223-01",
                modifier = Modifier.testTag("installment_ref_input")
            )
        }

        FluentCollapsibleSection(
            title = "Potongan & Denda (Opsional)",
            summaryBadge = extraBadge
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Potongan (Rp)")
                    FluentTextBox(
                        value = potonganText,
                        onValueChange = { if (it.all(Char::isDigit)) potonganText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("installment_discount_input")
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Denda (Rp)")
                    FluentTextBox(
                        value = dendaText,
                        onValueChange = { if (it.all(Char::isDigit)) dendaText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("installment_penalty_input")
                    )
                }
            }
        }

        FluentFormSection(title = "Estimasi Hasil") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Kas Diterima", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                Text(
                    FormatUtils.formatRupiah(netCashReceived),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.emeraldText
                )
            }
            if (mode != ReceivablePaymentMode.ALL_TERMINS) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Est. Sisa $targetLabel", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                    Text(
                        if (estTerminRemaining == 0L) "Lunas" else FormatUtils.formatRupiah(estTerminRemaining),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = if (estTerminRemaining == 0L) colors.emeraldText else colors.amberText
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Est. Sisa Piutang Nota", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                Text(
                    if (estNotaRemaining == 0L) "Lunas" else FormatUtils.formatRupiah(estNotaRemaining),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (estNotaRemaining == 0L) colors.emeraldText else colors.accentBlue
                )
            }
        }

        val submitLabel = when (mode) {
            ReceivablePaymentMode.TERMIN -> if (hasSchedule) "Lunasi #$selectedSetoranKe" else "Simpan Pelunasan"
            ReceivablePaymentMode.PARTIAL -> "Simpan Sebagian"
            ReceivablePaymentMode.ALL_TERMINS -> "Lunasi ${unpaidRows.size} Termin"
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = submitLabel,
                leadingIcon = FluentIcons.Save,
                containerColor = FluentEmerald,
                enabled = validationError == null,
                onClick = {
                    if (validationError != null) return@FluentPrimaryButton
                    val bankCode = if (selectedBankLabel == "Tidak ada") null else {
                        bankPairs.firstOrNull { (code, name) ->
                            selectedBankLabel == "$name ($code)" || selectedBankLabel == code
                        }?.first
                    }
                    if (mode == ReceivablePaymentMode.ALL_TERMINS) {
                        onSubmitAllTermins(
                            unpaidRows,
                            method,
                            payDateIso,
                            bankCode,
                            noRef.trim().takeIf { it.isNotEmpty() },
                            notes.trim(),
                            potonganVal,
                            dendaVal
                        )
                    } else {
                        onSubmitSingle(
                            selectedSetoranKe,
                            effectiveAmountVal,
                            terminRemaining,
                            method,
                            payDateIso,
                            bankCode,
                            noRef.trim().takeIf { it.isNotEmpty() },
                            notes.trim(),
                            potonganVal,
                            dendaVal
                        )
                    }
                },
                modifier = Modifier.weight(1.3f).testTag("installment_submit_button")
            )
        }
    }

    if (showDatePicker) {
        FluentDatePickerSheet(
            title = "Tanggal Bayar Cicilan",
            initialIso = payDateIso,
            onConfirmIso = {
                payDateIso = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TransactionReturnSheet(
    isSaleReturn: Boolean,
    docNumber: String,
    partyName: String,
    rawItems: List<String>,
    catalogItems: List<MasterItemEntity>,
    isCreditDoc: Boolean = false,
    onCancel: () -> Unit,
    onSubmit: (
        returnedQtys: Map<String, Int>,
        totalReturn: Long,
        reason: String,
        settlementMethod: String,
        tglRetur: String
    ) -> Unit
) {
    val colors = FluentTheme.colors
    val parsedLines = remember(rawItems) {
        rawItems.map { BackOfficeRepository.parseQtyAndName(it) ?: (1 to it) }
    }
    val qtyMap = remember(rawItems) {
        mutableStateMapOf<String, Int>().apply {
            parsedLines.forEach { (qty, name) ->
                put(name, (get(name) ?: 0) + qty.coerceAtMost(1))
            }
        }
    }
    val maxQtyByName = remember(parsedLines) {
        parsedLines.groupBy { it.second }.mapValues { entry -> entry.value.sumOf { it.first } }
    }
    val unitPriceByName = remember(catalogItems, isSaleReturn) {
        catalogItems.associate { item ->
            item.name.lowercase() to if (isSaleReturn) item.price else item.cost
        }
    }

    val estimatedTotal = qtyMap.entries.sumOf { (name, qty) ->
        val unitVal = unitPriceByName.entries.firstOrNull { (k, _) ->
            k == name.lowercase() || k.contains(name.lowercase()) || name.lowercase().contains(k)
        }?.value ?: 15_000L
        unitVal * qty
    }

    val methodOptions = remember(isSaleReturn) {
        if (isSaleReturn) com.example.data.api.BundleAndReturnRules.SALE_REFUND_METHODS
        else com.example.data.api.BundleAndReturnRules.PURCHASE_SETTLEMENT_METHODS
    }
    var selectedMethod by remember(isSaleReturn, isCreditDoc) {
        mutableStateOf(
            when {
                isSaleReturn && isCreditDoc -> "Potong Piutang"
                isSaleReturn -> "Tunai"
                !isSaleReturn && isCreditDoc -> "Potong Hutang"
                else -> "Refund Tunai"
            }
        )
    }
    var tglRetur by remember { mutableStateOf(FilterDateUtils.REFERENCE_TODAY_ISO) }
    var showDatePicker by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf(if (isSaleReturn) "Barang rusak / tukar item" else "Barang cacat / kadaluarsa dekat") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isSaleReturn) "Buat Retur Penjualan" else "Buat Retur Pembelian",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Ref: $docNumber • $partyName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FluentInfoBar(
            message = if (isSaleReturn) {
                "Stok barang yang diretur akan otomatis dikembalikan (+Stok) ke katalog."
            } else {
                "Stok barang yang diretur ke pemasok akan otomatis dikurangi (-Stok) dari katalog."
            },
            severity = InfoBarSeverity.INFO
        )

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Pilih Jumlah Barang Diretur") {
            maxQtyByName.entries.forEachIndexed { idx, (itemName, maxQty) ->
                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                val currentQty = qtyMap[itemName] ?: 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = itemName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Maks: $maxQty unit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FluentStepper(
                        value = currentQty,
                        onValueChange = { qtyMap[itemName] = it },
                        min = 0,
                        max = maxQty
                    )
                }
            }
        }

        FluentFormSection(title = if (isSaleReturn) "Metode Refund" else "Metode Penyelesaian") {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                methodOptions.forEach { method ->
                    FluentFilterChip(
                        label = method,
                        selected = selectedMethod == method,
                        onClick = { selectedMethod = method },
                        modifier = Modifier.testTag("return_method_${method.lowercase().replace(" ", "_")}")
                    )
                }
            }
            HorizontalDivider(color = colors.dividerColor)
            FluentFieldLabel("Tanggal Retur")
            FluentSecondaryButton(
                text = FilterDateUtils.formatShortDate(tglRetur),
                leadingIcon = FluentIcons.Calendar,
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth().testTag("return_date_button")
            )
            FluentFieldLabel("Alasan Retur", required = true)
            FluentTextBox(
                value = reason,
                onValueChange = { reason = it },
                placeholder = "Tulis alasan retur..."
            )
            HorizontalDivider(color = colors.dividerColor)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Estimasi Nilai Retur", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    FormatUtils.formatRupiah(estimatedTotal),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.roseText
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Proses Retur",
                leadingIcon = FluentIcons.ArrowReset,
                containerColor = FluentRose,
                onClick = {
                    val selected = qtyMap.filterValues { it > 0 }
                    if (selected.isEmpty()) {
                        errorMsg = "Pilih minimal 1 barang dengan jumlah > 0."
                    } else {
                        onSubmit(selected, estimatedTotal, reason.trim(), selectedMethod, tglRetur)
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("return_submit_button")
            )
        }
    }

    if (showDatePicker) {
        FluentDatePickerSheet(
            title = "Pilih Tanggal Retur",
            initialIso = tglRetur,
            onConfirmIso = {
                tglRetur = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

data class NewPurchaseSubmission(
    val supplier: String,
    val warehouse: String,
    val paymentMethod: String,
    val eta: String,
    val notes: String,
    val itemsSummary: String,
    val total: Long,
    val receiveImmediately: Boolean,
    val noFaktur: String = "",
    val potongan: Long = 0L,
    val biayaLain: Long = 0L,
    val jmlBayar: Long? = null,
    val jmlCicilan: Int = 0,
    val dueDateIso: String = "",
    val assignedBuyer: String = "",
    val openPdfAfterSave: Boolean = false
)

@Composable
fun EnhancedNewPoSheet(
    supplierOptions: List<String>,
    employeeOptions: List<String> = emptyList(),
    catalogItems: List<MasterItemEntity>,
    initialSupplier: String? = null,
    initialItems: Map<String, Int> = emptyMap(),
    defaultReceiveImmediately: Boolean = true,
    initialDraftSession: ActivePurchaseDraftSession? = null,
    initialLineNotes: Map<String, String> = emptyMap(),
    onDraftChanged: ((ActivePurchaseDraftSession, Map<String, String>, Boolean) -> Unit)? = null,
    onOpenAiReceipt: (() -> Unit)? = null,
    onPickFromMaster: ((ActivePurchaseDraftSession) -> Unit)? = null,
    onFetchLowStockSuggestions: (suspend (String?) -> List<LowStockSuggestionRow>)? = null,
    onCancel: () -> Unit,
    onCreate: (NewPurchaseSubmission) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()

    val warehouseOptions = remember {
        com.example.data.api.MasterLookupStore.current.warehouses.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    val buyerOptions = remember(employeeOptions) {
        listOf("Tanpa petugas khusus") + employeeOptions.filter { it.isNotBlank() }.distinct()
    }
    val resolvedSupplierOptions = remember(supplierOptions, initialSupplier, initialDraftSession) {
        (listOfNotNull(
            initialDraftSession?.supplier?.takeIf { it.isNotBlank() && it != "-" },
            initialSupplier?.takeIf { it.isNotBlank() && it != "-" }
        ) + supplierOptions)
            .filter { it.isNotBlank() }
            .distinct()
    }

    var receiveImmediately by remember(initialDraftSession, defaultReceiveImmediately) {
        mutableStateOf(initialDraftSession?.receiveImmediately ?: defaultReceiveImmediately)
    }
    var supplier by remember(initialDraftSession, initialSupplier, resolvedSupplierOptions) {
        mutableStateOf(
            initialDraftSession?.supplier?.takeIf { it.isNotBlank() && it != "-" }
                ?: initialSupplier?.takeIf { it.isNotBlank() && it != "-" }
                ?: resolvedSupplierOptions.firstOrNull().orEmpty()
        )
    }
    var warehouse by remember(initialDraftSession, warehouseOptions) {
        mutableStateOf(
            initialDraftSession?.warehouse?.takeIf { it.isNotBlank() && (warehouseOptions.isEmpty() || it in warehouseOptions) }
                ?: warehouseOptions.firstOrNull().orEmpty()
        )
    }
    var paymentMethod by remember(initialDraftSession) {
        mutableStateOf(initialDraftSession?.paymentMethod?.ifBlank { "Tempo 14 Hari" } ?: "Tempo 14 Hari")
    }
    var assignedBuyer by remember(initialDraftSession, buyerOptions) {
        mutableStateOf(
            initialDraftSession?.assignedBuyer?.takeIf { it.isNotBlank() && it in buyerOptions }
                ?: buyerOptions.first()
        )
    }
    var eta by remember(initialDraftSession) {
        mutableStateOf(initialDraftSession?.eta?.ifBlank { "27 Des 2026" } ?: "27 Des 2026")
    }
    var notes by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.notes.orEmpty()) }

    // Bagian tambahan dapat dilipat
    var noFaktur by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.noFaktur.orEmpty()) }
    var potonganText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.potonganText.orEmpty()) }
    var biayaLainText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.biayaLainText.orEmpty()) }
    var jmlBayarText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.jmlBayarText.orEmpty()) }
    var jmlCicilanText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.jmlCicilanText.orEmpty()) }
    var dueDateIso by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.dueDateIso.orEmpty()) }
    var openPdfAfterSave by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.openPdfAfterSave ?: true) }

    // Input produk massal: Filter Instan + Multi-Pilih Master + Barcode Scanner (TANPA dropdown barang)
    var showCatalogFilterDialog by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var scanNotice by remember { mutableStateOf<String?>(null) }

    val draftLines = remember(initialDraftSession, initialItems) {
        mutableStateMapOf<String, Int>().apply {
            val sourceMap = initialDraftSession?.draftLines?.ifEmpty { initialItems } ?: initialItems
            sourceMap.forEach { (name, qty) ->
                if (name.isNotBlank() && qty > 0) put(name, qty)
            }
        }
    }
    val lineNotes = remember(initialLineNotes, initialDraftSession) {
        mutableStateMapOf<String, String>().apply {
            initialLineNotes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
        }
    }
    var noteEditingItemName by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<LowStockSuggestionRow>>(emptyList()) }
    var showSuggestionsPanel by remember { mutableStateOf(false) }
    var isSuggestionsLoading by remember { mutableStateOf(false) }
    val checkedSuggestions = remember { mutableStateMapOf<String, Boolean>() }

    val itemByName = remember(catalogItems) { catalogItems.associateBy { it.name } }
    val computedSubtotal = draftLines.entries.sumOf { (name, qty) ->
        val cost = itemByName[name]?.cost ?: 0L
        cost * qty
    }
    var manualTotalText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.manualTotalText.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val buildSessionSnapshot: () -> ActivePurchaseDraftSession = {
        ActivePurchaseDraftSession(
            receiveImmediately = receiveImmediately,
            supplier = supplier,
            warehouse = warehouse,
            paymentMethod = paymentMethod,
            assignedBuyer = assignedBuyer,
            eta = eta,
            notes = notes,
            noFaktur = noFaktur,
            potonganText = potonganText,
            biayaLainText = biayaLainText,
            jmlBayarText = jmlBayarText,
            jmlCicilanText = jmlCicilanText,
            dueDateIso = dueDateIso,
            manualTotalText = manualTotalText,
            openPdfAfterSave = openPdfAfterSave,
            draftLines = draftLines.toMap()
        )
    }

    val potonganVal = potonganText.toLongOrNull() ?: 0L
    val biayaLainVal = biayaLainText.toLongOrNull() ?: 0L
    val baseAmount = if (manualTotalText.isNotBlank()) manualTotalText.toLongOrNull() ?: 0L else computedSubtotal
    val grandTotal = (baseAmount - potonganVal + biayaLainVal).coerceAtLeast(0L)

    val optionalFilledCount = listOf(
        noFaktur.isNotBlank(),
        potonganVal > 0L,
        biayaLainVal > 0L,
        jmlBayarText.isNotBlank(),
        jmlCicilanText.isNotBlank(),
        dueDateIso.isNotBlank()
    ).count { it }

    val draftLinesSnapshot = draftLines.toMap()
    val lineNotesSnapshot = lineNotes.toMap()
    LaunchedEffect(
        receiveImmediately, supplier, warehouse, paymentMethod, assignedBuyer, eta,
        notes, noFaktur, potonganText, biayaLainText, jmlBayarText, jmlCicilanText,
        dueDateIso, manualTotalText, openPdfAfterSave, draftLinesSnapshot, lineNotesSnapshot
    ) {
        val dirty = draftLinesSnapshot.isNotEmpty() ||
            lineNotesSnapshot.isNotEmpty() ||
            noFaktur.isNotBlank() ||
            notes.isNotBlank() ||
            manualTotalText.isNotBlank() ||
            potonganText.isNotBlank() ||
            biayaLainText.isNotBlank() ||
            jmlBayarText.isNotBlank()
        onDraftChanged?.invoke(buildSessionSnapshot(), lineNotesSnapshot, dirty)
    }

    noteEditingItemName?.let { targetItemName ->
        val matchedItem = itemByName[targetItemName]
        LineNoteMicroSheet(
            itemTitle = targetItemName,
            subtitle = matchedItem?.let { "SKU ${it.sku} • Qty ${draftLines[targetItemName] ?: 0} ${it.unit}" }
                ?: "Qty ${draftLines[targetItemName] ?: 0}",
            initialNote = lineNotes[targetItemName].orEmpty(),
            placeholder = "Catatan baris item (promo, expired, kemasan)...",
            quickPresets = listOf("Harga promo pemasok", "Cek tanggal kadaluarsa", "Kemasan karton", "Prioritas kirim"),
            onSave = { savedNote ->
                if (savedNote.isBlank()) lineNotes.remove(targetItemName) else lineNotes[targetItemName] = savedNote
                noteEditingItemName = null
            },
            onDismiss = { noteEditingItemName = null }
        )
    }

    if (showCatalogFilterDialog) {
        PurchaseCatalogFilterDialog(
            catalogItems = catalogItems,
            initialSupplier = supplier,
            onDismiss = { showCatalogFilterDialog = false },
            onInsertItems = { batch ->
                var added = 0
                batch.forEach { (name, qty) ->
                    if (name !in draftLines) {
                        draftLines[name] = qty.coerceAtLeast(1)
                        added++
                    } else {
                        draftLines[name] = (draftLines[name] ?: 0).coerceAtLeast(qty.coerceAtLeast(1))
                    }
                }
                scanNotice = if (added > 0) {
                    "$added produk dari filter ditambahkan ke daftar."
                } else {
                    "${batch.size} produk diperbarui di daftar."
                }
            }
        )
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Pindai Barang Pembelian",
            subtitle = "Barcode yang dipindai langsung masuk ke daftar barang",
            onDismiss = { showBarcodeScanner = false },
            onScanned = { code ->
                showBarcodeScanner = false
                val matched = catalogItems.firstOrNull {
                    it.sku.equals(code, true) || it.id.equals(code, true)
                }
                if (matched != null) {
                    draftLines[matched.name] = (draftLines[matched.name] ?: 0) + 1
                    scanNotice = "+1 ${matched.name} ditambahkan ke daftar."
                } else {
                    scanNotice = "Kode '$code' tidak ditemukan di katalog lokal."
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (receiveImmediately) "Pembelian Langsung (GRN)" else "Buat Rencana PO",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (receiveImmediately) {
                        "Lewati tahap PO — langsung terima barang, tambah stok & catat faktur."
                    } else {
                        "Susun daftar belanja & estimasi biaya; terima barang nanti."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onOpenAiReceipt != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.navPillActiveBg.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, alias.brandForeground1.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(FluentTheme.controls.button.height)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenAiReceipt)
                        .semantics { contentDescription = "Scan foto struk AI" }
                        .testTag("new_po_open_ai_receipt")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Toggle 2-Alur Pembelian: Rencana PO vs Beli Langsung (GRN)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentFilterChip(
                label = "Rencana PO",
                selected = !receiveImmediately,
                onClick = { receiveImmediately = false },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purchase_mode_po")
            )
            FluentFilterChip(
                label = "Beli Langsung (GRN)",
                selected = receiveImmediately,
                onClick = { receiveImmediately = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purchase_mode_direct")
            )
        }

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }
        if (scanNotice != null) {
            FluentInfoBar(scanNotice.orEmpty(), InfoBarSeverity.INFO, onDismiss = { scanNotice = null })
        }

        FluentFormSection(title = "Pemasok, Gudang & Tujuan") {
            FluentFieldLabel("Pemasok", required = true)
            FluentDropdownChip(
                selectedLabel = supplier.ifBlank { "Pilih Pemasok" },
                options = resolvedSupplierOptions,
                onSelect = { supplier = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Gudang Tujuan")
                    if (warehouseOptions.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = warehouse.ifBlank { warehouseOptions.first() },
                            options = warehouseOptions,
                            onSelect = { warehouse = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = warehouse,
                            onValueChange = { warehouse = it },
                            placeholder = "Default server"
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Cara Bayar")
                    val paymentTermOptions = remember(paymentMethod) {
                        val base = MasterLookupStore.current.enums.purchaseTerms
                            .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
                        if (paymentMethod.isNotBlank() && base.none { it.equals(paymentMethod, ignoreCase = true) }) {
                            listOf(paymentMethod) + base
                        } else {
                            base
                        }
                    }
                    FluentDropdownChip(
                        selectedLabel = paymentMethod,
                        options = paymentTermOptions,
                        onSelect = { paymentMethod = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (!receiveImmediately) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Petugas Belanja")
                        FluentDropdownChip(
                            selectedLabel = assignedBuyer,
                            options = buyerOptions,
                            onSelect = { assignedBuyer = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Target ETA")
                        FluentTextBox(
                            value = eta,
                            onValueChange = { eta = it },
                            placeholder = "27 Des 2026"
                        )
                    }
                }
            }
        }

        FluentFormSection(
            title = "${if (receiveImmediately) "Daftar Barang Dibeli" else "Daftar Belanja PO"} (${draftLines.size})"
        ) {
            // Aksi cepat massal TANPA dropdown: Filter & Masukkan + Pilih di Master + Scan Barcode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentPrimaryButton(
                    text = "Filter & Isi",
                    leadingIcon = FluentIcons.Filter,
                    onClick = { showCatalogFilterDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_po_open_filter_dialog_btn")
                )
                if (onPickFromMaster != null) {
                    FluentSecondaryButton(
                        text = "Pilih Master",
                        leadingIcon = FluentIcons.BoxRegular,
                        onClick = { onPickFromMaster(buildSessionSnapshot()) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_po_pick_from_master_btn")
                    )
                }
                FluentCompactIconButton(
                    iconRes = FluentIcons.BarcodeScanner,
                    contentDesc = "Pindai barcode barang",
                    onClick = { showBarcodeScanner = true },
                    modifier = Modifier.testTag("new_po_scan_barcode_button")
                )
            }
            if (onFetchLowStockSuggestions != null) {
                FluentSecondaryButton(
                    text = if (isSuggestionsLoading) "Memuat Saran Stok..." else "Saran Stok Menipis",
                    leadingIcon = FluentIcons.WarningFilled,
                    enabled = !isSuggestionsLoading,
                    onClick = {
                        scope.launch {
                            isSuggestionsLoading = true
                            showSuggestionsPanel = true
                            val serverList = onFetchLowStockSuggestions(supplier)
                            suggestions = if (serverList.isNotEmpty()) {
                                serverList
                            } else {
                                catalogItems
                                    .filter { com.example.data.StockPolicy.isNeedsReorder(it) }
                                    .take(20)
                                    .map { item ->
                                        LowStockSuggestionRow(
                                            kodeBarang = item.id,
                                            namaBarang = item.name,
                                            satuan = item.unit,
                                            stokAkhir = item.stock,
                                            stokMin = item.minStock,
                                            suggestedQty = com.example.data.StockPolicy.suggestedReorderQty(item),
                                            hargaBeli = item.cost,
                                            pemasok = item.supplier
                                        )
                                    }
                            }
                            checkedSuggestions.clear()
                            suggestions.forEach { checkedSuggestions[it.kodeBarang] = true }
                            isSuggestionsLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("new_po_low_stock_button")
                )
            }
            if (showSuggestionsPanel) {
                HorizontalDivider(color = colors.dividerColor)
                when {
                    isSuggestionsLoading -> Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    suggestions.isEmpty() -> Text(
                        text = "Semua stok barang untuk pemasok ini masih di atas batas minimum.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> {
                        Text(
                            text = "Saran Reorder (${suggestions.size} barang):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = alias.brandForeground1
                        )
                        suggestions.take(12).forEach { s ->
                            val isChecked = checkedSuggestions[s.kodeBarang] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Checkbox) { checkedSuggestions[s.kodeBarang] = !isChecked }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FluentCheckBox(
                                    checked = isChecked,
                                    onCheckedChange = { checkedSuggestions[s.kodeBarang] = it },
                                    contentDesc = "Pilih saran ${s.namaBarang}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.namaBarang,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Stok ${s.stokAkhir} / Min ${s.stokMin} • Saran +${s.suggestedQty} ${s.satuan}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        val pickedSug = suggestions.filter { checkedSuggestions[it.kodeBarang] == true }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FluentSecondaryButton(
                                text = "Tutup Saran",
                                onClick = { showSuggestionsPanel = false },
                                modifier = Modifier.weight(0.9f)
                            )
                            FluentPrimaryButton(
                                text = "Masukkan (${pickedSug.size})",
                                enabled = pickedSug.isNotEmpty(),
                                onClick = {
                                    pickedSug.forEach { s ->
                                        draftLines[s.namaBarang] = (draftLines[s.namaBarang] ?: 0) + s.suggestedQty
                                    }
                                    showSuggestionsPanel = false
                                },
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
            if (draftLines.isEmpty()) {
                Text(
                    text = "Belum ada barang. Gunakan Filter & Isi atau Pilih Master untuk menambah banyak produk sekaligus.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                HorizontalDivider(color = colors.dividerColor)
                draftLines.entries.toList().forEachIndexed { idx, (name, qty) ->
                    if (idx > 0) HorizontalDivider(color = alias.neutralStroke2)
                    val unitCost = itemByName[name]?.cost?.takeIf { it > 0L }
                    val lineSub = unitCost?.let { it * qty }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { draftLines.remove(name) }) {
                                FluentIcon(
                                    resId = FluentIcons.Delete,
                                    contentDescription = "Hapus $name",
                                    tint = colors.roseText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FluentStepper(
                                    value = qty,
                                    onValueChange = { nextQty ->
                                        if (nextQty <= 0) {
                                            draftLines.remove(name)
                                            lineNotes.remove(name)
                                        } else {
                                            draftLines[name] = nextQty
                                        }
                                    },
                                    min = 0,
                                    max = 999
                                )
                                val itemNote = lineNotes[name].orEmpty()
                                Surface(
                                    onClick = { noteEditingItemName = name },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (itemNote.isNotBlank()) alias.brandBackground2.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (itemNote.isNotBlank()) alias.brandForeground1.copy(alpha = 0.5f) else colors.cardBorder
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("po_line_note_btn_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FluentIcon(
                                            resId = FluentIcons.Edit,
                                            contentDescription = "Catatan $name",
                                            tint = if (itemNote.isNotBlank()) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (itemNote.isNotBlank()) "Catatan*" else "Catatan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (itemNote.isNotBlank()) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (lineSub != null) FormatUtils.formatRupiah(lineSub) else "—",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = alias.neutralForeground1
                                )
                                Text(
                                    text = if (unitCost != null) "$qty × ${FormatUtils.formatRupiah(unitCost)}" else "$qty × —",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        lineNotes[name]?.takeIf { it.isNotBlank() }?.let { notePreview ->
                            Text(
                                text = "Catatan: $notePreview",
                                style = MaterialTheme.typography.labelSmall,
                                color = alias.brandForeground1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        FluentCollapsibleSection(
            title = "Faktur, Potongan, Biaya & Cicilan",
            summaryBadge = if (optionalFilledCount > 0) "$optionalFilledCount terisi" else "Opsional"
        ) {
            FluentFieldLabel("No. Faktur / Surat Jalan")
            FluentTextBox(
                value = noFaktur,
                onValueChange = { noFaktur = it },
                placeholder = "Otomatis jika dikosongkan"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Potongan (Rp)")
                    FluentTextBox(
                        value = potonganText,
                        onValueChange = { if (it.all(Char::isDigit)) potonganText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Biaya Lain (Rp)")
                    FluentTextBox(
                        value = biayaLainText,
                        onValueChange = { if (it.all(Char::isDigit)) biayaLainText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Bayar / DP (Rp)")
                    FluentTextBox(
                        value = jmlBayarText,
                        onValueChange = { if (it.all(Char::isDigit)) jmlBayarText = it },
                        placeholder = "Auto sesuai cara bayar",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jml Cicilan")
                    FluentTextBox(
                        value = jmlCicilanText,
                        onValueChange = { if (it.all(Char::isDigit)) jmlCicilanText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
            FluentTextBox(
                value = dueDateIso,
                onValueChange = { dueDateIso = it },
                placeholder = "Otomatis sesuai termin bayar",
                leadingIcon = FluentIcons.Calendar
            )
        }

        FluentFormSection(title = if (receiveImmediately) "Nilai Pembelian & Catatan" else "Anggaran PO & Catatan") {
            FluentFieldLabel(if (receiveImmediately) "Subtotal / Total Pembelian (Rp)" else "Estimasi Anggaran PO (Rp)", required = true)
            FluentTextBox(
                value = manualTotalText,
                onValueChange = { if (it.all(Char::isDigit)) manualTotalText = it },
                placeholder = if (computedSubtotal > 0L) "Otomatis: ${FormatUtils.formatRupiah(computedSubtotal)}" else "Contoh: 5000000",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("new_po_total_input")
            )
            if (potonganVal > 0L || biayaLainVal > 0L || grandTotal > 0L) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (receiveImmediately) "Total Akhir Faktur" else "Total Anggaran Bersih",
                        style = MaterialTheme.typography.labelMedium,
                        color = alias.neutralForeground2
                    )
                    Text(
                        text = FormatUtils.formatRupiah(grandTotal),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForeground1
                    )
                }
            }
            FluentFieldLabel("Catatan")
            FluentTextBox(
                value = notes,
                onValueChange = { notes = it },
                placeholder = if (receiveImmediately) "Catatan penerimaan / promo pemasok..." else "Instruksi belanja untuk petugas..."
            )
            if (!receiveImmediately) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Checkbox) { openPdfAfterSave = !openPdfAfterSave },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentCheckBox(
                        checked = openPdfAfterSave,
                        onCheckedChange = { openPdfAfterSave = it },
                        contentDesc = "Buka pratinjau PDF PO setelah simpan"
                    )
                    Text(
                        text = "Langsung buka pratinjau PDF PO untuk cetak / bagikan",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(0.9f))
            FluentPrimaryButton(
                text = if (receiveImmediately) "Simpan Beli Langsung" else "Simpan Rencana PO",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val cleanDue = dueDateIso.trim()
                    when {
                        grandTotal <= 0L -> errorMsg = "Tambahkan item atau isi total nilai lebih dari Rp 0."
                        cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) ->
                            errorMsg = "Format Jatuh Tempo tidak valid. Gunakan YYYY-MM-DD."
                        else -> {
                            val summary = draftLines.entries.joinToString("||") { (name, qty) ->
                                val unitCost = itemByName[name]?.cost?.takeIf { it > 0L }
                                TransactionLineItem.encode(
                                    qty = qty,
                                    name = name,
                                    unitPrice = unitCost,
                                    lineTotal = unitCost?.let { it * qty }
                                )
                            }
                            val buyer = assignedBuyer.takeUnless { it == "Tanpa petugas khusus" }.orEmpty()
                            val lineNotesSummary = lineNotes.entries
                                .filter { (k, v) -> k in draftLines && v.isNotBlank() }
                                .joinToString("; ") { (k, v) -> "$k: $v" }
                            val mergedNotes = listOf(notes.trim(), lineNotesSummary.takeIf { it.isNotBlank() }?.let { "Catatan Item: $it" }.orEmpty())
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            onCreate(
                                NewPurchaseSubmission(
                                    supplier = supplier,
                                    warehouse = warehouse,
                                    paymentMethod = paymentMethod,
                                    eta = eta,
                                    notes = mergedNotes,
                                    itemsSummary = summary,
                                    total = grandTotal,
                                    receiveImmediately = receiveImmediately,
                                    noFaktur = noFaktur.trim(),
                                    potongan = potonganVal,
                                    biayaLain = biayaLainVal,
                                    jmlBayar = jmlBayarText.toLongOrNull(),
                                    jmlCicilan = jmlCicilanText.toIntOrNull() ?: 0,
                                    dueDateIso = cleanDue,
                                    assignedBuyer = buyer,
                                    openPdfAfterSave = !receiveImmediately && openPdfAfterSave
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1.3f).testTag("new_po_submit_button")
            )
        }
    }
}

@Composable
fun SupplierSettlementSheet(
    purchaseOrders: List<PurchaseOrderEntity>,
    supplierOptions: List<String> = emptyList(),
    isBusy: Boolean = false,
    onFetchServerPayables: (suspend (String) -> List<SupplierOpenPayableRow>?)? = null,
    onSubmitServerBatch: ((supplierName: String, items: List<BatchPayItem>, method: String, notes: String) -> Unit)? = null,
    onCancel: () -> Unit,
    onSubmit: (allocations: Map<PurchaseOrderEntity, Long>, method: String, notes: String) -> Unit
) {
    val colors = FluentTheme.colors
    val openPayables = remember(purchaseOrders) {
        purchaseOrders.filter { it.status == "Diterima" && it.remainingDebt > 0L }
    }
    val suppliersWithDebt = remember(openPayables, supplierOptions) {
        (openPayables.map { it.supplier } + supplierOptions).filter { it.isNotBlank() }.distinct().sorted()
    }
    var selectedSupplier by remember(suppliersWithDebt) {
        mutableStateOf(openPayables.firstOrNull()?.supplier ?: suppliersWithDebt.firstOrNull().orEmpty())
    }
    var serverPayables by remember { mutableStateOf<List<SupplierOpenPayableRow>?>(null) }
    var isLoadingServer by remember { mutableStateOf(false) }

    LaunchedEffect(selectedSupplier) {
        if (selectedSupplier.isBlank() || onFetchServerPayables == null) {
            serverPayables = null
            return@LaunchedEffect
        }
        isLoadingServer = true
        serverPayables = onFetchServerPayables(selectedSupplier)
        isLoadingServer = false
    }

    val usingServer = !serverPayables.isNullOrEmpty()
    val supplierInvoices = remember(openPayables, selectedSupplier) {
        openPayables.filter { it.supplier == selectedSupplier }
    }
    val checkedMap = remember(selectedSupplier, supplierInvoices, serverPayables) {
        mutableStateMapOf<String, Boolean>().apply {
            if (!serverPayables.isNullOrEmpty()) {
                serverPayables!!.forEach { put("${it.notrans}#${it.setoranKe}", true) }
            } else {
                supplierInvoices.forEach { put(it.poNumber, true) }
            }
        }
    }
    var method by remember { mutableStateOf("Transfer") }
    var notes by remember { mutableStateOf("Pelunasan multi-faktur pemasok") }

    val selectedServerRows = if (usingServer) {
        serverPayables!!.filter { checkedMap["${it.notrans}#${it.setoranKe}"] == true }
    } else emptyList()
    val selectedLocalInvoices = if (!usingServer) {
        supplierInvoices.filter { checkedMap[it.poNumber] == true }
    } else emptyList()

    val selectedCount = if (usingServer) selectedServerRows.size else selectedLocalInvoices.size
    val totalSettlement = if (usingServer) {
        selectedServerRows.sumOf { it.sisa }
    } else {
        selectedLocalInvoices.sumOf { it.remainingDebt }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pelunasan Pemasok (Multi-Faktur)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        if (suppliersWithDebt.isEmpty()) {
            FluentInfoBar("Seluruh faktur pemasok saat ini sudah lunas.", InfoBarSeverity.SUCCESS)
            FluentPrimaryButton("Tutup", onClick = onCancel, modifier = Modifier.fillMaxWidth())
        } else {
            FluentFormSection(title = if (usingServer) "Faktur Terbuka Server" else "Pilih Pemasok & Faktur Terbuka") {
                FluentFieldLabel("Pemasok")
                FluentDropdownChip(
                    selectedLabel = selectedSupplier,
                    options = suppliersWithDebt,
                    onSelect = { selectedSupplier = it },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = colors.dividerColor)
                when {
                    isLoadingServer -> Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    usingServer -> {
                        serverPayables!!.forEachIndexed { idx, row ->
                            if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                            val key = "${row.notrans}#${row.setoranKe}"
                            val checked = checkedMap[key] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Checkbox) { checkedMap[key] = !checked }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentCheckBox(
                                    checked = checked,
                                    onCheckedChange = { checkedMap[key] = it },
                                    contentDesc = "Pilih ${row.notrans}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${row.notrans} (Setoran #${row.setoranKe})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Tempo: ${FilterDateUtils.formatShortDate(row.tglSetor)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatRupiah(row.sisa),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.roseText
                                )
                            }
                        }
                    }
                    supplierInvoices.isEmpty() -> Text(
                        text = "Tidak ada hutang terbuka untuk pemasok $selectedSupplier.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> {
                        val (checkedInvoices, uncheckedInvoices) = supplierInvoices.partition { checkedMap[it.poNumber] == true }
                        val orderedInvoices = checkedInvoices + uncheckedInvoices
                        orderedInvoices.forEachIndexed { idx, inv ->
                            if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                            val checked = checkedMap[inv.poNumber] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Checkbox) { checkedMap[inv.poNumber] = !checked }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentCheckBox(
                                    checked = checked,
                                    onCheckedChange = { checkedMap[inv.poNumber] = it },
                                    contentDesc = "Pilih ${inv.poNumber}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inv.poNumber, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Tempo: ${FilterDateUtils.formatShortDate(inv.dueDateIso)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatRupiah(inv.remainingDebt),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.roseText
                                )
                            }
                        }
                    }
                }
            }

            FluentFormSection(title = "Detail Pelunasan") {
                FluentFieldLabel("Metode Pembayaran")
                FluentDropdownChip(
                    selectedLabel = method,
                    options = listOf("Transfer", "Tunai", "Bilyet Giro", "Debit"),
                    onSelect = { method = it },
                    modifier = Modifier.fillMaxWidth()
                )
                FluentFieldLabel("Catatan")
                FluentTextBox(value = notes, onValueChange = { notes = it }, placeholder = "Referensi bukti transfer...")
                HorizontalDivider(color = colors.dividerColor)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Pelunasan ($selectedCount tagihan)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FormatUtils.formatRupiah(totalSettlement), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldText)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isBusy) "Memproses..." else "Lunasi ($selectedCount)",
                    leadingIcon = FluentIcons.CheckmarkCircleFilled,
                    enabled = selectedCount > 0 && !isBusy,
                    containerColor = FluentEmerald,
                    onClick = {
                        if (usingServer && onSubmitServerBatch != null) {
                            val keterangan = listOf(method, notes.trim()).filter { it.isNotBlank() }.joinToString(" - ")
                            val batch = selectedServerRows.map { r ->
                                BatchPayItem(
                                    notrans = r.notrans,
                                    setoranKe = r.setoranKe,
                                    jmlBayar = r.sisa.toDouble(),
                                    keterangan = keterangan
                                )
                            }
                            onSubmitServerBatch(selectedSupplier, batch, method, notes)
                        } else {
                            val allocations = selectedLocalInvoices.associateWith { it.remainingDebt }
                            onSubmit(allocations, method, notes)
                        }
                    },
                    modifier = Modifier.weight(1.2f).testTag("supplier_settlement_submit")
                )
            }
        }
    }
}

@Composable
fun NewBilyetGiroSheet(
    supplierOptions: List<String>,
    poNumbers: List<String>,
    onCancel: () -> Unit,
    onCreate: (
        giroNumber: String,
        bankName: String,
        supplier: String,
        refPoNumber: String,
        dueDateIso: String,
        amount: Long,
        notes: String
    ) -> Unit
) {
    val bankOptions = remember {
        com.example.data.api.MasterLookupStore.current.banks.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    val defaultDueDate = remember { com.example.ui.FilterDateUtils.plusDaysIso(days = 30) }
    var giroNumber by remember { mutableStateOf("") }
    var bankName by remember(bankOptions) { mutableStateOf(bankOptions.firstOrNull().orEmpty()) }
    var supplier by remember(supplierOptions) { mutableStateOf(supplierOptions.firstOrNull().orEmpty()) }
    val poChoices = remember(poNumbers) { listOf("Tanpa Referensi PO") + poNumbers }
    var selectedRefPo by remember { mutableStateOf(poChoices.first()) }
    var dueDateIso by remember { mutableStateOf(defaultDueDate) }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Catat Bilyet Giro Baru", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Identitas Warkat Giro") {
            FluentFieldLabel("Nomor Bilyet Giro", required = true)
            FluentTextBox(
                value = giroNumber,
                onValueChange = { giroNumber = it },
                placeholder = "Nomor warkat giro",
                modifier = Modifier.testTag("new_giro_number_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Bank Penerbit")
                    if (bankOptions.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = bankName.ifBlank { bankOptions.first() },
                            options = bankOptions,
                            onSelect = { bankName = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = bankName,
                            onValueChange = { bankName = it },
                            placeholder = "Nama bank"
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
                    FluentTextBox(
                        value = dueDateIso,
                        onValueChange = { dueDateIso = it },
                        placeholder = defaultDueDate
                    )
                }
            }
            FluentFieldLabel("Pemasok", required = true)
            if (supplierOptions.isNotEmpty()) {
                FluentDropdownChip(
                    selectedLabel = supplier.ifBlank { supplierOptions.first() },
                    options = supplierOptions,
                    onSelect = { supplier = it },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                FluentTextBox(
                    value = supplier,
                    onValueChange = { supplier = it },
                    placeholder = "Nama pemasok"
                )
            }
            FluentFieldLabel("Referensi PO / Pembelian")
            FluentDropdownChip(
                selectedLabel = selectedRefPo,
                options = poChoices,
                onSelect = { selectedRefPo = it },
                modifier = Modifier.fillMaxWidth()
            )
            FluentFieldLabel("Nominal Giro (Rp)", required = true)
            FluentTextBox(
                value = amountText,
                onValueChange = { if (it.all(Char::isDigit)) amountText = it },
                placeholder = "Contoh: 4500000",
                leadingIcon = FluentIcons.Money,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("new_giro_amount_input")
            )
            FluentFieldLabel("Catatan")
            FluentTextBox(value = notes, onValueChange = { notes = it }, placeholder = "Keterangan pencairan giro...")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan Giro",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (giroNumber.isBlank() || amt <= 0L) {
                        errorMsg = "Nomor Bilyet Giro dan nominal wajib diisi."
                    } else {
                        val refPo = if (selectedRefPo == "Tanpa Referensi PO") "" else selectedRefPo
                        onCreate(giroNumber, bankName, supplier, refPo, dueDateIso, amt, notes)
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("new_giro_submit_button")
            )
        }
    }
}
