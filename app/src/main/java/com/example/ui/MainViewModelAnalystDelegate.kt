package com.example.ui

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.ReportExporter
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.resolveEffectiveSumopodApiKey
import com.example.data.ai.resolveEffectiveTavilyApiKey
import com.example.data.ai.analyst.AnalystChatMessage
import com.example.data.ai.analyst.AnalystChatRole
import com.example.data.ai.analyst.AnalystContextFilter
import com.example.data.ai.analyst.AnalystStructuredCard
import com.example.data.ai.analyst.DataAnalystSkillLoader
import com.example.data.ai.analyst.DataAnalystSkillManifest
import com.example.data.ai.analyst.LiveStoreToolBridge
import com.example.data.ai.analyst.OperationalDataSnapshot
import com.example.data.ai.analyst.ReadOnlyOperationalQueryExecutor
import com.example.data.ai.analyst.SyncFreshnessMeta
import com.example.data.api.ApiResult
import com.example.data.api.HomePeriod
import com.example.data.api.MasterLookupStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

internal fun MainViewModel.getAnalystManifestImpl(): DataAnalystSkillManifest? {
    cachedAnalystManifest?.let { return it }
    val loaded = DataAnalystSkillLoader.loadFromAssets(getApplication())
    return loaded.manifest?.also {
        cachedAnalystManifest = it
        updateAnalystManifestState(it)
    }
}

internal fun MainViewModel.ensureAnalystManifestLoadedImpl() {
    if (analystManifest.value != null) return
    viewModelScope.launch(Dispatchers.IO) {
        getAnalystManifest()
    }
}

internal fun MainViewModel.currentAnalystSyncMetaImpl(): SyncFreshnessMeta {
    val state = currentUiState
    val lastLabel = state.lastSyncLabel.ifBlank { "Belum sinkron" }
    val opnameSession = ReadOnlyOperationalQueryExecutor
        .parseOpnameDraft(preferences.value.stockOpnameDraftJson)
        ?.sessionId
    val isStale = !state.isServerOnline ||
        lastLabel.contains("Belum", ignoreCase = true) ||
        lastLabel.contains("Offline", ignoreCase = true) ||
        lastLabel.contains("Gagal", ignoreCase = true)
    val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date())
    return SyncFreshnessMeta(
        isOnline = state.isServerOnline,
        lastSyncLabel = lastLabel,
        generatedAtIso = nowIso,
        isStale = isStale,
        activeOpnameSessionId = opnameSession
    )
}

internal fun MainViewModel.openAiAssistantImpl(
    initialPrompt: String? = null,
    startNewConversation: Boolean = false
) {
    val current = currentUiState.destination
    val origin = if (current == AppDestination.AI_ASSISTANT) {
        currentUiState.aiAssistantOriginDestination
    } else {
        current
    }
    if (startNewConversation) {
        analystJob?.cancel()
    }
    updateUiState {
        it.copy(
            activeSheet = null,
            activeFilterDrawer = null,
            aiAssistantOriginDestination = origin,
            destination = AppDestination.AI_ASSISTANT,
            analystMessages = if (startNewConversation) emptyList() else it.analystMessages,
            isAnalystBusy = if (startNewConversation) false else it.isAnalystBusy,
            analystProgressLabel = if (startNewConversation) null else it.analystProgressLabel
        )
    }
    if (!initialPrompt.isNullOrBlank()) {
        askAiAssistant(initialPrompt)
    }
}

internal fun MainViewModel.closeAiAssistantImpl() {
    val backDest = currentUiState.aiAssistantOriginDestination
    updateUiState {
        it.copy(
            destination = if (backDest == AppDestination.AI_ASSISTANT) AppDestination.MORE else backDest,
            activeFilterDrawer = null
        )
    }
}

internal fun MainViewModel.updateAnalystFilterImpl(filter: AnalystContextFilter) {
    updateUiState { it.copy(analystFilter = filter) }
}

internal fun MainViewModel.clearAnalystChatImpl() {
    analystJob?.cancel()
    updateUiState {
        it.copy(
            analystMessages = emptyList(),
            isAnalystBusy = false,
            analystProgressLabel = null
        )
    }
}

internal fun MainViewModel.createLiveStoreToolBridge(): LiveStoreToolBridge = object : LiveStoreToolBridge {
    override suspend fun fetchLiveStoreSummary(
        periodKey: String,
        customFromIso: String?,
        customToIso: String?
    ): JSONObject {
        val period = HomePeriod.entries.firstOrNull { it.name.equals(periodKey, ignoreCase = true) }
            ?: HomePeriod.TODAY
        val res = repository.fetchHomeDashboard(
            period = period,
            customFromIso = customFromIso.orEmpty(),
            customToIso = customToIso.orEmpty()
        )
        return when (res) {
            is ApiResult.Success -> {
                val d = res.data
                JSONObject().apply {
                    put("source", "live_server")
                    put("period", d.window.period.label)
                    put("range_label", d.window.rangeLabel)
                    put("sales_revenue_rp", d.revenue)
                    put("sales_delta_pct", d.revenueDeltaPct ?: 0.0)
                    put("gross_profit_rp", d.profit)
                    put("margin_pct", d.trendMarginPct)
                    put("transactions_count", d.txCount)
                    put("low_stock_count", d.lowStockCount ?: 0)
                    put("open_po_count", d.activePoCount ?: 0)
                    put("open_po_value_rp", d.activePoValue ?: 0L)
                    put("stock_value_rp", d.stockValue ?: 0L)
                }
            }
            else -> JSONObject()
        }
    }

    override suspend fun fetchLiveStoreReminders(): JSONObject {
        return when (val res = operationalRepo.fetchHomeReminders()) {
            is ApiResult.Success -> JSONObject().apply {
                put("source", "live_server")
                put("reminders_count", res.data.size)
                put("reminders", JSONArray().apply {
                    res.data.take(25).forEach { r ->
                        put(JSONObject().apply {
                            put("category", r.category)
                            put("title", r.title)
                            put("subtitle", r.subtitle)
                            put("badge", r.badgeText)
                            put("target_code", r.targetCode)
                            put("is_receivable", r.isReceivable)
                            put("is_giro", r.isGiro)
                        })
                    }
                })
            }
            else -> JSONObject()
        }
    }

    override suspend fun fetchLiveWarehouseStockAndCard(
        warehouse: String?,
        query: String?,
        itemCode: String?
    ): JSONObject {
        val stockRes = operationalRepo.fetchGudangStock(warehouse, query ?: itemCode, page = 1, limit = 20)
        val cardRes = if (!itemCode.isNullOrBlank()) {
            operationalRepo.fetchKartuStok(itemCode, page = 1, limit = 15)
        } else null

        val out = JSONObject()
        if (stockRes is ApiResult.Success) {
            out.put("source", "live_server")
            out.put("warehouse_rows", JSONArray().apply {
                stockRes.data.rows.forEach { row ->
                    put(JSONObject().apply {
                        put("item_code", row.kodeBarang)
                        put("item_name", row.namaBarang)
                        put("warehouse", row.kodeGudang)
                        put("stock", row.stokAkhir)
                        put("unit", row.satuan)
                    })
                }
            })
        }
        if (cardRes is ApiResult.Success) {
            out.put("source", "live_server")
            out.put("stock_card_movements", JSONArray().apply {
                cardRes.data.rows.forEach { m ->
                    put(JSONObject().apply {
                        put("date", m.tanggal)
                        put("ref", m.noTrans)
                        put("type", m.periodeAtauJenis)
                        put("qty_in", m.masuk)
                        put("qty_out", m.keluar)
                        put("balance", m.saldoAkhir)
                    })
                }
            })
        }
        return out
    }

    override suspend fun fetchLiveFinanceAndPromos(supplierQuery: String?): JSONObject {
        val promosRes = operationalRepo.fetchPromos()
        val depositsRes = operationalRepo.fetchDeposits()
        val payablesRes = if (!supplierQuery.isNullOrBlank()) {
            operationalRepo.fetchPayablesBySupplier(supplierQuery)
        } else null

        val out = JSONObject()
        var hasAny = false
        if (promosRes is ApiResult.Success) {
            hasAny = true
            out.put("promos_count", promosRes.data.size)
            out.put("promos", JSONArray().apply {
                promosRes.data.take(15).forEach { p ->
                    put(JSONObject().apply {
                        put("category", p.category.label)
                        put("title", p.namaBarang)
                        put("target", p.kodeBarang)
                        put("benefit", p.nilaiLabel)
                        put("period", p.periodeLabel)
                        put("is_active", p.isActive)
                    })
                }
            })
        }
        if (depositsRes is ApiResult.Success) {
            hasAny = true
            out.put("deposits", JSONArray().apply {
                depositsRes.data.take(10).forEach { d ->
                    put(JSONObject().apply {
                        put("no_trans", d.noTrans)
                        put("date", d.tanggal)
                        put("cashier", d.usrId)
                        put("opening_cash_rp", d.saldoAwal)
                        put("deposit_rp", d.jmlSetor)
                        put("status", d.status)
                        put("is_open", d.isOpen)
                    })
                }
            })
        }
        if (payablesRes is ApiResult.Success) {
            hasAny = true
            out.put("supplier_payables", JSONArray().apply {
                payablesRes.data.take(15).forEach { ap ->
                    put(JSONObject().apply {
                        put("invoice_no", ap.notrans)
                        put("supplier", supplierQuery.orEmpty())
                        put("due_date", ap.tglSetor)
                        put("remaining_rp", ap.sisa)
                    })
                }
            })
        }
        if (hasAny) out.put("source", "live_server")
        return out
    }
}

internal fun MainViewModel.askAiAssistantImpl(rawQuestion: String) {
    val question = rawQuestion.trim()
    if (question.isBlank()) return
    analystJob?.cancel()

    val historyBeforeTurn = currentUiState.analystMessages
    val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date())
    val userMsg = AnalystChatMessage(
        id = "u_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
        role = AnalystChatRole.USER,
        text = question,
        timestampLabel = timeLabel
    )
    updateUiState {
        it.copy(
            analystMessages = it.analystMessages + userMsg,
            isAnalystBusy = true,
            analystProgressLabel = "Memahami pertanyaan..."
        )
    }

    analystJob = viewModelScope.launch {
        val manifest = withContext(Dispatchers.IO) { getAnalystManifest() }
        if (manifest == null) {
            val errCard = AnalystStructuredCard(
                title = "Asisten Belum Siap",
                modeLabel = "Offline",
                isOfflineFallback = true,
                verifiedFacts = "Maaf, pengaturan dasar Asisten AI belum berhasil dimuat. Coba tutup dan buka kembali halaman ini."
            )
            val assistantMsg = AnalystChatMessage(
                id = "a_${System.currentTimeMillis()}",
                role = AnalystChatRole.ASSISTANT,
                text = errCard.verifiedFacts,
                timestampLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date()),
                card = errCard
            )
            updateUiState {
                it.copy(
                    analystMessages = it.analystMessages + assistantMsg,
                    isAnalystBusy = false,
                    analystProgressLabel = null
                )
            }
            return@launch
        }

        val prefs = preferences.value
        val stateNow = currentUiState
        val effectiveKey = resolveEffectiveSumopodApiKey(prefs.aiApiKey, BuildConfig.SUMOPOD_API_KEY)
        val effectiveTavilyKey = resolveEffectiveTavilyApiKey(prefs.tavilyApiKey, BuildConfig.TAVILY_API_KEY)
        val aiConfig = AiProviderConfig(
            baseUrl = prefs.aiBaseUrl,
            apiKey = effectiveKey,
            model = prefs.aiModel,
            tavilyApiKey = effectiveTavilyKey
        )
        val snapshot = OperationalDataSnapshot(
            items = items.value,
            suppliers = suppliers.value,
            purchaseOrders = purchaseOrders.value,
            sales = sales.value,
            returns = transactionReturns.value,
            priceHistory = purchasePriceHistory.value,
            opnameDraftJson = prefs.stockOpnameDraftJson,
            lookups = MasterLookupStore.current,
            syncMeta = currentAnalystSyncMeta(),
            customers = customers.value,
            employees = employees.value,
            bilyetGiros = bilyetGiros.value,
            homeDashboard = stateNow.homeDashboard,
            homeReminders = stateNow.homeReminders,
            recentSales = stateNow.homeRecentSales,
            recentPurchases = stateNow.homeRecentPurchases
        )
        val activeFilter = stateNow.analystFilter

        val card = try {
            analystOrchestrator.analyzeQuestion(
                question = question,
                manifest = manifest,
                snapshot = snapshot,
                filter = activeFilter,
                aiConfig = aiConfig,
                conversationHistory = historyBeforeTurn,
                liveBridge = liveStoreToolBridge,
                onProgress = { label ->
                    updateUiState { it.copy(analystProgressLabel = label) }
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
            AnalystStructuredCard(
                title = "Kendala Sementara",
                modeLabel = "Offline",
                isOfflineFallback = true,
                dataQualityAlerts = listOf("Ada gangguan sementara saat membaca data (${err.message ?: "kesalahan jaringan"})."),
                verifiedFacts = "Maaf, saya belum bisa menyelesaikan pengecekan tadi. Data toko Anda tetap aman tanpa ada yang berubah."
            )
        }

        val assistantMsg = AnalystChatMessage(
            id = "a_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
            role = AnalystChatRole.ASSISTANT,
            text = card.verifiedFacts.ifBlank { card.title },
            timestampLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date()),
            card = card
        )
        updateUiState {
            it.copy(
                analystMessages = it.analystMessages + assistantMsg,
                isAnalystBusy = false,
                analystProgressLabel = null
            )
        }
    }
}

internal fun MainViewModel.openPoCartFromAnalystCardImpl(card: AnalystStructuredCard) {
    val suggested = card.suggestedPoLines.filter { it.itemId.isNotBlank() && it.qty > 0 }
    if (suggested.isEmpty()) {
        showToast("Belum ada saran SKU untuk dimasukkan ke draf PO.", isWarning = true)
        return
    }
    val itemsById = items.value.associateBy { it.id }
    val draftLines = linkedMapOf<String, Int>()
    val lineUnits = linkedMapOf<String, String>()
    val linePrices = linkedMapOf<String, Long>()
    suggested.forEach { line ->
        val master = itemsById[line.itemId]
        val targetId = master?.id ?: line.itemId
        draftLines[targetId] = (draftLines[targetId] ?: 0) + line.qty.coerceAtLeast(1)
        lineUnits[targetId] = line.unit.ifBlank { master?.unit ?: "pcs" }
        val unitCost = line.estimatedUnitCost.takeIf { it > 0L } ?: master?.cost ?: 0L
        if (unitCost > 0L) {
            linePrices[targetId] = unitCost
        }
    }
    val chosenSupplier = card.suggestedPoSupplier.ifBlank {
        suggested.firstNotNullOfOrNull { itemsById[it.itemId]?.supplier?.takeIf { s -> s.isNotBlank() } }
            ?: suppliers.value.firstOrNull()?.name.orEmpty()
    }
    val session = ActivePurchaseDraftSession(
        receiveImmediately = false,
        supplier = chosenSupplier,
        warehouse = currentUiState.analystFilter.warehouse.ifBlank {
            MasterLookupStore.current.defaultWarehouseName()
        },
        notes = "Draf PO dari Asisten AI (Analis Data) — harap tinjau sebelum simpan.",
        draftLines = draftLines,
        lineUnits = lineUnits,
        linePrices = linePrices
    )
    autoSavePurchaseDraft(session, emptyMap())
    openPurchaseEditor(
        prefillSupplier = chosenSupplier.ifBlank { null },
        prefillItems = draftLines,
        defaultReceiveImmediately = false,
        initialDraftSession = session
    )
    showToast("Draf PO (${draftLines.size} SKU) siap ditinjau sebelum disimpan.")
}

internal fun MainViewModel.exportAnalystCardCsvImpl(context: Context, card: AnalystStructuredCard) {
    if (card.tableHeaders.isEmpty() || card.tableRows.isEmpty()) {
        showToast("Tidak ada tabel data untuk diekspor ke CSV.", isWarning = true)
        return
    }
    runCatching {
        val file = ReportExporter.exportAnalystTableCsv(
            context = context,
            title = card.title,
            headers = card.tableHeaders,
            rows = card.tableRows.map { it.cells }
        )
        ReportExporter.shareFile(context, file, "text/csv", "Bagikan CSV Analis Data")
        showToast("CSV ${file.name} siap dibagikan.")
    }.onFailure { err ->
        showToast("Gagal mengekspor CSV: ${err.message ?: "Kesalahan berkas"}", isWarning = true)
    }
}
