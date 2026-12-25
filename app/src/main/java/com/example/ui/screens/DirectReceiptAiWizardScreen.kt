package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.ReceiptImageHelper
import com.example.data.ai.ReceiptMode
import com.example.data.ai.SumopodReceiptParserClient
import com.example.data.api.MasterLookupStore
import com.example.ui.FilterDateUtils
import com.example.ui.components.DirectReceiptAddItemDrawer
import com.example.ui.components.DirectReceiptCaptureStep
import com.example.ui.components.DirectReceiptItemsStep
import com.example.ui.components.DirectReceiptLineReconcileDrawer
import com.example.ui.components.DirectReceiptPriceAdjustDrawer
import com.example.ui.components.DirectReceiptPricingStep
import com.example.ui.components.DirectReceiptReviewStep
import com.example.ui.components.DirectReceiptStep
import com.example.ui.components.DirectReceiptStepperBar
import com.example.ui.components.DirectReceiptSupplierStep
import com.example.ui.components.DirectReceiptWizardFooter
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FullScreenEditorTopBar
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.PurchaseOptionPickerDrawer
import com.example.ui.components.ReceiptCameraCaptureDialog
import com.example.ui.components.SumopodConfigDialog
import com.example.ui.theme.FluentTheme

private enum class DirectReceiptPickerKind {
    WAREHOUSE, PAYMENT
}

/**
 * Halaman penuh Wizard Stepper 4-Langkah khusus Beli Langsung • Foto Struk AI:
 * 1. Foto Struk (Kamera / Galeri + ekstraksi AI bertahap)
 * 2. Pemasok (Verifikasi pemasok / buat pemasok baru)
 * 3. Cek Item (Strip metadata + filter status + daftar 3-kolom padat + micro-drawer cocokkan/edit)
 * 4. Faktur & Simpan (Gudang, cara bayar, no. faktur, DP, bagian lipat opsional & ringkasan akhir)
 */
@Composable
fun DirectReceiptAiWizardScreen(
    draft: GoodsReceiptDraft,
    catalogItems: List<MasterItemEntity>,
    suppliers: List<SupplierEntity>,
    warehouseOptions: List<String>,
    aiBaseUrl: String,
    aiApiKey: String,
    aiApiKeyOverride: String,
    aiKeyFromSecrets: Boolean,
    aiModel: String,
    isAiScanning: Boolean,
    aiScanStageLabel: String? = null,
    aiStatusBanner: String?,
    aiNeedsConfig: Boolean,
    isBusy: Boolean,
    submitStepLabel: String?,
    submitError: String?,
    onDraftChange: (GoodsReceiptDraft) -> Unit,
    onScanReceiptUri: (Uri, GoodsReceiptDraft) -> Unit,
    onScanReceiptUris: ((List<Uri>, GoodsReceiptDraft) -> Unit)? = null,
    onAppendReceiptUri: ((Uri, GoodsReceiptDraft) -> Unit)? = null,
    onRetryReceiptPage: ((Int, GoodsReceiptDraft) -> Unit)? = null,
    onSaveAiConfig: (baseUrl: String, apiKey: String, model: String) -> Unit,
    onDismissAiBanner: () -> Unit,
    onRequestExit: () -> Unit,
    onSaveDraftAndExit: (() -> Unit)?,
    onSubmit: (GoodsReceiptDraft) -> Unit
) {
    val context = LocalContext.current
    val colors = FluentTheme.colors

    // Jika memulihkan draf yang sudah berisi item, langsung lompat ke Langkah 3 (Cek Item)
    var activeStep by rememberSaveable(draft.draftId) {
        mutableStateOf(
            if (draft.lines.isNotEmpty()) DirectReceiptStep.ITEMS else DirectReceiptStep.CAPTURE
        )
    }
    var wasScanning by remember(draft.draftId) { mutableStateOf(false) }
    var showReceiptCamera by remember { mutableStateOf(false) }
    var showAiConfigDialog by remember { mutableStateOf(false) }
    var activePicker by remember { mutableStateOf<DirectReceiptPickerKind?>(null) }
    var editingLineId by remember { mutableStateOf<String?>(null) }
    var pricingLineId by remember { mutableStateOf<String?>(null) }
    var showAddItemDrawer by remember { mutableStateOf(false) }
    var stepValidationError by remember(draft.draftId) { mutableStateOf<String?>(null) }

    val availableUnits = remember {
        MasterLookupStore.current.units.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    val resolvedWarehouses = remember(warehouseOptions, draft.warehouse) {
        (listOf(draft.warehouse) + warehouseOptions)
            .filter { it.isNotBlank() }
            .distinct()
    }
    val paymentTermOptions = remember(draft.paymentMethod) {
        val base = MasterLookupStore.current.enums.purchaseTerms
            .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
        if (draft.paymentMethod.isNotBlank() && base.none { it.equals(draft.paymentMethod, ignoreCase = true) }) {
            listOf(draft.paymentMethod) + base
        } else {
            base
        }
    }

    // Auto-advance cerdas saat ekstraksi AI selesai pada Langkah 1
    LaunchedEffect(isAiScanning, draft.lines.size, draft.supplier.effectiveName) {
        if (isAiScanning) {
            wasScanning = true
        } else if (wasScanning) {
            wasScanning = false
            if (activeStep == DirectReceiptStep.CAPTURE &&
                (draft.lines.isNotEmpty() || draft.supplier.effectiveName.isNotBlank())
            ) {
                activeStep = DirectReceiptStep.SUPPLIER
                stepValidationError = null
            }
        }
    }

    if (aiNeedsConfig && !showAiConfigDialog) {
        LaunchedEffect(aiNeedsConfig) {
            showAiConfigDialog = true
        }
    }

    var cameraAppendMode by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker (multi-page 1–5) & Runtime Camera Permission
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(ReceiptImageHelper.MAX_RECEIPT_PAGES)
    ) { uris ->
        if (uris.isNotEmpty()) {
            stepValidationError = null
            if (onScanReceiptUris != null) {
                onScanReceiptUris(uris, draft)
            } else {
                onScanReceiptUri(uris.first(), draft)
            }
        }
    }

    val appendGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            stepValidationError = null
            if (onAppendReceiptUri != null) {
                onAppendReceiptUri(uri, draft)
            } else {
                onScanReceiptUri(uri, draft)
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showReceiptCamera = true
        } else {
            cameraAppendMode = false
            stepValidationError = "Izin kamera ditolak. Anda tetap bisa memilih foto struk dari galeri atau isi manual."
        }
    }

    val launchCameraForMode: (Boolean) -> Unit = { appendMode ->
        cameraAppendMode = appendMode
        val hasCamPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCamPerm) {
            showReceiptCamera = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val launchCamera = { launchCameraForMode(false) }
    val launchAppendCamera = { launchCameraForMode(true) }

    val launchGallery = {
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchAppendGallery = {
        appendGalleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Back sistem pada langkah 2-5 mundur 1 langkah; di langkah 1 memicu drawer konfirmasi keluar
    BackHandler(enabled = !isBusy && !isAiScanning) {
        if (activeStep != DirectReceiptStep.CAPTURE) {
            stepValidationError = null
            activeStep = DirectReceiptStep.entries[activeStep.ordinal - 1]
        } else {
            onRequestExit()
        }
    }

    // ─── Micro-Drawers & Dialogs ──────────────────────────────────────────────
    if (showReceiptCamera) {
        ReceiptCameraCaptureDialog(
            onCapturedUri = { capturedUri ->
                val isAppend = cameraAppendMode
                showReceiptCamera = false
                cameraAppendMode = false
                stepValidationError = null
                if (isAppend && onAppendReceiptUri != null) {
                    onAppendReceiptUri(capturedUri, draft)
                } else {
                    onScanReceiptUri(capturedUri, draft)
                }
            },
            onPickFromGallery = {
                val isAppend = cameraAppendMode
                showReceiptCamera = false
                cameraAppendMode = false
                if (isAppend) launchAppendGallery() else launchGallery()
            },
            onDismiss = {
                showReceiptCamera = false
                cameraAppendMode = false
            }
        )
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

    when (activePicker) {
        DirectReceiptPickerKind.WAREHOUSE -> PurchaseOptionPickerDrawer(
            title = "Gudang Tujuan",
            subtitle = "Pilih gudang penerima stok belanja langsung",
            options = resolvedWarehouses,
            selectedOption = draft.warehouse,
            searchable = resolvedWarehouses.size > 6,
            allowCustomInput = true,
            customPlaceholder = "Default server",
            tagPrefix = "direct_receipt_wh",
            onSelect = { onDraftChange(draft.copy(warehouse = it)) },
            onDismiss = { activePicker = null }
        )

        DirectReceiptPickerKind.PAYMENT -> PurchaseOptionPickerDrawer(
            title = "Cara Bayar",
            subtitle = "Termin pembayaran ke pemasok",
            options = paymentTermOptions,
            selectedOption = draft.paymentMethod,
            searchable = false,
            tagPrefix = "direct_receipt_pay",
            onSelect = { method ->
                val grand = draft.grandTotalFor(ReceiptMode.ACTUAL)
                val nextPaid = if ((method.equals("Cash", true) || method.equals("Tunai", true)) &&
                    draft.paidAmountText.isBlank() &&
                    grand > 0L
                ) {
                    grand.toString()
                } else {
                    draft.paidAmountText
                }
                onDraftChange(draft.copy(paymentMethod = method, paidAmountText = nextPaid))
            },
            onDismiss = { activePicker = null }
        )

        null -> Unit
    }

    val editingLine: GoodsReceiptLineDraft? = editingLineId?.let { id ->
        draft.lines.firstOrNull { it.lineId == id }
    }
    if (editingLine != null) {
        DirectReceiptLineReconcileDrawer(
            line = editingLine,
            catalogItems = catalogItems,
            availableUnits = availableUnits,
            onApply = { updatedLine ->
                onDraftChange(
                    draft.copy(
                        lines = draft.lines.map {
                            if (it.lineId == updatedLine.lineId) updatedLine else it
                        }
                    )
                )
                editingLineId = null
            },
            onDelete = {
                onDraftChange(
                    draft.copy(lines = draft.lines.filterNot { it.lineId == editingLine.lineId })
                )
                editingLineId = null
            },
            onDismiss = { editingLineId = null }
        )
    }

    val pricingLine: GoodsReceiptLineDraft? = pricingLineId?.let { id ->
        draft.lines.firstOrNull { it.lineId == id }
    }
    if (pricingLine != null) {
        DirectReceiptPriceAdjustDrawer(
            line = pricingLine,
            onApply = { newSellPrice ->
                onDraftChange(
                    draft.copy(
                        lines = draft.lines.map {
                            if (it.lineId == pricingLine.lineId) {
                                it.copy(sellPrice = newSellPrice, stagingSellPrice = newSellPrice)
                            } else it
                        }
                    )
                )
                pricingLineId = null
            },
            onDismiss = { pricingLineId = null }
        )
    }

    if (showAddItemDrawer) {
        DirectReceiptAddItemDrawer(
            catalogItems = catalogItems,
            onAddLine = { newLine ->
                stepValidationError = null
                onDraftChange(draft.copy(lines = draft.lines + newLine))
            },
            onDismiss = { showAddItemDrawer = false }
        )
    }

    // ─── Status Stepper & Validasi ────────────────────────────────────────────
    val completedSteps = buildSet {
        if (draft.aiConfidence != null || draft.lines.isNotEmpty() || activeStep.ordinal > DirectReceiptStep.CAPTURE.ordinal) {
            add(DirectReceiptStep.CAPTURE)
        }
        if (draft.supplier.effectiveName.isNotBlank()) {
            add(DirectReceiptStep.SUPPLIER)
        }
        if (draft.lines.any { it.qty > 0 }) {
            add(DirectReceiptStep.ITEMS)
        }
        if (activeStep.ordinal > DirectReceiptStep.REVIEW.ordinal) {
            add(DirectReceiptStep.REVIEW)
        }
    }

    val totalUnits = draft.lines.sumOf { it.qty.coerceAtLeast(0) }
    val grandTotal = draft.grandTotalFor(ReceiptMode.ACTUAL)

    val handleNextStep = {
        stepValidationError = null
        when (activeStep) {
            DirectReceiptStep.CAPTURE -> activeStep = DirectReceiptStep.SUPPLIER
            DirectReceiptStep.SUPPLIER -> {
                if (draft.supplier.effectiveName.isBlank()) {
                    stepValidationError = "Pilih pemasok dari daftar atau isi nama pemasok baru terlebih dahulu."
                } else {
                    activeStep = DirectReceiptStep.ITEMS
                }
            }
            DirectReceiptStep.ITEMS -> {
                if (draft.lines.none { it.qty > 0 }) {
                    stepValidationError = "Tambahkan minimal 1 barang sebelum lanjut ke halaman Faktur & Bayar."
                } else {
                    activeStep = DirectReceiptStep.REVIEW
                }
            }
            DirectReceiptStep.REVIEW -> {
                val cleanDue = draft.dueDateIso.trim()
                val cleanDate = draft.invoiceDateIso.trim()
                when {
                    cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) -> {
                        stepValidationError = "Format Jatuh Tempo tidak valid (gunakan YYYY-MM-DD)."
                    }
                    cleanDate.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDate) -> {
                        stepValidationError = "Format Tanggal Struk tidak valid (gunakan YYYY-MM-DD)."
                    }
                    else -> activeStep = DirectReceiptStep.PRICING
                }
            }
            DirectReceiptStep.PRICING -> Unit
        }
    }

    val handleFinalSubmit = {
        val cleanDue = draft.dueDateIso.trim()
        val cleanDate = draft.invoiceDateIso.trim()
        when {
            draft.lines.none { it.qty > 0 } -> {
                stepValidationError = "Tambahkan minimal 1 barang sebelum menyimpan belanja."
                activeStep = DirectReceiptStep.ITEMS
            }
            draft.supplier.effectiveName.isBlank() -> {
                stepValidationError = "Pilih pemasok atau isi nama pemasok draf terlebih dahulu."
                activeStep = DirectReceiptStep.SUPPLIER
            }
            cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) -> {
                stepValidationError = "Format Jatuh Tempo tidak valid (gunakan YYYY-MM-DD)."
                activeStep = DirectReceiptStep.REVIEW
            }
            cleanDate.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDate) -> {
                stepValidationError = "Format Tanggal Struk tidak valid (gunakan YYYY-MM-DD)."
                activeStep = DirectReceiptStep.REVIEW
            }
            else -> {
                stepValidationError = null
                onSubmit(draft)
            }
        }
    }

    val topSubtitle = buildString {
        append("Langkah ${activeStep.number} dari ${DirectReceiptStep.entries.size} • ${activeStep.fullLabel}")
        if (draft.scannedPages.size > 1) {
            append(" • ${draft.scannedPages.size} halaman")
        }
    }

    // ─── Main Full-Screen Layout ──────────────────────────────────────────────
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_receipt_ai_wizard_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Bar tunggal
            FullScreenEditorTopBar(
                title = "Beli Langsung • Foto Struk AI",
                subtitle = topSubtitle,
                onBack = onRequestExit,
                actions = {
                    if (activeStep != DirectReceiptStep.CAPTURE) {
                        TextButton(
                            onClick = { showAiConfigDialog = true },
                            modifier = Modifier.testTag("direct_receipt_topbar_ai_config")
                        ) {
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accentBlue
                            )
                        }
                    }
                    if (onSaveDraftAndExit != null) {
                        TextButton(
                            onClick = onSaveDraftAndExit,
                            enabled = !isBusy && !isAiScanning,
                            modifier = Modifier.testTag("goods_receipt_save_draft_btn")
                        ) {
                            Text(
                                text = "Simpan Draf",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accentBlue
                            )
                        }
                    }
                }
            )

            // 2. Stepper 4-Langkah Deterministik (tetap di atas, tidak berpindah antar langkah)
            DirectReceiptStepperBar(
                activeStep = activeStep,
                completedSteps = completedSteps,
                onSelectStep = { target ->
                    if (!isBusy && !isAiScanning) {
                        stepValidationError = null
                        activeStep = target
                    }
                }
            )

            // Banner error validasi langkah (inline)
            if (!stepValidationError.isNullOrBlank()) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    FluentInfoBar(
                        message = stepValidationError.orEmpty(),
                        severity = InfoBarSeverity.ERROR,
                        onDismiss = { stepValidationError = null }
                    )
                }
            }

            // 3. Konten Langkah Aktif (AnimatedContent + lebar adaptif tablet)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = activeStep,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        if (forward) {
                            (slideInHorizontally { it / 6 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 6 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 6 } + fadeOut())
                        }
                    },
                    label = "direct_receipt_step_transition",
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) { step ->
                    when (step) {
                        DirectReceiptStep.CAPTURE -> DirectReceiptCaptureStep(
                            draft = draft,
                            aiModel = aiModel,
                            aiApiKey = aiApiKey,
                            aiApiKeyOverride = aiApiKeyOverride,
                            aiKeyFromSecrets = aiKeyFromSecrets,
                            isAiScanning = isAiScanning,
                            aiScanStageLabel = aiScanStageLabel,
                            isBusy = isBusy,
                            aiStatusBanner = aiStatusBanner,
                            aiNeedsConfig = aiNeedsConfig,
                            onDismissAiBanner = onDismissAiBanner,
                            onCaptureCamera = launchCamera,
                            onPickGallery = launchGallery,
                            onAppendPageCamera = launchAppendCamera,
                            onAppendPageGallery = launchAppendGallery,
                            onRetryPage = { pageIdx ->
                                onRetryReceiptPage?.invoke(pageIdx, draft)
                            },
                            onOpenAiConfig = { showAiConfigDialog = true },
                            onSkipToManual = {
                                stepValidationError = null
                                activeStep = DirectReceiptStep.SUPPLIER
                            }
                        )

                        DirectReceiptStep.SUPPLIER -> DirectReceiptSupplierStep(
                            draft = draft,
                            suppliers = suppliers,
                            onDraftChange = onDraftChange
                        )

                        DirectReceiptStep.ITEMS -> DirectReceiptItemsStep(
                            draft = draft,
                            onDraftChange = onDraftChange,
                            isAiScanning = isAiScanning,
                            aiScanStageLabel = aiScanStageLabel,
                            onJumpToSupplier = {
                                stepValidationError = null
                                activeStep = DirectReceiptStep.SUPPLIER
                            },
                            onOpenWarehousePicker = { activePicker = DirectReceiptPickerKind.WAREHOUSE },
                            onOpenPaymentPicker = { activePicker = DirectReceiptPickerKind.PAYMENT },
                            onOpenAddItemDrawer = { showAddItemDrawer = true },
                            onAppendPageCamera = launchAppendCamera,
                            onAppendPageGallery = launchAppendGallery,
                            onOpenRescan = {
                                stepValidationError = null
                                activeStep = DirectReceiptStep.CAPTURE
                            },
                            onSelectLineToEdit = { line -> editingLineId = line.lineId }
                        )

                        DirectReceiptStep.REVIEW -> DirectReceiptReviewStep(
                            draft = draft,
                            onDraftChange = onDraftChange,
                            onJumpToSupplier = {
                                stepValidationError = null
                                activeStep = DirectReceiptStep.SUPPLIER
                            },
                            onJumpToItems = {
                                stepValidationError = null
                                activeStep = DirectReceiptStep.ITEMS
                            },
                            onOpenWarehousePicker = { activePicker = DirectReceiptPickerKind.WAREHOUSE },
                            onOpenPaymentPicker = { activePicker = DirectReceiptPickerKind.PAYMENT }
                        )

                        DirectReceiptStep.PRICING -> DirectReceiptPricingStep(
                            draft = draft,
                            onDraftChange = onDraftChange,
                            onSelectLineForPriceEdit = { line -> pricingLineId = line.lineId }
                        )
                    }
                }
            }

            // 4. Sticky Footer Navigasi Langkah & Simpan
            DirectReceiptWizardFooter(
                activeStep = activeStep,
                skuCount = draft.lines.size,
                totalUnits = totalUnits,
                grandTotal = grandTotal,
                isBusy = isBusy,
                isAiScanning = isAiScanning,
                submitStepLabel = submitStepLabel,
                submitError = submitError,
                onPrevious = {
                    stepValidationError = null
                    if (activeStep.ordinal > 0) {
                        activeStep = DirectReceiptStep.entries[activeStep.ordinal - 1]
                    }
                },
                onNext = handleNextStep,
                onSubmit = handleFinalSubmit
            )
        }
    }
}
