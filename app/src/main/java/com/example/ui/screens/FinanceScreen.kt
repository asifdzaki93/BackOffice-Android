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
import com.example.data.api.CashShiftRow
import com.example.data.api.CloseShiftRequest
import com.example.data.api.MasterLookupStore
import com.example.data.api.PettyCashRequest
import com.example.data.api.RbacPermissions
import com.example.data.api.SetoranDenomItem
import com.example.data.api.SetoranKasirRequest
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
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTealDark
import com.example.ui.theme.FluentTheme

private enum class FinanceTab(val label: String) {
    PETTY_CASH("Petty Cash"),
    SHIFTS("Shift Kasir"),
    DEPOSITS("Setoran Kasir")
}

private val DEFAULT_CASH_GROUPS = listOf("Kantor", "Kasir", "Bank", "Operasional")
private val DEFAULT_CASH_TYPES = listOf("Masuk", "Keluar")

private val IDR_DENOMS = listOf(
    Triple("KERTAS", 100_000L, "Rp 100.000"),
    Triple("KERTAS", 50_000L, "Rp 50.000"),
    Triple("KERTAS", 20_000L, "Rp 20.000"),
    Triple("KERTAS", 10_000L, "Rp 10.000"),
    Triple("KERTAS", 5_000L, "Rp 5.000"),
    Triple("KERTAS", 2_000L, "Rp 2.000"),
    Triple("KERTAS", 1_000L, "Rp 1.000"),
    Triple("LOGAM", 500L, "Rp 500")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    state: OperationalUiState,
    rbac: RbacPermissions,
    onLoadPettyCash: (String) -> Unit,
    onSavePettyCash: (PettyCashRequest, () -> Unit) -> Unit,
    onTransferCash: (from: String, to: String, nominal: Double, keterangan: String, onSuccess: () -> Unit) -> Unit,
    onLoadShifts: () -> Unit,
    onOpenShift: (saldoAwal: Double, catatan: String, onSuccess: () -> Unit) -> Unit,
    onCloseShift: (tid: String, req: CloseShiftRequest, onSuccess: () -> Unit) -> Unit,
    onLoadDeposits: () -> Unit,
    onSaveDeposit: (SetoranKasirRequest, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    var activeTab by remember { mutableStateOf(FinanceTab.PETTY_CASH) }
    var showRecordPettyCash by remember { mutableStateOf(false) }
    var showTransferCash by remember { mutableStateOf(false) }
    var showOpenShift by remember { mutableStateOf(false) }
    var shiftToClose by remember { mutableStateOf<CashShiftRow?>(null) }
    var showNewDeposit by remember { mutableStateOf(false) }
    val cashGroups = remember {
        MasterLookupStore.current.enums.pettyCashGroups.ifEmpty { DEFAULT_CASH_GROUPS }
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            FinanceTab.PETTY_CASH -> onLoadPettyCash(state.pettyCashGroup)
            FinanceTab.SHIFTS -> onLoadShifts()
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
                                    FluentIcon(resId = FluentIcons.Wallet, tint = Color(0xFFD1FAE5), modifier = Modifier.size(16.dp))
                                    Text("SALDO KAS · ${state.pettyCashGroup.uppercase()}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD1FAE5))
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(FormatUtils.formatRupiah(latestBalance), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Kas Masuk", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD1FAE5))
                                        Text("+ ${FormatUtils.formatRupiahCompact(totalIn)}", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Kas Keluar", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD1FAE5))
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

            FinanceTab.SHIFTS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FluentPrimaryButton(
                            text = "Buka Shift Kasir Baru",
                            leadingIcon = FluentIcons.Add,
                            onClick = { showOpenShift = true },
                            modifier = Modifier.fillMaxWidth().testTag("finance_open_shift_button")
                        )
                    }
                    if (state.isShiftsLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.shifts.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Belum ada data shift kasir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(state.shifts, key = { "${it.tid}_${it.tglBuka}" }) { s ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Kasir: ${s.usrId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text("Buka: ${s.tglBuka}${if (s.tid.isNotBlank()) " • #${s.tid}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusBadge(
                                            text = if (s.isOpen) "Aktif" else "Ditutup",
                                            textColor = if (s.isOpen) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            backgroundColor = if (s.isOpen) colors.emeraldBg else colors.inputBackground
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Modal Awal: ${FormatUtils.formatRupiah(s.saldoAwal)}", style = MaterialTheme.typography.labelSmall)
                                        Text("Tunai Aktual: ${FormatUtils.formatRupiah(s.tunaiAktual)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (s.isOpen && s.tid.isNotBlank()) {
                                        FluentSecondaryButton(
                                            text = "Tutup Shift Ini",
                                            onClick = { shiftToClose = s },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FinanceTab.DEPOSITS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (rbac.canDeposits) {
                        item {
                            FluentPrimaryButton(
                                text = "Buat Setoran Kasir (Hitung Pecahan)",
                                leadingIcon = FluentIcons.Calculator,
                                onClick = { showNewDeposit = true },
                                modifier = Modifier.fillMaxWidth().testTag("finance_new_deposit_button")
                            )
                        }
                    }
                    if (state.isDepositsLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.deposits.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Belum ada riwayat setoran kasir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(state.deposits) { d ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("Kasir: ${d.usrId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("${d.tanggal} • ${d.catatan}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(FormatUtils.formatRupiah(d.jmlSetor), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldText)
                                        StatusBadge(text = d.status, textColor = colors.accentBlue, backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f))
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

    if (showOpenShift) {
        OpenShiftSheet(
            isSubmitting = state.isSubmitting,
            onDismiss = { showOpenShift = false },
            onSubmit = { saldo, note -> onOpenShift(saldo, note) { showOpenShift = false } }
        )
    }

    shiftToClose?.let { s ->
        CloseShiftSheet(
            shift = s,
            isSubmitting = state.isSubmitting,
            onDismiss = { shiftToClose = null },
            onSubmit = { req -> onCloseShift(s.tid, req) { shiftToClose = null } }
        )
    }

    if (showNewDeposit) {
        NewDepositSheet(
            isSubmitting = state.isSubmitting,
            onDismiss = { showNewDeposit = false },
            onSubmit = { req -> onSaveDeposit(req) { showNewDeposit = false } }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenShiftSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Double, String) -> Unit
) {
    var saldoText by remember { mutableStateOf("200000") }
    var catatan by remember { mutableStateOf("") }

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
            Text("Buka Shift Kasir", style = MaterialTheme.typography.titleMedium)
            FluentFormSection {
                FluentFieldLabel("Saldo Awal / Modal Kasir (Rp)", required = true)
                FluentTextBox(
                    value = saldoText,
                    onValueChange = { if (it.all(Char::isDigit)) saldoText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                FluentFieldLabel("Catatan (Opsional)")
                FluentTextBox(value = catatan, onValueChange = { catatan = it }, placeholder = "Shift pagi...")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Membuka..." else "Buka Shift",
                    enabled = !isSubmitting,
                    onClick = { onSubmit(saldoText.toDoubleOrNull() ?: 0.0, catatan.trim()) },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloseShiftSheet(
    shift: CashShiftRow,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CloseShiftRequest) -> Unit
) {
    var tunaiText by remember { mutableStateOf(shift.saldoAwal.toString()) }
    var showNonCash by remember { mutableStateOf(false) }
    var kreditText by remember { mutableStateOf("0") }
    var kartuKreditText by remember { mutableStateOf("0") }
    var debetText by remember { mutableStateOf("0") }
    var poinText by remember { mutableStateOf("0") }
    var voucherText by remember { mutableStateOf("0") }
    var catatan by remember { mutableStateOf("") }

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
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Tutup Shift Kasir #${shift.tid}", style = MaterialTheme.typography.titleMedium)
            Text("Kasir ${shift.usrId} • Modal Awal ${FormatUtils.formatRupiah(shift.saldoAwal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FluentFormSection(title = "Rekap Kas Aktual") {
                FluentFieldLabel("Tunai Aktual di Laci (Rp)", required = true)
                FluentTextBox(
                    value = tunaiText,
                    onValueChange = { if (it.all(Char::isDigit)) tunaiText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                FluentSecondaryButton(
                    text = if (showNonCash) "Sembunyikan Non-Tunai" else "Isi Rincian Non-Tunai (Opsional)",
                    onClick = { showNonCash = !showNonCash },
                    modifier = Modifier.fillMaxWidth()
                )
                if (showNonCash) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Debit / EDC (Rp)")
                            FluentTextBox(
                                value = debetText,
                                onValueChange = { if (it.all(Char::isDigit)) debetText = it },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Kartu Kredit (Rp)")
                            FluentTextBox(
                                value = kartuKreditText,
                                onValueChange = { if (it.all(Char::isDigit)) kartuKreditText = it },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Piutang / Kredit (Rp)")
                            FluentTextBox(
                                value = kreditText,
                                onValueChange = { if (it.all(Char::isDigit)) kreditText = it },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Voucher (Rp)")
                            FluentTextBox(
                                value = voucherText,
                                onValueChange = { if (it.all(Char::isDigit)) voucherText = it },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                    FluentFieldLabel("Poin Ditukar (Rp)")
                    FluentTextBox(
                        value = poinText,
                        onValueChange = { if (it.all(Char::isDigit)) poinText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                FluentFieldLabel("Keterangan Tutup Shift")
                FluentTextBox(value = catatan, onValueChange = { catatan = it }, placeholder = "Opsional...")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menutup..." else "Tutup Shift",
                    enabled = !isSubmitting,
                    onClick = {
                        onSubmit(
                            CloseShiftRequest(
                                tunaiAktual = tunaiText.toDoubleOrNull() ?: 0.0,
                                kreditAktual = kreditText.toDoubleOrNull() ?: 0.0,
                                kartuKreditAktual = kartuKreditText.toDoubleOrNull() ?: 0.0,
                                debetAktual = debetText.toDoubleOrNull() ?: 0.0,
                                poinAktual = poinText.toDoubleOrNull() ?: 0.0,
                                voucherAktual = voucherText.toDoubleOrNull() ?: 0.0,
                                keterangan = catatan.trim().ifBlank { null }
                            )
                        )
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewDepositSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (SetoranKasirRequest) -> Unit
) {
    val colors = FluentTheme.colors
    val denomQty = remember { mutableStateMapOf<Long, Int>() }
    var saldoAwalText by remember { mutableStateOf("") }
    var jmlTransTunaiText by remember { mutableStateOf("") }
    var catatan by remember { mutableStateOf("Setoran kasir harian") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val totalSetor = IDR_DENOMS.sumOf { (_, nom, _) -> nom * (denomQty[nom] ?: 0) }
    val saldoAwalVal = saldoAwalText.toLongOrNull() ?: 0L
    val transTunaiVal = jmlTransTunaiText.toLongOrNull() ?: 0L
    val hasComparison = saldoAwalVal > 0L || transTunaiVal > 0L
    val expectedCash = saldoAwalVal + transTunaiVal
    val selisih = totalSetor - expectedCash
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
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Setoran Kasir & Hitung Pecahan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection(title = "Rincian Pecahan Uang") {
                IDR_DENOMS.forEach { (_, nom, label) ->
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

            FluentCollapsibleSection(
                title = "Pembanding Kas (Opsional)",
                subtitle = "Bandingkan modal awal + transaksi tunai terhadap setoran",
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
                if (hasComparison) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Target Kas: ${FormatUtils.formatRupiah(expectedCash)}",
                            style = MaterialTheme.typography.labelSmall,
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

            Text(
                text = "Total Setoran: ${FormatUtils.formatRupiah(totalSetor)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.emeraldText
            )
            FluentFieldLabel("Catatan Setoran")
            FluentTextBox(value = catatan, onValueChange = { catatan = it }, placeholder = "Setoran kasir shift sore...")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Setoran",
                    enabled = !isSubmitting,
                    onClick = {
                        if (totalSetor <= 0L) {
                            errorMsg = "Masukkan minimal satu pecahan uang untuk disetor."
                        } else {
                            val list = IDR_DENOMS.mapNotNull { (jenis, nom, _) ->
                                val qty = denomQty[nom] ?: 0
                                if (qty > 0) SetoranDenomItem(jenis = jenis, nominal = nom.toDouble(), jml = qty) else null
                            }
                            onSubmit(
                                SetoranKasirRequest(
                                    saldoAwal = saldoAwalVal.toDouble(),
                                    jmlSetor = totalSetor.toDouble(),
                                    jmlTransTunai = transTunaiVal.toDouble(),
                                    catatan = catatan.trim().ifBlank { null },
                                    denominations = list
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
