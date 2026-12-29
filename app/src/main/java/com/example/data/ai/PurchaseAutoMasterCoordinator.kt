package com.example.data.ai

import com.example.data.BackOfficeDao
import com.example.data.MasterItemEntity
import com.example.data.MutationResult
import com.example.data.PurchaseOrderEntity
import com.example.data.PurchasePriceHistoryEntity
import com.example.data.SupplierEntity
import com.example.data.TransactionLineItem
import com.example.data.api.ApiResult
import com.example.data.api.CreatePurchaseRequest
import com.example.data.api.FlexibleJson
import com.example.data.api.KasirApiClient
import com.example.data.api.KasirDtoMappers
import com.example.data.api.IdempotencyKeys
import com.example.data.api.MasterLookupRegistry
import com.example.data.api.MasterLookupStore
import com.example.data.api.PurchaseItemRequest
import com.example.data.api.ReceiveOrderItemRequest
import com.example.data.api.ReceiveOrderRequest
import com.example.data.api.safeJsonCall
import com.example.ui.FilterDateUtils

data class GoodsReceiptCommitResult(
    val mutation: MutationResult,
    val updatedDraft: GoodsReceiptDraft,
    val committedPoNumber: String = "",
    val createdSupplierCount: Int = 0,
    val createdItemCount: Int = 0,
    val failedStepLabel: String? = null
)

/**
 * Orkestrasi pencarian kata kunci (lokal + server) untuk hasil scan Struk AI
 * serta pipeline simpan 5 tahap yang idempoten:
 * 1) Validasi & normalisasi
 * 2) Ensure Supplier (cek nama -> reuse jika ada -> next-code -> POST -> update lookup)
 * 3) Ensure Items Baru (cek nama/barcode -> reuse jika ada -> next-plu -> POST stok=0 -> promote ke MATCHED)
 * 4) Commit Pembelian / Penerimaan (tangkap notrans resmi server)
 * 5) Atomic Room @Transaction dengan ID resmi server
 */
class PurchaseAutoMasterCoordinator(
    private val dao: BackOfficeDao,
    private val apiClient: KasirApiClient
) {

    suspend fun searchSuppliersByKeywords(
        rawSupplierName: String,
        localSuppliers: List<SupplierEntity>
    ): List<SupplierEntity> {
        val byId = linkedMapOf<String, SupplierEntity>()
        localSuppliers.forEach { byId[it.id] = it }

        if (apiClient.hasToken()) {
            val keywords = ReceiptMasterMatcher.buildSupplierSearchKeywords(rawSupplierName)
            val discovered = mutableListOf<SupplierEntity>()
            for (kw in keywords) {
                val res = safeJsonCall { apiClient.api.getSuppliers(query = kw) }
                if (res is ApiResult.Success) {
                    val parsed = KasirDtoMappers.parseSuppliers(res.data)
                    parsed.forEach { sup ->
                        byId[sup.id] = sup
                        discovered += sup
                    }
                    if (parsed.isNotEmpty()) {
                        val exactFound = ReceiptMasterMatcher.matchSupplier(rawSupplierName, parsed)
                        if (exactFound.status == MatchStatus.MATCHED) break
                    }
                }
            }
            if (discovered.isNotEmpty()) {
                val unique = discovered.distinctBy { it.id }
                dao.upsertSuppliers(unique)
                MasterLookupStore.update(MasterLookupStore.current.withSuppliers(unique))
            }
        }
        return byId.values.toList()
    }

    suspend fun buildAiReferenceContext(
        suppliers: List<SupplierEntity> = emptyList(),
        catalogItems: List<MasterItemEntity> = emptyList()
    ): AiReferenceContext {
        ensureLookupsLoadedIfNeeded(suppliers)
        val lookups = MasterLookupStore.current
        val divisions = lookups.divisions.allPairs().ifEmpty {
            catalogItems.map { it.category.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.uppercase() }
                .map { it to it }
        }
        val groups = lookups.groups.allPairs().map { (code, name) ->
            AiReferenceGroup(
                code = code,
                name = name,
                divisionCode = lookups.groupToDivision[code.uppercase()].orEmpty()
            )
        }.ifEmpty {
            catalogItems.mapNotNull { item ->
                val g = item.groupName.trim()
                if (g.isBlank()) null else AiReferenceGroup(code = g, name = g, divisionCode = item.category.trim())
            }.distinctBy { it.code.uppercase() }
        }
        val units = lookups.units.allPairs().ifEmpty {
            catalogItems.map { it.unit.trim().uppercase() }
                .filter { it.isNotBlank() }
                .distinct()
                .map { it to it }
        }
        val racks = lookups.racks.allPairs().ifEmpty {
            catalogItems.map { it.rack.trim() }
                .filter { it.isNotBlank() && it != "-" }
                .distinctBy { it.uppercase() }
                .map { it to it }
        }
        val supMap = linkedMapOf<String, String>()
        suppliers.filter { it.isActive }
            .sortedBy { it.name.lowercase() }
            .forEach { s ->
                if (s.id.isNotBlank() && s.name.isNotBlank()) supMap[s.id] = s.name
            }
        lookups.suppliers.allPairs()
            .sortedBy { it.second.lowercase() }
            .forEach { (code, name) ->
                if (code.isNotBlank() && name.isNotBlank()) supMap.putIfAbsent(code, name)
            }
        val itemTypes = lookups.enums.itemTypes.ifEmpty { lookups.itemTypes.allNames() }
        return AiReferenceContext(
            divisions = divisions,
            groups = groups,
            units = units,
            racks = racks,
            suppliers = supMap.entries.map { it.key to it.value },
            itemTypes = itemTypes
        )
    }

    suspend fun searchItemsByKeywords(
        rawItemName: String,
        localItems: List<MasterItemEntity>,
        extraKeywords: List<String> = emptyList(),
        maxKeywords: Int = 5,
        persistToDao: Boolean = true
    ): List<MasterItemEntity> {
        val byId = linkedMapOf<String, MasterItemEntity>()
        localItems.forEach { byId[it.id] = it }

        if (apiClient.hasToken()) {
            val baseKeywords = ReceiptMasterMatcher.buildItemSearchKeywords(rawItemName)
            val keywords = (extraKeywords.map { it.trim() }.filter { it.length >= 2 } + baseKeywords)
                .distinctBy { it.lowercase() }
                .take(maxKeywords.coerceIn(1, 5))
            val discovered = mutableListOf<MasterItemEntity>()
            for (kw in keywords) {
                val res = safeJsonCall {
                    apiClient.api.getItems(
                        limit = 30,
                        query = kw,
                        includeInactive = true,
                        refresh = false
                    )
                }
                if (res is ApiResult.Success) {
                    val parsed = KasirDtoMappers.parseItems(res.data)
                    parsed.forEach { item ->
                        byId[item.id] = item
                        discovered += item
                    }
                    if (parsed.isNotEmpty()) {
                        val exactFound = ReceiptMasterMatcher.matchItem(rawItemName, parsed)
                        if (exactFound.status == MatchStatus.MATCHED) break
                    }
                }
            }
            if (persistToDao && discovered.isNotEmpty()) {
                dao.upsertItems(discovered.distinctBy { it.id })
            }
        }
        return byId.values.toList()
    }

    suspend fun commitDraft(
        draft: GoodsReceiptDraft,
        catalogItems: List<MasterItemEntity>,
        suppliersList: List<SupplierEntity>,
        onProgress: (String) -> Unit = {}
    ): GoodsReceiptCommitResult {
        var workingDraft = draft
        var createdSuppliers = 0
        var createdItems = 0

        val validLines = draft.activeLines.filter { it.qty > 0 && it.displayName.isNotBlank() }
        if (validLines.isEmpty()) {
            return GoodsReceiptCommitResult(
                mutation = MutationResult(
                    rejected = true,
                    message = "Tambahkan minimal 1 barang dengan jumlah > 0."
                ),
                updatedDraft = workingDraft,
                failedStepLabel = "Validasi Baris"
            )
        }

        val sanitizedDraftMethod = PurchaseOrderEntity.sanitizeInputPaymentMethod(draft.paymentMethod)
        if (sanitizedDraftMethod != draft.paymentMethod) {
            workingDraft = workingDraft.copy(paymentMethod = sanitizedDraftMethod)
        }
        val normalizedPayment = normalizePaymentMethod(workingDraft.paymentMethod)
        ensureLookupsLoadedIfNeeded(suppliersList)
        val lookups = MasterLookupStore.current
        val whCode = lookups.resolveWarehouseCodeOrFallback(draft.warehouse)
        val cleanDate = draft.invoiceDateIso.trim().ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO }
        val cleanDue = draft.dueDateIso.trim().ifBlank { cleanDate }
        val apiDueDateTime = FlexibleJson.toIsoDateTimeOrNull(cleanDue)

        // ─── Tahap 2: Ensure Supplier (Cari dulu -> pakai jika ada -> buat jika belum ada) ──
        onProgress("1/3 Menyiapkan pemasok...")
        val allSuppliers = if (workingDraft.supplier.matchedSupplierId == null) {
            searchSuppliersByKeywords(workingDraft.supplier.effectiveName, suppliersList)
        } else {
            suppliersList
        }
        val usedSupCodes = allSuppliers.map { it.id }.toMutableSet()
        var supplierToCommitLocal: SupplierEntity? = null
        val finalSupplierCode: String
        val finalSupplierName: String

        val preMatchedSup = workingDraft.supplier.matchedSupplierId?.let { id ->
            allSuppliers.firstOrNull { it.id.equals(id, ignoreCase = true) }
                ?: MasterLookupStore.current.suppliers.canonicalCodes[id.uppercase()]?.let { code ->
                    SupplierEntity(
                        id = code,
                        name = MasterLookupStore.current.resolveSupplierName(code, fallback = workingDraft.supplier.effectiveName),
                        city = "-",
                        contact = "-",
                        terms = normalizedPayment
                    )
                }
        }
        if (preMatchedSup != null) {
            finalSupplierCode = preMatchedSup.id
            finalSupplierName = preMatchedSup.name
        } else {
            val wantedSupName = workingDraft.supplier.effectiveName.trim().ifBlank { "UMUM" }
            val reMatch = ReceiptMasterMatcher.matchSupplier(wantedSupName, allSuppliers)
            if (reMatch.status == MatchStatus.MATCHED && reMatch.matchedSupplier != null) {
                finalSupplierCode = reMatch.matchedSupplier.id
                finalSupplierName = reMatch.matchedSupplier.name
                workingDraft = workingDraft.copy(
                    supplier = workingDraft.supplier.copy(
                        matchStatus = MatchStatus.MATCHED,
                        matchedSupplierId = finalSupplierCode,
                        matchedSupplierName = finalSupplierName,
                        stagingCode = finalSupplierCode,
                        stagingName = finalSupplierName,
                        createNewMaster = false
                    )
                )
            } else if (workingDraft.supplier.createNewMaster || reMatch.status == MatchStatus.NEW) {
                val remoteCode = fetchNextSupplierCodeSafe()
                val chosenCode = remoteCode?.takeIf { it.isNotBlank() }
                    ?: workingDraft.supplier.stagingCode.trim().takeIf { it.isNotBlank() && it !in usedSupCodes }
                    ?: nextStagingCode("S", usedSupCodes)
                usedSupCodes.add(chosenCode)

                val candidateSupplier = SupplierEntity(
                    id = chosenCode,
                    name = wantedSupName,
                    address = "",
                    city = workingDraft.supplier.stagingCity.trim(),
                    contact = workingDraft.supplier.stagingContact.trim(),
                    terms = workingDraft.supplier.stagingTerms.ifBlank { normalizedPayment },
                    isActive = true
                )
                if (apiClient.hasToken()) {
                    val supCall = safeJsonCall {
                        apiClient.api.upsertSupplier(KasirDtoMappers.toUpsertSupplierRequest(candidateSupplier))
                    }
                    when (supCall) {
                        is ApiResult.Success -> {
                            val serverSupCode = extractIdFromJson(
                                supCall.data,
                                "kodePemasok", "kode_pemasok", "kode", "id"
                            ).ifBlank { candidateSupplier.id }
                            val savedSup = candidateSupplier.copy(id = serverSupCode)
                            supplierToCommitLocal = savedSup
                            finalSupplierCode = savedSup.id
                            finalSupplierName = savedSup.name
                            createdSuppliers += 1
                            // Persist segera agar MasterLookupStore & retry berikutnya langsung memakai kode resmi
                            dao.upsertSupplier(savedSup)
                            MasterLookupStore.registerSupplier(savedSup)
                            workingDraft = workingDraft.copy(
                                supplier = workingDraft.supplier.copy(
                                    matchStatus = MatchStatus.MATCHED,
                                    matchedSupplierId = savedSup.id,
                                    matchedSupplierName = savedSup.name,
                                    stagingCode = savedSup.id,
                                    stagingName = savedSup.name,
                                    createNewMaster = false
                                )
                            )
                        }
                        is ApiResult.HttpError -> {
                            return GoodsReceiptCommitResult(
                                mutation = MutationResult(
                                    rejected = true,
                                    message = "Gagal membuat pemasok '$wantedSupName': ${supCall.message}"
                                ),
                                updatedDraft = workingDraft,
                                failedStepLabel = "Pemasok"
                            )
                        }
                        is ApiResult.Unauthorized -> {
                            return GoodsReceiptCommitResult(
                                mutation = MutationResult(
                                    rejected = true,
                                    message = supCall.message
                                ),
                                updatedDraft = workingDraft,
                                failedStepLabel = "Pemasok"
                            )
                        }
                        is ApiResult.NetworkError -> {
                            supplierToCommitLocal = candidateSupplier
                            finalSupplierCode = candidateSupplier.id
                            finalSupplierName = candidateSupplier.name
                            createdSuppliers += 1
                            MasterLookupStore.registerSupplier(candidateSupplier)
                        }
                    }
                } else {
                    supplierToCommitLocal = candidateSupplier
                    finalSupplierCode = candidateSupplier.id
                    finalSupplierName = candidateSupplier.name
                    createdSuppliers += 1
                    MasterLookupStore.registerSupplier(candidateSupplier)
                }
            } else {
                val fallbackSup = reMatch.matchedSupplier ?: allSuppliers.firstOrNull()
                finalSupplierCode = fallbackSup?.id ?: lookups.resolveSupplierCode(wantedSupName).ifBlank { wantedSupName }
                finalSupplierName = fallbackSup?.name ?: wantedSupName
            }
        }

        // ─── Tahap 3: Ensure Items Baru (Cari dulu -> pakai jika ada -> next-plu -> POST stok=0) ──
        onProgress("2/3 Menyiapkan produk...")
        val mergedCatalog = catalogItems.associateBy { it.id }.toMutableMap()
        val usedItemCodes = mergedCatalog.keys.toMutableSet()
        val newItemsToCommit = mutableListOf<MasterItemEntity>()
        val stockUpdates = mutableMapOf<String, Int>()
        val costUpdates = mutableMapOf<String, Long>()
        val priceUpdates = mutableMapOf<String, Long>()
        val priceHistoryEntries = mutableListOf<PurchasePriceHistoryEntity>()
        val apiPurchaseItems = mutableListOf<PurchaseItemRequest>()
        val apiReceiveItems = mutableListOf<ReceiveOrderItemRequest>()
        val summaryParts = mutableListOf<String>()
        val updatedLines = workingDraft.lines.toMutableList()
        var encounteredNetworkOffline = false

        for (i in updatedLines.indices) {
            val line = updatedLines[i]
            if (line.isRemovedFromPo || line.qty <= 0 || line.displayName.isBlank()) continue

            val unitPrice = (line.actualUnitPrice ?: line.estimatedUnitPrice ?: 0L).coerceAtLeast(0L)

            var existing: MasterItemEntity? = line.matchedItemId?.let { mergedCatalog[it] }
            if (existing == null) {
                val searched = searchItemsByKeywords(
                    rawItemName = line.displayName,
                    localItems = mergedCatalog.values.toList(),
                    extraKeywords = listOfNotNull(
                        line.stagingBarcode.takeIf { it.isNotBlank() },
                        line.stagingName.takeIf { it.isNotBlank() && !it.equals(line.displayName, true) }
                    )
                )
                searched.forEach {
                    mergedCatalog[it.id] = it
                    usedItemCodes.add(it.id)
                }
                val match = ReceiptMasterMatcher.matchItem(
                    rawItemName = line.displayName,
                    catalogItems = mergedCatalog.values.toList(),
                    cleanNameHint = line.stagingName,
                    barcodeHint = line.stagingBarcode,
                    unitHint = line.stagingUnit
                )
                if (match.status == MatchStatus.MATCHED && match.matchedItem != null) {
                    existing = match.matchedItem
                }
            }

            // Prioritaskan harga jual yang disesuaikan pengguna (Step 5) sebelum fallback ke harga lama Master
            val sellPrice = line.sellPrice.takeIf { it > 0L }
                ?: line.stagingSellPrice.takeIf { it > 0L }
                ?: existing?.price?.takeIf { it > 0L }
                ?: 0L

            val resolvedId: String
            val resolvedName: String
            if (existing != null) {
                resolvedId = existing.id
                resolvedName = existing.name
                stockUpdates[resolvedId] = (stockUpdates[resolvedId] ?: existing.stock) + line.qty
                if (unitPrice > 0L) costUpdates[resolvedId] = unitPrice
                if (sellPrice > 0L && sellPrice != existing.price) {
                    priceUpdates[resolvedId] = sellPrice
                }
                updatedLines[i] = line.copy(
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = resolvedId,
                    matchedItemName = resolvedName,
                    sellPrice = sellPrice,
                    createNewMaster = false
                )
            } else {
                val currentLookups = MasterLookupStore.current
                val desiredName = line.stagingName.trim().ifBlank { line.rawName.trim() }.take(60)
                val validUnit = resolveValidUnitCode(line.stagingUnit, currentLookups, mergedCatalog.values)
                val (validDiv, validGroup) = resolveValidDivisionAndGroup(
                    rawDiv = line.stagingDivision.trim().ifBlank { "Umum" },
                    rawGroup = line.stagingGroup.trim(),
                    lookups = currentLookups,
                    fallbackCatalog = mergedCatalog.values
                )
                val validRack = resolveValidRackCode(
                    lookups = currentLookups,
                    rawRack = line.stagingRack.trim(),
                    fallbackCatalog = mergedCatalog.values
                )
                val validItemType = resolveValidItemType(currentLookups)
                val validSupplierCode = currentLookups.resolveSupplierCode(finalSupplierCode)
                    .trim()
                    .takeIf { it.isNotBlank() && it != "-" }
                val serverPlu = fetchNextItemPluSafe(validDiv, validGroup)
                val code = serverPlu?.takeIf { it.isNotBlank() }
                    ?: line.stagingPlu.trim().takeIf { it.isNotBlank() && it !in usedItemCodes }
                    ?: nextStagingCode("B", usedItemCodes)
                usedItemCodes.add(code)

                val effectiveSell = if (sellPrice > 0L) sellPrice else unitPrice
                val cleanAlias = line.stagingAlias.trim().take(40)
                val cleanBarcode = line.stagingBarcode.trim().take(32)
                // Stok awal = 0 saat create master agar transaksi pembelian tidak menambah stok dua kali
                val newItem = MasterItemEntity(
                    id = code,
                    sku = code,
                    factoryBarcode = cleanBarcode,
                    name = desiredName,
                    alias = cleanAlias,
                    unit = validUnit,
                    itemType = validItemType,
                    category = validDiv.orEmpty(),
                    groupName = validGroup.orEmpty(),
                    rack = validRack.orEmpty(),
                    supplier = validSupplierCode.orEmpty(),
                    price = effectiveSell,
                    cost = unitPrice,
                    stock = 0,
                    isActive = true,
                    createdAtIso = FlexibleJson.nowIsoDateTime()
                )

                onProgress("2/3 Menyiapkan produk (${i + 1}/${updatedLines.size}): ${desiredName.take(18)}...")
                if (apiClient.hasToken()) {
                    val req = KasirDtoMappers.toUpsertItemRequest(
                        e = newItem,
                        lookups = currentLookups
                    ).copy(
                        alias = cleanAlias.take(30).ifBlank { null },
                        barcode = cleanBarcode.take(20).ifBlank { null },
                        pemasok = validSupplierCode,
                        satuan = validUnit,
                        divisi = validDiv?.takeIf { it.isNotBlank() },
                        kelompok = validGroup?.takeIf { it.isNotBlank() },
                        kodeRak = validRack?.takeIf { it.isNotBlank() }
                    )
                    var itemCall = safeJsonCall { apiClient.api.upsertItem(req) }
                    if (itemCall is ApiResult.HttpError && itemCall.code >= 500) {
                        val retryVariants = listOf(
                            // Retry 1: bersihkan kodeRak & margin (cegah NUMERIC overflow / FK rak)
                            req.copy(kodeRak = null, margin = null),
                            // Retry 2: bersihkan field opsional & potong kodeCari (cegah string truncation / FK pemasok)
                            req.copy(
                                kodeCari = req.kodeBarang?.take(12),
                                alias = null,
                                barcode = null,
                                barcode2 = null,
                                kodeRak = null,
                                pemasok = null,
                                margin = null,
                                keterangan = null
                            ),
                            // Retry 3: payload inti minimum tanpa kodeCari/jenis opsional
                            req.copy(
                                kodeCari = null,
                                namaBarang = desiredName.take(40),
                                alias = null,
                                barcode = null,
                                barcode2 = null,
                                kodeRak = null,
                                pemasok = null,
                                jenis = null,
                                margin = null,
                                keterangan = null
                            )
                        )
                        for (variant in retryVariants) {
                            val retryCall = safeJsonCall { apiClient.api.upsertItem(variant) }
                            if (retryCall is ApiResult.Success) {
                                itemCall = retryCall
                                break
                            }
                            if (retryCall is ApiResult.Unauthorized || retryCall is ApiResult.NetworkError) {
                                itemCall = retryCall
                                break
                            }
                            if (retryCall is ApiResult.HttpError && retryCall.code < 500) {
                                itemCall = retryCall
                                break
                            }
                        }
                    }
                    when (itemCall) {
                        is ApiResult.Success -> {
                            val serverItemCode = extractIdFromJson(
                                itemCall.data,
                                "kodeBarang", "kode_barang", "plu", "kode", "id"
                            ).ifBlank { newItem.id }
                            val committedMaster = newItem.copy(
                                id = serverItemCode,
                                sku = serverItemCode,
                                category = currentLookups.divisions.resolveName(validDiv.orEmpty()),
                                groupName = currentLookups.groups.resolveName(validGroup.orEmpty()),
                                rack = currentLookups.racks.resolveName(validRack.orEmpty()),
                                supplier = finalSupplierName,
                                stock = line.qty
                            )
                            resolvedId = serverItemCode
                            resolvedName = desiredName
                            mergedCatalog[resolvedId] = committedMaster
                            newItemsToCommit += committedMaster
                            createdItems += 1
                            dao.upsertItem(committedMaster)
                            updatedLines[i] = line.copy(
                                matchStatus = MatchStatus.MATCHED,
                                matchedItemId = resolvedId,
                                matchedItemName = resolvedName,
                                stagingPlu = resolvedId,
                                createNewMaster = false
                            )
                            workingDraft = workingDraft.copy(lines = updatedLines.toList())
                        }
                        is ApiResult.HttpError -> {
                            workingDraft = workingDraft.copy(lines = updatedLines.toList())
                            val diagSuffix = if (itemCall.code >= 500 && itemCall.message.contains("HTTP 500")) {
                                " [PLU=${req.kodeBarang}, Div=${req.divisi ?: "-"}, Kel=${req.kelompok ?: "-"}, Sat=${req.satuan ?: "-"}, Sup=${req.pemasok ?: "-"}, Margin=${req.margin?.toString() ?: "-"}]"
                            } else ""
                            return GoodsReceiptCommitResult(
                                mutation = MutationResult(
                                    rejected = true,
                                    message = "Gagal membuat produk '$desiredName': ${itemCall.message}$diagSuffix"
                                ),
                                updatedDraft = workingDraft,
                                createdSupplierCount = createdSuppliers,
                                createdItemCount = createdItems,
                                failedStepLabel = "Produk ($desiredName)"
                            )
                        }
                        is ApiResult.Unauthorized -> {
                            workingDraft = workingDraft.copy(lines = updatedLines.toList())
                            return GoodsReceiptCommitResult(
                                mutation = MutationResult(
                                    rejected = true,
                                    message = itemCall.message
                                ),
                                updatedDraft = workingDraft,
                                createdSupplierCount = createdSuppliers,
                                createdItemCount = createdItems,
                                failedStepLabel = "Produk"
                            )
                        }
                        is ApiResult.NetworkError -> {
                            encounteredNetworkOffline = true
                            resolvedId = newItem.id
                            resolvedName = desiredName
                            val localMaster = newItem.copy(
                                category = currentLookups.divisions.resolveName(validDiv.orEmpty()),
                                groupName = currentLookups.groups.resolveName(validGroup.orEmpty()),
                                rack = currentLookups.racks.resolveName(validRack.orEmpty()),
                                supplier = finalSupplierName,
                                stock = line.qty
                            )
                            mergedCatalog[resolvedId] = localMaster
                            newItemsToCommit += localMaster
                            createdItems += 1
                        }
                    }
                } else {
                    resolvedId = newItem.id
                    resolvedName = desiredName
                    val localMaster = newItem.copy(
                        category = currentLookups.divisions.resolveName(validDiv.orEmpty()),
                        groupName = currentLookups.groups.resolveName(validGroup.orEmpty()),
                        rack = currentLookups.racks.resolveName(validRack.orEmpty()),
                        supplier = finalSupplierName,
                        stock = line.qty
                    )
                    mergedCatalog[resolvedId] = localMaster
                    newItemsToCommit += localMaster
                    createdItems += 1
                }
            }

            if (unitPrice > 0L) {
                priceHistoryEntries += PurchasePriceHistoryEntity(
                    itemId = resolvedId,
                    itemName = resolvedName,
                    lastUnitPrice = unitPrice,
                    lastSupplier = finalSupplierName,
                    updatedAtIso = cleanDate
                )
            }
            val cleanLineDiscount = line.lineDiscount.coerceAtLeast(0L)
            apiPurchaseItems += PurchaseItemRequest(
                kodeBarang = resolvedId,
                qty = line.qty.toDouble(),
                hargaBeli = unitPrice.toDouble(),
                hargaJual = sellPrice.takeIf { it > 0L }?.toDouble(),
                diskon = cleanLineDiscount.toDouble()
            )
            apiReceiveItems += ReceiveOrderItemRequest(
                kodeBarang = resolvedId,
                qty = line.qty.toDouble(),
                hargaBeli = unitPrice.toDouble(),
                hargaJual = sellPrice.takeIf { it > 0L }?.toDouble(),
                diskon = cleanLineDiscount.toDouble()
            )
            val netLineTotal = (line.qty.toLong() * unitPrice - cleanLineDiscount).coerceAtLeast(0L)
            summaryParts += TransactionLineItem.encode(
                qty = line.qty,
                name = resolvedName,
                unitPrice = unitPrice.takeIf { it > 0L },
                lineTotal = netLineTotal.takeIf { it > 0L }
            )
        }
        workingDraft = workingDraft.copy(lines = updatedLines.toList())

        // ─── Tahap 4: Commit Pembelian / Penerimaan ──────────────────────────────
        onProgress("3/3 Menyimpan pembelian...")
        val grandTotal = workingDraft.grandTotalFor(ReceiptMode.ACTUAL)
        val isImmediateNonDebt = PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(normalizedPayment)
        val paidVal = workingDraft.paidAmountText.toLongOrNull()?.coerceIn(0L, grandTotal)
            ?: if (isImmediateNonDebt) grandTotal else 0L
        val fallbackDocNumber = when (workingDraft.source) {
            GoodsReceiptSource.PO -> workingDraft.poNumber
            GoodsReceiptSource.DIRECT_RECEIPT_AI -> workingDraft.invoiceNumber.trim().ifBlank {
                "BL-AI-${System.currentTimeMillis().toString().takeLast(5)}"
            }
            GoodsReceiptSource.DIRECT_MANUAL -> workingDraft.invoiceNumber.trim().ifBlank {
                "BL-${System.currentTimeMillis().toString().takeLast(5)}"
            }
        }

        var officialPoNumber = fallbackDocNumber
        val cleanNotes = workingDraft.notes.trim().take(100).ifBlank { null }
        val cleanNoFaktur = workingDraft.invoiceNumber.trim().take(30).ifBlank { null }
        val idemScope = "grn_${workingDraft.draftId}"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val finalMutation: MutationResult = if (apiClient.hasToken() && !encounteredNetworkOffline && apiPurchaseItems.isNotEmpty()) {
            val purchaseCall = safeJsonCall {
                when (workingDraft.source) {
                    GoodsReceiptSource.PO -> apiClient.api.receivePurchaseOrder(
                        notrans = fallbackDocNumber,
                        kodeGudang = whCode,
                        request = ReceiveOrderRequest(
                            kodeGudang = whCode,
                            noFaktur = cleanNoFaktur,
                            caraBayar = normalizedPayment,
                            potongan = workingDraft.discount.coerceAtLeast(0L).toDouble(),
                            biayaLain = workingDraft.otherCost.coerceAtLeast(0L).toDouble(),
                            jmlBayar = paidVal.toDouble(),
                            jmlCicilan = workingDraft.installmentCount.coerceAtLeast(1),
                            tglJatuhTempo = apiDueDateTime,
                            catatan = cleanNotes,
                            items = apiReceiveItems
                        ),
                        idempotencyKey = idemKey
                    )
                    GoodsReceiptSource.DIRECT_RECEIPT_AI,
                    GoodsReceiptSource.DIRECT_MANUAL -> apiClient.api.createPurchaseReceipt(
                        CreatePurchaseRequest(
                            kodePemasok = finalSupplierCode,
                            noFaktur = cleanNoFaktur,
                            caraBayar = normalizedPayment,
                            keterangan = cleanNotes,
                            kodeGudang = whCode,
                            potongan = workingDraft.discount.coerceAtLeast(0L).toDouble(),
                            biayaLain = workingDraft.otherCost.coerceAtLeast(0L).toDouble(),
                            jmlBayar = paidVal.toDouble(),
                            jmlCicilan = workingDraft.installmentCount.coerceAtLeast(1),
                            tglJatuhTempo = apiDueDateTime,
                            isOrderOnly = false,
                            items = apiPurchaseItems
                        ),
                        idempotencyKey = idemKey
                    )
                }
            }
            when (purchaseCall) {
                is ApiResult.Success -> {
                    IdempotencyKeys.clear(idemScope)
                    val serverNotrans = extractIdFromJson(
                        purchaseCall.data,
                        "notrans", "noTrans", "poNumber", "noFaktur", "id"
                    )
                    if (serverNotrans.isNotBlank()) {
                        officialPoNumber = serverNotrans
                    }
                    MutationResult(syncedRemote = true)
                }
                is ApiResult.HttpError -> {
                    IdempotencyKeys.clear(idemScope)
                    return GoodsReceiptCommitResult(
                        mutation = MutationResult(
                            rejected = true,
                            message = "Gagal menyimpan transaksi pembelian: ${purchaseCall.message}"
                        ),
                        updatedDraft = workingDraft,
                        createdSupplierCount = createdSuppliers,
                        createdItemCount = createdItems,
                        failedStepLabel = "Pembelian"
                    )
                }
                is ApiResult.Unauthorized -> {
                    IdempotencyKeys.clear(idemScope)
                    return GoodsReceiptCommitResult(
                        mutation = MutationResult(
                            rejected = true,
                            message = purchaseCall.message
                        ),
                        updatedDraft = workingDraft,
                        createdSupplierCount = createdSuppliers,
                        createdItemCount = createdItems,
                        failedStepLabel = "Pembelian"
                    )
                }
                is ApiResult.NetworkError -> {
                    MutationResult(syncedRemote = false, message = "Tersimpan lokal (offline).")
                }
            }
        } else {
            MutationResult(
                syncedRemote = false,
                message = if (encounteredNetworkOffline) "Tersimpan lokal (offline)." else null
            )
        }

        // ─── Tahap 5: Atomic Room Transaction ────────────────────────────────────
        val committedPo = PurchaseOrderEntity(
            poNumber = officialPoNumber,
            supplier = finalSupplierName,
            warehouse = workingDraft.warehouse.ifBlank { MasterLookupStore.current.defaultWarehouseName() },
            eta = if (finalMutation.syncedRemote) "Diterima" else "Diterima (Lokal)",
            dateIso = cleanDate,
            dueDateIso = cleanDue,
            paymentMethod = normalizedPayment,
            notes = workingDraft.notes.trim(),
            total = grandTotal,
            paidAmount = paidVal,
            status = "Diterima",
            itemsSummary = summaryParts.joinToString("||")
        )
        dao.commitGoodsReceiptWithStagingMasters(
            newSupplier = supplierToCommitLocal,
            newItems = newItemsToCommit,
            po = committedPo,
            stockUpdates = stockUpdates,
            costUpdates = costUpdates,
            priceHistory = priceHistoryEntries,
            priceUpdates = priceUpdates
        )

        return GoodsReceiptCommitResult(
            mutation = finalMutation,
            updatedDraft = workingDraft,
            committedPoNumber = officialPoNumber,
            createdSupplierCount = createdSuppliers,
            createdItemCount = createdItems
        )
    }

    private suspend fun fetchNextSupplierCodeSafe(): String? {
        if (!apiClient.hasToken()) return null
        val res = safeJsonCall { apiClient.api.getNextSupplierCode() }
        return if (res is ApiResult.Success) {
            extractIdFromJson(res.data, "nextCode", "kode", "kodePemasok", "value").ifBlank { null }
        } else {
            null
        }
    }

    private suspend fun ensureLookupsLoadedIfNeeded(suppliers: List<SupplierEntity> = emptyList()) {
        if (!apiClient.hasToken()) return
        val cur = MasterLookupStore.current
        if (!cur.warehouses.isEmpty && !cur.divisions.isEmpty && !cur.groups.isEmpty && !cur.units.isEmpty) {
            return
        }
        val res = safeJsonCall { apiClient.api.getLookups(refresh = false) }
        if (res is ApiResult.Success) {
            MasterLookupStore.updateFromJson(res.data, suppliers)
        }
    }

    private suspend fun fetchNextItemPluSafe(divisi: String?, kelompok: String?): String? {
        if (!apiClient.hasToken()) return null
        val divParam = divisi?.takeIf { it.isNotBlank() }
        val grpParam = kelompok?.takeIf { it.isNotBlank() }
        val res = safeJsonCall { apiClient.api.getNextItemPlu(divisi = divParam, kelompok = grpParam) }
        if (res is ApiResult.Success) {
            val extracted = extractIdFromJson(
                res.data,
                "nextPlu", "next_plu", "kodeBarang", "kode_barang", "kode", "plu", "nextCode", "value"
            ).ifBlank { null }
            if (extracted != null) return extracted
        }
        if (grpParam != null) {
            val fallbackRes = safeJsonCall { apiClient.api.getNextItemPlu(divisi = divParam, kelompok = null) }
            if (fallbackRes is ApiResult.Success) {
                return extractIdFromJson(
                    fallbackRes.data,
                    "nextPlu", "next_plu", "kodeBarang", "kode_barang", "kode", "plu", "nextCode", "value"
                ).ifBlank { null }
            }
        }
        return null
    }

    companion object {
        fun extractIdFromJson(rawBody: String?, vararg keys: String): String {
            if (rawBody.isNullOrBlank()) return ""
            val obj = FlexibleJson.extractObject(rawBody, "data", "result", "item", "supplier", "receipt", "order")
                ?: return ""
            val direct = obj.str(*keys, default = "")
            if (direct.isNotBlank()) return direct
            // Fallback ke root jika envelope membungkus dengan nama lain
            val root = FlexibleJson.extractObject(rawBody) ?: return ""
            return root.str(*keys, default = "")
        }

        fun normalizePaymentMethod(raw: String): String {
            val cleaned = raw.trim()
            val lower = cleaned.lowercase(java.util.Locale.US)
            return when {
                cleaned.isBlank() ||
                    cleaned == "-" ||
                    lower == "n/a" ||
                    lower.contains("belum grn") ||
                    lower.contains("tunai") ||
                    lower.contains("cash") ||
                    lower.contains("kontan") -> "Cash"
                lower.contains("kredit") ||
                    lower.contains("tempo") ||
                    (lower.contains("credit") && !lower.contains("credit card")) ||
                    lower.contains("hutang") ||
                    lower.contains("utang") ||
                    lower.contains("cicil") ||
                    lower.contains("angsuran") ||
                    lower.contains("termin") -> "Kredit"
                else -> cleaned
            }
        }

        fun resolveValidUnitCode(
            rawUnit: String,
            lookups: MasterLookupRegistry,
            fallbackCatalog: Collection<MasterItemEntity> = emptyList()
        ): String {
            val cleaned = rawUnit.trim().ifBlank { "PCS" }
            val upper = cleaned.uppercase()
            if (!lookups.units.isEmpty) {
                if (lookups.units.canonicalCodes.containsKey(upper)) {
                    return lookups.units.canonicalCodes[upper] ?: upper
                }
                lookups.units.nameToCode[cleaned.lowercase()]?.let { return it }
                // Fallback aman ke "PCS" jika tersedia, else entri pertama server
                lookups.units.canonicalCodes["PCS"]?.let { return it }
                lookups.units.nameToCode["pcs"]?.let { return it }
                return lookups.units.canonicalCodes.values.firstOrNull() ?: upper
            }
            val catalogUnit = fallbackCatalog.firstOrNull { it.unit.equals(cleaned, ignoreCase = true) }?.unit
                ?: fallbackCatalog.firstOrNull { it.unit.equals("PCS", ignoreCase = true) }?.unit
                ?: fallbackCatalog.firstOrNull { it.unit.isNotBlank() }?.unit
            return catalogUnit?.trim()?.uppercase()?.ifBlank { upper } ?: upper
        }

        fun resolveValidDivisionCode(
            rawDiv: String,
            lookups: MasterLookupRegistry,
            fallbackCatalog: Collection<MasterItemEntity> = emptyList()
        ): String {
            val cleaned = rawDiv.trim()
            if (!lookups.divisions.isEmpty) {
                if (cleaned.isNotBlank()) {
                    val upper = cleaned.uppercase()
                    lookups.divisions.canonicalCodes[upper]?.let { return it }
                    lookups.divisions.nameToCode[cleaned.lowercase()]?.let { return it }
                }
                lookups.divisions.canonicalCodes.values.firstOrNull { it.isNotBlank() }?.let { return it }
            }
            val fromCatalog = fallbackCatalog.firstOrNull { it.category.isNotBlank() }?.category
            if (!fromCatalog.isNullOrBlank()) {
                return lookups.resolveDivisionCode(fromCatalog).ifBlank { fromCatalog }
            }
            return ""
        }

        fun resolveValidDivisionAndGroup(
            rawDiv: String,
            lookups: MasterLookupRegistry,
            fallbackCatalog: Collection<MasterItemEntity> = emptyList(),
            rawGroup: String = ""
        ): Pair<String?, String?> {
            val cleanedGroup = rawGroup.trim()
            val cleanedDiv = rawDiv.trim()
            if (!lookups.groups.isEmpty && cleanedGroup.isNotBlank()) {
                val matchedGroupCode = lookups.groups.canonicalCodes[cleanedGroup.uppercase()]
                    ?: lookups.groups.nameToCode[cleanedGroup.lowercase()]
                if (!matchedGroupCode.isNullOrBlank()) {
                    val parentDiv = lookups.groupToDivision[matchedGroupCode.uppercase()]?.takeIf { it.isNotBlank() }
                    val resolvedDiv = parentDiv
                        ?: resolveValidDivisionCode(cleanedDiv, lookups, fallbackCatalog).takeIf { it.isNotBlank() }
                    return resolvedDiv to matchedGroupCode
                }
            }
            val divCode = resolveValidDivisionCode(cleanedDiv, lookups, fallbackCatalog).takeIf { it.isNotBlank() }
            val groupCode = resolveValidGroupCode(divCode, lookups, fallbackCatalog, rawGroup = cleanedGroup)
            return divCode to groupCode
        }

        fun resolveValidGroupCode(
            divisiCode: String?,
            lookups: MasterLookupRegistry,
            fallbackCatalog: Collection<MasterItemEntity> = emptyList(),
            rawGroup: String = ""
        ): String? {
            if (!lookups.groups.isEmpty) {
                val forDiv = lookups.groupsForDivision(divisiCode.orEmpty())
                val cleaned = rawGroup.trim()
                if (cleaned.isNotBlank()) {
                    forDiv.firstOrNull { (code, name) ->
                        code.equals(cleaned, ignoreCase = true) || name.equals(cleaned, ignoreCase = true)
                    }?.first?.takeIf { it.isNotBlank() }?.let { return it }
                }
                forDiv.firstOrNull()?.first?.takeIf { it.isNotBlank() }?.let { return it }
                lookups.groups.canonicalCodes.values.firstOrNull { it.isNotBlank() }?.let { return it }
            }
            val fromSameDiv = if (!divisiCode.isNullOrBlank()) {
                fallbackCatalog.firstOrNull {
                    it.groupName.isNotBlank() &&
                        (it.category.equals(divisiCode, ignoreCase = true) ||
                            lookups.resolveDivisionCode(it.category).equals(divisiCode, ignoreCase = true))
                }?.groupName
            } else {
                null
            }
            val rawFound = fromSameDiv
                ?: fallbackCatalog.firstOrNull { it.groupName.isNotBlank() }?.groupName
                ?: return null
            return lookups.resolveGroupCode(rawFound).takeIf { it.isNotBlank() }
        }

        fun resolveValidRackCode(
            lookups: MasterLookupRegistry,
            fallbackCatalog: Collection<MasterItemEntity> = emptyList(),
            rawRack: String = ""
        ): String? {
            val cleaned = rawRack.trim()
            if (!lookups.racks.isEmpty) {
                if (cleaned.isNotBlank() && cleaned != "-") {
                    lookups.racks.canonicalCodes[cleaned.uppercase()]?.let { return it }
                    lookups.racks.nameToCode[cleaned.lowercase()]?.let { return it }
                }
                lookups.racks.allPairs().firstOrNull()?.first?.takeIf { it.isNotBlank() }?.let { return it }
            }
            if (cleaned.isNotBlank() && cleaned != "-") {
                val resolved = lookups.resolveRackCode(cleaned).takeIf { it.isNotBlank() && it != "-" }
                if (resolved != null) return resolved
            }
            val fromCatalog = fallbackCatalog.firstOrNull { it.rack.isNotBlank() && it.rack != "-" }?.rack
            return fromCatalog?.let { lookups.resolveRackCode(it).takeIf { code -> code.isNotBlank() && code != "-" } }
        }

        fun resolveValidItemType(lookups: MasterLookupRegistry): String {
            val raw = lookups.enums.itemTypes.firstOrNull()
                ?: lookups.itemTypes.allNames().firstOrNull()
                ?: "Barang"
            return lookups.resolveItemTypeCode(raw).ifBlank { raw }
        }

        fun nextStagingCode(prefix: String, existingCodes: Set<String>): String {
            val maxNum = existingCodes.mapNotNull { code ->
                if (!code.startsWith(prefix, ignoreCase = true)) null
                else code.drop(prefix.length).trimStart('-').toIntOrNull()
            }.maxOrNull() ?: 0
            var candidateNum = maxNum + 1
            var candidate = "$prefix${candidateNum.toString().padStart(4, '0')}"
            while (candidate in existingCodes) {
                candidateNum += 1
                candidate = "$prefix${candidateNum.toString().padStart(4, '0')}"
            }
            return candidate
        }
    }
}
