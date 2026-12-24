package com.example.data.ai

const val DEFAULT_SUMOPOD_BASE_URL = "https://ai.sumopod.com"
const val DEFAULT_SUMOPOD_MODEL = "gpt-4o-mini"
const val SUMOPOD_API_KEY_PLACEHOLDER = "MY_SUMOPOD_API_KEY"

fun resolveEffectiveSumopodApiKey(
    overrideKey: String,
    secretKey: String = ""
): String {
    val cleanOverride = overrideKey.trim()
    if (cleanOverride.isNotEmpty() && cleanOverride != SUMOPOD_API_KEY_PLACEHOLDER) {
        return cleanOverride
    }
    val cleanSecret = secretKey.trim()
    return if (
        cleanSecret.isEmpty() ||
        cleanSecret == SUMOPOD_API_KEY_PLACEHOLDER ||
        cleanSecret.equals("null", ignoreCase = true)
    ) {
        ""
    } else {
        cleanSecret
    }
}

data class AiProviderConfig(
    val baseUrl: String = DEFAULT_SUMOPOD_BASE_URL,
    val apiKey: String = "",
    val model: String = DEFAULT_SUMOPOD_MODEL
) {
    val isConfigured: Boolean
        get() = apiKey.trim().isNotEmpty()
}

/**
 * Referensi master database nyata yang disuntikkan ke prompt AI agar AI memilih
 * kode Divisi, Kelompok (sesuai parent Divisi), Satuan, Rak, dan Pemasok yang 100% valid di server.
 */
data class AiReferenceGroup(
    val code: String,
    val name: String,
    val divisionCode: String = ""
)

data class AiReferenceContext(
    val divisions: List<Pair<String, String>> = emptyList(),
    val groups: List<AiReferenceGroup> = emptyList(),
    val units: List<Pair<String, String>> = emptyList(),
    val racks: List<Pair<String, String>> = emptyList(),
    val suppliers: List<Pair<String, String>> = emptyList(),
    val itemTypes: List<String> = emptyList()
) {
    val hasReferences: Boolean
        get() = divisions.isNotEmpty() || groups.isNotEmpty() || units.isNotEmpty() ||
            racks.isNotEmpty() || suppliers.isNotEmpty()

    companion object {
        val EMPTY = AiReferenceContext()
    }
}

data class AiCandidateOption(
    val code: String,
    val name: String,
    val sku: String = "",
    val unit: String = "",
    val division: String = "",
    val lastCost: Long = 0L,
    val sellPrice: Long = 0L
)

data class AiAmbiguousLineQuery(
    val lineIndex: Int,
    val rawName: String,
    val cleanName: String,
    val unit: String,
    val unitPrice: Long?,
    val candidates: List<AiCandidateOption>
)

data class AiCatalogMatchDecision(
    val lineIndex: Int,
    val matchedCode: String?,
    val confidence: Double,
    val reason: String = ""
)

data class ParsedReceiptHeader(
    val supplierName: String = "",
    val matchedSupplierCode: String = "",
    val invoiceNumber: String = "",
    val invoiceDateIso: String = "",
    val subtotal: Long? = null,
    val discount: Long? = null,
    val tax: Long? = null,
    val total: Long? = null,
    val confidence: Double = 0.0
)

data class ParsedReceiptItem(
    val rawName: String,
    val qty: Double = 1.0,
    val unit: String = "",
    val unitPrice: Long? = null,
    val lineTotal: Long? = null,
    val confidence: Double = 0.0,
    val cleanName: String = "",
    val alias: String = "",
    val barcode: String = "",
    val divisionCode: String = "",
    val groupCode: String = "",
    val rackCode: String = "",
    val searchKeywords: List<String> = emptyList(),
    val suggestedMarginPct: Double? = null
) {
    val effectiveName: String
        get() = cleanName.trim().ifBlank { rawName.trim() }

    val resolvedUnitPrice: Long?
        get() = when {
            unitPrice != null && unitPrice >= 0L -> unitPrice
            lineTotal != null && lineTotal >= 0L && qty > 0.0 -> (lineTotal / qty).toLong()
            else -> null
        }

    val resolvedLineTotal: Long?
        get() = when {
            lineTotal != null && lineTotal >= 0L -> lineTotal
            unitPrice != null && unitPrice >= 0L && qty > 0.0 -> (unitPrice * qty).toLong()
            else -> null
        }
}

data class ParsedReceiptResult(
    val header: ParsedReceiptHeader,
    val items: List<ParsedReceiptItem>,
    val warnings: List<String> = emptyList()
)

sealed class ReceiptParseOutcome {
    data class Success(val result: ParsedReceiptResult) : ReceiptParseOutcome()
    data class MissingApiKey(val message: String) : ReceiptParseOutcome()
    data class InvalidJson(val message: String, val rawSnippet: String = "") : ReceiptParseOutcome()
    data class NetworkOrTimeoutError(val message: String, val isTimeout: Boolean = false) : ReceiptParseOutcome()
}

data class SumopodBalanceInfo(
    val spend: Double,
    val maxBudget: Double,
    val remaining: Double,
    val email: String = ""
)
