package com.example.data

import com.example.data.ai.DuplicateInvoiceAlert
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptMode
import com.example.data.ai.ReceiptPageEntry
import com.example.data.ai.ReceiptPageStatus
import com.example.data.ai.StagingSupplierDraft
import com.example.ui.ActivePurchaseDraftSession
import org.json.JSONArray
import org.json.JSONObject

enum class MasterDraftKind(val label: String) {
    ITEM("Barang"),
    CUSTOMER("Pelanggan"),
    SUPPLIER("Pemasok"),
    EMPLOYEE("Karyawan")
}

data class MasterDraftPayload(
    val kind: MasterDraftKind,
    val editingId: String? = null,
    val code: String = "",
    val name: String = "",
    val subtitle: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class DraftBannerSummary(
    val title: String,
    val subtitle: String,
    val itemCount: Int = 0
)

/**
 * Serialisasi JSON ringan untuk auto-save draf lokal di Jetpack DataStore
 * (Master, Pembelian/PO, Terima Barang GRN/AI, dan Stok Opname) tanpa migrasi Room.
 */
object LocalDraftCodec {

    // ─── Master Draft ────────────────────────────────────────────────────────
    fun encodeMasterDraft(draft: MasterDraftPayload): String = JSONObject().apply {
        put("kind", draft.kind.name)
        put("editingId", draft.editingId ?: "")
        put("code", draft.code)
        put("name", draft.name)
        put("subtitle", draft.subtitle)
        put("updatedAtMillis", draft.updatedAtMillis)
    }.toString()

    fun decodeMasterDraft(raw: String): MasterDraftPayload? {
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val kind = MasterDraftKind.entries.firstOrNull { it.name == o.optString("kind") }
                ?: return null
            val editId = o.optString("editingId", "").takeIf { it.isNotBlank() }
            MasterDraftPayload(
                kind = kind,
                editingId = editId,
                code = o.optString("code", ""),
                name = o.optString("name", ""),
                subtitle = o.optString("subtitle", ""),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()
    }

    fun summarizeMasterDraft(raw: String): DraftBannerSummary? {
        val d = decodeMasterDraft(raw) ?: return null
        val mode = if (d.editingId != null) "Edit" else "Tambah"
        val display = d.name.ifBlank { d.code }.ifBlank { "Belum dinamai" }
        val extra = d.subtitle.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        return DraftBannerSummary(
            title = "Lanjutkan Draf $mode ${d.kind.label}",
            subtitle = "$display$extra"
        )
    }

    // ─── Purchase / PO Draft ─────────────────────────────────────────────────
    fun encodePurchaseDraft(
        session: ActivePurchaseDraftSession,
        lineNotes: Map<String, String> = emptyMap()
    ): String = JSONObject().apply {
        put("receiveImmediately", session.receiveImmediately)
        put("supplier", session.supplier)
        put("warehouse", session.warehouse)
        put("paymentMethod", session.paymentMethod)
        put("assignedBuyer", session.assignedBuyer)
        put("eta", session.eta)
        put("notes", session.notes)
        put("noFaktur", session.noFaktur)
        put("potonganText", session.potonganText)
        put("biayaLainText", session.biayaLainText)
        put("jmlBayarText", session.jmlBayarText)
        put("jmlCicilanText", session.jmlCicilanText)
        put("dueDateIso", session.dueDateIso)
        put("manualTotalText", session.manualTotalText)
        put("openPdfAfterSave", session.openPdfAfterSave)
        put("draftLines", JSONObject().apply {
            session.draftLines.forEach { (k, v) -> if (v > 0) put(k, v) }
        })
        put("lineUnits", JSONObject().apply {
            session.lineUnits.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
        })
        put("linePrices", JSONObject().apply {
            session.linePrices.forEach { (k, v) -> if (v > 0L) put(k, v) }
        })
        put("lineNotes", JSONObject().apply {
            lineNotes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
        })
    }.toString()

    fun decodePurchaseDraft(raw: String): Pair<ActivePurchaseDraftSession, Map<String, String>>? {
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val lines = LinkedHashMap<String, Int>()
            o.optJSONObject("draftLines")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val q = obj.optInt(k, 0)
                    if (q > 0) lines[k] = q
                }
            }
            val unitsMap = LinkedHashMap<String, String>()
            o.optJSONObject("lineUnits")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "").trim()
                    if (v.isNotEmpty()) unitsMap[k] = v
                }
            }
            val pricesMap = LinkedHashMap<String, Long>()
            o.optJSONObject("linePrices")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optLong(k, 0L)
                    if (v > 0L) pricesMap[k] = v
                }
            }
            val notesMap = LinkedHashMap<String, String>()
            o.optJSONObject("lineNotes")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "").trim()
                    if (v.isNotEmpty()) notesMap[k] = v
                }
            }
            val session = ActivePurchaseDraftSession(
                receiveImmediately = o.optBoolean("receiveImmediately", true),
                supplier = o.optString("supplier", ""),
                warehouse = o.optString("warehouse", ""),
                paymentMethod = o.optString("paymentMethod", "Tunai"),
                assignedBuyer = o.optString("assignedBuyer", ""),
                eta = o.optString("eta", "27 Des 2026"),
                notes = o.optString("notes", ""),
                noFaktur = o.optString("noFaktur", ""),
                potonganText = o.optString("potonganText", ""),
                biayaLainText = o.optString("biayaLainText", ""),
                jmlBayarText = o.optString("jmlBayarText", ""),
                jmlCicilanText = o.optString("jmlCicilanText", ""),
                dueDateIso = o.optString("dueDateIso", ""),
                manualTotalText = o.optString("manualTotalText", ""),
                openPdfAfterSave = o.optBoolean("openPdfAfterSave", true),
                draftLines = lines,
                lineUnits = unitsMap,
                linePrices = pricesMap
            )
            session to notesMap
        }.getOrNull()
    }

    fun summarizePurchaseDraft(raw: String): DraftBannerSummary? {
        val (session, _) = decodePurchaseDraft(raw) ?: return null
        val count = session.draftLines.size
        val hasContent = count > 0 || session.noFaktur.isNotBlank() || session.notes.isNotBlank() || session.manualTotalText.isNotBlank()
        if (!hasContent) return null
        val modeLabel = if (session.receiveImmediately) "Pembelian Langsung" else "Pesanan PO"
        val sup = session.supplier.ifBlank { "Pemasok belum dipilih" }
        val qtyInfo = if (count > 0) "$count item" else "Draft form"
        return DraftBannerSummary(
            title = "Lanjutkan Draf $modeLabel",
            subtitle = "$sup • $qtyInfo",
            itemCount = count
        )
    }

    // ─── Goods Receipt (GRN / Foto Struk AI) Draft ───────────────────────────
    fun encodeGoodsReceiptDraft(draft: GoodsReceiptDraft): String = JSONObject().apply {
        put("draftId", draft.draftId)
        put("source", draft.source.name)
        put("initialMode", draft.initialMode.name)
        put("poNumber", draft.poNumber)
        put("warehouse", draft.warehouse)
        put("invoiceNumber", draft.invoiceNumber)
        put("invoiceDateIso", draft.invoiceDateIso)
        put("paymentMethod", draft.paymentMethod)
        put("dueDateIso", draft.dueDateIso)
        put("paidAmountText", draft.paidAmountText)
        put("discount", draft.discount)
        put("otherCost", draft.otherCost)
        put("installmentCount", draft.installmentCount)
        put("notes", draft.notes)
        draft.reportedReceiptTotal?.let { put("reportedReceiptTotal", it) }
        draft.aiConfidence?.let { put("aiConfidence", it) }
        put("aiWarnings", JSONArray().apply { draft.aiWarnings.forEach { put(it) } })
        put("scannedPages", JSONArray().apply {
            draft.scannedPages.forEach { p ->
                put(JSONObject().apply {
                    put("pageIndex", p.pageIndex)
                    put("uriString", p.uriString)
                    put("status", p.status.name)
                    put("errorMsg", p.errorMsg)
                    put("itemCount", p.itemCount)
                })
            }
        })
        draft.duplicateInvoiceAlert?.let { dup ->
            put("duplicateInvoiceAlert", JSONObject().apply {
                put("poNumber", dup.poNumber)
                put("dateIso", dup.dateIso)
                put("supplierName", dup.supplierName)
                put("total", dup.total)
                put("reason", dup.reason)
            })
        }
        put("supplier", JSONObject().apply {
            val s = draft.supplier
            put("matchStatus", s.matchStatus.name)
            put("matchedSupplierId", s.matchedSupplierId ?: "")
            put("matchedSupplierName", s.matchedSupplierName)
            put("stagingCode", s.stagingCode)
            put("stagingName", s.stagingName)
            put("stagingContact", s.stagingContact)
            put("stagingCity", s.stagingCity)
            put("stagingTerms", s.stagingTerms)
            put("createNewMaster", s.createNewMaster)
        })
        put("lines", JSONArray().apply {
            draft.lines.forEach { l ->
                put(JSONObject().apply {
                    put("lineId", l.lineId)
                    put("rawName", l.rawName)
                    put("matchStatus", l.matchStatus.name)
                    put("matchedItemId", l.matchedItemId ?: "")
                    put("matchedItemName", l.matchedItemName)
                    put("createNewMaster", l.createNewMaster)
                    put("stagingPlu", l.stagingPlu)
                    put("stagingName", l.stagingName)
                    put("stagingUnit", l.stagingUnit)
                    put("stagingSellPrice", l.stagingSellPrice)
                    put("stagingDivision", l.stagingDivision)
                    put("stagingGroup", l.stagingGroup)
                    put("stagingRack", l.stagingRack)
                    put("stagingAlias", l.stagingAlias)
                    put("stagingBarcode", l.stagingBarcode)
                    put("aiMatchNote", l.aiMatchNote)
                    put("previousSellPrice", l.previousSellPrice)
                    put("previousBuyPrice", l.previousBuyPrice)
                    put("qty", l.qty)
                    l.estimatedUnitPrice?.let { put("estimatedUnitPrice", it) }
                    l.actualUnitPrice?.let { put("actualUnitPrice", it) }
                    put("sellPrice", l.sellPrice)
                    put("confidence", l.confidence)
                    put("matchReason", l.matchReason)
                    put("lineFlags", JSONArray().apply { l.lineFlags.forEach { put(it) } })
                    put("isBonusFree", l.isBonusFree)
                    put("lineDiscount", l.lineDiscount)
                    put("pageIndex", l.pageIndex)
                    l.orderedQty?.let { put("orderedQty", it) }
                    l.orderedUnitPrice?.let { put("orderedUnitPrice", it) }
                    put("isRemovedFromPo", l.isRemovedFromPo)
                })
            }
        })
    }.toString()

    fun decodeGoodsReceiptDraft(raw: String): GoodsReceiptDraft? {
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val source = GoodsReceiptSource.entries.firstOrNull { it.name == o.optString("source") }
                ?: GoodsReceiptSource.DIRECT_RECEIPT_AI
            val mode = ReceiptMode.entries.firstOrNull { it.name == o.optString("initialMode") }
                ?: ReceiptMode.ACTUAL
            val warnings = mutableListOf<String>()
            o.optJSONArray("aiWarnings")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val w = arr.optString(i, "")
                    if (w.isNotBlank()) warnings.add(w)
                }
            }
            val scannedPages = mutableListOf<ReceiptPageEntry>()
            o.optJSONArray("scannedPages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val po = arr.optJSONObject(i) ?: continue
                    val uriStr = po.optString("uriString", "")
                    if (uriStr.isNotBlank()) {
                        scannedPages.add(
                            ReceiptPageEntry(
                                pageIndex = po.optInt("pageIndex", i),
                                uriString = uriStr,
                                status = ReceiptPageStatus.entries.firstOrNull { it.name == po.optString("status") }
                                    ?: ReceiptPageStatus.DONE,
                                errorMsg = po.optString("errorMsg", ""),
                                itemCount = po.optInt("itemCount", 0)
                            )
                        )
                    }
                }
            }
            val dupObj = o.optJSONObject("duplicateInvoiceAlert")
            val duplicateAlert = dupObj?.let { d ->
                val poNo = d.optString("poNumber", "")
                if (poNo.isNotBlank()) {
                    DuplicateInvoiceAlert(
                        poNumber = poNo,
                        dateIso = d.optString("dateIso", ""),
                        supplierName = d.optString("supplierName", ""),
                        total = d.optLong("total", 0L),
                        reason = d.optString("reason", "")
                    )
                } else null
            }

            val sObj = o.optJSONObject("supplier")
            val supplier = if (sObj != null) {
                StagingSupplierDraft(
                    matchStatus = MatchStatus.entries.firstOrNull { it.name == sObj.optString("matchStatus") } ?: MatchStatus.NEW,
                    matchedSupplierId = sObj.optString("matchedSupplierId", "").takeIf { it.isNotBlank() },
                    matchedSupplierName = sObj.optString("matchedSupplierName", ""),
                    stagingCode = sObj.optString("stagingCode", ""),
                    stagingName = sObj.optString("stagingName", ""),
                    stagingContact = sObj.optString("stagingContact", ""),
                    stagingCity = sObj.optString("stagingCity", ""),
                    stagingTerms = sObj.optString("stagingTerms", "Tunai"),
                    createNewMaster = sObj.optBoolean("createNewMaster", false)
                )
            } else StagingSupplierDraft()

            val lines = mutableListOf<GoodsReceiptLineDraft>()
            o.optJSONArray("lines")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val lo = arr.optJSONObject(i) ?: continue
                    val flags = mutableListOf<String>()
                    lo.optJSONArray("lineFlags")?.let { fArr ->
                        for (j in 0 until fArr.length()) {
                            val f = fArr.optString(j, "")
                            if (f.isNotBlank()) flags.add(f)
                        }
                    }
                    lines.add(
                        GoodsReceiptLineDraft(
                            lineId = lo.optString("lineId", "line-$i"),
                            rawName = lo.optString("rawName", ""),
                            matchStatus = MatchStatus.entries.firstOrNull { it.name == lo.optString("matchStatus") } ?: MatchStatus.NEW,
                            matchedItemId = lo.optString("matchedItemId", "").takeIf { it.isNotBlank() },
                            matchedItemName = lo.optString("matchedItemName", ""),
                            createNewMaster = lo.optBoolean("createNewMaster", false),
                            stagingPlu = lo.optString("stagingPlu", ""),
                            stagingName = lo.optString("stagingName", lo.optString("rawName", "")),
                            stagingUnit = lo.optString("stagingUnit", "pcs"),
                            stagingSellPrice = lo.optLong("stagingSellPrice", 0L),
                            stagingDivision = lo.optString("stagingDivision", ""),
                            stagingGroup = lo.optString("stagingGroup", ""),
                            stagingRack = lo.optString("stagingRack", ""),
                            stagingAlias = lo.optString("stagingAlias", ""),
                            stagingBarcode = lo.optString("stagingBarcode", ""),
                            aiMatchNote = lo.optString("aiMatchNote", ""),
                            previousSellPrice = lo.optLong("previousSellPrice", 0L),
                            previousBuyPrice = lo.optLong("previousBuyPrice", 0L),
                            qty = lo.optInt("qty", 1).coerceAtLeast(1),
                            estimatedUnitPrice = if (lo.has("estimatedUnitPrice")) lo.optLong("estimatedUnitPrice") else null,
                            actualUnitPrice = if (lo.has("actualUnitPrice")) lo.optLong("actualUnitPrice") else null,
                            sellPrice = lo.optLong("sellPrice", 0L),
                            confidence = lo.optDouble("confidence", 1.0),
                            matchReason = lo.optString("matchReason", ""),
                            lineFlags = flags,
                            isBonusFree = lo.optBoolean("isBonusFree", false),
                            lineDiscount = lo.optLong("lineDiscount", 0L),
                            pageIndex = lo.optInt("pageIndex", 0),
                            orderedQty = if (lo.has("orderedQty")) lo.optInt("orderedQty") else null,
                            orderedUnitPrice = if (lo.has("orderedUnitPrice")) lo.optLong("orderedUnitPrice") else null,
                            isRemovedFromPo = lo.optBoolean("isRemovedFromPo", false)
                        )
                    )
                }
            }

            GoodsReceiptDraft(
                draftId = o.optString("draftId", "GRN-DRAFT"),
                source = source,
                initialMode = mode,
                poNumber = o.optString("poNumber", ""),
                warehouse = o.optString("warehouse", ""),
                invoiceNumber = o.optString("invoiceNumber", ""),
                invoiceDateIso = o.optString("invoiceDateIso", ""),
                paymentMethod = com.example.data.PurchaseOrderEntity.sanitizeInputPaymentMethod(
                    o.optString("paymentMethod", "Tunai")
                ),
                dueDateIso = o.optString("dueDateIso", ""),
                paidAmountText = o.optString("paidAmountText", ""),
                discount = o.optLong("discount", 0L),
                otherCost = o.optLong("otherCost", 0L),
                installmentCount = o.optInt("installmentCount", 1).coerceAtLeast(1),
                notes = o.optString("notes", ""),
                supplier = supplier,
                lines = lines,
                reportedReceiptTotal = if (o.has("reportedReceiptTotal")) o.optLong("reportedReceiptTotal") else null,
                aiConfidence = if (o.has("aiConfidence")) o.optDouble("aiConfidence") else null,
                aiWarnings = warnings,
                scannedPages = scannedPages,
                duplicateInvoiceAlert = duplicateAlert
            )
        }.getOrNull()
    }

    fun summarizeGoodsReceiptDraft(raw: String): DraftBannerSummary? {
        val d = decodeGoodsReceiptDraft(raw) ?: return null
        if (d.lines.isEmpty() && d.invoiceNumber.isBlank() && d.poNumber.isBlank()) return null
        val kindLabel = when (d.source) {
            GoodsReceiptSource.PO -> "Terima Order ${d.poNumber.ifBlank { "PO" }}"
            GoodsReceiptSource.DIRECT_RECEIPT_AI -> "Beli Langsung AI"
            GoodsReceiptSource.DIRECT_MANUAL -> "Pembelian Langsung"
        }
        val activeCount = d.activeLines.size
        val sup = d.supplier.effectiveName.ifBlank { "Pemasok belum dipilih" }
        return DraftBannerSummary(
            title = "Lanjutkan Draf $kindLabel",
            subtitle = "$sup • $activeCount item",
            itemCount = activeCount
        )
    }

    // ─── Stock Opname Draft Summary ──────────────────────────────────────────
    fun summarizeStockOpnameDraft(raw: String): DraftBannerSummary? {
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val counts = o.optJSONObject("counts") ?: return null
            val count = counts.length()
            if (count <= 0) return null
            val wh = o.optString("warehouse", "").ifBlank { "Gudang aktif" }
            val rack = o.optString("rackFilter", "").takeIf { it.isNotBlank() && it != "Semua" }
            val div = o.optString("divisionFilter", "").takeIf { it.isNotBlank() && it != "Semua" }
            val grp = o.optString("groupFilter", "").takeIf { it.isNotBlank() && it != "Semua" }
            val scopeLabel = listOfNotNull(
                rack?.let { "Rak $it" },
                div,
                grp
            ).joinToString(" / ")
            val subtitle = buildString {
                append(wh.substringAfter(" - ", wh))
                if (scopeLabel.isNotBlank()) append(" • $scopeLabel")
                append(" • $count SKU terhitung")
            }
            DraftBannerSummary(
                title = "Lanjutkan Draf Stok Opname",
                subtitle = subtitle,
                itemCount = count
            )
        }.getOrNull()
    }
}
