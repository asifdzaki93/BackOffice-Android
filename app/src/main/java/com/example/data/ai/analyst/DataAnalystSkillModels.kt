package com.example.data.ai.analyst

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class AnalystTone {
    NEUTRAL,
    BRAND,
    POSITIVE,
    WARNING,
    DANGER
}

data class AnalystKpiMetric(
    val label: String,
    val value: String,
    val tone: AnalystTone = AnalystTone.NEUTRAL
)

data class AnalystTableRow(
    val cells: List<String>,
    val badgeTone: AnalystTone = AnalystTone.NEUTRAL
)

data class AnalystAuditMeta(
    val period: String,
    val activeFilters: String,
    val sampleSizeN: Int
)

data class AnalystSuggestedPoLine(
    val itemId: String,
    val itemName: String,
    val qty: Int,
    val unit: String = "pcs",
    val estimatedUnitCost: Long = 0L
)

data class SyncFreshnessMeta(
    val isOnline: Boolean,
    val lastSyncLabel: String,
    val generatedAtIso: String,
    val isStale: Boolean,
    val activeOpnameSessionId: String? = null
) {
    val contextSummaryLine: String
        get() = buildString {
            append("Sumber: Room DB")
            append(" • ")
            append(if (lastSyncLabel.isNotBlank()) "Sinkron $lastSyncLabel" else "Belum sinkron")
            append(" • ")
            append(if (isOnline) "Online" else "Offline")
            if (!activeOpnameSessionId.isNullOrBlank()) {
                append(" • Sesi #$activeOpnameSessionId")
            }
        }
}

data class AnalystContextFilter(
    val periodDays: Int = 30,
    val warehouse: String = "",
    val leadTimeDays: Int = 5
) {
    val summaryLabel: String
        get() = buildString {
            append("$periodDays hari")
            if (warehouse.isNotBlank()) append(" • Gudang: $warehouse") else append(" • Semua Gudang")
        }
}

data class UnitConversionEntry(
    val itemId: String,
    val nativeUnit: String,
    val baseUnit: String,
    val conversionFactor: Double?
) {
    val isMissing: Boolean
        get() = conversionFactor == null || conversionFactor <= 0.0
}

data class AnalystStructuredCard(
    val title: String,
    val modeLabel: String = "Aktif",
    val isOfflineFallback: Boolean = false,
    val isMutationRefused: Boolean = false,
    val dataQualityAlerts: List<String> = emptyList(),
    val kpis: List<AnalystKpiMetric> = emptyList(),
    val auditMeta: AnalystAuditMeta = AnalystAuditMeta(
        period = "30 hari terakhir",
        activeFilters = "Semua Gudang",
        sampleSizeN = 0
    ),
    val verifiedFacts: String = "",
    val estimatesAndProjections: String = "",
    val tableHeaders: List<String> = emptyList(),
    val tableRows: List<AnalystTableRow> = emptyList(),
    val recommendation: String = "",
    val suggestedPoSupplier: String = "",
    val suggestedPoLines: List<AnalystSuggestedPoLine> = emptyList(),
    val showOpnameAction: Boolean = false,
    val toolsUsed: List<String> = emptyList()
)

enum class AnalystChatRole {
    USER,
    ASSISTANT
}

data class AnalystChatMessage(
    val id: String,
    val role: AnalystChatRole,
    val text: String,
    val timestampLabel: String,
    val card: AnalystStructuredCard? = null
)

data class DataAnalystSkillManifest(
    val skillId: String,
    val displayName: String,
    val assistantName: String,
    val version: String,
    val readOnly: Boolean,
    val skillSelectorEnabled: Boolean,
    val capabilities: List<String>,
    val entityNames: List<String>,
    val toolNames: List<String>,
    val systemPromptCore: String,
    val rawToolsJson: JSONArray,
    val rawManifestJson: JSONObject
)

data class SkillValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val manifest: DataAnalystSkillManifest? = null
)

object DataAnalystSkillLoader {
    const val ASSET_PATH = "skills/data_analyst_pro.json"

    private val REQUIRED_ENTITIES = setOf(
        "products",
        "unit_conversions",
        "warehouses_and_racks",
        "suppliers",
        "opname_sessions",
        "opname_items",
        "purchase_orders",
        "po_items",
        "sales_orders",
        "sales_items",
        "sync_metadata"
    )

    private val REQUIRED_TOOLS = setOf(
        "get_sync_and_data_health",
        "query_inventory_and_units",
        "query_stock_opname_progress",
        "query_sales_and_margin",
        "query_purchasing_and_suppliers",
        "compute_abc_turnover_and_rop"
    )

    fun loadFromAssets(context: Context): SkillValidationResult {
        val raw = runCatching {
            context.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse { err ->
            return SkillValidationResult(
                isValid = false,
                errors = listOf("Gagal memuat $ASSET_PATH: ${err.message}")
            )
        }
        return parseAndValidate(raw)
    }

    fun parseAndValidate(rawJson: String): SkillValidationResult {
        val errors = mutableListOf<String>()
        val root = runCatching { JSONObject(rawJson) }.getOrElse { err ->
            return SkillValidationResult(false, listOf("JSON manifest tidak valid: ${err.message}"))
        }

        val skillId = root.optString("skill_id", "").trim()
        val displayName = root.optString("display_name", "Analis Data").trim()
        val assistantName = root.optString("assistant_name", "Asisten AI").trim()
        val version = root.optString("version", "").trim()
        val readOnly = root.optBoolean("read_only", false)
        val selectorEnabled = root.optBoolean("skill_selector_enabled", true)
        val systemPrompt = root.optString("system_prompt_core", "").trim()

        if (skillId != "data_analyst_pro") errors += "skill_id wajib bernilai 'data_analyst_pro'."
        if (version.isBlank()) errors += "version wajib diisi."
        if (!readOnly) errors += "read_only wajib bernilai true."
        if (selectorEnabled) errors += "skill_selector_enabled wajib bernilai false (satu skill tunggal)."
        if (systemPrompt.length < 80) errors += "system_prompt_core terlalu pendek atau kosong."

        val capArr = root.optJSONArray("capabilities") ?: JSONArray()
        val capabilities = (0 until capArr.length()).mapNotNull { capArr.optString(it).takeIf { s -> s.isNotBlank() } }
        if (capabilities.size < 8) errors += "capabilities belum mencakup seluruh kapabilitas analis data."

        val scopeObj = root.optJSONObject("data_scope")
        val directMutProhibited = scopeObj?.optBoolean("direct_mutation_prohibited", false) == true
        if (!directMutProhibited) errors += "data_scope.direct_mutation_prohibited wajib bernilai true."

        val entArr = scopeObj?.optJSONArray("entities") ?: JSONArray()
        val entityNames = (0 until entArr.length()).mapNotNull {
            entArr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() }
        }
        val missingEntities = REQUIRED_ENTITIES - entityNames.toSet()
        if (missingEntities.isNotEmpty()) {
            errors += "Entitas data_scope belum lengkap: ${missingEntities.joinToString(", ")}"
        }

        val toolsArr = root.optJSONArray("read_only_tools") ?: JSONArray()
        val toolNames = (0 until toolsArr.length()).mapNotNull {
            toolsArr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() }
        }
        val missingTools = REQUIRED_TOOLS - toolNames.toSet()
        if (missingTools.isNotEmpty()) {
            errors += "Definisi read_only_tools belum lengkap: ${missingTools.joinToString(", ")}"
        }

        val responseContract = root.optJSONObject("response_contract")
        if (responseContract == null || responseContract.optJSONArray("required") == null) {
            errors += "response_contract wajib menyediakan daftar required fields."
        }

        if (errors.isNotEmpty()) {
            return SkillValidationResult(isValid = false, errors = errors)
        }

        return SkillValidationResult(
            isValid = true,
            errors = emptyList(),
            manifest = DataAnalystSkillManifest(
                skillId = skillId,
                displayName = displayName,
                assistantName = assistantName,
                version = version,
                readOnly = readOnly,
                skillSelectorEnabled = selectorEnabled,
                capabilities = capabilities,
                entityNames = entityNames,
                toolNames = toolNames,
                systemPromptCore = systemPrompt,
                rawToolsJson = toolsArr,
                rawManifestJson = root
            )
        )
    }
}
