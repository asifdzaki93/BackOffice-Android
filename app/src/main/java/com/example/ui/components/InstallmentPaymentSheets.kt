package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.api.InstallmentScheduleRow
import com.example.data.api.MasterLookupStore
import com.example.data.api.ReceivablePaymentMode
import com.example.data.api.ReceivablePaymentRules
import com.example.data.api.SaleCreditSummary
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme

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

    val effectiveAmountVal = when (mode) {
        ReceivablePaymentMode.TERMIN -> (terminRemaining - potonganVal).coerceAtLeast(0L)
        ReceivablePaymentMode.PARTIAL -> partialAmountText.toLongOrNull() ?: 0L
        ReceivablePaymentMode.ALL_TERMINS -> (totalUnpaidRemaining - potonganVal).coerceAtLeast(0L)
    }
    val appliedPrincipal = effectiveAmountVal + potonganVal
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
