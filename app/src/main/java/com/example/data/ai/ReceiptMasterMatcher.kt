package com.example.data.ai

import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import java.util.Locale

enum class MatchStatus(val label: String) {
    MATCHED("Cocok"),
    AMBIGUOUS("Perlu Pilih"),
    NEW("Baru (Draf)")
}

data class SupplierMatchResult(
    val status: MatchStatus,
    val matchedSupplier: SupplierEntity? = null,
    val candidates: List<SupplierEntity> = emptyList(),
    val reason: String = ""
)

data class ItemMatchResult(
    val status: MatchStatus,
    val matchedItem: MasterItemEntity? = null,
    val candidates: List<MasterItemEntity> = emptyList(),
    val reason: String = ""
)

/**
 * Pencocokan pemasok & barang anti-duplikasi berbasis normalisasi nama, SKU/PLU,
 * serta token overlap sebelum commit ke Room / server.
 */
object ReceiptMasterMatcher {

    private val supplierNoisePrefixes = listOf(
        "pt", "cv", "ud", "pd", "fa", "tb", "toko", "warung", "depot", "grosir", "supermarket", "minimarket"
    )

    private val itemUnitNoiseWords = setOf(
        "pcs", "pc", "buah", "bh", "unit", "dus", "karton", "ctn", "box", "pak", "pack",
        "slop", "renceng", "rtg", "bks", "bungkus", "kg", "gr", "gram", "ltr", "liter", "ml", "btl", "botol"
    )

    private val retailAbbreviations = mapOf(
        "vnl" to "vanilla",
        "vanila" to "vanilla",
        "ckl" to "coklat",
        "cokelat" to "coklat",
        "choco" to "coklat",
        "grg" to "goreng",
        "spc" to "spesial",
        "spcl" to "spesial",
        "ori" to "original",
        "strw" to "stroberi",
        "stwb" to "stroberi",
        "kcg" to "kacang",
        "mns" to "manis",
        "pds" to "pedas",
        "aym" to "ayam",
        "bwg" to "bawang",
        "soto" to "soto",
        "myk" to "minyak",
        "gl" to "gula",
        "tpg" to "tepung",
        "sbn" to "sabun",
        "shmp" to "shampo",
        "psg" to "pisang",
        "jrk" to "jeruk",
        "kp" to "kopi",
        "th" to "teh",
        "ss" to "susu",
        "skm" to "susu kental manis",
        "uht" to "uht",
        "bisk" to "biskuit"
    )

    fun normalizeEntityName(raw: String): String {
        return raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("([a-z])(\\d)"), "$1 $2")
            .replace(Regex("(\\d)([a-z])"), "$1 $2")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun normalizeSupplierCoreName(raw: String): String {
        val tokens = normalizeEntityName(raw)
            .split(' ')
            .filter { it.isNotBlank() && it !in supplierNoisePrefixes }
        return tokens.joinToString(" ").ifBlank { normalizeEntityName(raw) }
    }

    fun extractSizeTokens(raw: String): Set<String> {
        val lower = raw.trim().lowercase(Locale.ROOT)
        val regex = Regex("(\\d+(?:[.,]\\d+)?)\\s*(kg|gr|gram|g|ml|ltr|liter|l)\\b")
        return regex.findAll(lower).map { m ->
            val num = m.groupValues[1].replace(",", ".")
            val unit = when (m.groupValues[2]) {
                "gram", "gr" -> "g"
                "liter", "ltr" -> "l"
                else -> m.groupValues[2]
            }
            "$num$unit"
        }.toSet()
    }

    private fun normalizeSizeToBase(token: String): Pair<String, Double>? {
        val m = Regex("^(\\d+(?:\\.\\d+)?)(kg|g|ml|l)$").matchEntire(token.lowercase(Locale.ROOT))
            ?: return null
        val num = m.groupValues[1].toDoubleOrNull() ?: return null
        return when (m.groupValues[2]) {
            "kg" -> "mass" to (num * 1000.0)
            "g" -> "mass" to num
            "l" -> "vol" to (num * 1000.0)
            "ml" -> "vol" to num
            else -> null
        }
    }

    fun hasSizeConflict(rawA: String, rawB: String): Boolean {
        val sizesA = extractSizeTokens(rawA).mapNotNull(::normalizeSizeToBase)
        val sizesB = extractSizeTokens(rawB).mapNotNull(::normalizeSizeToBase)
        if (sizesA.isEmpty() || sizesB.isEmpty()) return false
        val byDimA = sizesA.groupBy { it.first }
        val byDimB = sizesB.groupBy { it.first }
        for ((dim, listA) in byDimA) {
            val listB = byDimB[dim] ?: continue
            val valuesA = listA.map { it.second }
            val valuesB = listB.map { it.second }
            val anyOverlap = valuesA.any { va -> valuesB.any { vb -> kotlin.math.abs(va - vb) <= 1.0 } }
            if (!anyOverlap) return true
        }
        return false
    }

    fun normalizeUnitFamily(raw: String): String {
        val u = raw.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z]"), "")
        return when (u) {
            "pcs", "pc", "buah", "bh", "unit", "biji", "bj", "ea" -> "PCS"
            "dus", "karton", "ctn", "box", "dos", "krt" -> "DUS"
            "pak", "pack", "pck" -> "PAK"
            "bks", "bungkus" -> "BKS"
            "btl", "botol" -> "BTL"
            "rtg", "renceng", "rcg" -> "RTG"
            "slop", "slp" -> "SLOP"
            "kg", "kilo", "kilogram" -> "KG"
            "gr", "gram", "g" -> "G"
            "ltr", "liter", "l" -> "L"
            "ml" -> "ML"
            "lusin", "lsn", "doz" -> "LSN"
            "sak", "zak", "karung", "krg" -> "SAK"
            "kaleng", "klg" -> "KLG"
            "sachet", "sct" -> "SCT"
            "" -> ""
            else -> u.uppercase(Locale.ROOT)
        }
    }

    fun hasUnitConflict(unitA: String, unitB: String): Boolean {
        val famA = normalizeUnitFamily(unitA)
        val famB = normalizeUnitFamily(unitB)
        if (famA.isBlank() || famB.isBlank()) return false
        return famA != famB
    }

    /**
     * Mengembalikan alasan konflik ukuran/satuan (jika ada) untuk mencegah pencocokan otomatis
     * yang keliru seperti 500g vs 1kg atau DUS vs PCS.
     */
    fun conflictReasonBetween(
        inputName: String,
        inputUnit: String,
        candidate: MasterItemEntity
    ): String? {
        if (hasSizeConflict(inputName, "${candidate.name} ${candidate.alias}")) {
            return "Beda ukuran"
        }
        if (hasUnitConflict(inputUnit, candidate.unit)) {
            return "Beda satuan"
        }
        return null
    }

    fun normalizeItemCoreName(raw: String): String {
        val cleaned = normalizeEntityName(raw)
            .replace(Regex("\\b\\d+\\s*(x|pcs|gr|gram|g|ml|kg|ltr|liter|l)\\b"), " ")
        val tokens = cleaned.split(' ')
            .filter { it.isNotBlank() && it !in itemUnitNoiseWords }
            .flatMap { token ->
                val expanded = retailAbbreviations[token] ?: token
                expanded.split(' ')
            }
            .filter { it.isNotBlank() && it !in itemUnitNoiseWords }
        return tokens.joinToString(" ").ifBlank { normalizeEntityName(raw) }
    }

    /**
     * Menghasilkan daftar kata kunci ringkas dari nama pemasok hasil scan AI
     * untuk pencarian ke database lokal dan endpoint server (`/api/master/suppliers?q=`).
     */
    fun buildSupplierSearchKeywords(raw: String, maxKeywords: Int = 2): List<String> {
        val core = normalizeSupplierCoreName(raw)
        if (core.isBlank()) return emptyList()
        val keywords = linkedSetOf<String>()
        keywords.add(core)
        val longestToken = core.split(' ')
            .filter { it.length >= 3 }
            .maxByOrNull { it.length }
        if (longestToken != null && longestToken != core) {
            keywords.add(longestToken)
        }
        return keywords.take(maxKeywords)
    }

    /**
     * Menghasilkan kata kunci pencarian produk dari teks struk AI (mis.
     * "INDOMIE GORENG SPC 85GR" -> ["indomie goreng spc", "indomie goreng", "indomie"]).
     */
    fun buildItemSearchKeywords(raw: String, maxKeywords: Int = 2): List<String> {
        val core = normalizeItemCoreName(raw)
        if (core.isBlank()) return emptyList()
        val tokens = core.split(' ').filter { it.length >= 2 }
        val keywords = linkedSetOf<String>()
        if (tokens.size >= 2) {
            keywords.add(tokens.take(2).joinToString(" "))
        } else {
            keywords.add(core)
        }
        val primary = tokens.maxByOrNull { it.length }
        if (primary != null && primary.length >= 3) {
            keywords.add(primary)
        }
        return keywords.take(maxKeywords)
    }

    fun matchSupplier(
        rawSupplierName: String,
        suppliers: List<SupplierEntity>
    ): SupplierMatchResult {
        val normInput = normalizeEntityName(rawSupplierName)
        if (normInput.isBlank() || suppliers.isEmpty()) {
            return SupplierMatchResult(status = MatchStatus.NEW)
        }
        val coreInput = normalizeSupplierCoreName(rawSupplierName)

        // 1. Exact code atau exact normalized name / core name
        val exactMatches = suppliers.filter { s ->
            val normS = normalizeEntityName(s.name)
            val coreS = normalizeSupplierCoreName(s.name)
            s.id.equals(rawSupplierName.trim(), ignoreCase = true) ||
                normS == normInput ||
                (coreInput.isNotBlank() && coreS == coreInput)
        }
        if (exactMatches.size == 1) {
            return SupplierMatchResult(
                status = MatchStatus.MATCHED,
                matchedSupplier = exactMatches.first(),
                candidates = exactMatches,
                reason = "Cocok nama"
            )
        }
        if (exactMatches.size > 1) {
            return SupplierMatchResult(
                status = MatchStatus.AMBIGUOUS,
                matchedSupplier = exactMatches.first(),
                candidates = exactMatches.take(6),
                reason = "Ada beberapa pemasok mirip"
            )
        }

        // 2. Token similarity & substring overlap
        val inputTokens = coreInput.split(' ').filter { it.length >= 2 }.toSet()
        val scored = suppliers.mapNotNull { s ->
            val coreS = normalizeSupplierCoreName(s.name)
            if (coreS.isBlank()) return@mapNotNull null
            val sTokens = coreS.split(' ').filter { it.length >= 2 }.toSet()
            val jaccard = tokenJaccard(inputTokens, sTokens)
            val containsBoost = when {
                coreInput.length >= 4 && (coreS.contains(coreInput) || coreInput.contains(coreS)) -> 0.35
                else -> 0.0
            }
            val score = (jaccard + containsBoost).coerceAtMost(1.0)
            if (score >= 0.45) s to score else null
        }.sortedByDescending { it.second }

        if (scored.isEmpty()) {
            return SupplierMatchResult(status = MatchStatus.NEW, reason = "Pemasok baru")
        }
        val top = scored.first()
        val secondScore = scored.getOrNull(1)?.second ?: 0.0
        return if (top.second >= 0.80 && (top.second - secondScore) >= 0.15) {
            SupplierMatchResult(
                status = MatchStatus.MATCHED,
                matchedSupplier = top.first,
                candidates = scored.take(5).map { it.first },
                reason = "Cocok nama"
            )
        } else {
            SupplierMatchResult(
                status = MatchStatus.AMBIGUOUS,
                matchedSupplier = top.first,
                candidates = scored.take(5).map { it.first },
                reason = "Perlu dicek"
            )
        }
    }

    fun matchItem(
        rawItemName: String,
        catalogItems: List<MasterItemEntity>,
        cleanNameHint: String = "",
        barcodeHint: String = "",
        unitHint: String = ""
    ): ItemMatchResult {
        val trimmed = rawItemName.trim()
        val cleanHint = cleanNameHint.trim()
        val cleanBarcode = barcodeHint.trim()
        val combinedNameForSize = "$trimmed $cleanHint"
        val normInput = normalizeEntityName(trimmed)
        val normHint = normalizeEntityName(cleanHint)
        if ((normInput.isBlank() && normHint.isBlank() && cleanBarcode.isBlank()) || catalogItems.isEmpty()) {
            return ItemMatchResult(status = MatchStatus.NEW, reason = "Barang baru")
        }
        val coreInput = normalizeItemCoreName(trimmed)
        val coreHint = normalizeItemCoreName(cleanHint)
        val inputSizes = extractSizeTokens(combinedNameForSize)

        // 1. Exact ID / SKU / Barcode / Alias / Normalized Name
        if (cleanBarcode.isNotBlank()) {
            val byBarcode = catalogItems.filter { item ->
                item.id.equals(cleanBarcode, ignoreCase = true) ||
                    (item.sku.isNotBlank() && item.sku.equals(cleanBarcode, ignoreCase = true)) ||
                    (item.factoryBarcode.isNotBlank() && item.factoryBarcode.equals(cleanBarcode, ignoreCase = true))
            }
            if (byBarcode.size == 1) {
                val cand = byBarcode.first()
                val conflict = conflictReasonBetween(combinedNameForSize, unitHint, cand)
                return if (conflict != null) {
                    ItemMatchResult(
                        status = MatchStatus.AMBIGUOUS,
                        matchedItem = cand,
                        candidates = byBarcode,
                        reason = conflict
                    )
                } else {
                    ItemMatchResult(
                        status = MatchStatus.MATCHED,
                        matchedItem = cand,
                        candidates = byBarcode,
                        reason = "Cocok barcode"
                    )
                }
            }
        }

        val exact = catalogItems.filter { item ->
            val itemNorm = normalizeEntityName(item.name)
            val itemCore = normalizeItemCoreName(item.name)
            val aliasNorm = normalizeEntityName(item.alias)
            item.id.equals(trimmed, ignoreCase = true) ||
                (item.sku.isNotBlank() && item.sku.equals(trimmed, ignoreCase = true)) ||
                (item.factoryBarcode.isNotBlank() && item.factoryBarcode.equals(trimmed, ignoreCase = true)) ||
                (normInput.isNotBlank() && itemNorm == normInput) ||
                (normHint.isNotBlank() && itemNorm == normHint) ||
                (aliasNorm.isNotBlank() && (aliasNorm == normInput || (normHint.isNotBlank() && aliasNorm == normHint))) ||
                (coreInput.isNotBlank() && itemCore == coreInput) ||
                (coreHint.isNotBlank() && itemCore == coreHint)
        }
        if (exact.size == 1) {
            val cand = exact.first()
            val conflict = conflictReasonBetween(combinedNameForSize, unitHint, cand)
            return if (conflict != null) {
                ItemMatchResult(
                    status = MatchStatus.AMBIGUOUS,
                    matchedItem = cand,
                    candidates = exact,
                    reason = conflict
                )
            } else {
                ItemMatchResult(
                    status = MatchStatus.MATCHED,
                    matchedItem = cand,
                    candidates = exact,
                    reason = "Cocok nama"
                )
            }
        }
        if (exact.size > 1) {
            return ItemMatchResult(
                status = MatchStatus.AMBIGUOUS,
                matchedItem = exact.first(),
                candidates = exact.take(6),
                reason = "Ada beberapa barang mirip"
            )
        }

        // 2. Fuzzy token similarity (gabungan rawName + cleanNameHint + bobot ukuran/gramasi)
        val inputTokens = (coreInput.split(' ') + coreHint.split(' '))
            .filter { it.length >= 2 }
            .toSet()
        val scored = catalogItems.mapNotNull { item ->
            val coreName = normalizeItemCoreName(item.name)
            val coreAlias = normalizeItemCoreName(item.alias)
            val candidateTokens = (coreName.split(' ') + coreAlias.split(' '))
                .filter { it.length >= 2 }
                .toSet()
            val jaccard = tokenJaccard(inputTokens, candidateTokens)
            val containsBoost = when {
                coreInput.length >= 4 && (coreName.contains(coreInput) || coreInput.contains(coreName)) -> 0.30
                coreHint.length >= 4 && (coreName.contains(coreHint) || coreHint.contains(coreName)) -> 0.28
                else -> 0.0
            }
            val itemSizes = extractSizeTokens("${item.name} ${item.alias}")
            val sizeConflict = hasSizeConflict(combinedNameForSize, "${item.name} ${item.alias}")
            val sizeDelta = when {
                sizeConflict -> -0.25
                inputSizes.isNotEmpty() && itemSizes.isNotEmpty() && inputSizes.intersect(itemSizes).isNotEmpty() -> 0.12
                inputSizes.isNotEmpty() && itemSizes.isNotEmpty() -> -0.15
                else -> 0.0
            }
            val score = (jaccard + containsBoost + sizeDelta).coerceIn(0.0, 1.0)
            if (score >= 0.40) item to score else null
        }.sortedByDescending { it.second }

        if (scored.isEmpty()) {
            return ItemMatchResult(status = MatchStatus.NEW, reason = "Barang baru")
        }

        val top = scored.first()
        val secondScore = scored.getOrNull(1)?.second ?: 0.0
        val conflict = conflictReasonBetween(combinedNameForSize, unitHint, top.first)
        return when {
            conflict != null -> ItemMatchResult(
                status = MatchStatus.AMBIGUOUS,
                matchedItem = top.first,
                candidates = scored.take(6).map { it.first },
                reason = conflict
            )
            top.second >= 0.82 && (top.second - secondScore) >= 0.15 -> ItemMatchResult(
                status = MatchStatus.MATCHED,
                matchedItem = top.first,
                candidates = scored.take(6).map { it.first },
                reason = "Cocok nama"
            )
            else -> ItemMatchResult(
                status = MatchStatus.AMBIGUOUS,
                matchedItem = top.first,
                candidates = scored.take(6).map { it.first },
                reason = "Perlu dicek"
            )
        }
    }

    private fun tokenJaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return if (union <= 0.0) 0.0 else intersection / union
    }
}
