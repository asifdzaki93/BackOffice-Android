package com.example.data.ai

const val DEFAULT_SUMOPOD_BASE_URL = "https://ai.sumopod.com"
const val DEFAULT_SUMOPOD_MODEL = "gpt-4o-mini"
const val SUMOPOD_API_KEY_PLACEHOLDER = "MY_SUMOPOD_API_KEY"
const val TAVILY_API_KEY_PLACEHOLDER = "MY_TAVILY_API_KEY"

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

fun resolveEffectiveTavilyApiKey(
    overrideKey: String,
    secretKey: String = ""
): String {
    val cleanOverride = overrideKey.trim()
    if (cleanOverride.isNotEmpty() && cleanOverride != TAVILY_API_KEY_PLACEHOLDER) {
        return cleanOverride
    }
    val cleanSecret = secretKey.trim()
    return if (
        cleanSecret.isEmpty() ||
        cleanSecret == TAVILY_API_KEY_PLACEHOLDER ||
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
    val model: String = DEFAULT_SUMOPOD_MODEL,
    val tavilyApiKey: String = ""
) {
    val isConfigured: Boolean
        get() = apiKey.trim().isNotEmpty()

    val isWebSearchEnabled: Boolean
        get() = tavilyApiKey.trim().isNotEmpty()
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

enum class ReceiptPageStatus(val label: String) {
    PENDING("Menunggu"),
    SCANNING("Membaca"),
    DONE("Selesai"),
    FAILED("Gagal")
}

data class ReceiptPageEntry(
    val pageIndex: Int,
    val uriString: String,
    val status: ReceiptPageStatus = ReceiptPageStatus.PENDING,
    val errorMsg: String = "",
    val itemCount: Int = 0
)

data class DuplicateInvoiceAlert(
    val poNumber: String,
    val dateIso: String,
    val supplierName: String,
    val total: Long,
    val reason: String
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
    val suggestedMarginPct: Double? = null,
    val isBonusFree: Boolean = false,
    val lineDiscount: Long = 0L,
    val lineMathMismatch: Boolean = false,
    val lineWarnings: List<String> = emptyList(),
    val pageIndex: Int = 0
) {
    val effectiveName: String
        get() = cleanName.trim().ifBlank { rawName.trim() }

    val resolvedUnitPrice: Long?
        get() = when {
            isBonusFree -> 0L
            unitPrice != null && unitPrice >= 0L -> unitPrice
            lineTotal != null && lineTotal >= 0L && qty > 0.0 -> ((lineTotal + lineDiscount.coerceAtLeast(0L)) / qty).toLong()
            else -> null
        }

    val resolvedLineTotal: Long?
        get() = when {
            isBonusFree -> 0L
            lineTotal != null && lineTotal >= 0L -> lineTotal
            unitPrice != null && unitPrice >= 0L && qty > 0.0 ->
                ((unitPrice * qty).toLong() - lineDiscount.coerceAtLeast(0L)).coerceAtLeast(0L)
            else -> null
        }
}

data class ParsedReceiptResult(
    val header: ParsedReceiptHeader,
    val items: List<ParsedReceiptItem>,
    val warnings: List<String> = emptyList(),
    val isTruncated: Boolean = false,
    val pageIndex: Int = 0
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
