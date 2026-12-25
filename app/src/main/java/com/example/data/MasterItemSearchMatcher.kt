package com.example.data

/**
 * Pencocokan pencarian dan barcode terpadu untuk katalog [MasterItemEntity]:
 * mendukung PLU ([MasterItemEntity.id]), barcode utama ([MasterItemEntity.sku]),
 * barcode pabrik/kedua/satuan ([MasterItemEntity.factoryBarcode]), alias, nama multi-kata,
 * penghapusan spasi/strip, dan normalisasi nol di depan (UPC-A 12 <-> EAN-13 13).
 */
object MasterItemSearchMatcher {

    fun normalizeBarcodeKey(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (!ch.isWhitespace() && ch != '-') {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun stripLeadingZerosIfNumeric(normalized: String, minLength: Int = 6): String? {
        if (normalized.length < minLength) return null
        for (ch in normalized) {
            if (!ch.isDigit()) return null
        }
        return normalized.trimStart('0').ifEmpty { "0" }
    }

    fun barcodeMatchesExact(candidate: String, query: String): Boolean {
        val normCandidate = normalizeBarcodeKey(candidate)
        val normQuery = normalizeBarcodeKey(query)
        if (normCandidate.isEmpty() || normQuery.isEmpty()) return false
        if (normCandidate == normQuery) return true
        val cStripped = stripLeadingZerosIfNumeric(normCandidate)
        val qStripped = stripLeadingZerosIfNumeric(normQuery)
        return cStripped != null && qStripped != null && cStripped == qStripped
    }

    class CompiledQuery(rawQuery: String) {
        val trimmedLower: String = rawQuery.trim().lowercase()
        val isEmpty: Boolean = trimmedLower.isEmpty()
        val normalizedBarcode: String = normalizeBarcodeKey(rawQuery)
        val strippedNumericBarcode: String? = stripLeadingZerosIfNumeric(normalizedBarcode)
        val tokens: List<String> = if (isEmpty) emptyList() else {
            trimmedLower.split(Regex("\\s+")).filter { it.isNotEmpty() }
        }
        private val tokenNorms: List<String> = tokens.map { normalizeBarcodeKey(it) }
        private val tokenStrippedNumeric: List<String?> = tokenNorms.map {
            stripLeadingZerosIfNumeric(it, minLength = 4)
        }

        fun matches(item: MasterItemEntity, extraAliases: Set<String> = emptySet()): Boolean {
            if (isEmpty) return true
            if (matchesBarcodeExactInternal(item, extraAliases)) return true

            val nameLower = item.name.lowercase()
            val aliasLower = item.alias.lowercase()
            val idLower = item.id.lowercase()
            val skuLower = item.sku.lowercase()
            val factoryLower = item.factoryBarcode.lowercase()
            val rackLower = item.rack.lowercase()

            val idNorm = normalizeBarcodeKey(item.id)
            val skuNorm = normalizeBarcodeKey(item.sku)
            val factoryNorm = normalizeBarcodeKey(item.factoryBarcode)

            for (i in tokens.indices) {
                val tok = tokens[i]
                val tokNorm = tokenNorms[i]
                val tokStripped = tokenStrippedNumeric[i]

                val matchedPlain =
                    nameLower.contains(tok) ||
                        aliasLower.contains(tok) ||
                        idLower.contains(tok) ||
                        skuLower.contains(tok) ||
                        factoryLower.contains(tok) ||
                        rackLower.contains(tok)

                val matchedNorm = !matchedPlain && tokNorm.isNotEmpty() && (
                    idNorm.contains(tokNorm) ||
                        skuNorm.contains(tokNorm) ||
                        factoryNorm.contains(tokNorm) ||
                        extraAliases.any { it.contains(tokNorm) }
                    )

                val matchedNumeric = !matchedPlain && !matchedNorm && tokStripped != null && (
                    stripLeadingZerosIfNumeric(idNorm, minLength = 4)?.contains(tokStripped) == true ||
                        stripLeadingZerosIfNumeric(skuNorm, minLength = 4)?.contains(tokStripped) == true ||
                        stripLeadingZerosIfNumeric(factoryNorm, minLength = 4)?.contains(tokStripped) == true ||
                        extraAliases.any {
                            stripLeadingZerosIfNumeric(it, minLength = 4)?.contains(tokStripped) == true
                        }
                    )

                if (!matchedPlain && !matchedNorm && !matchedNumeric) {
                    return false
                }
            }
            return true
        }

        private fun matchesBarcodeExactInternal(
            item: MasterItemEntity,
            extraAliases: Set<String>
        ): Boolean {
            if (normalizedBarcode.isEmpty()) return false
            if (matchesSingleNorm(item.id) ||
                matchesSingleNorm(item.sku) ||
                matchesSingleNorm(item.factoryBarcode)
            ) {
                return true
            }
            for (aliasKey in extraAliases) {
                if (aliasKey == normalizedBarcode) return true
                if (strippedNumericBarcode != null) {
                    val aStripped = stripLeadingZerosIfNumeric(aliasKey)
                    if (aStripped != null && aStripped == strippedNumericBarcode) return true
                }
            }
            return false
        }

        private fun matchesSingleNorm(candidate: String): Boolean {
            val norm = normalizeBarcodeKey(candidate)
            if (norm.isEmpty()) return false
            if (norm == normalizedBarcode) return true
            if (strippedNumericBarcode != null) {
                val cStripped = stripLeadingZerosIfNumeric(norm)
                if (cStripped != null && cStripped == strippedNumericBarcode) return true
            }
            return false
        }
    }

    fun compile(rawQuery: String): CompiledQuery = CompiledQuery(rawQuery)
}

fun MasterItemEntity.matchesBarcodeExact(
    rawCode: String,
    extraAliases: Set<String> = emptySet()
): Boolean {
    val normCode = MasterItemSearchMatcher.normalizeBarcodeKey(rawCode)
    if (normCode.isEmpty()) return false
    if (MasterItemSearchMatcher.barcodeMatchesExact(id, rawCode) ||
        MasterItemSearchMatcher.barcodeMatchesExact(sku, rawCode) ||
        MasterItemSearchMatcher.barcodeMatchesExact(factoryBarcode, rawCode)
    ) {
        return true
    }
    return extraAliases.any { MasterItemSearchMatcher.barcodeMatchesExact(it, rawCode) }
}

fun MasterItemEntity.matchesSearchQuery(
    rawQuery: String,
    extraAliases: Set<String> = emptySet()
): Boolean = MasterItemSearchMatcher.compile(rawQuery).matches(this, extraAliases)

fun List<MasterItemEntity>.findByBarcodeOrCode(
    rawCode: String,
    aliasesByItemId: Map<String, Set<String>> = emptyMap()
): MasterItemEntity? {
    val norm = MasterItemSearchMatcher.normalizeBarcodeKey(rawCode)
    if (norm.isEmpty()) return null

    // 1. Prefer direct exact normalized match (PLU, sku, factoryBarcode, server alias)
    firstOrNull { item ->
        MasterItemSearchMatcher.normalizeBarcodeKey(item.sku) == norm ||
            MasterItemSearchMatcher.normalizeBarcodeKey(item.id) == norm ||
            MasterItemSearchMatcher.normalizeBarcodeKey(item.factoryBarcode) == norm ||
            aliasesByItemId[item.id]?.contains(norm) == true
    }?.let { return it }

    // 2. Fallback to leading-zero-normalized numeric barcode match (UPC-A 12 <-> EAN-13 13)
    val stripped = MasterItemSearchMatcher.stripLeadingZerosIfNumeric(norm)
    if (stripped != null) {
        firstOrNull { item ->
            item.matchesBarcodeExact(rawCode, aliasesByItemId[item.id].orEmpty())
        }?.let { return it }
    }

    return null
}
