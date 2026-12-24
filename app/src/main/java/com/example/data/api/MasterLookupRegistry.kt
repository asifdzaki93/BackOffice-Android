package com.example.data.api

import com.example.data.SupplierEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Kamus pemetaan dua arah (Kode <-> Nama) dari GET /api/master/lookups dan /api/master/suppliers.
 *
 * Tujuan:
 * - Tampilan UI & laporan selalu menampilkan nama asli (Divisi, Kelompok, Rak, Satuan, Pemasok, Gudang)
 *   alih-alih kode mentah Firebird seperti "001", "008", atau "S0001".
 * - Pengiriman mutasi (POST/PUT item, bulk attributes) dan query filter laporan menerjemahkan
 *   nama tampilan kembali ke kode kanonik Firebird agar integritas FK & query SQL tetap akurat.
 */
data class LookupTable(
    val codeToName: Map<String, String> = emptyMap(),
    val nameToCode: Map<String, String> = emptyMap(),
    val canonicalCodes: Map<String, String> = emptyMap()
) {
    val isEmpty: Boolean get() = codeToName.isEmpty()

    fun allNames(): List<String> = codeToName.values.filter { it.isNotBlank() }.distinct().sorted()

    fun allPairs(): List<Pair<String, String>> =
        canonicalCodes.entries.mapNotNull { (upper, code) ->
            val name = codeToName[upper] ?: return@mapNotNull null
            code to name
        }.sortedBy { it.second.lowercase() }

    /**
     * Menerjemahkan kode mentah menjadi nama tampilan yang mudah dibaca.
     * Jika tidak ditemukan di kamus atau sudah berupa nama, nilai asli dikembalikan dengan aman.
     */
    fun resolveName(raw: String, fallback: String = ""): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return fallback
        val key = trimmed.uppercase()
        val mapped = codeToName[key]
        return if (!mapped.isNullOrBlank()) mapped else trimmed
    }

    /**
     * Menerjemahkan nama tampilan kembali ke kode asli Firebird untuk mutasi/filter API.
     * Jika nilai sudah berupa kode yang dikenal atau tidak ada di kamus, dikembalikan apa adanya.
     */
    fun resolveCode(nameOrCode: String): String {
        val trimmed = nameOrCode.trim()
        if (trimmed.isEmpty()) return ""
        val upper = trimmed.uppercase()
        canonicalCodes[upper]?.let { return it }
        nameToCode[trimmed.lowercase()]?.let { return it }
        if (trimmed.contains(" - ")) {
            val left = trimmed.substringBefore(" - ").trim()
            val right = trimmed.substringAfter(" - ").trim()
            canonicalCodes[left.uppercase()]?.let { return it }
            nameToCode[right.lowercase()]?.let { return it }
            if (left.isNotBlank()) return left
        }
        return trimmed
    }

    fun mergedWith(other: LookupTable): LookupTable {
        if (other.isEmpty) return this
        if (this.isEmpty) return other
        return LookupTable(
            codeToName = this.codeToName + other.codeToName,
            nameToCode = this.nameToCode + other.nameToCode,
            canonicalCodes = this.canonicalCodes + other.canonicalCodes
        )
    }

    companion object {
        val EMPTY = LookupTable()

        fun fromPairs(pairs: Iterable<Pair<String, String>>): LookupTable {
            val c2n = linkedMapOf<String, String>()
            val n2c = linkedMapOf<String, String>()
            val canonical = linkedMapOf<String, String>()
            for ((rawCode, rawName) in pairs) {
                val code = rawCode.trim()
                val name = rawName.trim()
                if (code.isEmpty() || name.isEmpty()) continue
                val upperCode = code.uppercase()
                c2n[upperCode] = name
                canonical[upperCode] = code
                // Simpan pemetaan pertama untuk nama yang sama agar deterministik
                n2c.putIfAbsent(name.lowercase(), code)
            }
            return LookupTable(
                codeToName = c2n,
                nameToCode = n2c,
                canonicalCodes = canonical
            )
        }
    }
}

data class MasterLookupRegistry(
    val divisions: LookupTable = LookupTable.EMPTY,
    val groups: LookupTable = LookupTable.EMPTY,
    val groupToDivision: Map<String, String> = emptyMap(),
    val units: LookupTable = LookupTable.EMPTY,
    val racks: LookupTable = LookupTable.EMPTY,
    val suppliers: LookupTable = LookupTable.EMPTY,
    val warehouses: LookupTable = LookupTable.EMPTY,
    val branches: LookupTable = LookupTable.EMPTY,
    val banks: LookupTable = LookupTable.EMPTY,
    val itemTypes: LookupTable = LookupTable.EMPTY,
    val enums: MasterEnums = MasterEnums.EMPTY
) {
    val isEmpty: Boolean
        get() = divisions.isEmpty && groups.isEmpty && units.isEmpty &&
            racks.isEmpty && suppliers.isEmpty && warehouses.isEmpty &&
            branches.isEmpty && banks.isEmpty && itemTypes.isEmpty && enums.isEmpty

    fun groupsForDivision(divisionNameOrCode: String): List<Pair<String, String>> {
        val all = groups.allPairs()
        if (divisionNameOrCode.isBlank() || groupToDivision.isEmpty()) return all
        val targetDivCode = resolveDivisionCode(divisionNameOrCode).uppercase()
        if (targetDivCode.isBlank()) return all
        val filtered = all.filter { (grpCode, _) ->
            val parentDiv = groupToDivision[grpCode.uppercase()]
            parentDiv.isNullOrBlank() || parentDiv.equals(targetDivCode, ignoreCase = true)
        }
        return filtered.ifEmpty { all }
    }

    fun formatCodeName(code: String, name: String): String {
        val c = code.trim()
        val n = name.trim()
        return if (c.isBlank() || c.equals(n, ignoreCase = true)) n else "$c - $n"
    }

    fun resolveDivisionName(raw: String, fallback: String = "Umum"): String =
        divisions.resolveName(raw, fallback)

    fun resolveGroupName(raw: String, fallback: String = "Umum"): String =
        groups.resolveName(raw, fallback)

    fun resolveUnitName(raw: String, fallback: String = "PCS"): String =
        units.resolveName(raw, fallback)

    fun resolveRackName(raw: String, fallback: String = "-"): String =
        racks.resolveName(raw, fallback)

    fun resolveSupplierName(raw: String, fallback: String = "-"): String =
        suppliers.resolveName(raw, fallback)

    fun resolveWarehouseName(raw: String, fallback: String = ""): String =
        warehouses.resolveName(raw, fallback)

    /** Mengembalikan nama gudang default langsung dari tabel gudang database (kosong bila kamus belum termuat). */
    fun defaultWarehouseName(): String {
        if (warehouses.isEmpty) return ""
        val pairs = warehouses.allPairs()
        return pairs.firstOrNull { it.second.contains("utama", ignoreCase = true) }?.second
            ?: pairs.firstOrNull()?.second
            .orEmpty()
    }

    /** Mengembalikan kode gudang default langsung dari tabel gudang database (null bila kamus belum termuat). */
    fun defaultWarehouseCode(): String? {
        if (warehouses.isEmpty) return null
        val pairs = warehouses.allPairs()
        return pairs.firstOrNull { it.second.contains("utama", ignoreCase = true) }?.first
            ?: pairs.firstOrNull()?.first
    }

    /** Mengembalikan label "KODE - NAMA" gudang default dari database (kosong bila kamus belum termuat). */
    fun defaultWarehouseLabel(): String {
        if (warehouses.isEmpty) return ""
        val pairs = warehouses.allPairs()
        val chosen = pairs.firstOrNull { it.second.contains("utama", ignoreCase = true) }
            ?: pairs.firstOrNull()
            ?: return ""
        return formatCodeName(chosen.first, chosen.second)
    }

    /** Daftar seluruh gudang dari database dalam format "KODE - NAMA" tanpa data fiktif. */
    fun warehouseCodeNameOptions(): List<String> =
        warehouses.allPairs()
            .map { (k, v) -> formatCodeName(k, v) }
            .distinct()

    fun resolveBranchName(raw: String, fallback: String = ""): String =
        branches.resolveName(raw, fallback)

    fun resolveBankName(raw: String, fallback: String = ""): String =
        banks.resolveName(raw, fallback)

    fun resolveItemTypeName(raw: String, fallback: String = "Barang"): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return fallback
        val fromLookup = itemTypes.resolveName(trimmed, fallback = "")
        if (fromLookup.isNotBlank() && !fromLookup.equals(trimmed, ignoreCase = true)) {
            return fromLookup
        }
        return when (trimmed.uppercase()) {
            "B", "0", "1", "BRG", "BARANG" -> "Barang"
            "J", "2", "JASA" -> "Jasa"
            "G", "BG", "GAB", "GABUNGAN", "BARANG GABUNGAN" -> "Barang Gabungan"
            "H", "BHP" -> "BHP"
            else -> trimmed
        }
    }

    fun resolveDivisionCode(nameOrCode: String): String = divisions.resolveCode(nameOrCode)
    fun resolveGroupCode(nameOrCode: String): String = groups.resolveCode(nameOrCode)
    fun resolveUnitCode(nameOrCode: String): String = units.resolveCode(nameOrCode)
    fun resolveRackCode(nameOrCode: String): String = racks.resolveCode(nameOrCode)
    fun resolveSupplierCode(nameOrCode: String): String = suppliers.resolveCode(nameOrCode)
    fun resolveWarehouseCode(nameOrCode: String): String = warehouses.resolveCode(nameOrCode)

    /**
     * Mengembalikan kode gudang Firebird yang valid atau `null` bila nama tampilan
     * (mis. "Gudang Utama") tidak terdaftar di kamus, agar server dapat memakai gudang default
     * alih-alih melempar HTTP 500 akibat string terlalu panjang / pelanggaran FK.
     */
    fun resolveWarehouseCodeOrFallback(nameOrCode: String?): String? {
        val trimmed = nameOrCode?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return if (warehouses.isEmpty) null else {
                warehouses.allPairs().firstOrNull { it.second.contains("utama", ignoreCase = true) }?.first
                    ?: warehouses.canonicalCodes.values.firstOrNull()
            }
        }
        val upper = trimmed.uppercase()
        warehouses.canonicalCodes[upper]?.let { return it }
        warehouses.nameToCode[trimmed.lowercase()]?.let { return it }
        if (trimmed.contains(" - ")) {
            val left = trimmed.substringBefore(" - ").trim()
            val right = trimmed.substringAfter(" - ").trim()
            warehouses.canonicalCodes[left.uppercase()]?.let { return it }
            warehouses.nameToCode[right.lowercase()]?.let { return it }
        }
        if (!warehouses.isEmpty) {
            // Jika input adalah label generik ("Gudang Utama" / "Utama") atau tidak dikenal,
            // pakai gudang utama yang benar-benar ada di server.
            warehouses.allPairs().firstOrNull {
                it.second.contains(trimmed, ignoreCase = true) || trimmed.contains(it.second, ignoreCase = true)
            }?.let { return it.first }
            warehouses.allPairs().firstOrNull { it.second.contains("utama", ignoreCase = true) }?.let { return it.first }
            return warehouses.canonicalCodes.values.firstOrNull()
        }
        // Kamus gudang kosong: kirim hanya jika tampak seperti kode pendek tanpa spasi.
        return if (!trimmed.contains(' ') && trimmed.length <= 10) trimmed else null
    }

    fun resolveBranchCode(nameOrCode: String): String = branches.resolveCode(nameOrCode)
    fun resolveBankCode(nameOrCode: String): String = banks.resolveCode(nameOrCode)
    fun resolveItemTypeCode(nameOrCode: String): String = itemTypes.resolveCode(nameOrCode)

    fun withSuppliers(supplierEntities: List<SupplierEntity>): MasterLookupRegistry {
        if (supplierEntities.isEmpty()) return this
        val fromEntities = LookupTable.fromPairs(
            supplierEntities.mapNotNull { s ->
                val code = s.id.trim()
                val name = s.name.trim()
                if (code.isNotEmpty() && name.isNotEmpty()) code to name else null
            }
        )
        return copy(suppliers = suppliers.mergedWith(fromEntities))
    }

    companion object {
        val EMPTY = MasterLookupRegistry()

        fun parse(
            lookupsRawJson: String?,
            supplierEntities: List<SupplierEntity> = emptyList()
        ): MasterLookupRegistry {
            val base = parseLookupsJson(lookupsRawJson)
            return base.withSuppliers(supplierEntities)
        }

        private fun parseLookupsJson(rawJson: String?): MasterLookupRegistry {
            if (rawJson.isNullOrBlank()) return EMPTY
            val rootObj = FlexibleJson.parseRoot(rawJson) as? JSONObject ?: return EMPTY
            val rootNode = JsonNode(rootObj)
            val dataNode = rootNode.obj("data", "result", "lookups", "payload") ?: rootNode

            val groupSectionAliases = arrayOf("kelompok", "groups", "kelompokBarang", "subKategori", "kelompokList", "masterKelompok")
            val groupCodeAliases = arrayOf("kode", "kodeKelompok", "kelompok", "id", "code", "value", "key")
            return MasterLookupRegistry(
                divisions = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("divisi", "divisions", "kategori", "categories", "divisiList", "masterDivisi"),
                    codeAliases = arrayOf("kode", "kodeDivisi", "divisi", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaDivisi", "name", "label", "keterangan", "deskripsi", "text")
                ),
                groups = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = groupSectionAliases,
                    codeAliases = groupCodeAliases,
                    nameAliases = arrayOf("nama", "namaKelompok", "name", "label", "keterangan", "deskripsi", "text")
                ),
                groupToDivision = extractGroupToDivisionMap(
                    parent = dataNode,
                    sectionAliases = groupSectionAliases,
                    groupCodeAliases = groupCodeAliases
                ),
                units = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("satuan", "units", "satuanList", "masterSatuan"),
                    codeAliases = arrayOf("kode", "kodeSatuan", "satuan", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaSatuan", "name", "label", "keterangan", "deskripsi", "text", "satuan")
                ),
                racks = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("rak", "racks", "kodeRak", "lokasi", "rakList", "masterRak"),
                    codeAliases = arrayOf("kode", "kodeRak", "rak", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaRak", "name", "label", "keterangan", "deskripsi", "lokasi", "text")
                ),
                suppliers = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("pemasok", "suppliers", "pemasokList", "masterPemasok"),
                    codeAliases = arrayOf("kode", "kodePemasok", "pemasok", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaPemasok", "name", "label", "keterangan", "text")
                ),
                warehouses = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("gudang", "warehouses", "gudangList", "masterGudang"),
                    codeAliases = arrayOf("kode", "kodeGudang", "gudang", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaGudang", "name", "label", "keterangan", "text")
                ),
                branches = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("cabang", "branches", "cabangList", "masterCabang", "tokoCabang"),
                    codeAliases = arrayOf("kode", "kodeCabang", "cabang", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaCabang", "name", "label", "keterangan", "text")
                ),
                banks = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("bank", "banks", "bankList", "masterBank"),
                    codeAliases = arrayOf("kode", "kodeBank", "bank", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaBank", "name", "label", "keterangan", "text")
                ),
                itemTypes = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("jenis", "jenisBarang", "itemTypes", "types"),
                    codeAliases = arrayOf("kode", "kodeJenis", "jenis", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaJenis", "name", "label", "keterangan", "text")
                ),
                enums = dataNode.obj("enums")?.let { MasterEnums.fromNode(it) } ?: MasterEnums.EMPTY
            )
        }

        private fun extractGroupToDivisionMap(
            parent: JsonNode,
            sectionAliases: Array<String>,
            groupCodeAliases: Array<String>
        ): Map<String, String> {
            val rawSection = findRawValue(parent, sectionAliases) as? JSONArray ?: return emptyMap()
            val map = linkedMapOf<String, String>()
            for (i in 0 until rawSection.length()) {
                val obj = rawSection.optJSONObject(i) ?: continue
                val node = JsonNode(obj)
                val grpCode = node.str(*groupCodeAliases, default = "").trim()
                val divCode = node.str("kodeDivisi", "divisi", "idDivisi", "divisionCode", "parentCode", default = "").trim()
                if (grpCode.isNotBlank() && divCode.isNotBlank()) {
                    map[grpCode.uppercase()] = divCode
                }
            }
            return map
        }

        private fun extractLookupTable(
            parent: JsonNode,
            sectionAliases: Array<String>,
            codeAliases: Array<String>,
            nameAliases: Array<String>
        ): LookupTable {
            val rawSection = findRawValue(parent, sectionAliases) ?: return LookupTable.EMPTY
            val pairs = mutableListOf<Pair<String, String>>()

            when (rawSection) {
                is JSONArray -> {
                    for (i in 0 until rawSection.length()) {
                        when (val elem = rawSection.opt(i)) {
                            is JSONObject -> {
                                val node = JsonNode(elem)
                                val code = node.str(*codeAliases, default = "")
                                val name = node.str(*nameAliases, default = "")
                                if (code.isNotBlank() && name.isNotBlank()) {
                                    pairs += code to name
                                } else if (code.isNotBlank()) {
                                    pairs += code to code
                                }
                            }
                            is String -> {
                                val text = elem.trim()
                                if (text.isNotEmpty() && !text.equals("null", ignoreCase = true)) {
                                    val dashParts = text.split(" - ", limit = 2)
                                    if (dashParts.size == 2 && dashParts[0].isNotBlank() && dashParts[1].isNotBlank()) {
                                        pairs += dashParts[0].trim() to dashParts[1].trim()
                                    } else {
                                        pairs += text to text
                                    }
                                }
                            }
                        }
                    }
                }
                is JSONObject -> {
                    val keys = rawSection.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = rawSection.opt(k)
                        if (v != null && v !== JSONObject.NULL) {
                            val name = v.toString().trim()
                            if (k.isNotBlank() && name.isNotBlank() && !name.equals("null", ignoreCase = true)) {
                                pairs += k.trim() to name
                            }
                        }
                    }
                }
            }
            return LookupTable.fromPairs(pairs)
        }

        private fun findRawValue(node: JsonNode, aliases: Array<String>): Any? {
            val normalizedMap = buildMap<String, String> {
                for (k in node.allKeys()) {
                    put(k.lowercase().replace("_", "").replace("-", "").replace(" ", ""), k)
                }
            }
            for (alias in aliases) {
                if (node.raw.has(alias) && !node.raw.isNull(alias)) {
                    return node.raw.opt(alias)
                }
                val norm = alias.lowercase().replace("_", "").replace("-", "").replace(" ", "")
                val actual = normalizedMap[norm]
                if (actual != null && !node.raw.isNull(actual)) {
                    return node.raw.opt(actual)
                }
            }
            return null
        }
    }
}

/**
 * Penyimpanan in-memory thread-safe untuk kamus lookup aktif (diisi dari DataStore saat startup
 * dan diperbarui otomatis setiap kali sinkronisasi server berhasil).
 */
object MasterLookupStore {
    @Volatile
    var current: MasterLookupRegistry = MasterLookupRegistry.EMPTY
        private set

    fun update(registry: MasterLookupRegistry) {
        current = registry
    }

    fun updateFromJson(lookupsRawJson: String?, suppliers: List<SupplierEntity> = emptyList()) {
        val parsed = MasterLookupRegistry.parse(lookupsRawJson, suppliers)
        val preservedEnums = current.enums
        current = when {
            !parsed.isEmpty -> if (parsed.enums.isEmpty && !preservedEnums.isEmpty) {
                parsed.copy(enums = preservedEnums)
            } else {
                parsed
            }
            suppliers.isNotEmpty() -> current.withSuppliers(suppliers)
            else -> current
        }
    }

    fun updateEnums(enums: MasterEnums) {
        if (!enums.isEmpty) {
            current = current.copy(enums = enums)
        }
    }

    fun updateEnumsFromJson(rawJson: String?) {
        val parsed = MasterEnums.parse(rawJson)
        if (!parsed.isEmpty) {
            current = current.copy(enums = parsed)
        }
    }

    fun registerSupplier(supplier: SupplierEntity) {
        current = current.withSuppliers(listOf(supplier))
    }

    fun updateReferenceTable(type: ReferenceEntityType, pairs: List<Pair<String, String>>) {
        val table = LookupTable.fromPairs(pairs)
        current = when (type) {
            ReferenceEntityType.DIVISIONS -> current.copy(divisions = table)
            ReferenceEntityType.GROUPS -> current.copy(groups = table)
            ReferenceEntityType.UNITS -> current.copy(units = table)
            ReferenceEntityType.WAREHOUSES -> current.copy(warehouses = table)
            ReferenceEntityType.RACKS -> current.copy(racks = table)
            ReferenceEntityType.BANKS -> current.copy(banks = table)
            ReferenceEntityType.BRANCHES -> current.copy(branches = table)
            ReferenceEntityType.SERVICES -> current
        }
    }
}

/**
 * Daftar opsi enum terpusat langsung dari server (`GET /api/master/enums` atau `lookups.enums`).
 */
data class MasterEnums(
    val paymentMethods: List<String> = emptyList(),
    val purchaseTerms: List<String> = emptyList(),
    val memberLevels: List<String> = emptyList(),
    val itemTypes: List<String> = emptyList(),
    val positions: List<String> = emptyList(),
    val shifts: List<String> = emptyList(),
    val cashTypes: List<String> = emptyList(),
    val pettyCashGroups: List<String> = emptyList(),
    val userLevels: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = paymentMethods.isEmpty() && purchaseTerms.isEmpty() && memberLevels.isEmpty() &&
            itemTypes.isEmpty() && positions.isEmpty() && shifts.isEmpty() &&
            cashTypes.isEmpty() && pettyCashGroups.isEmpty() && userLevels.isEmpty()

    companion object {
        val EMPTY = MasterEnums()

        fun parse(rawJson: String?): MasterEnums {
            if (rawJson.isNullOrBlank()) return EMPTY
            val obj = FlexibleJson.extractObject(rawJson, "enums", "data") ?: return EMPTY
            return fromNode(obj)
        }

        fun fromNode(node: JsonNode): MasterEnums = MasterEnums(
            paymentMethods = cleanList(node.stringList("paymentMethods")),
            purchaseTerms = cleanList(node.stringList("purchaseTerms")),
            memberLevels = cleanList(node.stringList("memberLevels")),
            itemTypes = cleanList(node.stringList("itemTypes")),
            positions = cleanList(node.stringList("positions")),
            shifts = cleanList(node.stringList("shifts")),
            cashTypes = cleanList(node.stringList("cashTypes")),
            pettyCashGroups = cleanList(node.stringList("pettyCashGroups")),
            userLevels = cleanList(node.stringList("userLevels"))
        )

        private fun cleanList(raw: List<String>): List<String> =
            raw.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
}

/**
 * Snapshot versi per modul dari `GET /api/sync/versions` untuk sinkronisasi delta ringan.
 */
data class SyncVersions(
    val serverTimeUtc: String = "",
    val items: String = "",
    val lookups: String = "",
    val enums: String = "",
    val customers: String = "",
    val suppliers: String = "",
    val employees: String = "",
    val sales: String = "",
    val purchasing: String = "",
    val cash: String = ""
) {
    companion object {
        fun parse(rawJson: String?): SyncVersions? {
            if (rawJson.isNullOrBlank()) return null
            val node = FlexibleJson.extractObject(rawJson, "data") ?: return null
            val v = SyncVersions(
                serverTimeUtc = node.str("serverTimeUtc", default = ""),
                items = node.str("items", default = ""),
                lookups = node.str("lookups", default = ""),
                enums = node.str("enums", default = ""),
                customers = node.str("customers", default = ""),
                suppliers = node.str("suppliers", default = ""),
                employees = node.str("employees", default = ""),
                sales = node.str("sales", default = ""),
                purchasing = node.str("purchasing", default = ""),
                cash = node.str("cash", default = "")
            )
            return if (v.items.isBlank() && v.lookups.isBlank() && v.sales.isBlank() && v.purchasing.isBlank()) null else v
        }
    }
}

/**
 * Cache in-memory ETag & versi modul untuk delta sync (`If-None-Match` → 304 Not Modified).
 */
object SyncCacheState {
    @Volatile var lastVersions: SyncVersions? = null
    @Volatile var lastPeriodKey: String? = null
    @Volatile var lookupsEtag: String? = null
    @Volatile var enumsEtag: String? = null
    @Volatile var itemsEtag: String? = null

    fun clear() {
        lastVersions = null
        lastPeriodKey = null
        lookupsEtag = null
        enumsEtag = null
        itemsEtag = null
    }
}

/**
 * Hasil `GET /api/purchasing/last-prices` (harga beli terakhir per SKU dengan fallback HRG_BELI).
 */
data class LastPurchasePriceRow(
    val kodeBarang: String,
    val lastPurchasePrice: Long,
    val lastPurchaseDate: String = "",
    val lastNotrans: String = "",
    val kodePemasok: String = "",
    val namaPemasok: String = "",
    val masterHrgBeli: Long = 0L
) {
    val effectiveUnitPrice: Long
        get() = lastPurchasePrice.takeIf { it > 0L } ?: masterHrgBeli.coerceAtLeast(0L)

    companion object {
        fun parseList(rawJson: String?): List<LastPurchasePriceRow> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return FlexibleJson.extractArray(rawJson, "items", "prices", "data").mapNotNull { n ->
                val code = n.str("kodeBarang", "KODE_BARANG", "kode", "sku", default = "").trim()
                if (code.isEmpty()) return@mapNotNull null
                LastPurchasePriceRow(
                    kodeBarang = code,
                    lastPurchasePrice = n.lng("lastPurchasePrice", "hargaBeliTerakhir", "lastPrice", default = 0L).coerceAtLeast(0L),
                    lastPurchaseDate = n.isoDate("lastPurchaseDate", "tglBeliTerakhir", "tanggal", default = ""),
                    lastNotrans = n.str("lastNotrans", "notrans", default = ""),
                    kodePemasok = n.str("kodePemasok", "pemasok", default = ""),
                    namaPemasok = n.str("namaPemasok", default = ""),
                    masterHrgBeli = n.lng("masterHrgBeli", "hrgBeli", "hargaBeli", default = 0L).coerceAtLeast(0L)
                )
            }
        }
    }
}
