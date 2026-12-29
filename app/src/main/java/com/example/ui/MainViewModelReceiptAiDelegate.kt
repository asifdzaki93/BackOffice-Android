package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.data.LocalDraftCodec
import com.example.data.PurchaseOrderEntity
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.ParsedReceiptResult
import com.example.data.ai.ReceiptImageHelper
import com.example.data.ai.ReceiptMode
import com.example.data.ai.ReceiptMultiPageMerger
import com.example.data.ai.ReceiptPageEntry
import com.example.data.ai.ReceiptPageStatus
import com.example.data.ai.ReceiptParseOutcome
import com.example.data.ai.mergeCatalogSelectionIntoDraft
import com.example.ui.screens.CommittedPurchaseReceipt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface PendingCartReplacement {
    data class Po(val po: PurchaseOrderEntity) : PendingCartReplacement
    data object AiReceipt : PendingCartReplacement
}

internal fun MainViewModel.openPoGoodsReceiptImpl(po: PurchaseOrderEntity, forceReplace: Boolean = false) {
    val existing = currentUiState.activeGoodsReceiptDraft
    val hasDifferentActiveCart = !forceReplace &&
        existing != null &&
        existing.activeLines.isNotEmpty() &&
        existing.poNumber != po.poNumber
    if (hasDifferentActiveCart) {
        updateUiState {
            it.copy(
                activeSheet = null,
                pendingCartReplacement = PendingCartReplacement.Po(po)
            )
        }
        return
    }
    val origin = currentUiState.destination.takeIf {
        it != AppDestination.GOODS_RECEIPT_EDITOR && it != AppDestination.DIRECT_PURCHASE_PICKER
    } ?: AppDestination.PURCHASING
    // Tutup sheet & tampilkan loading instan agar klik Terima Barang bebas ANR
    updateUiState {
        it.copy(
            activeSheet = null,
            activeFilterDrawer = null,
            pendingCartReplacement = null,
            lastCommittedReceipt = null,
            isPreparingCart = true,
            goodsReceiptSubmitStep = null,
            goodsReceiptSubmitError = null
        )
    }
    viewModelScope.launch {
        try {
            val draft = repository.buildGoodsReceiptDraftFromPo(po, items.value, suppliers.value)
            val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                LocalDraftCodec.encodeGoodsReceiptDraft(draft)
            }
            prefsStore.saveGoodsReceiptDraftJson(encoded)
            updateUiState {
                it.copy(
                    isPreparingCart = false,
                    isAiScanningReceipt = false,
                    aiScanStatusBanner = null,
                    aiScanNeedsConfig = false,
                    goodsReceiptSubmitStep = null,
                    goodsReceiptSubmitError = null,
                    activeSheet = null,
                    activeFilterDrawer = null,
                    activeGoodsReceiptDraft = draft,
                    goodsReceiptOriginDestination = origin,
                    directPickerAutoLaunchedFromEmptyForm = false,
                    goodsReceiptAiCompletedToForm = false,
                    destination = AppDestination.GOODS_RECEIPT_EDITOR
                )
            }
        } catch (e: Exception) {
            updateUiState { it.copy(isPreparingCart = false) }
            showToast(e.message ?: "Gagal menyiapkan item PO ke Cart.", isWarning = true)
        }
    }
}

internal fun MainViewModel.openDirectReceiptAiDrawerImpl(forceReplace: Boolean = false) {
    val existing = currentUiState.activeGoodsReceiptDraft
    val hasActiveCart = !forceReplace &&
        existing != null &&
        existing.activeLines.isNotEmpty() &&
        existing.source != GoodsReceiptSource.DIRECT_RECEIPT_AI
    if (hasActiveCart) {
        updateUiState {
            it.copy(
                activeSheet = null,
                pendingCartReplacement = PendingCartReplacement.AiReceipt
            )
        }
        return
    }
    val draft = repository.buildEmptyDirectReceiptDraft(suppliers.value)
    val origin = currentUiState.destination.takeIf {
        it != AppDestination.GOODS_RECEIPT_EDITOR && it != AppDestination.DIRECT_PURCHASE_PICKER
    } ?: AppDestination.PURCHASING
    updateUiState {
        it.copy(
            isPreparingCart = false,
            pendingCartReplacement = null,
            lastCommittedReceipt = null,
            isAiScanningReceipt = false,
            aiScanStatusBanner = null,
            aiScanNeedsConfig = false,
            goodsReceiptSubmitStep = null,
            goodsReceiptSubmitError = null,
            activeSheet = null,
            activeFilterDrawer = null,
            activeGoodsReceiptDraft = draft,
            goodsReceiptOriginDestination = origin,
            directPickerAutoLaunchedFromEmptyForm = false,
            goodsReceiptAiCompletedToForm = false,
            destination = AppDestination.GOODS_RECEIPT_EDITOR
        )
    }
}

internal fun MainViewModel.confirmReplaceCartImpl(saveCurrentDraft: Boolean) {
    val pending = currentUiState.pendingCartReplacement ?: return
    val currentDraft = currentUiState.activeGoodsReceiptDraft
    viewModelScope.launch {
        if (saveCurrentDraft && currentDraft != null) {
            val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                LocalDraftCodec.encodeGoodsReceiptDraft(currentDraft)
            }
            prefsStore.saveGoodsReceiptDraftJson(encoded)
            showToast("Draf Cart sebelumnya disimpan.")
        }
        updateUiState { it.copy(pendingCartReplacement = null) }
        when (pending) {
            is PendingCartReplacement.Po -> openPoGoodsReceiptImpl(pending.po, forceReplace = true)
            is PendingCartReplacement.AiReceipt -> openDirectReceiptAiDrawerImpl(forceReplace = true)
        }
    }
}

internal fun MainViewModel.dismissReplaceCartImpl() {
    updateUiState { it.copy(pendingCartReplacement = null) }
}

internal fun MainViewModel.openDirectManualPurchaseImpl(
    selectedItems: List<Pair<com.example.data.MasterItemEntity, Int>>,
    initialSupplierName: String = "",
    priceOverrides: Map<String, Long> = emptyMap(),
    originOverride: AppDestination? = null
) {
    updateUiState { it.copy(isPreparingCart = true) }
    viewModelScope.launch {
        try {
            val draft = repository.buildDirectManualReceiptDraft(
                selectedItems = selectedItems,
                suppliers = suppliers.value,
                initialSupplierName = initialSupplierName,
                priceOverrides = priceOverrides
            )
            val origin = originOverride ?: currentUiState.destination.takeIf {
                it != AppDestination.GOODS_RECEIPT_EDITOR && it != AppDestination.DIRECT_PURCHASE_PICKER
            } ?: AppDestination.PURCHASING
            val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                LocalDraftCodec.encodeGoodsReceiptDraft(draft)
            }
            prefsStore.saveGoodsReceiptDraftJson(encoded)
            updateUiState {
                it.copy(
                    isPreparingCart = false,
                    isAiScanningReceipt = false,
                    aiScanStatusBanner = null,
                    aiScanNeedsConfig = false,
                    goodsReceiptSubmitStep = null,
                    goodsReceiptSubmitError = null,
                    activeSheet = null,
                    activeFilterDrawer = null,
                    activeGoodsReceiptDraft = draft,
                    goodsReceiptOriginDestination = origin,
                    directPickerAutoLaunchedFromEmptyForm = false,
                    goodsReceiptAiCompletedToForm = false,
                    destination = AppDestination.GOODS_RECEIPT_EDITOR
                )
            }
        } catch (e: Exception) {
            updateUiState { it.copy(isPreparingCart = false) }
            showToast(e.message ?: "Gagal menyiapkan Cart pembelian.", isWarning = true)
        }
    }
}

internal fun MainViewModel.openDirectManualFormEntryImpl() {
    viewModelScope.launch {
        val emptyDraft = repository.buildDirectManualReceiptDraft(
            selectedItems = emptyList(),
            suppliers = suppliers.value,
            initialSupplierName = ""
        )
        val origin = currentUiState.destination.takeIf {
            it != AppDestination.GOODS_RECEIPT_EDITOR &&
                it != AppDestination.DIRECT_PURCHASE_PICKER &&
                it != AppDestination.MASTER
        } ?: AppDestination.PURCHASING
        updateUiState {
            it.copy(
                isPreparingCart = false,
                lastCommittedReceipt = null,
                isAiScanningReceipt = false,
                aiScanStatusBanner = null,
                aiScanNeedsConfig = false,
                goodsReceiptSubmitStep = null,
                goodsReceiptSubmitError = null,
                activeSheet = null,
                activeFilterDrawer = null,
                activeGoodsReceiptDraft = emptyDraft,
                goodsReceiptOriginDestination = origin,
                goodsReceiptAiCompletedToForm = false,
                directPickerAutoLaunchedFromEmptyForm = true,
                isPickingItemsForPurchaseDraft = false,
                isPickingItemsForPurchaseCart = true,
                selectedItemIds = emptySet(),
                masterTab = MasterTab.ITEMS,
                destination = AppDestination.MASTER
            )
        }
    }
}

internal fun MainViewModel.openMainCatalogForPurchaseCartImpl() {
    val draft = currentUiState.activeGoodsReceiptDraft
    if (draft == null) {
        openDirectManualFormEntryImpl()
    } else {
        openCatalogPickerFromDraftImpl()
    }
}

internal fun MainViewModel.openCatalogPickerFromDraftImpl() {
    updateUiState {
        it.copy(
            directPickerAutoLaunchedFromEmptyForm = false,
            isPickingItemsForPurchaseDraft = false,
            isPickingItemsForPurchaseCart = true,
            selectedItemIds = emptySet(),
            activeSheet = null,
            activeFilterDrawer = null,
            masterTab = MasterTab.ITEMS,
            destination = AppDestination.MASTER
        )
    }
}

internal fun MainViewModel.addSingleItemToPurchaseCartImpl(item: com.example.data.MasterItemEntity) {
    val current = currentUiState.activeGoodsReceiptDraft ?: return
    val existingIdx = current.lines.indexOfFirst { line ->
        line.matchedItemId != null && line.matchedItemId.equals(item.id, ignoreCase = true)
    }
    val updatedLines = if (existingIdx >= 0) {
        current.lines.toMutableList().apply {
            val line = get(existingIdx)
            val nextQty = if (line.isRemovedFromPo) 1 else (line.qty.coerceAtLeast(0) + 1)
            set(existingIdx, line.copy(qty = nextQty, isRemovedFromPo = false))
        }
    } else {
        val nextBuy = item.cost.coerceAtLeast(0L)
        val nextSell = item.price.coerceAtLeast(0L)
        current.lines + com.example.data.ai.GoodsReceiptLineDraft(
            lineId = "cart_${item.id}_${System.currentTimeMillis()}",
            rawName = item.name,
            matchStatus = com.example.data.ai.MatchStatus.MATCHED,
            matchedItemId = item.id,
            matchedItemName = item.name,
            stagingPlu = item.sku,
            stagingName = item.name,
            stagingUnit = item.unit.ifBlank { "pcs" },
            stagingSellPrice = nextSell,
            stagingBarcode = item.factoryBarcode,
            qty = 1,
            orderedQty = null,
            previousBuyPrice = nextBuy,
            previousSellPrice = nextSell,
            actualUnitPrice = nextBuy,
            sellPrice = nextSell
        )
    }
    val updatedDraft = current.copy(lines = updatedLines)
    updateUiState {
        it.copy(activeGoodsReceiptDraft = updatedDraft)
    }
    viewModelScope.launch {
        prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(updatedDraft))
    }
}

internal fun MainViewModel.returnFromMainCatalogToPurchaseCartImpl() {
    val draft = currentUiState.activeGoodsReceiptDraft
    val autoEmpty = currentUiState.directPickerAutoLaunchedFromEmptyForm &&
        (draft == null || draft.activeLines.isEmpty())
    if (autoEmpty) {
        updateUiState {
            it.copy(
                activeGoodsReceiptDraft = null,
                directPickerAutoLaunchedFromEmptyForm = false,
                goodsReceiptAiCompletedToForm = false,
                isPickingItemsForPurchaseCart = false,
                destination = it.goodsReceiptOriginDestination
            )
        }
    } else if (draft != null) {
        updateUiState {
            it.copy(
                directPickerAutoLaunchedFromEmptyForm = false,
                isPickingItemsForPurchaseCart = false,
                destination = AppDestination.GOODS_RECEIPT_EDITOR
            )
        }
    } else {
        updateUiState {
            it.copy(
                directPickerAutoLaunchedFromEmptyForm = false,
                isPickingItemsForPurchaseCart = false,
                destination = AppDestination.PURCHASING
            )
        }
    }
}

internal fun MainViewModel.applyCatalogSelectionToDraftImpl(
    selectedItems: List<Pair<com.example.data.MasterItemEntity, Int>>,
    preferredSupplier: String = ""
) {
    updateUiState { it.copy(isPreparingCart = true) }
    viewModelScope.launch {
        try {
            val current = currentUiState.activeGoodsReceiptDraft
            val existingIds = current?.lines?.mapNotNull { it.matchedItemId }?.toSet().orEmpty()
            val newlyAddedIds = selectedItems.map { it.first.id }.filterNot { it in existingIds }.distinct()
            val priceOverrides = if (newlyAddedIds.isNotEmpty()) {
                val serverPrices = runCatching { repository.fetchLastPurchasePrices(codes = newlyAddedIds) }
                    .getOrDefault(emptyMap())
                serverPrices.mapNotNull { (code, row) ->
                    row.effectiveUnitPrice.takeIf { it > 0L }?.let { code to it }
                }.toMap()
            } else {
                emptyMap()
            }

            val updatedDraft = if (current == null) {
                repository.buildDirectManualReceiptDraft(
                    selectedItems = selectedItems,
                    suppliers = suppliers.value,
                    initialSupplierName = preferredSupplier,
                    priceOverrides = priceOverrides
                )
            } else {
                mergeCatalogSelectionIntoDraft(
                    draft = current,
                    selectedItems = selectedItems,
                    preferredSupplier = preferredSupplier,
                    suppliers = suppliers.value,
                    priceOverrides = priceOverrides
                )
            }

            val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                LocalDraftCodec.encodeGoodsReceiptDraft(updatedDraft)
            }
            prefsStore.saveGoodsReceiptDraftJson(encoded)
            updateUiState {
                it.copy(
                    isPreparingCart = false,
                    activeGoodsReceiptDraft = updatedDraft,
                    directPickerAutoLaunchedFromEmptyForm = false,
                    goodsReceiptSubmitError = null,
                    destination = AppDestination.GOODS_RECEIPT_EDITOR
                )
            }
        } catch (e: Exception) {
            updateUiState { it.copy(isPreparingCart = false) }
            showToast(e.message ?: "Gagal memperbarui Cart.", isWarning = true)
        }
    }
}

internal fun MainViewModel.backFromDirectPurchasePickerImpl() {
    val draft = currentUiState.activeGoodsReceiptDraft
    val autoEmpty = currentUiState.directPickerAutoLaunchedFromEmptyForm &&
        (draft == null || draft.lines.isEmpty())
    if (autoEmpty) {
        updateUiState {
            it.copy(
                activeGoodsReceiptDraft = null,
                directPickerAutoLaunchedFromEmptyForm = false,
                goodsReceiptAiCompletedToForm = false,
                destination = it.goodsReceiptOriginDestination
            )
        }
    } else if (draft != null) {
        updateUiState {
            it.copy(
                directPickerAutoLaunchedFromEmptyForm = false,
                destination = AppDestination.GOODS_RECEIPT_EDITOR
            )
        }
    } else {
        updateUiState {
            it.copy(
                directPickerAutoLaunchedFromEmptyForm = false,
                destination = AppDestination.PURCHASING
            )
        }
    }
}

internal fun MainViewModel.proceedAiDraftToUnifiedFormImpl(draft: GoodsReceiptDraft) {
    viewModelScope.launch {
        val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            LocalDraftCodec.encodeGoodsReceiptDraft(draft)
        }
        prefsStore.saveGoodsReceiptDraftJson(encoded)
    }
    updateUiState {
        it.copy(
            activeGoodsReceiptDraft = draft,
            goodsReceiptAiCompletedToForm = true,
            goodsReceiptSubmitError = null,
            destination = AppDestination.GOODS_RECEIPT_EDITOR
        )
    }
}

internal fun MainViewModel.reopenAiCaptureForActiveDraftImpl() {
    updateUiState {
        it.copy(
            goodsReceiptAiCompletedToForm = false,
            destination = AppDestination.GOODS_RECEIPT_EDITOR
        )
    }
}

internal fun MainViewModel.resumeGoodsReceiptDraftImpl() {
    val draft = LocalDraftCodec.decodeGoodsReceiptDraft(preferences.value.goodsReceiptDraftJson) ?: return
    val origin = currentUiState.destination.takeIf { it != AppDestination.GOODS_RECEIPT_EDITOR } ?: AppDestination.PURCHASING
    updateUiState {
        it.copy(
            isAiScanningReceipt = false,
            aiScanStatusBanner = null,
            aiScanNeedsConfig = false,
            goodsReceiptSubmitStep = null,
            goodsReceiptSubmitError = null,
            activeSheet = null,
            activeFilterDrawer = null,
            activeGoodsReceiptDraft = draft,
            goodsReceiptOriginDestination = origin,
            directPickerAutoLaunchedFromEmptyForm = false,
            goodsReceiptAiCompletedToForm = false,
            destination = AppDestination.GOODS_RECEIPT_EDITOR
        )
    }
}

internal fun MainViewModel.clearGoodsReceiptDraftImpl() {
    viewModelScope.launch {
        prefsStore.saveGoodsReceiptDraftJson("")
    }
    updateUiState {
        it.copy(
            activeGoodsReceiptDraft = null,
            directPickerAutoLaunchedFromEmptyForm = false,
            goodsReceiptAiCompletedToForm = false
        )
    }
}

internal fun MainViewModel.closeGoodsReceiptEditorImpl(saveDraft: Boolean) {
    val currentDraft = currentUiState.activeGoodsReceiptDraft
    val origin = currentUiState.goodsReceiptOriginDestination
    viewModelScope.launch {
        if (saveDraft && currentDraft != null) {
            prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(currentDraft))
            showToast("Draf terima barang disimpan lokal.")
        } else if (!saveDraft) {
            prefsStore.saveGoodsReceiptDraftJson("")
        }
    }
    updateUiState {
        it.copy(
            activeSheet = null,
            goodsReceiptSubmitError = null,
            goodsReceiptSubmitStep = null,
            directPickerAutoLaunchedFromEmptyForm = false,
            goodsReceiptAiCompletedToForm = false,
            isPickingItemsForPurchaseCart = false,
            activeGoodsReceiptDraft = if (saveDraft) currentDraft else null,
            destination = origin
        )
    }
}

internal fun MainViewModel.updateActiveGoodsReceiptDraftImpl(draft: GoodsReceiptDraft) {
    val checkedDraft = if (draft.source == GoodsReceiptSource.DIRECT_RECEIPT_AI) {
        val dup = ReceiptMultiPageMerger.detectDuplicateInvoice(
            invoiceNumber = draft.invoiceNumber,
            invoiceDateIso = draft.invoiceDateIso,
            supplierName = draft.supplier.effectiveName,
            total = draft.reportedReceiptTotal ?: draft.grandTotalFor(ReceiptMode.ACTUAL),
            existingOrders = purchaseOrders.value
        )
        draft.copy(duplicateInvoiceAlert = dup)
    } else {
        draft
    }
    updateUiState { state ->
        state.copy(
            goodsReceiptSubmitError = null,
            activeGoodsReceiptDraft = checkedDraft,
            activeSheet = if (state.activeSheet is ActiveSheet.GoodsReceipt) {
                ActiveSheet.GoodsReceipt(checkedDraft)
            } else {
                state.activeSheet
            }
        )
    }
    viewModelScope.launch {
        prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(checkedDraft))
    }
}

internal fun MainViewModel.dismissAiScanBannerImpl() {
    updateUiState {
        it.copy(
            aiScanStatusBanner = null,
            aiScanNeedsConfig = false,
            goodsReceiptSubmitError = null
        )
    }
}

internal fun MainViewModel.scanReceiptPagesForDraftImpl(
    context: Context,
    uris: List<Uri>,
    currentDraft: GoodsReceiptDraft
) {
    val cleanUris = uris.take(ReceiptImageHelper.MAX_RECEIPT_PAGES)
    if (cleanUris.isEmpty()) return
    viewModelScope.launch {
        val pageEntries = cleanUris.mapIndexed { idx, uri ->
            ReceiptPageEntry(
                pageIndex = idx,
                uriString = uri.toString(),
                status = if (idx == 0) ReceiptPageStatus.SCANNING else ReceiptPageStatus.PENDING
            )
        }.toMutableList()

        fun publishPages(draftBase: GoodsReceiptDraft = currentDraft) {
            val updated = draftBase.copy(scannedPages = pageEntries.toList())
            updateUiState { state ->
                state.copy(
                    activeGoodsReceiptDraft = updated,
                    activeSheet = if (state.activeSheet is ActiveSheet.GoodsReceipt) {
                        ActiveSheet.GoodsReceipt(updated)
                    } else {
                        state.activeSheet
                    }
                )
            }
        }

        updateUiState {
            it.copy(
                isAiScanningReceipt = true,
                aiScanStageLabel = if (cleanUris.size > 1) {
                    "Menyiapkan halaman 1 dari ${cleanUris.size}…"
                } else {
                    "Menyiapkan foto struk…"
                },
                aiScanStatusBanner = null,
                aiScanNeedsConfig = false
            )
        }
        publishPages()

        val prefs = preferences.value
        val config = AiProviderConfig(
            baseUrl = prefs.aiBaseUrl,
            apiKey = prefs.effectiveAiApiKey,
            model = prefs.aiModel
        )

        val (prefetchedContext, firstCompressed) = coroutineScope {
            val refDeferred = async {
                repository.buildAiReferenceContext(
                    suppliers = suppliers.value,
                    catalogItems = items.value
                )
            }
            val imgDeferred = async {
                ReceiptImageHelper.compressUriToBase64Jpeg(context, cleanUris.first())
            }
            refDeferred.await() to imgDeferred.await()
        }

        val parsedPages = mutableListOf<ParsedReceiptResult>()
        var missingKeyMsg: String? = null
        var failedPageCount = 0

        for (idx in cleanUris.indices) {
            pageEntries[idx] = pageEntries[idx].copy(status = ReceiptPageStatus.SCANNING, errorMsg = "")
            publishPages()
            updateUiState {
                it.copy(
                    aiScanStageLabel = if (cleanUris.size > 1) {
                        "Membaca halaman ${idx + 1} dari ${cleanUris.size}…"
                    } else {
                        "Membaca nama barang, qty & harga…"
                    }
                )
            }

            val compressed = if (idx == 0) {
                firstCompressed
            } else {
                ReceiptImageHelper.compressUriToBase64Jpeg(context, cleanUris[idx])
            }
            val base64 = compressed.getOrElse { err ->
                failedPageCount += 1
                pageEntries[idx] = pageEntries[idx].copy(
                    status = ReceiptPageStatus.FAILED,
                    errorMsg = err.message ?: "Gagal memproses foto."
                )
                publishPages()
                continue
            }

            val outcome = repository.analyzeReceiptWithAi(
                config = config,
                imageBase64Jpeg = base64,
                suppliers = suppliers.value,
                catalogItems = items.value,
                prefetchedReferenceContext = prefetchedContext,
                includeReferenceContext = (idx == 0),
                pageIndex = idx,
                totalPages = cleanUris.size,
                onProgress = { label ->
                    updateUiState { it.copy(aiScanStageLabel = label) }
                }
            )
            when (outcome) {
                is ReceiptParseOutcome.Success -> {
                    parsedPages += outcome.result
                    pageEntries[idx] = pageEntries[idx].copy(
                        status = ReceiptPageStatus.DONE,
                        errorMsg = "",
                        itemCount = outcome.result.items.size
                    )
                    publishPages()
                }
                is ReceiptParseOutcome.MissingApiKey -> {
                    missingKeyMsg = outcome.message
                    pageEntries[idx] = pageEntries[idx].copy(
                        status = ReceiptPageStatus.FAILED,
                        errorMsg = outcome.message
                    )
                    publishPages()
                    break
                }
                is ReceiptParseOutcome.InvalidJson -> {
                    failedPageCount += 1
                    pageEntries[idx] = pageEntries[idx].copy(
                        status = ReceiptPageStatus.FAILED,
                        errorMsg = outcome.message
                    )
                    publishPages()
                }
                is ReceiptParseOutcome.NetworkOrTimeoutError -> {
                    failedPageCount += 1
                    pageEntries[idx] = pageEntries[idx].copy(
                        status = ReceiptPageStatus.FAILED,
                        errorMsg = outcome.message
                    )
                    publishPages()
                }
            }
        }

        if (missingKeyMsg != null) {
            updateUiState {
                it.copy(
                    isAiScanningReceipt = false,
                    aiScanStageLabel = null,
                    aiScanStatusBanner = missingKeyMsg,
                    aiScanNeedsConfig = true
                )
            }
            return@launch
        }

        if (parsedPages.isEmpty()) {
            val firstErr = pageEntries.firstOrNull { it.status == ReceiptPageStatus.FAILED }?.errorMsg
                ?: "Gagal membaca foto struk. Coba ulangi atau isi manual."
            updateUiState {
                it.copy(
                    isAiScanningReceipt = false,
                    aiScanStageLabel = null,
                    aiScanStatusBanner = firstErr,
                    aiScanNeedsConfig = false
                )
            }
            return@launch
        }

        val mergedParsed = ReceiptMultiPageMerger.mergePages(parsedPages)
        val scannedDraft = repository.buildGoodsReceiptDraftFromParsedReceipt(
            parsed = mergedParsed,
            catalogItems = items.value,
            suppliers = suppliers.value,
            warehouse = currentDraft.warehouse,
            aiConfig = config,
            existingOrders = purchaseOrders.value,
            scannedPages = pageEntries.toList(),
            onProgress = { label ->
                updateUiState { it.copy(aiScanStageLabel = label) }
            }
        )
        prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(scannedDraft))
        val partialBanner = if (failedPageCount > 0) {
            "$failedPageCount halaman gagal dibaca. Anda bisa menekan Ulangi pada halaman tersebut atau lanjut cek barang yang sudah masuk."
        } else null
        updateUiState {
            it.copy(
                isAiScanningReceipt = false,
                aiScanStageLabel = null,
                aiScanStatusBanner = partialBanner,
                aiScanNeedsConfig = false,
                activeGoodsReceiptDraft = scannedDraft,
                activeSheet = if (it.activeSheet is ActiveSheet.GoodsReceipt) {
                    ActiveSheet.GoodsReceipt(scannedDraft)
                } else {
                    it.activeSheet
                }
            )
        }
        val msg = if (cleanUris.size > 1) {
            "Struk ${parsedPages.size}/${cleanUris.size} halaman dibaca (${scannedDraft.lines.size} barang)."
        } else {
            "Struk berhasil dibaca (${scannedDraft.lines.size} barang). Periksa lalu lanjutkan."
        }
        showToast(msg, isWarning = failedPageCount > 0)
    }
}

internal fun MainViewModel.appendReceiptPageToDraftImpl(
    context: Context,
    uri: Uri,
    currentDraft: GoodsReceiptDraft
) {
    if (currentDraft.scannedPages.size >= ReceiptImageHelper.MAX_RECEIPT_PAGES) {
        showToast("Maksimal ${ReceiptImageHelper.MAX_RECEIPT_PAGES} halaman per nota.", isWarning = true)
        return
    }
    viewModelScope.launch {
        val nextIndex = (currentDraft.scannedPages.maxOfOrNull { it.pageIndex } ?: -1) + 1
        val pageEntry = ReceiptPageEntry(
            pageIndex = nextIndex,
            uriString = uri.toString(),
            status = ReceiptPageStatus.SCANNING
        )
        updateUiState {
            it.copy(
                isAiScanningReceipt = true,
                aiScanStageLabel = "Membaca halaman tambahan ${nextIndex + 1}…",
                aiScanStatusBanner = null,
                aiScanNeedsConfig = false
            )
        }
        val prefs = preferences.value
        val config = AiProviderConfig(
            baseUrl = prefs.aiBaseUrl,
            apiKey = prefs.effectiveAiApiKey,
            model = prefs.aiModel
        )
        val compressed = ReceiptImageHelper.compressUriToBase64Jpeg(context, uri)
        val base64 = compressed.getOrElse { err ->
            updateUiState {
                it.copy(
                    isAiScanningReceipt = false,
                    aiScanStageLabel = null,
                    aiScanStatusBanner = err.message ?: "Gagal membaca foto tambahan."
                )
            }
            return@launch
        }
        val outcome = repository.analyzeReceiptWithAi(
            config = config,
            imageBase64Jpeg = base64,
            suppliers = suppliers.value,
            catalogItems = items.value,
            includeReferenceContext = (currentDraft.lines.isEmpty()),
            pageIndex = nextIndex,
            totalPages = nextIndex + 1,
            onProgress = { label ->
                updateUiState { it.copy(aiScanStageLabel = label) }
            }
        )
        when (outcome) {
            is ReceiptParseOutcome.Success -> {
                val beforeCount = currentDraft.lines.size
                val mergedDraft = repository.appendParsedPageToDraft(
                    currentDraft = currentDraft,
                    parsedPage = outcome.result,
                    pageEntry = pageEntry.copy(status = ReceiptPageStatus.DONE),
                    catalogItems = items.value,
                    suppliers = suppliers.value,
                    existingOrders = purchaseOrders.value,
                    aiConfig = config,
                    onProgress = { label ->
                        updateUiState { it.copy(aiScanStageLabel = label) }
                    }
                )
                val added = (mergedDraft.lines.size - beforeCount).coerceAtLeast(0)
                prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(mergedDraft))
                updateUiState {
                    it.copy(
                        isAiScanningReceipt = false,
                        aiScanStageLabel = null,
                        aiScanStatusBanner = null,
                        aiScanNeedsConfig = false,
                        activeGoodsReceiptDraft = mergedDraft,
                        activeSheet = if (it.activeSheet is ActiveSheet.GoodsReceipt) {
                            ActiveSheet.GoodsReceipt(mergedDraft)
                        } else {
                            it.activeSheet
                        }
                    )
                }
                showToast("+$added barang baru ditambahkan dari halaman ${nextIndex + 1}.")
            }
            is ReceiptParseOutcome.MissingApiKey -> {
                updateUiState {
                    it.copy(
                        isAiScanningReceipt = false,
                        aiScanStageLabel = null,
                        aiScanStatusBanner = outcome.message,
                        aiScanNeedsConfig = true
                    )
                }
            }
            is ReceiptParseOutcome.InvalidJson -> {
                updateUiState {
                    it.copy(
                        isAiScanningReceipt = false,
                        aiScanStageLabel = null,
                        aiScanStatusBanner = outcome.message
                    )
                }
            }
            is ReceiptParseOutcome.NetworkOrTimeoutError -> {
                updateUiState {
                    it.copy(
                        isAiScanningReceipt = false,
                        aiScanStageLabel = null,
                        aiScanStatusBanner = outcome.message
                    )
                }
            }
        }
    }
}

internal fun MainViewModel.retryReceiptPageForDraftImpl(
    context: Context,
    pageIndex: Int,
    currentDraft: GoodsReceiptDraft
) {
    val target = currentDraft.scannedPages.firstOrNull { it.pageIndex == pageIndex } ?: return
    val uri = runCatching { Uri.parse(target.uriString) }.getOrNull() ?: return
    val strippedDraft = currentDraft.copy(
        scannedPages = currentDraft.scannedPages.filterNot { it.pageIndex == pageIndex }
    )
    appendReceiptPageToDraft(context, uri, strippedDraft)
}

internal fun MainViewModel.submitGoodsReceiptDraftImpl(draft: GoodsReceiptDraft) {
    viewModelScope.launch {
        updateUiState {
            it.copy(
                isBulkBusy = true,
                goodsReceiptSubmitStep = "1/3 Menyiapkan pemasok...",
                goodsReceiptSubmitError = null
            )
        }
        val cleanSubmitDraft = draft.copy(
            paymentMethod = PurchaseOrderEntity.sanitizeInputPaymentMethod(draft.paymentMethod)
        )
        val detailed = repository.commitGoodsReceiptDraftDetailed(
            draft = cleanSubmitDraft,
            catalogItems = items.value,
            suppliersList = suppliers.value,
            onProgress = { stepLabel ->
                updateUiState { it.copy(goodsReceiptSubmitStep = stepLabel) }
            }
        )
        val res = detailed.mutation
        if (res.rejected) {
            prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(detailed.updatedDraft))
            updateUiState { state ->
                state.copy(
                    isBulkBusy = false,
                    goodsReceiptSubmitStep = null,
                    goodsReceiptSubmitError = res.message ?: "Gagal menyimpan transaksi. Periksa data lalu coba ulang.",
                    activeGoodsReceiptDraft = detailed.updatedDraft,
                    activeSheet = if (state.activeSheet is ActiveSheet.GoodsReceipt) {
                        ActiveSheet.GoodsReceipt(detailed.updatedDraft)
                    } else {
                        state.activeSheet
                    }
                )
            }
            return@launch
        }
        prefsStore.saveGoodsReceiptDraftJson("")
        val activeLines = detailed.updatedDraft.activeLines
        val subtotal = detailed.updatedDraft.grossSubtotalFor(ReceiptMode.ACTUAL)
        val totalDiscount = detailed.updatedDraft.discount + detailed.updatedDraft.totalLineDiscount
        val grandTotal = detailed.updatedDraft.grandTotalFor(ReceiptMode.ACTUAL)
        val isTempo = !PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(detailed.updatedDraft.paymentMethod)
        val paidAmount = detailed.updatedDraft.paidAmountText.toLongOrNull()
            ?: if (!isTempo) grandTotal else 0L
        val changeOrDebt = if (isTempo) {
            (grandTotal - paidAmount).coerceAtLeast(0L)
        } else {
            (paidAmount - grandTotal).coerceAtLeast(0L)
        }
        val docLabel = detailed.committedPoNumber.ifBlank {
            draft.poNumber.ifBlank { draft.invoiceNumber.ifBlank { "BL-${System.currentTimeMillis() % 100000}" } }
        }
        val matchedSup = suppliers.value.firstOrNull { sup ->
            sup.id == detailed.updatedDraft.supplier.matchedSupplierId ||
                sup.name.equals(detailed.updatedDraft.supplier.effectiveName, ignoreCase = true)
        }
        val nowLabel = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")).format(Date())
        val itemsSummaryEncoded = activeLines.joinToString("||") { line ->
            val unitPrice = line.actualUnitPrice ?: line.estimatedUnitPrice ?: 0L
            com.example.data.TransactionLineItem.encode(
                qty = line.qty,
                name = line.displayName,
                unitPrice = unitPrice,
                lineTotal = line.lineTotal(ReceiptMode.ACTUAL)
            )
        }
        val previewNames = activeLines.take(4).joinToString(", ") { it.displayName }.let { base ->
            if (activeLines.size > 4) "$base, +${activeLines.size - 4} lainnya" else base
        }
        val poSnapshot = PurchaseOrderEntity(
            poNumber = docLabel,
            supplier = detailed.updatedDraft.supplier.effectiveName.ifBlank { "-" },
            warehouse = detailed.updatedDraft.warehouse.ifBlank { "Gudang Utama" },
            eta = "Diterima",
            dateIso = detailed.updatedDraft.invoiceDateIso.ifBlank {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            },
            dueDateIso = detailed.updatedDraft.dueDateIso,
            paymentMethod = PurchaseOrderEntity.sanitizeInputPaymentMethod(detailed.updatedDraft.paymentMethod),
            notes = detailed.updatedDraft.notes,
            total = grandTotal,
            paidAmount = paidAmount.coerceAtMost(grandTotal),
            status = "Diterima",
            itemsSummary = itemsSummaryEncoded
        )
        val receiptSnapshot = CommittedPurchaseReceipt(
            documentNumber = docLabel,
            timestampLabel = nowLabel,
            supplierName = poSnapshot.supplier,
            supplierWhatsapp = matchedSup?.whatsapp.orEmpty(),
            warehouse = poSnapshot.warehouse,
            paymentMethod = poSnapshot.paymentMethod,
            isTempo = isTempo,
            subtotal = subtotal,
            discount = totalDiscount,
            otherCost = detailed.updatedDraft.otherCost,
            totalAmount = grandTotal,
            paidAmount = paidAmount,
            changeOrDebtAmount = changeOrDebt,
            itemCount = activeLines.size,
            totalQty = activeLines.sumOf { it.qty.coerceAtLeast(0) },
            itemNamesPreview = previewNames,
            poSnapshot = poSnapshot,
            isSyncedRemote = res.syncedRemote
        )
        updateUiState {
            it.copy(
                isBulkBusy = false,
                goodsReceiptSubmitStep = null,
                goodsReceiptSubmitError = null,
                activeGoodsReceiptDraft = null,
                lastCommittedReceipt = receiptSnapshot,
                activeSheet = null,
                destination = AppDestination.GOODS_RECEIPT_EDITOR
            )
        }
        val extras = buildList {
            if (detailed.createdSupplierCount > 0) add("+${detailed.createdSupplierCount} pemasok")
            if (detailed.createdItemCount > 0) add("+${detailed.createdItemCount} produk baru")
        }
        val suffix = if (extras.isNotEmpty()) " (${extras.joinToString(", ")})" else ""
        notifyMutation(res, "$docLabel tersimpan$suffix & stok diperbarui.")
        purchasingDirty = true
        if (res.syncedRemote) {
            refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
            invalidateHomeCacheAndRefresh()
            triggerSync(silent = true)
        }
    }
}

internal fun MainViewModel.dismissCommittedReceiptImpl() {
    val origin = currentUiState.goodsReceiptOriginDestination
    updateUiState {
        it.copy(
            lastCommittedReceipt = null,
            activeGoodsReceiptDraft = null,
            goodsReceiptAiCompletedToForm = false,
            directPickerAutoLaunchedFromEmptyForm = false,
            destination = origin
        )
    }
}

internal fun MainViewModel.startNewPurchaseAfterReceiptImpl() {
    updateUiState {
        it.copy(
            lastCommittedReceipt = null,
            activeGoodsReceiptDraft = null,
            goodsReceiptAiCompletedToForm = false,
            directPickerAutoLaunchedFromEmptyForm = false,
            goodsReceiptOriginDestination = AppDestination.PURCHASING
        )
    }
    openDirectManualFormEntryImpl()
}
