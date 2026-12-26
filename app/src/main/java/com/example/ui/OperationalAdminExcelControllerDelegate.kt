package com.example.ui

import android.content.Context
import android.net.Uri
import com.example.data.ExcelFileHelper
import com.example.data.api.AdminMenuEntry
import com.example.data.api.ApiResult
import com.example.data.api.ExcelTransferKind
import com.example.data.api.ExcelTransferRules
import com.example.data.api.ServerStoreSettings
import com.example.data.api.UserCreateUpdateRequest
import kotlinx.coroutines.launch
import java.io.File

internal fun OperationalController.loadAdminUsersImpl() {
    scope.launch {
        updateState { it.copy(isAdminUsersLoading = true) }
        when (val res = repo.fetchAdminUsers()) {
            is ApiResult.Success -> updateState { it.copy(adminUsers = res.data, isAdminUsersLoading = false) }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isAdminUsersLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> updateState { it.copy(isAdminUsersLoading = false) }
        }
    }
}

internal fun OperationalController.saveAdminUserImpl(req: UserCreateUpdateRequest, onSuccess: () -> Unit) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.saveAdminUser(req)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Pengguna ${req.usrId} berhasil disimpan.", false)
                loadAdminUsers()
                onSuccess()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.deactivateAdminUserImpl(usrId: String, onSuccess: () -> Unit) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.deactivateAdminUser(usrId)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Pengguna $usrId dinonaktifkan.", false)
                loadAdminUsers()
                onSuccess()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}

internal suspend fun OperationalController.fetchUserMenusImpl(usrId: String): List<AdminMenuEntry>? {
    return when (val res = repo.fetchAdminUserMenus(usrId)) {
        is ApiResult.Success -> res.data
        is ApiResult.Unauthorized -> {
            onUnauthorized()
            null
        }
        else -> null
    }
}

internal fun OperationalController.saveUserMenusImpl(
    usrId: String,
    entries: List<AdminMenuEntry>,
    onSuccess: () -> Unit
) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.saveAdminUserMenus(usrId, entries)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Hak akses menu $usrId disimpan.", false)
                onSuccess()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.loadStoreSettingsImpl() {
    scope.launch {
        updateState { it.copy(isStoreSettingsLoading = true) }
        when (val res = repo.fetchStoreSettings()) {
            is ApiResult.Success -> updateState { it.copy(storeSettings = res.data, isStoreSettingsLoading = false) }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isStoreSettingsLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> updateState { it.copy(isStoreSettingsLoading = false) }
        }
    }
}

internal fun OperationalController.saveStoreSettingsImpl(settings: ServerStoreSettings) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.saveStoreSettings(settings)) {
            is ApiResult.Success -> {
                updateState { it.copy(storeSettings = settings, isSubmitting = false) }
                onToast("Profil toko & pengaturan server disimpan.", false)
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.loadAuditLogsImpl(
    query: String = currentState.auditLogsQuery,
    page: Int = 1,
    sortDesc: Boolean = currentState.auditLogsSortDesc
) {
    scope.launch {
        updateState {
            it.copy(
                isAuditLogsLoading = true,
                auditLogsQuery = query,
                auditLogsSortDesc = sortDesc
            )
        }
        when (val res = repo.fetchAdminLogs(query = query, page = page, sortDesc = sortDesc)) {
            is ApiResult.Success -> updateState {
                it.copy(
                    auditLogs = res.data.rows,
                    auditLogsPage = page,
                    auditLogsHasMore = res.data.hasMore,
                    isAuditLogsLoading = false
                )
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isAuditLogsLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> updateState { it.copy(isAuditLogsLoading = false) }
        }
    }
}

internal fun OperationalController.loadBackupsImpl() {
    scope.launch {
        updateState { it.copy(isBackupsLoading = true) }
        when (val res = repo.fetchAdminBackups()) {
            is ApiResult.Success -> updateState { it.copy(backups = res.data, isBackupsLoading = false) }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isBackupsLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> updateState { it.copy(isBackupsLoading = false) }
        }
    }
}

internal fun OperationalController.runBackupImpl() {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.runAdminBackup()) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Backup database server berhasil dibuat.", false)
                loadBackups()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.closePeriodImpl(kodePeriode: String, onSuccess: () -> Unit) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.closeAdminPeriod(kodePeriode)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Tutup periode $kodePeriode berhasil dijalankan.", false)
                onSuccess()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.recalcKartuStokImpl(onSuccess: () -> Unit) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.recalcKartuStok()) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Rekalkulasi kartu stok selesai dijalankan.", false)
                onAfterStockChanged()
                onSuccess()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}

// ─── Admin Excel 8-Sheet Export / Template / Import ──────────────────────

internal fun OperationalController.loadExcelMetadataImpl(force: Boolean = false) {
    if (!force && currentState.excelMetadataLoaded) return
    scope.launch {
        updateState { it.copy(isExcelMetadataLoading = true, excelMetadataError = null) }
        when (val res = repo.fetchAdminExcelMetadata()) {
            is ApiResult.Success -> {
                val allNames = res.data.sheets.map { it.name }.toSet()
                updateState { cur ->
                    cur.copy(
                        excelMetadata = res.data,
                        excelMetadataLoaded = true,
                        isExcelMetadataLoading = false,
                        excelMetadataError = null,
                        excelFormat = if (cur.excelFormat in res.data.supportedFormats) {
                            cur.excelFormat
                        } else {
                            res.data.supportedFormats.firstOrNull() ?: "xlsx"
                        },
                        excelExportSelectedSheets = cur.excelExportSelectedSheets.intersect(allNames),
                        excelImportSelectedSheets = cur.excelImportSelectedSheets.intersect(allNames)
                    )
                }
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isExcelMetadataLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState {
                    it.copy(
                        isExcelMetadataLoading = false,
                        excelMetadataError = res.message
                    )
                }
            }
            is ApiResult.NetworkError -> {
                updateState {
                    it.copy(
                        isExcelMetadataLoading = false,
                        excelMetadataError = res.message
                    )
                }
            }
        }
    }
}

internal fun OperationalController.setExcelFormatImpl(format: String) {
    updateState { it.copy(excelFormat = ExcelTransferRules.normalizeFormat(format)) }
}

internal fun OperationalController.setExcelExportAllSheetsImpl(all: Boolean) {
    updateState { cur ->
        cur.copy(
            excelExportAllSheets = all,
            excelExportSelectedSheets = if (all) emptySet() else cur.excelExportSelectedSheets
        )
    }
}

internal fun OperationalController.toggleExcelExportSheetImpl(sheetName: String) {
    updateState { cur ->
        val next = cur.excelExportSelectedSheets.toMutableSet()
        if (!next.add(sheetName)) next.remove(sheetName)
        cur.copy(
            excelExportAllSheets = false,
            excelExportSelectedSheets = next
        )
    }
}

internal fun OperationalController.setExcelIncludeInactiveImpl(include: Boolean) {
    updateState { it.copy(excelIncludeInactive = include) }
}

internal fun OperationalController.downloadExcelImpl(context: Context, kind: ExcelTransferKind) {
    val cur = currentState
    if (cur.isExcelDownloading) return
    val allNames = cur.excelMetadata.sheets.map { it.name }
    val sheetsParam = if (cur.excelExportAllSheets) {
        "all"
    } else {
        ExcelTransferRules.buildSheetsQueryParam(cur.excelExportSelectedSheets, allNames)
    }
    if (sheetsParam.isBlank()) {
        onToast("Pilih minimal satu sheet sebelum mengunduh.", true)
        return
    }
    scope.launch {
        updateState {
            it.copy(
                isExcelDownloading = true,
                excelDownloadingKind = kind,
                excelDownloadError = null
            )
        }
        val appCtx = context.applicationContext
        when (
            val res = repo.downloadAdminExcel(
                kind = kind,
                sheets = sheetsParam,
                format = cur.excelFormat,
                includeInactive = if (kind == ExcelTransferKind.EXPORT) cur.excelIncludeInactive else false,
                targetDir = ExcelFileHelper.reportsCacheDir(appCtx)
            )
        ) {
            is ApiResult.Success -> {
                val saved = ExcelFileHelper.saveToDownloadsAndBuildMeta(
                    context = appCtx,
                    kind = kind,
                    cacheFile = res.data.file,
                    fileName = res.data.fileName,
                    mimeType = res.data.mimeType
                )
                updateState {
                    it.copy(
                        isExcelDownloading = false,
                        excelDownloadingKind = null,
                        excelLastSavedFile = saved,
                        excelDownloadError = null
                    )
                }
                onToast("${kind.label} tersimpan di Downloads: ${saved.fileName}", false)
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isExcelDownloading = false, excelDownloadingKind = null) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState {
                    it.copy(
                        isExcelDownloading = false,
                        excelDownloadingKind = null,
                        excelDownloadError = res.message
                    )
                }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState {
                    it.copy(
                        isExcelDownloading = false,
                        excelDownloadingKind = null,
                        excelDownloadError = res.message
                    )
                }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.selectExcelImportFileImpl(context: Context, uri: Uri) {
    scope.launch {
        updateState {
            it.copy(
                excelImportError = null,
                excelImportPreview = null,
                excelLastCommittedResult = null
            )
        }
        val result = ExcelFileHelper.copySelectedImportFile(context.applicationContext, uri)
        result.onSuccess { selected ->
            updateState {
                it.copy(
                    excelSelectedImportFile = selected,
                    excelImportError = null,
                    excelImportPreview = null,
                    excelLastCommittedResult = null
                )
            }
            onToast("File siap divalidasi: ${selected.fileName}", false)
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "File Excel tidak valid."
            updateState {
                it.copy(
                    excelSelectedImportFile = null,
                    excelImportError = msg,
                    excelImportPreview = null
                )
            }
            onToast(msg, true)
        }
    }
}

internal fun OperationalController.clearExcelImportFileImpl(context: Context) {
    ExcelFileHelper.clearImportCache(context.applicationContext)
    updateState {
        it.copy(
            excelSelectedImportFile = null,
            excelImportPreview = null,
            excelLastCommittedResult = null,
            excelImportError = null
        )
    }
}

internal fun OperationalController.setExcelImportAllSheetsImpl(all: Boolean) {
    updateState { cur ->
        cur.copy(
            excelImportAllSheets = all,
            excelImportSelectedSheets = if (all) emptySet() else cur.excelImportSelectedSheets,
            excelImportPreview = null,
            excelLastCommittedResult = null
        )
    }
}

internal fun OperationalController.toggleExcelImportSheetImpl(sheetName: String) {
    updateState { cur ->
        val next = cur.excelImportSelectedSheets.toMutableSet()
        if (!next.add(sheetName)) next.remove(sheetName)
        cur.copy(
            excelImportAllSheets = false,
            excelImportSelectedSheets = next,
            excelImportPreview = null,
            excelLastCommittedResult = null
        )
    }
}

internal fun OperationalController.setExcelUpdateExistingImpl(enabled: Boolean) {
    updateState {
        it.copy(
            excelUpdateExisting = enabled,
            excelImportPreview = null,
            excelLastCommittedResult = null
        )
    }
}

internal fun OperationalController.setExcelUpdateStockImpl(enabled: Boolean) {
    updateState {
        it.copy(
            excelUpdateStock = enabled,
            excelImportPreview = null,
            excelLastCommittedResult = null
        )
    }
}

private fun resolveImportSheetsParam(cur: OperationalUiState): String {
    val allNames = cur.excelMetadata.sheets.map { it.name }
    return if (cur.excelImportAllSheets) {
        "all"
    } else {
        ExcelTransferRules.buildSheetsQueryParam(cur.excelImportSelectedSheets, allNames)
    }
}

internal fun OperationalController.runExcelDryRunImportImpl() {
    val cur = currentState
    val selected = cur.excelSelectedImportFile
    if (selected == null) {
        onToast("Pilih file Excel (.xlsx / .xls) terlebih dahulu.", true)
        return
    }
    val sheetsParam = resolveImportSheetsParam(cur)
    if (sheetsParam.isBlank()) {
        onToast("Pilih minimal satu sheet untuk divalidasi.", true)
        return
    }
    val cacheFile = File(selected.cacheFilePath)
    if (!cacheFile.exists()) {
        updateState {
            it.copy(
                excelSelectedImportFile = null,
                excelImportPreview = null,
                excelImportError = "File sementara sudah tidak tersedia. Pilih ulang file Excel."
            )
        }
        return
    }
    scope.launch {
        updateState {
            it.copy(
                isExcelImporting = true,
                excelImportPhaseLabel = "Memvalidasi isi workbook (dry-run)...",
                excelImportError = null,
                excelLastCommittedResult = null
            )
        }
        when (
            val res = repo.importAdminExcel(
                file = cacheFile,
                fileName = selected.fileName,
                format = selected.extension,
                dryRun = true,
                sheets = sheetsParam,
                updateExisting = cur.excelUpdateExisting,
                updateStock = cur.excelUpdateStock
            )
        ) {
            is ApiResult.Success -> {
                updateState {
                    it.copy(
                        isExcelImporting = false,
                        excelImportPhaseLabel = null,
                        excelImportPreview = res.data,
                        excelImportError = null
                    )
                }
                if (res.data.totalErrors > 0) {
                    onToast("Ditemukan ${res.data.totalErrors} error. Impor diblokir sampai error nol.", true)
                } else if (res.data.totalRows == 0) {
                    onToast("Workbook tidak berisi baris data yang dapat diimpor.", true)
                } else {
                    onToast("Validasi lolos tanpa error. Siap diterapkan ke server.", false)
                }
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isExcelImporting = false, excelImportPhaseLabel = null) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState {
                    it.copy(
                        isExcelImporting = false,
                        excelImportPhaseLabel = null,
                        excelImportPreview = null,
                        excelImportError = res.message
                    )
                }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState {
                    it.copy(
                        isExcelImporting = false,
                        excelImportPhaseLabel = null,
                        excelImportPreview = null,
                        excelImportError = res.message
                    )
                }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.commitExcelImportImpl(context: Context) {
    val cur = currentState
    if (!ExcelTransferRules.canCommitImport(cur.excelImportPreview, cur.isExcelImporting)) {
        onToast("Jalankan pratinjau tanpa error terlebih dahulu sebelum menerapkan impor.", true)
        return
    }
    val selected = cur.excelSelectedImportFile ?: return
    val sheetsParam = resolveImportSheetsParam(cur)
    if (sheetsParam.isBlank()) return
    val cacheFile = File(selected.cacheFilePath)
    if (!cacheFile.exists()) {
        updateState {
            it.copy(
                excelSelectedImportFile = null,
                excelImportPreview = null,
                excelImportError = "File sementara sudah tidak tersedia. Pilih ulang file Excel."
            )
        }
        return
    }
    scope.launch {
        updateState {
            it.copy(
                isExcelImporting = true,
                excelImportPhaseLabel = "Menyimpan data master ke database server...",
                excelImportError = null
            )
        }
        when (
            val res = repo.importAdminExcel(
                file = cacheFile,
                fileName = selected.fileName,
                format = selected.extension,
                dryRun = false,
                sheets = sheetsParam,
                updateExisting = cur.excelUpdateExisting,
                updateStock = cur.excelUpdateStock
            )
        ) {
            is ApiResult.Success -> {
                ExcelFileHelper.clearImportCache(context.applicationContext)
                updateState {
                    it.copy(
                        isExcelImporting = false,
                        excelImportPhaseLabel = null,
                        excelImportPreview = null,
                        excelSelectedImportFile = null,
                        excelLastCommittedResult = res.data,
                        excelImportError = null
                    )
                }
                val totalChanged = res.data.totalInserted + res.data.totalUpdated
                onToast("Impor selesai: $totalChanged data diproses. Menyinkronkan katalog...", false)
                onRefreshLookups()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isExcelImporting = false, excelImportPhaseLabel = null) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState {
                    it.copy(
                        isExcelImporting = false,
                        excelImportPhaseLabel = null,
                        excelImportError = res.message
                    )
                }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState {
                    it.copy(
                        isExcelImporting = false,
                        excelImportPhaseLabel = null,
                        excelImportError = res.message
                    )
                }
                onToast(res.message, true)
            }
        }
    }
}
