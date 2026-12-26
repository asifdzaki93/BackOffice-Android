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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal fun MainViewModel.openPoGoodsReceiptImpl(po: PurchaseOrderEntity) {
    viewModelScope.launch {
        val draft = repository.buildGoodsReceiptDraftFromPo(po, items.value, suppliers.value)
        val origin = currentUiState.destination.takeIf { it != AppDestination.GOODS_RECEIPT_EDITOR } ?: AppDestination.PURCHASING
        prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(draft))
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
                destination = AppDestination.GOODS_RECEIPT_EDITOR
            )
        }
    }
}

internal fun MainViewModel.openDirectReceiptAiDrawerImpl() {
    val draft = repository.buildEmptyDirectReceiptDraft(suppliers.value)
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
            destination = AppDestination.GOODS_RECEIPT_EDITOR
        )
    }
}

internal fun MainViewModel.clearGoodsReceiptDraftImpl() {
    viewModelScope.launch {
        prefsStore.saveGoodsReceiptDraftJson("")
    }
    updateUiState { it.copy(activeGoodsReceiptDraft = null) }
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
        val detailed = repository.commitGoodsReceiptDraftDetailed(
            draft = draft,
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
        val origin = currentUiState.goodsReceiptOriginDestination
        updateUiState {
            it.copy(
                isBulkBusy = false,
                goodsReceiptSubmitStep = null,
                goodsReceiptSubmitError = null,
                activeGoodsReceiptDraft = null,
                activeSheet = null,
                destination = if (it.destination == AppDestination.GOODS_RECEIPT_EDITOR) origin else it.destination
            )
        }
        val docLabel = detailed.committedPoNumber.ifBlank {
            draft.poNumber.ifBlank { draft.invoiceNumber.ifBlank { "Beli Langsung" } }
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
