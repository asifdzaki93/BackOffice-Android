package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.data.AppPreferences
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.api.MasterLookupStore
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.components.GoodsReceiptSheet
import com.example.ui.components.UnsavedChangesDialog

@Composable
fun GoodsReceiptEditorScreen(
    draft: GoodsReceiptDraft,
    uiState: MainUiState,
    preferences: AppPreferences,
    viewModel: MainViewModel,
    items: List<MasterItemEntity>,
    suppliers: List<SupplierEntity>
) {
    val context = LocalContext.current
    val warehouseOptions = remember {
        MasterLookupStore.current.warehouses.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    var showExitDialog by remember(draft.draftId) { mutableStateOf(false) }

    val hasWork = draft.lines.isNotEmpty() ||
        draft.invoiceNumber.isNotBlank() ||
        draft.notes.isNotBlank() ||
        draft.poNumber.isNotBlank()

    val handleRequestExit = {
        if (hasWork && !uiState.isBulkBusy) {
            showExitDialog = true
        } else if (!uiState.isBulkBusy) {
            viewModel.closeGoodsReceiptEditor(saveDraft = false)
        }
    }

    if (draft.source != GoodsReceiptSource.DIRECT_RECEIPT_AI) {
        BackHandler(enabled = !uiState.isBulkBusy) {
            handleRequestExit()
        }
    }

    if (showExitDialog) {
        UnsavedChangesDialog(
            title = if (draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI) {
                "Keluar dari Beli Langsung AI?"
            } else {
                "Keluar dari Terima Barang?"
            },
            message = "Anda memiliki ${draft.lines.size} baris barang di dokumen ini. Simpan sebagai draf lokal agar tidak perlu scan/input ulang?",
            onSaveDraftAndExit = {
                showExitDialog = false
                viewModel.closeGoodsReceiptEditor(saveDraft = true)
            },
            onDiscardAndExit = {
                showExitDialog = false
                viewModel.closeGoodsReceiptEditor(saveDraft = false)
            },
            onDismiss = { showExitDialog = false }
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("goods_receipt_editor_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        if (draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI) {
            DirectReceiptAiWizardScreen(
                draft = draft,
                catalogItems = items,
                suppliers = suppliers,
                warehouseOptions = warehouseOptions,
                aiBaseUrl = preferences.aiBaseUrl,
                aiApiKey = preferences.effectiveAiApiKey,
                aiApiKeyOverride = preferences.aiApiKey,
                aiKeyFromSecrets = preferences.isAiApiKeyFromSecrets,
                aiModel = preferences.aiModel,
                isAiScanning = uiState.isAiScanningReceipt,
                aiScanStageLabel = uiState.aiScanStageLabel,
                aiStatusBanner = uiState.aiScanStatusBanner,
                aiNeedsConfig = uiState.aiScanNeedsConfig,
                isBusy = uiState.isBulkBusy,
                submitStepLabel = uiState.goodsReceiptSubmitStep,
                submitError = uiState.goodsReceiptSubmitError,
                onDraftChange = { updated -> viewModel.updateActiveGoodsReceiptDraft(updated) },
                onScanReceiptUri = { uri, currentDraft ->
                    viewModel.scanReceiptPhotoForDraft(context, uri, currentDraft)
                },
                onScanReceiptUris = { uris, currentDraft ->
                    viewModel.scanReceiptPagesForDraft(context, uris, currentDraft)
                },
                onAppendReceiptUri = { uri, currentDraft ->
                    viewModel.appendReceiptPageToDraft(context, uri, currentDraft)
                },
                onRetryReceiptPage = { pageIndex, currentDraft ->
                    viewModel.retryReceiptPageForDraft(context, pageIndex, currentDraft)
                },
                onSaveAiConfig = { baseUrl, apiKey, model ->
                    viewModel.saveAiProviderConfig(baseUrl, apiKey, model)
                },
                onDismissAiBanner = { viewModel.dismissAiScanBanner() },
                onRequestExit = handleRequestExit,
                onSaveDraftAndExit = if (hasWork) {
                    { viewModel.closeGoodsReceiptEditor(saveDraft = true) }
                } else {
                    null
                },
                onSubmit = { finalized -> viewModel.submitGoodsReceiptDraft(finalized) }
            )
        } else {
            GoodsReceiptSheet(
                draft = draft,
                catalogItems = items,
                suppliers = suppliers,
                warehouseOptions = warehouseOptions,
                aiBaseUrl = preferences.aiBaseUrl,
                aiApiKey = preferences.effectiveAiApiKey,
                aiApiKeyOverride = preferences.aiApiKey,
                aiKeyFromSecrets = preferences.isAiApiKeyFromSecrets,
                aiModel = preferences.aiModel,
                isAiScanning = uiState.isAiScanningReceipt,
                aiStatusBanner = uiState.aiScanStatusBanner,
                aiNeedsConfig = uiState.aiScanNeedsConfig,
                isBusy = uiState.isBulkBusy,
                submitStepLabel = uiState.goodsReceiptSubmitStep,
                submitError = uiState.goodsReceiptSubmitError,
                onDraftChange = { updated -> viewModel.updateActiveGoodsReceiptDraft(updated) },
                onScanReceiptUri = { uri, currentDraft ->
                    viewModel.scanReceiptPhotoForDraft(context, uri, currentDraft)
                },
                onSaveAiConfig = { baseUrl, apiKey, model ->
                    viewModel.saveAiProviderConfig(baseUrl, apiKey, model)
                },
                onDismissAiBanner = { viewModel.dismissAiScanBanner() },
                onCancel = handleRequestExit,
                onSubmitManual = { finalized -> viewModel.submitGoodsReceiptDraft(finalized) },
                isFullScreen = true,
                onSaveDraftAndExit = if (hasWork) {
                    { viewModel.closeGoodsReceiptEditor(saveDraft = true) }
                } else {
                    null
                }
            )
        }
    }
}
