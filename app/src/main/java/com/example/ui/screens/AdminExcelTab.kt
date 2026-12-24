package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExcelFileHelper
import com.example.data.api.ExcelImportResult
import com.example.data.api.ExcelImportSheetResult
import com.example.data.api.ExcelSavedFile
import com.example.data.api.ExcelTransferKind
import com.example.data.api.ExcelTransferRules
import com.example.ui.OperationalUiState
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentFilterChip
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentToggleSwitch
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme
import java.util.Locale

private enum class DataTransferSubTab(val label: String) {
    EXPORT("Ekspor"),
    IMPORT("Impor")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdminExcelTab(
    state: OperationalUiState,
    onRefreshMetadata: () -> Unit,
    onSelectFormat: (String) -> Unit,
    onSetExportAllSheets: (Boolean) -> Unit,
    onToggleExportSheet: (String) -> Unit,
    onSetIncludeInactive: (Boolean) -> Unit,
    onDownloadExcel: (ExcelTransferKind) -> Unit,
    onSelectImportUri: (android.net.Uri) -> Unit,
    onClearImportFile: () -> Unit,
    onSetImportAllSheets: (Boolean) -> Unit,
    onToggleImportSheet: (String) -> Unit,
    onSetUpdateExisting: (Boolean) -> Unit,
    onSetUpdateStock: (Boolean) -> Unit,
    onRunDryRun: () -> Unit,
    onCommitImport: () -> Unit,
    onNotify: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val tnum = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")

    val sheets = state.excelMetadata.sheets
    val formats = state.excelMetadata.supportedFormats.ifEmpty { listOf("xlsx", "xls") }
    val canDownload = !state.isExcelDownloading &&
        (state.excelExportAllSheets || state.excelExportSelectedSheets.isNotEmpty())
    val canDryRun = !state.isExcelImporting &&
        state.excelSelectedImportFile != null &&
        (state.excelImportAllSheets || state.excelImportSelectedSheets.isNotEmpty())
    val canCommit = ExcelTransferRules.canCommitImport(state.excelImportPreview, state.isExcelImporting)

    var activeSubTab by remember { mutableStateOf(DataTransferSubTab.EXPORT) }
    var showCommitConfirm by remember { mutableStateOf(false) }
    var schemaExpanded by remember { mutableStateOf(false) }
    val expandedPreviewSheets = remember { mutableStateMapOf<String, Boolean>() }
    val expandedSchemaSheets = remember { mutableStateMapOf<String, Boolean>() }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSelectImportUri(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented sub-tab Ekspor | Impor yang selalu mudah dijangkau di sisi atas
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.inputBackground,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DataTransferSubTab.entries.forEach { tab ->
                        val isSelected = activeSubTab == tab
                        val icon = if (tab == DataTransferSubTab.EXPORT) {
                            FluentIcons.Download
                        } else {
                            FluentIcons.DocumentTable
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { activeSubTab = tab }
                                .testTag("data_transfer_tab_${tab.name.lowercase(Locale.ROOT)}"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, colors.cardBorder) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                FluentIcon(
                                    resId = icon,
                                    tint = if (isSelected) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeSubTab == DataTransferSubTab.EXPORT) {
                // ─── Section 1: Ekspor & Template ────────────────────────────────
                item {
                    FluentFormSection(title = "Ekspor & Template Excel (8-Sheet SIMPOS)") {
                    Text(
                        text = "Format workbook kompatibel penuh dengan Template Grosir.xls milik KASIR.exe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Format File",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        formats.forEach { fmt ->
                            val label = if (fmt == "xlsx") ".xlsx (Disarankan)" else ".xls"
                            FluentFilterChip(
                                label = label,
                                selected = state.excelFormat == fmt,
                                onClick = { onSelectFormat(fmt) },
                                modifier = Modifier.testTag("excel_format_$fmt")
                            )
                        }
                    }

                    Text(
                        text = "Cakupan Sheet",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentFilterChip(
                            label = "Semua (${sheets.size})",
                            selected = state.excelExportAllSheets,
                            onClick = { onSetExportAllSheets(true) },
                            modifier = Modifier.testTag("excel_export_sheet_all")
                        )
                        sheets.forEach { sheet ->
                            FluentFilterChip(
                                label = sheet.name,
                                selected = !state.excelExportAllSheets && sheet.name in state.excelExportSelectedSheets,
                                onClick = { onToggleExportSheet(sheet.name) },
                                modifier = Modifier.testTag("excel_export_sheet_${sheet.name.lowercase(Locale.ROOT)}")
                            )
                        }
                    }

                    ExcelToggleRow(
                        title = "Sertakan data non-aktif",
                        subtitle = "Khusus untuk unduhan Ekspor Data Master.",
                        checked = state.excelIncludeInactive,
                        onCheckedChange = onSetIncludeInactive,
                        testTag = "excel_include_inactive_toggle"
                    )

                    if (!state.excelDownloadError.isNullOrBlank()) {
                        FluentInfoBar(
                            message = state.excelDownloadError,
                            severity = InfoBarSeverity.ERROR,
                            title = "Unduhan Gagal"
                        )
                    }

                    if (state.isExcelDownloading) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Mengunduh ${state.excelDownloadingKind?.label ?: "Excel"} (${state.excelFormat})...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentPrimaryButton(
                            text = if (state.isExcelDownloading && state.excelDownloadingKind == ExcelTransferKind.EXPORT) {
                                "Mengunduh..."
                            } else "Ekspor Data",
                            leadingIcon = FluentIcons.Download,
                            enabled = canDownload,
                            onClick = { onDownloadExcel(ExcelTransferKind.EXPORT) },
                            modifier = Modifier.weight(1.1f).testTag("excel_export_button")
                        )
                        FluentSecondaryButton(
                            text = if (state.isExcelDownloading && state.excelDownloadingKind == ExcelTransferKind.TEMPLATE) {
                                "Mengunduh..."
                            } else "Template",
                            leadingIcon = FluentIcons.DocumentTable,
                            enabled = canDownload,
                            onClick = { onDownloadExcel(ExcelTransferKind.TEMPLATE) },
                            modifier = Modifier.weight(0.9f).testTag("excel_template_button")
                        )
                    }

                    if (!state.excelExportAllSheets && state.excelExportSelectedSheets.isEmpty()) {
                        Text(
                            text = "Pilih minimal satu sheet untuk mengaktifkan tombol unduh.",
                            style = MaterialTheme.typography.labelSmall,
                            color = alias.statusWarningFg
                        )
                    }
                }
            }

            // ─── Kartu File Tersimpan di Downloads ───────────────────────────
            state.excelLastSavedFile?.let { saved ->
                item {
                    SavedExcelFileCard(
                        saved = saved,
                        onOpen = {
                            ExcelFileHelper.openSavedExcel(context, saved)
                                .onFailure { onNotify(it.localizedMessage ?: "Gagal membuka file.", true) }
                        },
                        onShare = {
                            ExcelFileHelper.shareSavedExcel(context, saved)
                                .onFailure { onNotify(it.localizedMessage ?: "Gagal membagikan file.", true) }
                        }
                    )
                }
            }

            // ─── Section 2: Impor Data Master (2 Tahap) ──────────────────────
            } else {
            item {
                FluentFormSection(title = "Impor Data Master (Validasi 2 Tahap)") {
                    state.excelLastCommittedResult?.let { done ->
                        FluentInfoBar(
                            title = "Impor Berhasil Disimpan",
                            message = "${done.totalInserted} baru, ${done.totalUpdated} diperbarui, ${done.totalSkipped} dilewati dari ${done.fileName}. Sinkronisasi katalog sedang dijalankan.",
                            severity = InfoBarSeverity.SUCCESS
                        )
                    }

                    val selectedFile = state.excelSelectedImportFile
                    if (selectedFile == null) {
                        FluentSecondaryButton(
                            text = "Pilih File Excel (.xlsx / .xls)",
                            leadingIcon = FluentIcons.DocumentTable,
                            enabled = !state.isExcelImporting,
                            onClick = {
                                filePicker.launch(
                                    arrayOf(
                                        ExcelTransferRules.XLSX_MIME,
                                        ExcelTransferRules.XLS_MIME,
                                        "application/octet-stream"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("excel_pick_file_button")
                        )
                        Text(
                            text = "Maks. ukuran file 50 MB. Perubahan tidak akan disimpan ke database sebelum lolos validasi dry-run (0 error).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.DocumentTable,
                                    tint = alias.brandForeground1,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedFile.fileName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${selectedFile.extension.uppercase(Locale.ROOT)} • ${ExcelTransferRules.formatByteSize(selectedFile.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    enabled = !state.isExcelImporting,
                                    onClick = onClearImportFile,
                                    modifier = Modifier.testTag("excel_clear_file_button")
                                ) {
                                    FluentIcon(
                                        resId = FluentIcons.Delete,
                                        contentDescription = "Hapus file terpilih",
                                        tint = colors.roseText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Sheet yang Diimpor",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentFilterChip(
                            label = "Semua (${sheets.size})",
                            selected = state.excelImportAllSheets,
                            onClick = { onSetImportAllSheets(true) },
                            modifier = Modifier.testTag("excel_import_sheet_all")
                        )
                        sheets.forEach { sheet ->
                            FluentFilterChip(
                                label = sheet.name,
                                selected = !state.excelImportAllSheets && sheet.name in state.excelImportSelectedSheets,
                                onClick = { onToggleImportSheet(sheet.name) },
                                modifier = Modifier.testTag("excel_import_sheet_${sheet.name.lowercase(Locale.ROOT)}")
                            )
                        }
                    }
                    Text(
                        text = "Urutan dependensi server: ${sheets.joinToString(" → ") { it.name }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ExcelToggleRow(
                        title = "Perbarui data yang sudah ada",
                        subtitle = "Jika nonaktif, baris dengan kode lama akan dilewati.",
                        checked = state.excelUpdateExisting,
                        onCheckedChange = onSetUpdateExisting,
                        testTag = "excel_update_existing_toggle"
                    )
                    ExcelToggleRow(
                        title = "Ikut perbarui stok opname",
                        subtitle = "Default mati demi keamanan stok fisik berjalan.",
                        checked = state.excelUpdateStock,
                        onCheckedChange = onSetUpdateStock,
                        testTag = "excel_update_stock_toggle"
                    )
                    if (state.excelUpdateStock) {
                        FluentInfoBar(
                            message = "Mode perbarui stok aktif. Kolom STOK OPNAME di workbook akan menimpa saldo stok di server saat commit.",
                            severity = InfoBarSeverity.WARNING
                        )
                    }

                    if (!state.excelImportError.isNullOrBlank()) {
                        FluentInfoBar(
                            message = state.excelImportError,
                            severity = InfoBarSeverity.ERROR,
                            title = "Gagal Validasi / Impor"
                        )
                    }

                    if (state.isExcelImporting) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = state.excelImportPhaseLabel ?: "Memproses workbook...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FluentSecondaryButton(
                        text = if (state.isExcelImporting && state.excelImportPreview == null) {
                            "Memvalidasi..."
                        } else "Validasi & Pratinjau (Dry-Run)",
                        leadingIcon = FluentIcons.Filter,
                        enabled = canDryRun,
                        onClick = onRunDryRun,
                        modifier = Modifier.fillMaxWidth().testTag("excel_dry_run_button")
                    )

                    state.excelImportPreview?.let { preview ->
                        HorizontalDivider(color = colors.dividerColor)
                        ExcelImportPreviewSection(
                            preview = preview,
                            tnumStyle = tnum,
                            expandedSheets = expandedPreviewSheets,
                            onToggleSheet = { name ->
                                expandedPreviewSheets[name] = !(expandedPreviewSheets[name] ?: false)
                            }
                        )
                        FluentPrimaryButton(
                            text = when {
                                preview.totalErrors > 0 -> "Impor Diblokir (${preview.totalErrors} Error)"
                                preview.totalRows == 0 -> "Tidak Ada Baris untuk Diimpor"
                                else -> "Terapkan Impor ke Server"
                            },
                            leadingIcon = if (canCommit) FluentIcons.CheckmarkCircleFilled else FluentIcons.LockClosed,
                            enabled = canCommit,
                            onClick = { showCommitConfirm = true },
                            modifier = Modifier.fillMaxWidth().testTag("excel_commit_import_button")
                        )
                    }
                }
            }
            }

            // ─── Section 3: Referensi Skema Kolom 8 Sheet ────────────────────
            item {
                FluentCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { schemaExpanded = !schemaExpanded }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Skema & Kolom Resmi (${sheets.size} Sheet)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (state.excelMetadataLoaded) "Dimuat dari server • Ketuk untuk lihat kolom" else "Gunakan default lokal • Ketuk untuk segarkan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onRefreshMetadata,
                                    enabled = !state.isExcelMetadataLoading,
                                    modifier = Modifier.testTag("excel_refresh_metadata_button")
                                ) {
                                    if (state.isExcelMetadataLoading) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        FluentIcon(resId = FluentIcons.ArrowSync, contentDescription = "Muat ulang metadata", modifier = Modifier.size(18.dp))
                                    }
                                }
                                FluentIcon(
                                    resId = if (schemaExpanded) FluentIcons.ChevronDown else FluentIcons.ChevronRight,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        if (!state.excelMetadataError.isNullOrBlank()) {
                            FluentInfoBar(
                                message = state.excelMetadataError,
                                severity = InfoBarSeverity.WARNING
                            )
                        }

                        AnimatedVisibility(visible = schemaExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                sheets.forEach { sheet ->
                                    val isOpen = expandedSchemaSheets[sheet.name] == true
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        color = colors.inputBackground,
                                        border = BorderStroke(1.dp, colors.cardBorder)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { expandedSchemaSheets[sheet.name] = !isOpen },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${sheet.dependencyOrder}. ${sheet.name} (${sheet.tableName})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "${sheet.columns.size} kolom",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            AnimatedVisibility(visible = isOpen) {
                                                if (sheet.columns.isEmpty()) {
                                                    Text(
                                                        text = "Tekan ikon sinkron untuk memuat daftar kolom dari server.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    Text(
                                                        text = sheet.columns.joinToString(", "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }
        }
    }

    if (showCommitConfirm && state.excelImportPreview != null) {
        val preview = state.excelImportPreview
        ModalBottomSheet(
            onDismissRequest = { showCommitConfirm = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Konfirmasi Terapkan Impor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Data dari ${preview.fileName} akan disimpan secara atomik ke database server dan dicatat di audit log.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExcelKpiStrip(preview = preview, tnumStyle = tnum)
                if (state.excelUpdateStock) {
                    FluentInfoBar(
                        message = "Perbarui stok opname AKTIF — saldo stok fisik server akan ikut berubah.",
                        severity = InfoBarSeverity.WARNING
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentSecondaryButton(
                        text = "Batal",
                        onClick = { showCommitConfirm = false },
                        modifier = Modifier.weight(1f)
                    )
                    FluentPrimaryButton(
                        text = "Ya, Terapkan",
                        leadingIcon = FluentIcons.CheckmarkCircleFilled,
                        onClick = {
                            showCommitConfirm = false
                            onCommitImport()
                        },
                        modifier = Modifier.weight(1.2f).testTag("excel_confirm_commit_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedExcelFileCard(
    saved: ExcelSavedFile,
    onOpen: () -> Unit,
    onShare: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    FluentCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    FluentIcon(
                        resId = FluentIcons.CheckmarkCircleFilled,
                        tint = alias.statusSuccessFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "File Tersimpan di Downloads",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = alias.statusSuccessFg
                    )
                }
                StatusBadge(
                    text = saved.kind.label,
                    textColor = alias.brandForeground1,
                    backgroundColor = alias.brandBackground2.copy(alpha = 0.55f)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = saved.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${ExcelTransferRules.formatByteSize(saved.sizeBytes)} • ${saved.timestampLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = saved.savedLocationLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FluentPrimaryButton(
                    text = "Buka",
                    leadingIcon = FluentIcons.DocumentTable,
                    onClick = onOpen,
                    modifier = Modifier.weight(1f).testTag("excel_open_saved_button")
                )
                FluentSecondaryButton(
                    text = "Share",
                    leadingIcon = FluentIcons.Share,
                    onClick = onShare,
                    modifier = Modifier.weight(1f).testTag("excel_share_saved_button")
                )
            }
        }
    }
}

@Composable
private fun ExcelToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FluentToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDesc = title,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ExcelKpiStrip(
    preview: ExcelImportResult,
    tnumStyle: androidx.compose.ui.text.TextStyle
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ExcelKpiCell("Baris", preview.totalRows, MaterialTheme.colorScheme.onSurface, tnumStyle, Modifier.weight(1f))
        ExcelKpiCell("Baru", preview.totalInserted, alias.brandForeground1, tnumStyle, Modifier.weight(1f))
        ExcelKpiCell("Update", preview.totalUpdated, colors.emeraldText, tnumStyle, Modifier.weight(1f))
        ExcelKpiCell("Lewat", preview.totalSkipped, alias.statusWarningFg, tnumStyle, Modifier.weight(1f))
        ExcelKpiCell(
            "Error",
            preview.totalErrors,
            if (preview.totalErrors > 0) alias.statusDangerFg else MaterialTheme.colorScheme.onSurfaceVariant,
            tnumStyle,
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun ExcelKpiCell(
    label: String,
    value: Int,
    valueColor: Color,
    tnumStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = colors.inputBackground,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value.toString(), style = tnumStyle, fontWeight = FontWeight.Bold, color = valueColor)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExcelImportPreviewSection(
    preview: ExcelImportResult,
    tnumStyle: androidx.compose.ui.text.TextStyle,
    expandedSheets: Map<String, Boolean>,
    onToggleSheet: (String) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Hasil Pratinjau Dry-Run",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        ExcelKpiStrip(preview = preview, tnumStyle = tnumStyle)
        when {
            preview.totalErrors > 0 -> FluentInfoBar(
                title = "Impor Diblokir",
                message = "Ditemukan ${preview.totalErrors} error validasi. Perbaiki baris bertanda merah di file Excel lalu unggah ulang sampai error nol.",
                severity = InfoBarSeverity.ERROR
            )
            preview.totalRows == 0 -> FluentInfoBar(
                title = "Workbook Kosong",
                message = "Tidak ada baris data yang ditemukan pada sheet yang dipilih.",
                severity = InfoBarSeverity.WARNING
            )
            else -> FluentInfoBar(
                title = "Siap Diterapkan",
                message = "Seluruh validasi lolos dengan 0 error. Tekan Terapkan Impor ke Server untuk menyimpan.",
                severity = InfoBarSeverity.SUCCESS
            )
        }
        preview.sheets.forEach { sheet ->
            val hasIssues = sheet.issues.isNotEmpty()
            val isOpen = expandedSheets[sheet.sheetName] ?: (sheet.errors > 0)
            ExcelPreviewSheetCard(
                sheet = sheet,
                expanded = isOpen,
                hasIssues = hasIssues,
                onToggle = { onToggleSheet(sheet.sheetName) }
            )
        }
    }
}

@Composable
private fun ExcelPreviewSheetCard(
    sheet: ExcelImportSheetResult,
    expanded: Boolean,
    hasIssues: Boolean,
    onToggle: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val borderColor = if (sheet.errors > 0) alias.statusDangerBorder else colors.cardBorder
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = colors.cardBackground,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = hasIssues, onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = sheet.sheetName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${sheet.totalRows} baris • +${sheet.inserted} • ~${sheet.updated} • lewat ${sheet.skipped}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (sheet.errors > 0) {
                        StatusBadge(
                            text = "${sheet.errors} error",
                            textColor = alias.statusDangerFg,
                            backgroundColor = alias.statusDangerBg
                        )
                    } else if (hasIssues) {
                        StatusBadge(
                            text = "${sheet.issues.size} catatan",
                            textColor = alias.statusWarningFg,
                            backgroundColor = alias.statusWarningBg
                        )
                    }
                    if (hasIssues) {
                        FluentIcon(
                            resId = if (expanded) FluentIcons.ChevronDown else FluentIcons.ChevronRight,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            AnimatedVisibility(visible = expanded && hasIssues) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = colors.dividerColor)
                    sheet.issues.forEach { issue ->
                        val fg = if (issue.isError) alias.statusDangerFg else alias.statusWarningFg
                        val bg = if (issue.isError) alias.statusDangerBg else alias.statusWarningBg
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(6.dp),
                            color = bg
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Baris ${issue.rowNumber} • ${issue.code}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                                Text(text = issue.message, style = MaterialTheme.typography.labelSmall, color = fg)
                            }
                        }
                    }
                }
            }
        }
    }
}
