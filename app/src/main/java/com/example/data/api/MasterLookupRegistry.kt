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
    val itemTypes: LookupTable = LookupTable.EMPTY
) {
    val isEmpty: Boolean
        get() = divisions.isEmpty && groups.isEmpty && units.isEmpty &&
            racks.isEmpty && suppliers.isEmpty && warehouses.isEmpty &&
            branches.isEmpty && itemTypes.isEmpty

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

    fun resolveWarehouseName(raw: String, fallback: String = "Gudang Utama"): String =
        warehouses.resolveName(raw, fallback)

    fun resolveBranchName(raw: String, fallback: String = ""): String =
        branches.resolveName(raw, fallback)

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
    fun resolveBranchCode(nameOrCode: String): String = branches.resolveCode(nameOrCode)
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
                itemTypes = extractLookupTable(
                    parent = dataNode,
                    sectionAliases = arrayOf("jenis", "jenisBarang", "itemTypes", "types"),
                    codeAliases = arrayOf("kode", "kodeJenis", "jenis", "id", "code", "value", "key"),
                    nameAliases = arrayOf("nama", "namaJenis", "name", "label", "keterangan", "text")
                )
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
        current = if (!parsed.isEmpty) {
            parsed
        } else if (suppliers.isNotEmpty()) {
            current.withSuppliers(suppliers)
        } else {
            current
        }
    }
}
