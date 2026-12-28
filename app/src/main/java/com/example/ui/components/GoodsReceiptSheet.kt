package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.ai.DEFAULT_SUMOPOD_BASE_URL
import com.example.data.ai.DEFAULT_SUMOPOD_MODEL
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptMode
import com.example.data.ai.SumopodReceiptParserClient
import com.example.data.api.MasterLookupStore
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme
import kotlin.math.abs

private fun tabularStyle(base: TextStyle): TextStyle = base.copy(fontFeatureSettings = "tnum")

enum class GoodsReceiptStage {
    INVOICE_FORM,
    GRN_AND_PRICING
}

/**
 * Drawer Terima Barang terpadu (ModalBottomSheet compact 1-kolom) untuk PO maupun
 * Beli Langsung via Foto Struk AI (SumoPod OpenAI-compatible).
 *
 * ATURAN KETAT:
 * - Memakai kontrak seragam GoodsReceiptDraft.
 * - TIDAK PERNAH menampilkan kata "Dipesan" atau "Diterima" pada baris produk.
 * - Memakai satu composable ReceiptLineRow(mode = ESTIMATE | ACTUAL) dengan tabular numerals
 *   dan tanpa horizontal scroll.
 */
@Composable
fun GoodsReceiptSheet(
    draft: GoodsReceiptDraft,
    catalogItems: List<MasterItemEntity>,
    suppliers: List<SupplierEntity>,
    warehouseOptions: List<String>,
    aiBaseUrl: String,
    aiApiKey: String,
    aiApiKeyOverride: String = "",
    aiKeyFromSecrets: Boolean = false,
    aiModel: String,
    isAiScanning: Boolean,
    aiStatusBanner: String?,
    aiNeedsConfig: Boolean,
    isBusy: Boolean,
    submitStepLabel: String? = null,
    submitError: String? = null,
    onDraftChange: (GoodsReceiptDraft) -> Unit,
    onScanReceiptUri: (Uri, GoodsReceiptDraft) -> Unit,
    onSaveAiConfig: (baseUrl: String, apiKey: String, model: String) -> Unit,
    onDismissAiBanner: () -> Unit,
    onCancel: () -> Unit,
    onSubmitManual: (GoodsReceiptDraft) -> Unit,
    isFullScreen: Boolean = false,
    onSaveDraftAndExit: (() -> Unit)? = null,
    onOpenCatalogPicker: (() -> Unit)? = null,
    onBackToAiCapture: (() -> Unit)? = null,
    initialStage: GoodsReceiptStage = if (draft.source == GoodsReceiptSource.PO) {
        GoodsReceiptStage.GRN_AND_PRICING
    } else {
        GoodsReceiptStage.INVOICE_FORM
    }
) {
    val context = LocalContext.current
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val showStageBar = draft.source != GoodsReceiptSource.PO
    var activeStage by remember(draft.draftId, draft.source) {
        mutableStateOf(
            if (draft.source == GoodsReceiptSource.PO) GoodsReceiptStage.GRN_AND_PRICING else initialStage
        )
    }
    var receiptMode by remember(draft.draftId, draft.initialMode) { mutableStateOf(draft.initialMode) }
    var showAiConfigDialog by remember { mutableStateOf(false) }
    var showReceiptCamera by remember { mutableStateOf(false) }
    var formError by remember(draft.draftId) { mutableStateOf<String?>(null) }

    BackHandler(enabled = showStageBar && activeStage == GoodsReceiptStage.GRN_AND_PRICING && !isBusy) {
        formError = null
        activeStage = GoodsReceiptStage.INVOICE_FORM
    }

    // Manual item picker untuk menambah baris atau fallback manual bila AI gagal
    var manualSearchQuery by remember { mutableStateOf("") }
    var manualNewItemMode by remember { mutableStateOf(false) }
    var manualNewItemName by remember { mutableStateOf("") }
    var manualNewItemUnit by remember { mutableStateOf("pcs") }
    var manualQty by remember { mutableStateOf(1) }

    val resolvedWarehouses = remember(warehouseOptions, draft.warehouse) {
        (listOf(draft.warehouse) + warehouseOptions)
            .filter { it.isNotBlank() }
            .distinct()
    }

    val filteredCatalog = remember(catalogItems, manualSearchQuery) {
        val q = manualSearchQuery.trim().lowercase()
        if (q.isEmpty()) catalogItems
        else catalogItems.filter {
            it.name.lowercase().contains(q) || it.id.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }
    var pickedCatalogName by remember(filteredCatalog) {
        mutableStateOf(filteredCatalog.firstOrNull()?.name ?: "Pilih barang")
    }

    // Zero-permission Photo Picker untuk galeri
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onScanReceiptUri(uri, draft)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showReceiptCamera = true
        } else {
            formError = "Izin kamera ditolak. Anda tetap bisa memilih foto struk dari galeri atau isi manual."
        }
    }

    if (showReceiptCamera) {
        ReceiptCameraCaptureDialog(
            onCapturedUri = { capturedUri ->
                showReceiptCamera = false
                onScanReceiptUri(capturedUri, draft)
            },
            onPickFromGallery = {
                showReceiptCamera = false
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showReceiptCamera = false }
        )
    }

    if (aiNeedsConfig && !showAiConfigDialog) {
        LaunchedEffect(aiNeedsConfig) {
            showAiConfigDialog = true
        }
    }

    if (showAiConfigDialog) {
        SumopodConfigDialog(
            initialBaseUrl = aiBaseUrl,
            initialApiKey = aiApiKeyOverride,
            hasSecretFallback = aiKeyFromSecrets,
            effectiveMaskedKey = SumopodReceiptParserClient.maskApiKey(aiApiKey),
            initialModel = aiModel,
            onDismiss = { showAiConfigDialog = false },
            onSave = { base, key, model ->
                onSaveAiConfig(base, key, model)
                showAiConfigDialog = false
            }
        )
    }

    val headerTitle = when {
        draft.source == GoodsReceiptSource.PO -> "Terima Order • ${draft.poNumber}"
        activeStage == GoodsReceiptStage.GRN_AND_PRICING -> "Penerimaan (GRN) & Harga Jual"
        draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI -> "Form Pembelian • Hasil AI"
        else -> "Form Input Pembelian"
    }
    val headerSubtitle = buildString {
        append(draft.supplier.effectiveName.ifBlank { "Pemasok belum dipilih" })
        append(" • ")
        append(draft.warehouse)
        draft.aiConfidence?.let { conf ->
            append(" • OCR ${(conf * 100).toInt()}%")
        }
    }
    val handleHeaderBack: () -> Unit = {
        if (showStageBar && activeStage == GoodsReceiptStage.GRN_AND_PRICING && !isBusy) {
            formError = null
            activeStage = GoodsReceiptStage.INVOICE_FORM
        } else {
            onCancel()
        }
    }

    FluentDrawerStickyLayout(
        modifier = Modifier
            .then(if (isFullScreen) Modifier.fillMaxSize() else Modifier)
            .testTag("goods_receipt_sheet"),
        fillBody = isFullScreen,
        applyHeaderPadding = !isFullScreen,
        header = {
            if (isFullScreen) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FullScreenEditorTopBar(
                        title = headerTitle,
                        subtitle = headerSubtitle,
                        onBack = handleHeaderBack,
                        actions = {
                            if (draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI) {
                                FluentSubtleButton(
                                    text = if (onBackToAiCapture != null) "Scan Ulang" else if (aiApiKey.isBlank()) "Atur AI" else "Config AI",
                                    onClick = {
                                        if (onBackToAiCapture != null) onBackToAiCapture()
                                        else showAiConfigDialog = true
                                    },
                                    contentColor = colors.accentBlue,
                                    modifier = Modifier.testTag("goods_receipt_ai_config_btn")
                                )
                            }
                            if (onSaveDraftAndExit != null) {
                                FluentSubtleButton(
                                    text = "Simpan Draf",
                                    onClick = onSaveDraftAndExit,
                                    enabled = !isBusy,
                                    contentColor = colors.accentBlue,
                                    modifier = Modifier.testTag("goods_receipt_save_draft_btn")
                                )
                            }
                        }
                    )
                    if (showStageBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FluentFilterChip(
                                label = "03 • Form Pembelian",
                                selected = activeStage == GoodsReceiptStage.INVOICE_FORM,
                                onClick = {
                                    formError = null
                                    activeStage = GoodsReceiptStage.INVOICE_FORM
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("grn_stage_tab_form")
                            )
                            FluentFilterChip(
                                label = "05 • GRN & Harga Jual",
                                selected = activeStage == GoodsReceiptStage.GRN_AND_PRICING,
                                onClick = {
                                    when {
                                        draft.activeLines.none { it.qty > 0 } ->
                                            formError = "Tambahkan minimal 1 barang aktif sebelum lanjut ke GRN."
                                        draft.supplier.effectiveName.isBlank() ->
                                            formError = "Pilih pemasok atau isi nama pemasok draf terlebih dahulu."
                                        else -> {
                                            formError = null
                                            activeStage = GoodsReceiptStage.GRN_AND_PRICING
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("grn_stage_tab_grn")
                            )
                        }
                        HorizontalDivider(color = colors.dividerColor)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI) {
                            FluentSubtleButton(
                                text = if (aiApiKey.isBlank()) "Atur AI" else "Config AI",
                                onClick = { showAiConfigDialog = true },
                                contentColor = colors.accentBlue,
                                modifier = Modifier.testTag("goods_receipt_ai_config_btn")
                            )
                        }
                        FluentSubtleButton(
                            text = "Tutup",
                            onClick = handleHeaderBack,
                            enabled = !isBusy
                        )
                    }
                }
            }
        },
        body = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

        // Panel Scanner Struk AI (khusus Beli Langsung tanpa PO saat tidak lewat wizard)
        if (draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI && onBackToAiCapture == null) {
            FluentFormSection(title = "Pindai Foto Struk (SumoPod AI)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentPrimaryButton(
                        text = if (isAiScanning) "Membaca..." else "Foto Struk",
                        leadingIcon = FluentIcons.BarcodeScanner,
                        enabled = !isAiScanning && !isBusy,
                        onClick = {
                            val hasCamPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCamPerm) {
                                showReceiptCamera = true
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_receipt_camera_btn")
                    )
                    FluentSecondaryButton(
                        text = "Galeri",
                        leadingIcon = FluentIcons.Image,
                        enabled = !isAiScanning && !isBusy,
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_receipt_gallery_btn")
                    )
                }
                if (isAiScanning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Mengompresi & mengekstrak header/item struk via $aiModel...",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentBlue
                        )
                    }
                } else {
                    val keySourceTag = when {
                        aiApiKeyOverride.isNotBlank() -> "Override Lokal"
                        aiKeyFromSecrets -> "Secrets"
                        else -> "Belum diatur"
                    }
                    Text(
                        text = "Model: $aiModel • Key: ${SumopodReceiptParserClient.maskApiKey(aiApiKey)} ($keySourceTag)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!aiStatusBanner.isNullOrBlank()) {
            FluentInfoBar(
                message = aiStatusBanner,
                severity = if (aiNeedsConfig) InfoBarSeverity.WARNING else InfoBarSeverity.ERROR,
                onDismiss = onDismissAiBanner
            )
        }
        if (draft.aiWarnings.isNotEmpty()) {
            FluentInfoBar(
                message = draft.aiWarnings.joinToString(" • "),
                severity = InfoBarSeverity.WARNING
            )
        }
        if (formError != null) {
            FluentInfoBar(
                message = formError.orEmpty(),
                severity = InfoBarSeverity.ERROR,
                onDismiss = { formError = null }
            )
        }

        // Switch Konsep UI "Mode Struk": Struk Estimasi vs Struk Realisasi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentFilterChip(
                label = "Struk Estimasi",
                selected = receiptMode == ReceiptMode.ESTIMATE,
                onClick = { receiptMode = ReceiptMode.ESTIMATE },
                modifier = Modifier
                    .weight(1f)
                    .testTag("receipt_mode_estimate")
            )
            FluentFilterChip(
                label = "Struk Realisasi",
                selected = receiptMode == ReceiptMode.ACTUAL,
                onClick = { receiptMode = ReceiptMode.ACTUAL },
                modifier = Modifier
                    .weight(1f)
                    .testTag("receipt_mode_actual")
            )
        }

        // Pencocokan Pemasok + Staging Master Baru (tampil di Form 03 & jalur PO 05)
        if (activeStage == GoodsReceiptStage.INVOICE_FORM || draft.source == GoodsReceiptSource.PO) {
            SupplierStagingSection(
                draft = draft,
                suppliers = suppliers,
                onDraftChange = onDraftChange
            )
        }

        // Aksi cepat dua arah 03 <-> 04 (Katalog) & 03 -> 02 (Pindai Ulang AI)
        if (activeStage == GoodsReceiptStage.INVOICE_FORM && (onOpenCatalogPicker != null || onBackToAiCapture != null)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onOpenCatalogPicker != null) {
                    FluentSecondaryButton(
                        text = "+ Pilih / Tambah dari Katalog",
                        leadingIcon = FluentIcons.BoxRegular,
                        onClick = onOpenCatalogPicker,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("goods_receipt_open_catalog_btn")
                    )
                }
                if (onBackToAiCapture != null) {
                    FluentSubtleButton(
                        text = "Scan Ulang AI",
                        onClick = onBackToAiCapture,
                        contentColor = colors.accentBlue,
                        modifier = Modifier.testTag("goods_receipt_rescan_ai_btn")
                    )
                }
            }
        }

        // Dokumen, Gudang & Pembayaran (compact 1-kolom)
        FluentFormSection(title = if (activeStage == GoodsReceiptStage.GRN_AND_PRICING) "Penyelesaian & Pembayaran" else "Dokumen & Pembayaran") {
            if (activeStage == GoodsReceiptStage.GRN_AND_PRICING) {
                val isCashPaid = draft.paymentMethod.equals("Cash", true) || draft.paymentMethod.equals("Tunai", true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentFilterChip(
                        label = "Lunas (Tunai)",
                        selected = isCashPaid,
                        onClick = {
                            val grand = draft.grandTotalFor(ReceiptMode.ACTUAL)
                            onDraftChange(draft.copy(paymentMethod = "Tunai", paidAmountText = if (grand > 0L) grand.toString() else ""))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grn_pay_mode_lunas")
                    )
                    FluentFilterChip(
                        label = "Hutang Tempo",
                        selected = !isCashPaid,
                        onClick = {
                            val nextMethod = if (isCashPaid) "Tempo 14 Hari" else draft.paymentMethod
                            onDraftChange(draft.copy(paymentMethod = nextMethod, paidAmountText = "0"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grn_pay_mode_tempo")
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Gudang Tujuan")
                    if (resolvedWarehouses.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = draft.warehouse.ifBlank { resolvedWarehouses.first() },
                            options = resolvedWarehouses,
                            onSelect = { onDraftChange(draft.copy(warehouse = it)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = draft.warehouse,
                            onValueChange = { onDraftChange(draft.copy(warehouse = it)) },
                            placeholder = "Default server"
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Cara Bayar")
                    val paymentTermOptions = remember(draft.paymentMethod) {
                        val base = MasterLookupStore.current.enums.purchaseTerms
                            .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
                        if (draft.paymentMethod.isNotBlank() && base.none { it.equals(draft.paymentMethod, ignoreCase = true) }) {
                            listOf(draft.paymentMethod) + base
                        } else {
                            base
                        }
                    }
                    FluentDropdownChip(
                        selectedLabel = draft.paymentMethod,
                        options = paymentTermOptions,
                        onSelect = { method ->
                            val grand = draft.grandTotalFor(ReceiptMode.ACTUAL)
                            val nextPaid = if ((method.equals("Cash", true) || method.equals("Tunai", true)) && draft.paidAmountText.isBlank() && grand > 0L) {
                                grand.toString()
                            } else {
                                draft.paidAmountText
                            }
                            onDraftChange(draft.copy(paymentMethod = method, paidAmountText = nextPaid))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. Faktur / Struk")
                    FluentTextBox(
                        value = draft.invoiceNumber,
                        onValueChange = { onDraftChange(draft.copy(invoiceNumber = it)) },
                        placeholder = "Otomatis jika kosong",
                        modifier = Modifier.testTag("goods_receipt_invoice_input")
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tanggal Struk")
                    FluentTextBox(
                        value = draft.invoiceDateIso,
                        onValueChange = { onDraftChange(draft.copy(invoiceDateIso = it)) },
                        placeholder = "YYYY-MM-DD",
                        leadingIcon = FluentIcons.Calendar
                    )
                }
            }
            FluentFieldLabel("Nominal Dibayar Saat Terima (Rp)")
            FluentTextBox(
                value = draft.paidAmountText,
                onValueChange = { if (it.all(Char::isDigit)) onDraftChange(draft.copy(paidAmountText = it)) },
                placeholder = "Kosongkan = auto sesuai cara bayar",
                leadingIcon = FluentIcons.Money,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("goods_receipt_paid_amount_input")
            )
            val currentActualTotal = draft.grandTotalFor(ReceiptMode.ACTUAL)
            val typedPaidAmount = draft.paidAmountText.toLongOrNull() ?: 0L
            if (currentActualTotal > 0L && typedPaidAmount > currentActualTotal) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Melebihi total (${FormatUtils.formatRupiah(currentActualTotal)}), otomatis dibatasi saat simpan.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.amberText,
                        modifier = Modifier.weight(1f)
                    )
                    FluentSubtleButton(
                        text = "Sesuaikan",
                        onClick = { onDraftChange(draft.copy(paidAmountText = currentActualTotal.toString())) },
                        contentColor = colors.accentBlue,
                        modifier = Modifier.testTag("goods_receipt_sync_paid_btn")
                    )
                }
            }
            FluentCollapsibleSection(
                title = "Diskon Global, Biaya Tambahan & Catatan",
                summaryBadge = if (draft.discount > 0L || draft.otherCost > 0L || draft.notes.isNotBlank()) "Terisi" else "Opsional"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Diskon Global (Rp)")
                        FluentTextBox(
                            value = if (draft.discount > 0L) draft.discount.toString() else "",
                            onValueChange = { raw ->
                                if (raw.all(Char::isDigit)) {
                                    onDraftChange(draft.copy(discount = raw.toLongOrNull() ?: 0L))
                                }
                            },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("goods_receipt_global_discount_input")
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Biaya Tambahan (Rp)")
                        FluentTextBox(
                            value = if (draft.otherCost > 0L) draft.otherCost.toString() else "",
                            onValueChange = { raw ->
                                if (raw.all(Char::isDigit)) {
                                    onDraftChange(draft.copy(otherCost = raw.toLongOrNull() ?: 0L))
                                }
                            },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("goods_receipt_other_cost_input")
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Ongkir", "Kuli", "Bongkar").forEach { tag ->
                        val isTagged = draft.notes.contains(tag, ignoreCase = true)
                        FluentFilterChip(
                            label = tag,
                            selected = isTagged,
                            onClick = {
                                val nextNotes = if (isTagged) {
                                    draft.notes
                                        .replace(Regex("(^| • |, )?${Regex.escape(tag)}( • |, |$)", RegexOption.IGNORE_CASE), " ")
                                        .replace(Regex("\\s{2,}"), " ")
                                        .trim(' ', ',', '•')
                                } else {
                                    listOf(draft.notes.trim(), tag).filter { it.isNotBlank() }.joinToString(" • ")
                                }
                                onDraftChange(draft.copy(notes = nextNotes))
                            },
                            modifier = Modifier.testTag("goods_receipt_cost_chip_${tag.lowercase()}")
                        )
                    }
                }
                FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
                FluentTextBox(
                    value = draft.dueDateIso,
                    onValueChange = { onDraftChange(draft.copy(dueDateIso = it)) },
                    placeholder = FilterDateUtils.REFERENCE_TODAY_ISO,
                    leadingIcon = FluentIcons.Calendar
                )
                FluentFieldLabel("Catatan")
                FluentTextBox(
                    value = draft.notes,
                    onValueChange = { onDraftChange(draft.copy(notes = it)) },
                    placeholder = "Keterangan tambahan struk..."
                )
            }
        }

        // Daftar Rincian Barang (1-kolom compact, tanpa horizontal scroll)
        val activeLineCount = draft.activeLines.size
        val removedLineCount = draft.lines.size - activeLineCount
        val linesSectionTitle = if (removedLineCount > 0) {
            "Rincian Barang ($activeLineCount aktif • $removedLineCount tak dikirim)"
        } else {
            "Rincian Barang ($activeLineCount baris)"
        }
        FluentFormSection(title = linesSectionTitle) {
            if (draft.lines.isEmpty()) {
                Text(
                    text = if (draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI) {
                        "Belum ada baris barang. Pindai foto struk atau tambahkan item manual di bawah."
                    } else {
                        "Belum ada baris barang. Tambahkan item di bawah."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                draft.lines.forEachIndexed { idx, line ->
                    if (idx > 0) HorizontalDivider(color = alias.neutralStroke2)
                    val canSoftRemove = draft.source == GoodsReceiptSource.PO && line.orderedQty != null
                    ReceiptLineRow(
                        mode = receiptMode,
                        line = line,
                        catalogItems = catalogItems,
                        isPoSource = draft.source == GoodsReceiptSource.PO,
                        onUpdateLine = { updatedLine ->
                            val nextLines = draft.lines.toMutableList().apply { set(idx, updatedLine) }
                            onDraftChange(draft.copy(lines = nextLines))
                        },
                        onRemoveLine = {
                            if (canSoftRemove) {
                                val nextLines = draft.lines.toMutableList().apply {
                                    set(idx, line.copy(isRemovedFromPo = !line.isRemovedFromPo))
                                }
                                onDraftChange(draft.copy(lines = nextLines))
                            } else {
                                val nextLines = draft.lines.filterNot { it.lineId == line.lineId }
                                onDraftChange(draft.copy(lines = nextLines))
                            }
                        }
                    )
                }
            }

            HorizontalDivider(color = colors.dividerColor)

            // Tambah Baris Manual (selalu tersedia sebagai pelengkap / fallback manual)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentFieldLabel("Tambah Barang Manual")
                    FluentSubtleButton(
                        text = if (manualNewItemMode) "Pilih Katalog" else "+ Barang Baru (Draf)",
                        onClick = { manualNewItemMode = !manualNewItemMode },
                        contentColor = colors.accentBlue,
                        modifier = Modifier.testTag("goods_receipt_toggle_new_item")
                    )
                }
                if (manualNewItemMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FluentTextBox(
                            value = manualNewItemName,
                            onValueChange = { manualNewItemName = it },
                            placeholder = "Nama barang baru...",
                            modifier = Modifier.weight(1.6f)
                        )
                        FluentTextBox(
                            value = manualNewItemUnit,
                            onValueChange = { manualNewItemUnit = it },
                            placeholder = "pcs",
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                } else {
                    FluentTextBox(
                        value = manualSearchQuery,
                        onValueChange = { manualSearchQuery = it },
                        placeholder = "Cari barang di katalog...",
                        leadingIcon = FluentIcons.Search
                    )
                    if (filteredCatalog.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = pickedCatalogName,
                            options = filteredCatalog.take(35).map { it.name },
                            onSelect = { pickedCatalogName = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentStepper(value = manualQty, onValueChange = { manualQty = it }, min = 1, max = 999)
                    FluentSecondaryButton(
                        text = "Tambah Baris",
                        leadingIcon = FluentIcons.Add,
                        onClick = {
                            if (manualNewItemMode) {
                                val cleanName = manualNewItemName.trim()
                                if (cleanName.isBlank()) {
                                    formError = "Isi nama barang baru terlebih dahulu."
                                } else {
                                    val newLine = GoodsReceiptLineDraft(
                                        lineId = "manual_${System.nanoTime()}",
                                        rawName = cleanName,
                                        matchStatus = MatchStatus.NEW,
                                        matchedItemId = null,
                                        matchedItemName = cleanName,
                                        createNewMaster = true,
                                        stagingName = cleanName,
                                        stagingUnit = manualNewItemUnit.ifBlank { "pcs" },
                                        qty = manualQty,
                                        estimatedUnitPrice = null,
                                        actualUnitPrice = 0L
                                    )
                                    onDraftChange(draft.copy(lines = draft.lines + newLine))
                                    manualNewItemName = ""
                                    manualQty = 1
                                }
                            } else {
                                val matched = filteredCatalog.firstOrNull { it.name == pickedCatalogName }
                                if (matched != null) {
                                    val newLine = GoodsReceiptLineDraft(
                                        lineId = "manual_${System.nanoTime()}",
                                        rawName = matched.name,
                                        matchStatus = MatchStatus.MATCHED,
                                        matchedItemId = matched.id,
                                        matchedItemName = matched.name,
                                        candidates = listOf(matched),
                                        createNewMaster = false,
                                        stagingName = matched.name,
                                        stagingUnit = matched.unit.ifBlank { "pcs" },
                                        stagingSellPrice = matched.price,
                                        qty = manualQty,
                                        estimatedUnitPrice = matched.cost.takeIf { it > 0L },
                                        actualUnitPrice = matched.cost.takeIf { it > 0L } ?: 0L,
                                        sellPrice = matched.price
                                    )
                                    onDraftChange(draft.copy(lines = draft.lines + newLine))
                                    manualQty = 1
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("goods_receipt_add_line_btn")
                    )
                }
            }
        }

        // Panel Terpadu Penyesuaian Harga Jual & Margin (digabung ke Tahap 05)
        if (activeStage == GoodsReceiptStage.GRN_AND_PRICING) {
            GoodsReceiptSellPricePanel(
                draft = draft,
                onDraftChange = onDraftChange
            )
        }

        // Ringkasan Struk & Peringatan Selisih
        FluentFormSection(
            title = if (receiptMode == ReceiptMode.ESTIMATE) "Ringkasan Struk Estimasi" else "Ringkasan Struk Realisasi"
        ) {
            val grossSubtotal = draft.grossSubtotalFor(receiptMode)
            val totalLineDiscount = draft.totalLineDiscount
            val activeGrandTotal = draft.grandTotalFor(receiptMode)

            ReceiptSummaryLine(
                if (totalLineDiscount > 0L) "Subtotal Bruto" else "Subtotal",
                FormatUtils.formatRupiah(grossSubtotal),
                alias.neutralForeground1
            )
            if (totalLineDiscount > 0L) {
                ReceiptSummaryLine("Diskon Item", "-${FormatUtils.formatRupiah(totalLineDiscount)}", colors.emeraldText)
            }
            if (draft.discount > 0L) {
                ReceiptSummaryLine("Diskon Global", "-${FormatUtils.formatRupiah(draft.discount)}", colors.emeraldText)
            }
            if (draft.otherCost > 0L) {
                ReceiptSummaryLine("Biaya Tambahan", "+${FormatUtils.formatRupiah(draft.otherCost)}", alias.neutralForeground2)
            }
            HorizontalDivider(color = colors.dividerColor)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (receiptMode == ReceiptMode.ESTIMATE) "Total Estimasi" else "Total Akhir",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = FormatUtils.formatRupiah(activeGrandTotal),
                    style = tabularStyle(MaterialTheme.typography.titleMedium),
                    fontWeight = FontWeight.Bold,
                    color = alias.brandForeground1,
                    modifier = Modifier.testTag("goods_receipt_total_text")
                )
            }

            if (receiptMode == ReceiptMode.ACTUAL) {
                draft.estimateToActualTotalDelta?.let { delta ->
                    val sign = if (delta > 0L) "+" else "-"
                    val deltaColor = if (delta > 0L) colors.roseText else colors.emeraldText
                    ReceiptSummaryLine(
                        label = "Selisih vs Estimasi PO",
                        value = "$sign${FormatUtils.formatRupiah(abs(delta))}",
                        valueColor = deltaColor
                    )
                }
                draft.receiptTotalDiscrepancy?.let { disc ->
                    val sign = if (disc > 0L) "+" else "-"
                    FluentInfoBar(
                        message = "Peringatan selisih $sign${FormatUtils.formatRupiah(abs(disc))} terhadap total dokumen terbaca (${FormatUtils.formatRupiah(draft.reportedReceiptTotal ?: 0L)}).",
                        severity = InfoBarSeverity.WARNING,
                        modifier = Modifier.testTag("goods_receipt_discrepancy_warning")
                    )
                }
            }
        }
            }
        },
        footer = {
            val activeGrandTotal = draft.grandTotalFor(receiptMode)
            val combinedError = submitError ?: formError
            if (!combinedError.isNullOrBlank()) {
                FluentInfoBar(
                    message = combinedError,
                    severity = InfoBarSeverity.ERROR,
                    modifier = Modifier.testTag("goods_receipt_submit_error_banner")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = if (receiptMode == ReceiptMode.ESTIMATE) "Total Estimasi" else "Total Akhir",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatRupiah(activeGrandTotal),
                        style = tabularStyle(MaterialTheme.typography.titleSmall),
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForeground1
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                if (showStageBar && activeStage == GoodsReceiptStage.INVOICE_FORM) {
                    FluentPrimaryButton(
                        text = "Lanjut ke GRN & Harga →",
                        leadingIcon = FluentIcons.ChevronRight,
                        enabled = !isBusy && !isAiScanning,
                        onClick = {
                            val cleanDue = draft.dueDateIso.trim()
                            val cleanDate = draft.invoiceDateIso.trim()
                            when {
                                draft.activeLines.none { it.qty > 0 } ->
                                    formError = "Tambahkan minimal 1 barang aktif sebelum lanjut ke GRN."
                                draft.supplier.effectiveName.isBlank() ->
                                    formError = "Pilih pemasok atau isi nama pemasok draf terlebih dahulu."
                                cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) ->
                                    formError = "Format Jatuh Tempo tidak valid (gunakan YYYY-MM-DD)."
                                cleanDate.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDate) ->
                                    formError = "Format Tanggal Struk tidak valid (gunakan YYYY-MM-DD)."
                                else -> {
                                    formError = null
                                    activeStage = GoodsReceiptStage.GRN_AND_PRICING
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("goods_receipt_to_grn_btn")
                    )
                } else {
                    FluentPrimaryButton(
                        text = when {
                            isBusy -> submitStepLabel?.ifBlank { "Menyimpan..." } ?: "Menyimpan..."
                            !submitError.isNullOrBlank() -> "Coba Ulang"
                            draft.source == GoodsReceiptSource.PO -> "Simpan & Terapkan Harga"
                            else -> "Simpan & Terapkan Harga"
                        },
                        leadingIcon = FluentIcons.CheckmarkCircleFilled,
                        enabled = !isBusy && !isAiScanning,
                        containerColor = FluentEmerald,
                        onClick = {
                            val cleanDue = draft.dueDateIso.trim()
                            val cleanDate = draft.invoiceDateIso.trim()
                            when {
                                draft.activeLines.none { it.qty > 0 } ->
                                    formError = "Tambahkan minimal 1 barang aktif sebelum menyimpan."
                                draft.supplier.effectiveName.isBlank() ->
                                    formError = "Pilih pemasok atau isi nama pemasok draf terlebih dahulu."
                                cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) ->
                                    formError = "Format Jatuh Tempo tidak valid (gunakan YYYY-MM-DD)."
                                cleanDate.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDate) ->
                                    formError = "Format Tanggal Struk tidak valid (gunakan YYYY-MM-DD)."
                                else -> {
                                    formError = null
                                    onSubmitManual(draft)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("goods_receipt_submit_button")
                    )
                }
            }
        }
    )
}

/**
 * Satu Composable tunggal untuk baris produk pada Mode Struk (`ESTIMATE` | `ACTUAL`).
 * Memakai tabular numerals (`tnum`), tata letak 1 kolom tanpa horizontal scroll,
 * dan bebas dari kata "Dipesan" / "Diterima".
 */
@Composable
fun ReceiptLineRow(
    mode: ReceiptMode,
    line: GoodsReceiptLineDraft,
    catalogItems: List<MasterItemEntity>,
    onUpdateLine: (GoodsReceiptLineDraft) -> Unit,
    onRemoveLine: () -> Unit,
    isPoSource: Boolean = false
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var showCandidatePicker by remember(line.lineId) { mutableStateOf(false) }

    val (badgeText, badgeFg, badgeBg) = when (line.matchStatus) {
        MatchStatus.MATCHED -> Triple("Cocok", colors.emeraldText, colors.emeraldBg)
        MatchStatus.AMBIGUOUS -> Triple("Perlu Pilih", colors.amberText, colors.amberBg)
        MatchStatus.NEW -> Triple("Baru (Draf)", colors.accentBlue, colors.navPillActiveBg.copy(alpha = 0.72f))
    }
    val canSoftRemove = isPoSource && line.orderedQty != null
    val isExtraLine = isPoSource && line.isExtraFromPo

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("receipt_line_row_${line.lineId}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = line.displayName,
                    style = MaterialTheme.typography.bodySmall.copy(
                        textDecoration = if (line.isRemovedFromPo) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (line.isRemovedFromPo) MaterialTheme.colorScheme.onSurfaceVariant else alias.neutralForeground1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (line.isRemovedFromPo) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.roseBg
                        ) {
                            Text(
                                text = "Tak Dikirim",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.roseText,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeBg,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showCandidatePicker = !showCandidatePicker }
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isExtraLine && !line.isRemovedFromPo) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.amberBg
                        ) {
                            Text(
                                text = "Susulan",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.amberText,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (line.stagingUnit.isNotBlank()) {
                        Text(
                            text = line.stagingUnit,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (canSoftRemove && line.isRemovedFromPo) {
                FluentSubtleButton(
                    text = "Urungkan",
                    onClick = onRemoveLine,
                    contentColor = colors.accentBlue,
                    modifier = Modifier.testTag("receipt_line_undo_${line.lineId}")
                )
            } else {
                IconButton(
                    onClick = onRemoveLine,
                    modifier = Modifier.testTag("receipt_line_remove_${line.lineId}")
                ) {
                    FluentIcon(
                        resId = FluentIcons.Delete,
                        contentDescription = if (canSoftRemove) "Tandai tak dikirim ${line.displayName}" else "Hapus baris ${line.displayName}",
                        tint = colors.roseText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (line.isRemovedFromPo) {
            Text(
                text = "Order awal ${line.orderedQty} ${line.stagingUnit} tidak masuk pengiriman & diabaikan dari total.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        // Pemilih kandidat jika AMBIGUOUS atau pengguna klik badge status
        if (line.matchStatus == MatchStatus.AMBIGUOUS || showCandidatePicker) {
            val candidateChoices = remember(line.candidates, catalogItems) {
                (line.candidates + catalogItems).distinctBy { it.id }.take(25)
            }
            if (candidateChoices.isNotEmpty()) {
                val options = listOf("+ Jadikan Barang Baru (Draf)") + candidateChoices.map { "${it.id} • ${it.name}" }
                FluentDropdownChip(
                    selectedLabel = line.matchedItemId?.let { id ->
                        candidateChoices.firstOrNull { it.id == id }?.let { "${it.id} • ${it.name}" }
                    } ?: "Pilih master barang cocok...",
                    options = options,
                    onSelect = { chosen ->
                        if (chosen.startsWith("+ Jadikan")) {
                            onUpdateLine(
                                line.copy(
                                    matchStatus = MatchStatus.NEW,
                                    matchedItemId = null,
                                    createNewMaster = true
                                )
                            )
                        } else {
                            val code = chosen.substringBefore(" • ").trim()
                            val picked = candidateChoices.firstOrNull { it.id == code }
                            if (picked != null) {
                                onUpdateLine(
                                    line.copy(
                                        matchStatus = MatchStatus.MATCHED,
                                        matchedItemId = picked.id,
                                        matchedItemName = picked.name,
                                        createNewMaster = false,
                                        stagingUnit = picked.unit.ifBlank { line.stagingUnit },
                                        sellPrice = picked.price
                                    )
                                )
                            }
                        }
                        showCandidatePicker = false
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Field draf master baru (belum disimpan ke DB sampai Submit Manual)
        if (line.createNewMaster && line.matchedItemId == null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.inputBackground,
                border = BorderStroke(0.75.dp, colors.accentBlue.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Draf Master Baru (commit atomik saat Submit Manual)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentBlue,
                        fontWeight = FontWeight.Medium
                    )
                    FluentTextBox(
                        value = line.stagingName,
                        onValueChange = { onUpdateLine(line.copy(stagingName = it)) },
                        placeholder = "Nama master barang baru"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FluentTextBox(
                            value = line.stagingUnit,
                            onValueChange = { onUpdateLine(line.copy(stagingUnit = it)) },
                            placeholder = "Satuan",
                            modifier = Modifier.weight(0.8f)
                        )
                        FluentTextBox(
                            value = if (line.stagingSellPrice > 0L) line.stagingSellPrice.toString() else "",
                            onValueChange = { raw ->
                                if (raw.all(Char::isDigit)) {
                                    val sp = raw.toLongOrNull() ?: 0L
                                    onUpdateLine(line.copy(stagingSellPrice = sp, sellPrice = sp))
                                }
                            },
                            placeholder = "Harga Jual",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }

        // Baris Angka Mode Struk: 1 kolom compact dengan tabular numerals & tanpa scroll horizontal
        when (mode) {
            ReceiptMode.ESTIMATE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentStepper(
                        value = line.qty,
                        onValueChange = { q -> onUpdateLine(line.copy(qty = q)) },
                        min = 0,
                        max = 9999
                    )
                    FluentTextBox(
                        value = line.estimatedUnitPrice?.toString().orEmpty(),
                        onValueChange = { raw ->
                            if (raw.all(Char::isDigit)) {
                                val nextEst = if (raw.isEmpty()) null else raw.toLongOrNull()
                                val nextAct = if (line.actualUnitPrice == null || line.actualUnitPrice == line.estimatedUnitPrice) {
                                    nextEst
                                } else {
                                    line.actualUnitPrice
                                }
                                onUpdateLine(line.copy(estimatedUnitPrice = nextEst, actualUnitPrice = nextAct))
                            }
                        },
                        placeholder = "—",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_est_price_${line.lineId}")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (line.estimatedUnitPrice != null) "Harga beli terakhir (DAO)" else "Belum ada riwayat harga",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (line.estimatedUnitPrice != null) {
                            FormatUtils.formatRupiah(line.lineTotal(ReceiptMode.ESTIMATE))
                        } else {
                            "—"
                        },
                        style = tabularStyle(MaterialTheme.typography.bodySmall),
                        fontWeight = FontWeight.Bold,
                        color = if (line.estimatedUnitPrice != null) alias.neutralForeground1 else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ReceiptMode.ACTUAL -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentStepper(
                        value = line.qty,
                        onValueChange = { q -> onUpdateLine(line.copy(qty = q)) },
                        min = 0,
                        max = 9999
                    )
                    FluentTextBox(
                        value = line.actualUnitPrice?.toString().orEmpty(),
                        onValueChange = { raw ->
                            if (raw.all(Char::isDigit)) {
                                onUpdateLine(line.copy(actualUnitPrice = if (raw.isEmpty()) null else raw.toLongOrNull()))
                            }
                        },
                        placeholder = line.estimatedUnitPrice?.toString() ?: "Harga satuan",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_act_price_${line.lineId}")
                    )
                }
                // Diskon baris (opsional, langsung mengurangi total baris & terkirim sebagai diskon item ke API)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Diskon Item (Rp)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FluentTextBox(
                        value = if (line.lineDiscount > 0L) line.lineDiscount.toString() else "",
                        onValueChange = { raw ->
                            if (raw.all(Char::isDigit)) {
                                onUpdateLine(line.copy(lineDiscount = raw.toLongOrNull() ?: 0L))
                            }
                        },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_line_discount_${line.lineId}")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val delta = line.priceDeltaFromPo ?: line.unitPriceDelta
                    val qtyDelta = line.qtyDeltaFromPo
                    val metaText = buildList {
                        if (isPoSource && qtyDelta != null && line.orderedQty != null) {
                            add("Order ${line.orderedQty} → ${line.qty}")
                        }
                        if (delta != null) {
                            val sign = if (delta > 0L) "+" else "-"
                            add("$sign${FormatUtils.formatRupiah(abs(delta))}/unit")
                        } else if (line.estimatedUnitPrice != null) {
                            add("Sesuai est")
                        } else {
                            add("Harga realisasi")
                        }
                    }.joinToString(" • ")
                    val metaColor = when {
                        delta != null && delta > 0L -> colors.roseText
                        delta != null && delta < 0L -> colors.emeraldText
                        isPoSource && qtyDelta != null -> colors.amberText
                        line.estimatedUnitPrice != null -> colors.emeraldText
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = metaText,
                        style = tabularStyle(MaterialTheme.typography.labelSmall),
                        fontWeight = if (delta != null || qtyDelta != null) FontWeight.Medium else FontWeight.Normal,
                        color = metaColor,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = FormatUtils.formatRupiah(line.lineTotal(ReceiptMode.ACTUAL)),
                        style = tabularStyle(MaterialTheme.typography.bodySmall),
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForeground1
                    )
                }
            }
        }
    }
}

@Composable
private fun SupplierStagingSection(
    draft: GoodsReceiptDraft,
    suppliers: List<SupplierEntity>,
    onDraftChange: (GoodsReceiptDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val sup = draft.supplier
    val (statusLabel, statusFg, statusBg) = when {
        sup.matchedSupplierId != null -> Triple("Cocok", colors.emeraldText, colors.emeraldBg)
        sup.matchStatus == MatchStatus.AMBIGUOUS -> Triple("Perlu Pilih", colors.amberText, colors.amberBg)
        else -> Triple("Baru (Draf)", colors.accentBlue, colors.navPillActiveBg.copy(alpha = 0.72f))
    }

    FluentFormSection(title = "Pemasok & Anti-Duplikasi") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sup.effectiveName.ifBlank { "Belum ditentukan" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = statusFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        val supplierChoices = remember(sup.candidates, suppliers) {
            (sup.candidates + suppliers).distinctBy { it.id }
        }
        val dropdownOptions = remember(supplierChoices) {
            listOf("+ Buat Pemasok Baru (Draf)") + supplierChoices.map { "${it.id} • ${it.name}" }
        }
        val currentLabel = sup.matchedSupplierId?.let { id ->
            supplierChoices.firstOrNull { it.id == id }?.let { "${it.id} • ${it.name}" }
        } ?: "+ Buat Pemasok Baru (Draf)"

        FluentDropdownChip(
            selectedLabel = currentLabel,
            options = dropdownOptions,
            onSelect = { chosen ->
                if (chosen.startsWith("+ Buat")) {
                    onDraftChange(
                        draft.copy(
                            supplier = sup.copy(
                                matchStatus = MatchStatus.NEW,
                                matchedSupplierId = null,
                                createNewMaster = true
                            )
                        )
                    )
                } else {
                    val code = chosen.substringBefore(" • ").trim()
                    val picked = supplierChoices.firstOrNull { it.id == code }
                    if (picked != null) {
                        onDraftChange(
                            draft.copy(
                                supplier = sup.copy(
                                    matchStatus = MatchStatus.MATCHED,
                                    matchedSupplierId = picked.id,
                                    matchedSupplierName = picked.name,
                                    createNewMaster = false
                                )
                            )
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (sup.matchedSupplierId == null && sup.createNewMaster) {
            FluentTextBox(
                value = sup.stagingName,
                onValueChange = { onDraftChange(draft.copy(supplier = sup.copy(stagingName = it))) },
                placeholder = "Nama pemasok baru (draf)",
                modifier = Modifier.testTag("goods_receipt_staging_supplier_name")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentTextBox(
                    value = sup.stagingCode,
                    onValueChange = { onDraftChange(draft.copy(supplier = sup.copy(stagingCode = it))) },
                    placeholder = "Kode S...",
                    modifier = Modifier.weight(0.8f)
                )
                FluentTextBox(
                    value = sup.stagingContact,
                    onValueChange = { onDraftChange(draft.copy(supplier = sup.copy(stagingContact = it))) },
                    placeholder = "No. Telp / WA",
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@Composable
private fun ReceiptSummaryLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = tabularStyle(MaterialTheme.typography.bodySmall),
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SumopodConfigDialog(
    initialBaseUrl: String,
    initialApiKey: String,
    hasSecretFallback: Boolean,
    effectiveMaskedKey: String,
    initialModel: String,
    onDismiss: () -> Unit,
    onSave: (baseUrl: String, apiKey: String, model: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var baseUrl by remember { mutableStateOf(initialBaseUrl.ifBlank { DEFAULT_SUMOPOD_BASE_URL }) }
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var model by remember { mutableStateOf(initialModel.ifBlank { DEFAULT_SUMOPOD_MODEL }) }
    var showKey by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        FluentDrawerStickyLayout(
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Konfigurasi AI SumoPod",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    FluentSubtleButton(text = "Tutup", onClick = onDismiss)
                }
            },
            body = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentFieldLabel("Base URL (OpenAI-Compatible)")
                    FluentTextBox(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        placeholder = DEFAULT_SUMOPOD_BASE_URL
                    )
                    FluentFieldLabel("Model Vision")
                    FluentTextBox(
                        value = model,
                        onValueChange = { model = it },
                        placeholder = DEFAULT_SUMOPOD_MODEL
                    )
                    FluentFieldLabel(
                        if (hasSecretFallback) "API Key Override (Opsional)" else "API Key SumoPod"
                    )
                    FluentTextBox(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        placeholder = if (hasSecretFallback) {
                            "Aktif dari Secrets: $effectiveMaskedKey"
                        } else {
                            "sk-..."
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            IconButton(onClick = { showKey = !showKey }) {
                                FluentIcon(
                                    resId = if (showKey) FluentIcons.EyeOff else FluentIcons.Eye,
                                    contentDescription = if (showKey) "Sembunyikan key" else "Tampilkan key",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )
                    Text(
                        text = if (hasSecretFallback && apiKey.isBlank()) {
                            "Key dari Secrets aktif ($effectiveMaskedKey). Kosongkan kolom ini untuk memakai Secrets, atau isi untuk mengganti lokal."
                        } else {
                            "Key override disimpan lokal di perangkat dan tidak pernah dicatat di log."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            footer = {
                FluentPrimaryButton(
                    text = "Simpan Konfigurasi",
                    onClick = { onSave(baseUrl, apiKey, model) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sumopod_dialog_save_btn")
                )
            }
        )
    }
}
