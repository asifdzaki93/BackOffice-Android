package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.api.MasterLookupStore
import com.example.data.api.PettyCashRequest
import com.example.data.api.RbacPermissions
import com.example.data.api.SetoranDenomItem
import com.example.data.api.SetoranKasirRequest
import com.example.data.api.CashDepositRow
import com.example.data.api.DepositSortOption
import com.example.ui.FormatUtils
import com.example.ui.OperationalUiState
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentCollapsibleSection
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentStepper
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.components.ThermalReceiptBottomSheet
import com.example.ui.components.formatCashReportThermalText
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTealDark
import com.example.ui.theme.FluentTheme

private enum class FinanceTab(val label: String) {
    PETTY_CASH("Petty Cash"),
    DEPOSITS("Setoran Kasir")
}

private val DEFAULT_CASH_GROUPS = listOf("Kantor", "Kasir", "Bank", "Operasional")
private val DEFAULT_CASH_TYPES = listOf("Masuk", "Keluar")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    state: OperationalUiState,
    rbac: RbacPermissions,
    onLoadPettyCash: (String) -> Unit,
    onSavePettyCash: (PettyCashRequest, () -> Unit) -> Unit,
    onTransferCash: (from: String, to: String, nominal: Double, keterangan: String, onSuccess: () -> Unit) -> Unit,
    onLoadDeposits: () -> Unit,
    onOpenDeposit: (saldoAwal: Double, catatan: String, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onLoadDepositSummary: (String) -> Unit = {},
    onClearDepositSummary: () -> Unit = {},
    onLoadDepositReceipt: (String) -> Unit = {},
    onClearDepositReceipt: () -> Unit = {},
    onSaveDeposit: (SetoranKasirRequest, () -> Unit) -> Unit,
    onNotify: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    var activeTab by remember { mutableStateOf(FinanceTab.PETTY_CASH) }
    var showRecordPettyCash by remember { mutableStateOf(false) }
    var showTransferCash by remember { mutableStateOf(false) }
    var showOpenDeposit by remember { mutableStateOf(false) }
    var showNewDeposit by remember { mutableStateOf(false) }
    var depositToClose by remember { mutableStateOf<CashDepositRow?>(null) }
    var receiptDepositNoTrans by remember { mutableStateOf<String?>(null) }
    var depositSort by remember { mutableStateOf(DepositSortOption.OPEN_FIRST) }
    val cashGroups = remember {
        MasterLookupStore.current.enums.pettyCashGroups.ifEmpty { DEFAULT_CASH_GROUPS }
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            FinanceTab.PETTY_CASH -> onLoadPettyCash(state.pettyCashGroup)
            FinanceTab.DEPOSITS -> onLoadDeposits()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinanceTab.entries.forEach { tab ->
                    FluentPillButton(
                        text = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag("finance_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        when (activeTab) {
            FinanceTab.PETTY_CASH -> {
                val totalIn = state.pettyCashRows.filter { it.isIncome }.sumOf { it.nominal }
                val totalOut = state.pettyCashRows.filter { !it.isIncome }.sumOf { it.nominal }
                val latestBalance = state.pettyCashRows.firstOrNull()?.saldo ?: (totalIn - totalOut)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(FluentEmerald, FluentTealDark)))
                                .padding(16.dp)
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FluentIcon(resId = FluentIcons.Wallet, tint = FluentTheme.colors.emeraldOnHero, modifier = Modifier.size(16.dp))
                                    Text("SALDO KAS · ${state.pettyCashGroup.uppercase()}", style = MaterialTheme.typography.labelSmall, color = FluentTheme.colors.emeraldOnHero)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(FormatUtils.formatRupiah(latestBalance), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Kas Masuk", style = MaterialTheme.typography.labelSmall, color = FluentTheme.colors.emeraldOnHero)
                                        Text("+ ${FormatUtils.formatRupiahCompact(totalIn)}", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Kas Keluar", style = MaterialTheme.typography.labelSmall, color = FluentTheme.colors.emeraldOnHero)
                                        Text("- ${FormatUtils.formatRupiahCompact(totalOut)}", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                cashGroups.forEach { grp ->
                                    FluentPillButton(
                                        text = grp,
                                        selected = state.pettyCashGroup.equals(grp, ignoreCase = true),
                                        onClick = { onLoadPettyCash(grp) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                if (rbac.canPettyCash) {
                                    FluentPrimaryButton(
                                        text = "Catat Kas",
                                        leadingIcon = FluentIcons.Add,
                                        onClick = { showRecordPettyCash = true },
                                        modifier = Modifier.weight(1f).testTag("finance_record_petty_cash_button")
                                    )
                                }
                                if (rbac.canTransferCash) {
                                    FluentSecondaryButton(
                                        text = "Transfer Kas",
                                        leadingIcon = FluentIcons.ArrowSwap,
                                        onClick = { showTransferCash = true },
                                        modifier = Modifier.weight(1f).testTag("finance_transfer_cash_button")
                                    )
                                }
                            }
                        }
                    }

                    if (state.isPettyCashLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.pettyCashRows.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Belum ada mutasi kas untuk kelompok ${state.pettyCashGroup}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(state.pettyCashRows) { row ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(row.keterangan, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("${row.tanggal} • ${row.jenis}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        val sign = if (row.isIncome) "+" else "-"
                                        Text(
                                            text = "$sign ${FormatUtils.formatRupiah(row.nominal)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (row.isIncome) colors.emeraldText else colors.roseText
                                        )
                                        if (row.saldo != 0L) {
                                            Text("Saldo ${FormatUtils.formatRupiahCompact(row.saldo)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FinanceTab.DEPOSITS -> {
                val sortedDeposits = remember(state.deposits, depositSort) {
                    when (depositSort) {
                        DepositSortOption.NEWEST -> state.deposits.sortedWith(compareByDescending<CashDepositRow> { it.tanggal }.thenByDescending { it.noTrans })
                        DepositSortOption.OLDEST -> state.deposits.sortedWith(compareBy<CashDepositRow> { it.tanggal }.thenBy { it.noTrans })
                        DepositSortOption.HIGHEST -> state.deposits.sortedByDescending { it.jmlSetor }
                        DepositSortOption.OPEN_FIRST -> state.deposits.sortedWith(compareByDescending<CashDepositRow> { it.isOpen }.thenByDescending { it.tanggal }.thenByDescending { it.noTrans })
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.activeDeposit?.let { active ->
                        item {
                            FluentCard(
                                modifier = Modifier.fillMaxWidth().testTag("finance_active_deposit_banner"),
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = "Shift Kasir Berjalan • #${active.noTrans}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accentBlue
                                            )
                                            Text(
                                                text = "Kasir: ${active.usrId} • Modal awal ${FormatUtils.formatRupiah(active.saldoAwal)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusBadge(
                                            text = "Berjalan",
                                            textColor = colors.accentBlue,
                                            backgroundColor = colors.navPillActiveBg
                                        )
                                    }
                                    if (rbac.canDeposits) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            FluentPrimaryButton(
                                                text = "Cek & Tutup",
                                                onClick = { depositToClose = active },
                                                modifier = Modifier.weight(1f).testTag("finance_active_deposit_close_btn")
                                            )
                                            FluentSecondaryButton(
                                                text = "Lihat Struk",
                                                leadingIcon = FluentIcons.Print,
                                                onClick = {
                                                    receiptDepositNoTrans = active.noTrans
                                                    onLoadDepositReceipt(active.noTrans)
                                                },
                                                modifier = Modifier.weight(0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (rbac.canDeposits) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentPrimaryButton(
                                    text = "Buka Setoran",
                                    leadingIcon = FluentIcons.Add,
                                    onClick = { showOpenDeposit = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("finance_open_deposit_button")
                                )
                                FluentSecondaryButton(
                                    text = "Setor Langsung",
                                    leadingIcon = FluentIcons.Calculator,
                                    onClick = { showNewDeposit = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("finance_new_deposit_button")
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${sortedDeposits.size} setoran",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FluentDropdownChip(
                                selectedLabel = depositSort.label,
                                options = DepositSortOption.entries.map { it.label },
                                onSelect = { picked ->
                                    depositSort = DepositSortOption.entries.firstOrNull { it.label == picked }
                                        ?: DepositSortOption.OPEN_FIRST
                                },
                                modifier = Modifier.testTag("finance_deposit_sort_dropdown")
                            )
                        }
                    }
                    if (state.isDepositsLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (sortedDeposits.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Belum ada riwayat setoran kasir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(sortedDeposits, key = { "${it.noTrans}_${it.tanggal}_${it.usrId}_${it.statusCode}" }) { d ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = listOfNotNull(
                                                    "Kasir: ${d.usrId}",
                                                    d.noTrans.takeIf { it.isNotBlank() }?.let { "#$it" }
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${d.tanggal} • ${d.catatan}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = FormatUtils.formatRupiah(d.jmlSetor),
                                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                color = if (d.isOpen) colors.accentBlue else colors.emeraldText
                                            )
                                            StatusBadge(
                                                text = d.status,
                                                textColor = if (d.isOpen) colors.accentBlue else colors.emeraldText,
                                                backgroundColor = if (d.isOpen) colors.navPillActiveBg.copy(alpha = 0.8f) else colors.emeraldBg
                                            )
                                        }
                                    }
                                    if (d.noTrans.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (d.isOpen && rbac.canDeposits) {
                                                FluentSecondaryButton(
                                                    text = "Cek & Tutup",
                                                    onClick = { depositToClose = d },
                                                    modifier = Modifier
                                                        .weight(1.1f)
                                                        .testTag("finance_close_deposit_${d.noTrans}")
                                                )
                                            }
                                            FluentSecondaryButton(
                                                text = "Lihat Struk",
                                                leadingIcon = FluentIcons.Print,
                                                onClick = {
                                                    receiptDepositNoTrans = d.noTrans
                                                    onLoadDepositReceipt(d.noTrans)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("finance_receipt_deposit_${d.noTrans}")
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
    }

    if (showRecordPettyCash) {
        RecordPettyCashSheet(
            defaultGroup = state.pettyCashGroup,
            isSubmitting = state.isSubmitting,
            onDismiss = { showRecordPettyCash = false },
            onSubmit = { req -> onSavePettyCash(req) { showRecordPettyCash = false } }
        )
    }

    if (showTransferCash) {
        TransferCashSheet(
            isSubmitting = state.isSubmitting,
            onDismiss = { showTransferCash = false },
            onSubmit = { f, t, nom, ket -> onTransferCash(f, t, nom, ket) { showTransferCash = false } }
        )
    }

    if (showOpenDeposit) {
        OpenDepositSheet(
            isSubmitting = state.isSubmitting,
            onDismiss = { showOpenDeposit = false },
            onSubmit = { saldo, note ->
                onOpenDeposit(saldo, note) { showOpenDeposit = false }
            }
        )
    }

    depositToClose?.let { target ->
        DepositDetailSheet(
            targetDeposit = target,
            summary = state.activeDepositSummary,
            isSummaryLoading = state.isDepositSummaryLoading,
            summaryError = state.depositSummaryError,
            isSubmitting = state.isSubmitting,
            onLoadSummary = onLoadDepositSummary,
            onDismiss = {
                depositToClose = null
                onClearDepositSummary()
            },
            onSubmit = { req ->
                onSaveDeposit(req) {
                    depositToClose = null
                    onClearDepositSummary()
                }
            }
        )
    }

    if (showNewDeposit) {
        DepositDetailSheet(
            isSubmitting = state.isSubmitting,
            onDismiss = { showNewDeposit = false },
            onSubmit = { req -> onSaveDeposit(req) { showNewDeposit = false } }
        )
    }

    receiptDepositNoTrans?.let { noTrans ->
        ThermalReceiptBottomSheet(
            title = "Laporan Kasir #$noTrans",
            isLoading = state.isDepositReceiptLoading,
            errorMessage = state.depositReceiptError,
            receiptText = state.depositReceiptPayload?.let(::formatCashReportThermalText),
            onRetry = { onLoadDepositReceipt(noTrans) },
            onNotify = onNotify,
            onDismiss = {
                receiptDepositNoTrans = null
                onClearDepositReceipt()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPettyCashSheet(
    defaultGroup: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PettyCashRequest) -> Unit
) {
    val cashGroups = remember {
        MasterLookupStore.current.enums.pettyCashGroups.ifEmpty { DEFAULT_CASH_GROUPS }
    }
    val cashTypes = remember {
        MasterLookupStore.current.enums.cashTypes.ifEmpty { DEFAULT_CASH_TYPES }
    }
    var kelompok by remember {
        mutableStateOf(defaultGroup.takeIf { it.isNotBlank() } ?: cashGroups.first())
    }
    var jenis by remember {
        mutableStateOf(
            cashTypes.firstOrNull { it.equals("Keluar", ignoreCase = true) }
                ?: cashTypes.first()
        )
    }
    var nominalText by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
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
            Text("Catat Transaksi Petty Cash", style = MaterialTheme.typography.titleMedium)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                cashTypes.forEach { type ->
                    FluentPillButton(
                        text = "KAS ${type.uppercase()}",
                        selected = jenis.equals(type, ignoreCase = true),
                        onClick = { jenis = type },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            FluentFormSection {
                FluentFieldLabel("Kelompok Kas")
                FluentDropdownChip(kelompok, cashGroups, { kelompok = it }, Modifier.fillMaxWidth())
                FluentFieldLabel("Nominal (Rp)", required = true)
                FluentTextBox(
                    value = nominalText,
                    onValueChange = { if (it.all(Char::isDigit)) nominalText = it },
                    placeholder = "150000",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                FluentFieldLabel("Keterangan", required = true)
                FluentTextBox(value = keterangan, onValueChange = { keterangan = it }, placeholder = "Pembelian ATK / Biaya listrik...")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Kas",
                    enabled = !isSubmitting,
                    onClick = {
                        val nom = nominalText.toDoubleOrNull() ?: 0.0
                        when {
                            nom <= 0.0 -> errorMsg = "Nominal harus lebih dari Rp 0."
                            keterangan.isBlank() -> errorMsg = "Keterangan wajib diisi."
                            else -> onSubmit(PettyCashRequest(kelompok = kelompok, jenis = jenis, keterangan = keterangan.trim(), nominal = nom))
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
private fun TransferCashSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Double, String) -> Unit
) {
    val cashGroups = remember {
        MasterLookupStore.current.enums.pettyCashGroups.ifEmpty { DEFAULT_CASH_GROUPS }
    }
    var fromGroup by remember {
        mutableStateOf(cashGroups.firstOrNull { it.equals("Kasir", ignoreCase = true) } ?: cashGroups.first())
    }
    var toGroup by remember {
        mutableStateOf(
            cashGroups.firstOrNull { it.equals("Kantor", ignoreCase = true) }
                ?: cashGroups.firstOrNull { !it.equals(fromGroup, ignoreCase = true) }
                ?: cashGroups.first()
        )
    }
    var nominalText by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("Transfer kas harian") }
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
            Text("Transfer Antar Kelompok Kas", style = MaterialTheme.typography.titleMedium)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection {
                FluentFieldLabel("Dari Kas")
                FluentDropdownChip(fromGroup, cashGroups, { fromGroup = it }, Modifier.fillMaxWidth())
                FluentFieldLabel("Ke Kas")
                FluentDropdownChip(toGroup, cashGroups, { toGroup = it }, Modifier.fillMaxWidth())
                FluentFieldLabel("Nominal Transfer (Rp)", required = true)
                FluentTextBox(
                    value = nominalText,
                    onValueChange = { if (it.all(Char::isDigit)) nominalText = it },
                    placeholder = "500000",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                FluentFieldLabel("Keterangan")
                FluentTextBox(value = keterangan, onValueChange = { keterangan = it }, placeholder = "Catatan transfer...")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Memproses..." else "Transfer",
                    enabled = !isSubmitting,
                    onClick = {
                        val nom = nominalText.toDoubleOrNull() ?: 0.0
                        when {
                            fromGroup == toGroup -> errorMsg = "Kas asal dan tujuan tidak boleh sama."
                            nom <= 0.0 -> errorMsg = "Nominal transfer harus lebih dari Rp 0."
                            else -> onSubmit(fromGroup, toGroup, nom, keterangan.trim().ifBlank { "Transfer kas" })
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}
