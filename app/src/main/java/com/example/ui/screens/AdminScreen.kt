package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EmployeeEntity
import com.example.data.api.AdminMenuEntry
import com.example.data.api.AdminUserRow
import com.example.data.api.MasterLookupStore
import com.example.data.api.RbacPermissions
import com.example.data.api.ServerStoreSettings
import com.example.data.api.UserCreateUpdateRequest
import java.util.Calendar
import java.util.Locale
import com.example.ui.OperationalUiState
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentCheckBox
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
import com.example.ui.components.FluentTextBox
import com.example.ui.components.FluentToggleSwitch
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.components.TypedConfirmSheetContent
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme

private enum class AdminTab(val label: String) {
    USERS("User & Akses"),
    STORE("Profil Toko"),
    LOGS("Audit Log"),
    BACKUP("Periode & Backup"),
    EXCEL("Mutasi Data")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    state: OperationalUiState,
    rbac: RbacPermissions,
    employees: List<EmployeeEntity> = emptyList(),
    onLoadUsers: () -> Unit,
    onSaveUser: (UserCreateUpdateRequest, () -> Unit) -> Unit,
    onDeactivateUser: (String, () -> Unit) -> Unit,
    onFetchUserMenus: suspend (String) -> List<AdminMenuEntry>?,
    onSaveUserMenus: (String, List<AdminMenuEntry>, () -> Unit) -> Unit,
    onLoadStoreSettings: () -> Unit,
    onSaveStoreSettings: (ServerStoreSettings) -> Unit,
    onOpenFullSystemSettings: () -> Unit = {},
    onLoadAuditLogs: (query: String, page: Int, sortDesc: Boolean) -> Unit,
    onLoadBackups: () -> Unit,
    onRunBackup: () -> Unit,
    onClosePeriod: (kodePeriode: String, () -> Unit) -> Unit,
    onRecalcKartuStok: (() -> Unit) -> Unit,
    onRequestResetCache: () -> Unit,
    onLoadExcelMetadata: (force: Boolean) -> Unit,
    onSelectExcelFormat: (String) -> Unit,
    onSetExcelExportAllSheets: (Boolean) -> Unit,
    onToggleExcelExportSheet: (String) -> Unit,
    onSetExcelIncludeInactive: (Boolean) -> Unit,
    onDownloadExcel: (com.example.data.api.ExcelTransferKind) -> Unit,
    onSelectExcelImportUri: (android.net.Uri) -> Unit,
    onClearExcelImportFile: () -> Unit,
    onSetExcelImportAllSheets: (Boolean) -> Unit,
    onToggleExcelImportSheet: (String) -> Unit,
    onSetExcelUpdateExisting: (Boolean) -> Unit,
    onSetExcelUpdateStock: (Boolean) -> Unit,
    onRunExcelDryRun: () -> Unit,
    onCommitExcelImport: () -> Unit,
    onNotify: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    var activeTab by remember { mutableStateOf(AdminTab.USERS) }
    var auditSearchInput by remember(state.auditLogsQuery) { mutableStateOf(state.auditLogsQuery) }
    var editingUser by remember { mutableStateOf<AdminUserRow?>(null) }
    var showUserEditor by remember { mutableStateOf(false) }
    var menuUserTarget by remember { mutableStateOf<AdminUserRow?>(null) }
    var deactivateTarget by remember { mutableStateOf<AdminUserRow?>(null) }
    var showClosePeriodConfirm by remember { mutableStateOf(false) }
    var showRecalcConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            AdminTab.USERS -> onLoadUsers()
            AdminTab.STORE -> onLoadStoreSettings()
            AdminTab.LOGS -> onLoadAuditLogs(state.auditLogsQuery, 1, state.auditLogsSortDesc)
            AdminTab.BACKUP -> onLoadBackups()
            AdminTab.EXCEL -> onLoadExcelMetadata(false)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminTab.entries.forEach { tab ->
                    FluentPillButton(
                        text = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        when (activeTab) {
            AdminTab.USERS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (rbac.canManageUsers) {
                        item {
                            FluentPrimaryButton(
                                text = "Tambah Pengguna Baru",
                                leadingIcon = FluentIcons.Add,
                                onClick = {
                                    editingUser = null
                                    showUserEditor = true
                                },
                                modifier = Modifier.fillMaxWidth().testTag("admin_add_user_button")
                            )
                        }
                    }
                    if (state.isAdminUsersLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.adminUsers.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Belum ada data pengguna dari server.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(state.adminUsers, key = { it.usrId }) { user ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text("${user.namaKaryawan} (${user.usrId})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("Level: ${user.usrLevel}${if (user.kodeKaryawan.isNotBlank()) " • Karyawan ${user.kodeKaryawan}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusBadge(
                                            text = if (user.isActive) "Aktif" else "Nonaktif",
                                            textColor = if (user.isActive) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            backgroundColor = if (user.isActive) colors.emeraldBg else colors.inputBackground
                                        )
                                    }
                                    if (rbac.canManageUsers) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                            FluentSecondaryButton(
                                                text = "Edit",
                                                leadingIcon = FluentIcons.Edit,
                                                onClick = {
                                                    editingUser = user
                                                    showUserEditor = true
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            FluentSecondaryButton(
                                                text = "Hak Akses",
                                                leadingIcon = FluentIcons.ShieldKeyhole,
                                                onClick = { menuUserTarget = user },
                                                modifier = Modifier.weight(1.2f)
                                            )
                                            if (user.isActive) {
                                                FluentSecondaryButton(
                                                    text = "Nonaktif",
                                                    onClick = { deactivateTarget = user },
                                                    modifier = Modifier.weight(1f)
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

            AdminTab.STORE -> {
                var nama by remember(state.storeSettings) { mutableStateOf(state.storeSettings.namaPerusahaan) }
                var alamat by remember(state.storeSettings) { mutableStateOf(state.storeSettings.alamat) }
                var telp by remember(state.storeSettings) { mutableStateOf(state.storeSettings.telp) }
                var updateHrg by remember(state.storeSettings) { mutableStateOf(state.storeSettings.updateHrgJual) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.isStoreSettingsLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else {
                        item {
                            FluentFormSection(title = "Profil Toko") {
                                FluentFieldLabel("Nama Toko / Usaha", required = true)
                                FluentTextBox(value = nama, onValueChange = { nama = it }, placeholder = "Toko Serba Ada")
                                FluentFieldLabel("Alamat Lengkap")
                                FluentTextBox(value = alamat, onValueChange = { alamat = it }, placeholder = "Jl. Pandanaran No. 1...")
                                FluentFieldLabel("Nomor Telepon")
                                FluentTextBox(value = telp, onValueChange = { telp = it }, placeholder = "024-...")
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("Sesuaikan Harga Jual Saat Kulakan", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                        Text("Harga jual ikut berubah otomatis saat harga beli bertambah.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    FluentToggleSwitch(checked = updateHrg, onCheckedChange = { updateHrg = it }, contentDesc = "Sesuaikan harga jual otomatis")
                                }
                            }
                        }
                        if (rbac.canStoreSettings) {
                            item {
                                FluentPrimaryButton(
                                    text = if (state.isSubmitting) "Menyimpan..." else "Simpan Pengaturan Toko",
                                    leadingIcon = FluentIcons.Save,
                                    enabled = !state.isSubmitting && nama.isNotBlank(),
                                    onClick = {
                                        onSaveStoreSettings(
                                            state.storeSettings.copy(
                                                namaPerusahaan = nama,
                                                alamat = alamat,
                                                telp = telp,
                                                updateHrgJual = updateHrg
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("admin_save_store_button")
                                )
                            }
                        }
                        item {
                            FluentSecondaryButton(
                                text = "Buka Pengaturan Toko Lengkap",
                                leadingIcon = FluentIcons.Settings,
                                onClick = onOpenFullSystemSettings,
                                modifier = Modifier.fillMaxWidth().testTag("admin_open_full_seting_button")
                            )
                        }
                    }
                }
            }

            AdminTab.LOGS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Audit Log Aktivitas Server", style = MaterialTheme.typography.titleSmall)
                                FluentSecondaryButton(
                                    text = if (state.auditLogsSortDesc) "Terbaru ↓" else "Terlama ↑",
                                    onClick = { onLoadAuditLogs(auditSearchInput.trim(), 1, !state.auditLogsSortDesc) }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FluentTextBox(
                                    value = auditSearchInput,
                                    onValueChange = { auditSearchInput = it },
                                    placeholder = "Cari user, aktivitas, atau no. ref...",
                                    leadingIcon = FluentIcons.Search,
                                    modifier = Modifier.weight(1f).testTag("admin_audit_search_input")
                                )
                                FluentPrimaryButton(
                                    text = "Cari",
                                    onClick = { onLoadAuditLogs(auditSearchInput.trim(), 1, state.auditLogsSortDesc) },
                                    modifier = Modifier.testTag("admin_audit_search_button")
                                )
                            }
                        }
                    }
                    if (state.isAuditLogsLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.auditLogs.isEmpty()) {
                        item {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Belum ada catatan audit log.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(state.auditLogs) { log ->
                            FluentCard(contentPadding = PaddingValues(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(log.usrId, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                                        Text(log.tanggal, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(log.activity, style = MaterialTheme.typography.bodySmall)
                                    if (log.noRef.isNotBlank() && log.noRef != "-") {
                                        Text("Ref: ${log.noRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        item {
                            PaginationFooter(
                                page = state.auditLogsPage,
                                hasMore = state.auditLogsHasMore,
                                onPrev = { onLoadAuditLogs(state.auditLogsQuery, (state.auditLogsPage - 1).coerceAtLeast(1), state.auditLogsSortDesc) },
                                onNext = { onLoadAuditLogs(state.auditLogsQuery, state.auditLogsPage + 1, state.auditLogsSortDesc) }
                            )
                        }
                    }
                }
            }

            AdminTab.BACKUP -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (rbac.canBackup) {
                        item {
                            FluentPrimaryButton(
                                text = if (state.isSubmitting) "Memproses Backup..." else "Jalankan Backup Database Server",
                                leadingIcon = FluentIcons.Save,
                                enabled = !state.isSubmitting,
                                onClick = onRunBackup,
                                modifier = Modifier.fillMaxWidth().testTag("admin_run_backup_button")
                            )
                        }
                    }

                    item {
                        FluentFormSection(title = "Daftar File Backup Server (${state.backups.size})") {
                            if (state.isBackupsLoading) {
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                }
                            } else if (state.backups.isEmpty()) {
                                Text("Belum ada file backup tercatat di server.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                state.backups.forEachIndexed { idx, b ->
                                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(b.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(b.createdAt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusBadge(text = b.sizeLabel, textColor = colors.accentBlue, backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }

                    // Zona Berbahaya & Pemeliharaan Sistem (Type-to-Confirm)
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.roseBg.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, colors.roseBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FluentIcon(resId = FluentIcons.WarningFilled, tint = colors.roseText, modifier = Modifier.size(17.dp))
                                    Text("Pemeliharaan Sistem & Zona Berbahaya", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.roseText)
                                }
                                if (rbac.canClosePeriod) {
                                    FluentSecondaryButton(
                                        text = "Tutup Periode Akuntansi",
                                        onClick = { showClosePeriodConfirm = true },
                                        modifier = Modifier.fillMaxWidth().testTag("admin_close_period_button")
                                    )
                                }
                                FluentSecondaryButton(
                                    text = "Rekalkulasi Kartu Stok Server",
                                    onClick = { showRecalcConfirm = true },
                                    modifier = Modifier.fillMaxWidth().testTag("admin_recalc_kartu_stok_button")
                                )
                                FluentPrimaryButton(
                                    text = "Reset Cache Lokal Perangkat",
                                    onClick = onRequestResetCache,
                                    containerColor = FluentRose,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_reset_cache_button")
                                )
                            }
                        }
                    }
                }
            }

            AdminTab.EXCEL -> AdminExcelTab(
                state = state,
                onRefreshMetadata = { onLoadExcelMetadata(true) },
                onSelectFormat = onSelectExcelFormat,
                onSetExportAllSheets = onSetExcelExportAllSheets,
                onToggleExportSheet = onToggleExcelExportSheet,
                onSetIncludeInactive = onSetExcelIncludeInactive,
                onDownloadExcel = onDownloadExcel,
                onSelectImportUri = onSelectExcelImportUri,
                onClearImportFile = onClearExcelImportFile,
                onSetImportAllSheets = onSetExcelImportAllSheets,
                onToggleImportSheet = onToggleExcelImportSheet,
                onSetUpdateExisting = onSetExcelUpdateExisting,
                onSetUpdateStock = onSetExcelUpdateStock,
                onRunDryRun = onRunExcelDryRun,
                onCommitImport = onCommitExcelImport,
                onNotify = onNotify
            )
        }
    }

    if (showUserEditor) {
        AdminUserEditorSheet(
            user = editingUser,
            employees = employees,
            isSubmitting = state.isSubmitting,
            onDismiss = { showUserEditor = false },
            onSubmit = { req -> onSaveUser(req) { showUserEditor = false } }
        )
    }

    menuUserTarget?.let { target ->
        UserMenusMatrixSheet(
            user = target,
            isSubmitting = state.isSubmitting,
            onFetchMenus = { onFetchUserMenus(target.usrId) },
            onDismiss = { menuUserTarget = null },
            onSave = { entries -> onSaveUserMenus(target.usrId, entries) { menuUserTarget = null } }
        )
    }

    deactivateTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { deactivateTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp)) {
                TypedConfirmSheetContent(
                    keyword = target.usrId,
                    message = "Nonaktifkan akun pengguna ${target.namaKaryawan} (${target.usrId})?",
                    warningNote = "Pengguna tidak akan dapat login sampai diaktifkan kembali.",
                    accentRose = colors.roseText,
                    onCancel = { deactivateTarget = null },
                    onConfirm = { onDeactivateUser(target.usrId) { deactivateTarget = null } }
                )
            }
        }
    }

    if (showClosePeriodConfirm) {
        val defaultPeriod = remember {
            val cal = Calendar.getInstance()
            String.format(Locale.US, "%04d%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }
        var kodePeriode by remember { mutableStateOf(defaultPeriod) }
        ModalBottomSheet(
            onDismissRequest = { showClosePeriodConfirm = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FluentFieldLabel("Kode Periode (YYYYMM)", required = true)
                FluentTextBox(value = kodePeriode, onValueChange = { kodePeriode = it }, placeholder = defaultPeriod)
                TypedConfirmSheetContent(
                    keyword = "TUTUP PERIODE",
                    message = "Menutup periode $kodePeriode akan mengunci saldo akhir periode pada database server.",
                    warningNote = "Pastikan backup database telah dibuat sebelum melanjutkan.",
                    accentRose = colors.roseText,
                    onCancel = { showClosePeriodConfirm = false },
                    onConfirm = { onClosePeriod(kodePeriode) { showClosePeriodConfirm = false } }
                )
            }
        }
    }

    if (showRecalcConfirm) {
        ModalBottomSheet(
            onDismissRequest = { showRecalcConfirm = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp)) {
                TypedConfirmSheetContent(
                    keyword = "REKALKULASI",
                    message = "Hitung ulang seluruh saldo Kartu Stok di server berdasarkan riwayat transaksi?",
                    warningNote = "Proses dapat memakan waktu beberapa detik tergantung jumlah transaksi.",
                    accentRose = colors.roseText,
                    onCancel = { showRecalcConfirm = false },
                    onConfirm = { onRecalcKartuStok { showRecalcConfirm = false } }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminUserEditorSheet(
    user: AdminUserRow?,
    employees: List<EmployeeEntity> = emptyList(),
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (UserCreateUpdateRequest) -> Unit
) {
    val employeeChoices = remember(employees) {
        listOf("Input manual") + employees.filter { it.isActive }.map { "${it.id} - ${it.name}" }
    }
    var selectedEmployeeLabel by remember(user, employeeChoices) {
        val pre = user?.kodeKaryawan?.takeIf { it.isNotBlank() }?.let { code ->
            employeeChoices.firstOrNull { it.startsWith("$code - ", ignoreCase = true) }
        }
        mutableStateOf(pre ?: employeeChoices.first())
    }
    var usrId by remember(user) { mutableStateOf(user?.usrId.orEmpty()) }
    var kodeKaryawan by remember(user) { mutableStateOf(user?.kodeKaryawan.orEmpty()) }
    var nama by remember(user) { mutableStateOf(user?.namaKaryawan.orEmpty()) }
    var level by remember(user) { mutableStateOf(user?.usrLevel ?: "Kasir") }
    var password by remember(user) { mutableStateOf("") }
    var aktif by remember(user) { mutableStateOf(user?.isActive ?: true) }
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
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (user != null) "Edit Pengguna" else "Tambah Pengguna Baru", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection {
                if (employeeChoices.size > 1) {
                    FluentFieldLabel("Pilih Cepat dari Master Karyawan")
                    FluentDropdownChip(
                        selectedLabel = selectedEmployeeLabel,
                        options = employeeChoices,
                        onSelect = { label ->
                            selectedEmployeeLabel = label
                            if (label != "Input manual") {
                                val empCode = label.substringBefore(" - ").trim()
                                val empName = label.substringAfter(" - ", "").trim()
                                kodeKaryawan = empCode
                                if (empName.isNotBlank()) nama = empName
                                if (user == null && usrId.isBlank() && empName.isNotBlank()) {
                                    usrId = empName.lowercase().replace(Regex("[^a-z0-9]"), "").take(12)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FluentFieldLabel("User ID Login", required = true)
                FluentTextBox(value = usrId, onValueChange = { usrId = it }, placeholder = "kasir01")
                FluentFieldLabel("Kode Karyawan")
                FluentTextBox(value = kodeKaryawan, onValueChange = { kodeKaryawan = it }, placeholder = "E0001")
                FluentFieldLabel("Nama Lengkap", required = true)
                FluentTextBox(value = nama, onValueChange = { nama = it }, placeholder = "Nama pengguna...")
                FluentFieldLabel("Level Akses")
                val userLevelOptions = remember(level) {
                    val base = MasterLookupStore.current.enums.userLevels
                        .ifEmpty { listOf("Administrator", "Kasir", "Gudang", "Supervisor") }
                    if (level.isNotBlank() && base.none { it.equals(level, ignoreCase = true) }) {
                        listOf(level) + base
                    } else {
                        base
                    }
                }
                FluentDropdownChip(level, userLevelOptions, { level = it }, Modifier.fillMaxWidth())
                FluentFieldLabel(if (user != null) "Password Baru (Kosongkan jika tetap)" else "Password API", required = user == null)
                FluentTextBox(value = password, onValueChange = { password = it }, placeholder = "••••••••")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Akun Aktif", style = MaterialTheme.typography.bodySmall)
                    FluentToggleSwitch(checked = aktif, onCheckedChange = { aktif = it }, contentDesc = "Status aktif user")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan",
                    enabled = !isSubmitting,
                    onClick = {
                        when {
                            usrId.isBlank() || nama.isBlank() -> errorMsg = "User ID dan Nama wajib diisi."
                            user == null && password.isBlank() -> errorMsg = "Password wajib diisi untuk pengguna baru."
                            else -> onSubmit(
                                UserCreateUpdateRequest(
                                    kodeKaryawan = kodeKaryawan.trim().ifBlank { usrId.trim() },
                                    usrId = usrId.trim(),
                                    namaKaryawan = nama.trim(),
                                    usrLevel = level,
                                    aktif = if (aktif) 1 else 0,
                                    apiPassword = password.trim().ifBlank { null }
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
private fun UserMenusMatrixSheet(
    user: AdminUserRow,
    isSubmitting: Boolean,
    onFetchMenus: suspend () -> List<AdminMenuEntry>?,
    onDismiss: () -> Unit,
    onSave: (List<AdminMenuEntry>) -> Unit
) {
    var loading by remember(user.usrId) { mutableStateOf(true) }
    val entries = remember(user.usrId) { mutableStateListOf<AdminMenuEntry>() }

    LaunchedEffect(user.usrId) {
        loading = true
        entries.clear()
        onFetchMenus()?.let { entries.addAll(it) }
        loading = false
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
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Hak Akses Menu · ${user.usrId}", style = MaterialTheme.typography.titleMedium)
            Text("Centang modul yang diizinkan untuk ${user.namaKaryawan}.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (loading) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            } else if (entries.isEmpty()) {
                Text("Daftar menu tidak tersedia dari server.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FluentSecondaryButton(
                        text = "Pilih Semua",
                        onClick = { for (i in entries.indices) entries[i] = entries[i].copy(enabled = true) },
                        modifier = Modifier.weight(1f)
                    )
                    FluentSecondaryButton(
                        text = "Hapus Semua",
                        onClick = { for (i in entries.indices) entries[i] = entries[i].copy(enabled = false) },
                        modifier = Modifier.weight(1f)
                    )
                }
                FluentFormSection(title = "Daftar Menu (${entries.count { it.enabled }} / ${entries.size} aktif)") {
                    entries.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Checkbox) {
                                    entries[idx] = entry.copy(enabled = !entry.enabled)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentCheckBox(
                                checked = entry.enabled,
                                onCheckedChange = { entries[idx] = entry.copy(enabled = it) },
                                contentDesc = entry.label
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text("${entry.idMenu} • ${entry.group}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Tutup", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Akses",
                    leadingIcon = FluentIcons.Save,
                    enabled = !isSubmitting && entries.isNotEmpty(),
                    onClick = { onSave(entries.toList()) },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}
