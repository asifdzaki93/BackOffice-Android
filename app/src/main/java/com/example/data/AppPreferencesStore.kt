package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.ai.DEFAULT_SUMOPOD_BASE_URL
import com.example.data.ai.DEFAULT_SUMOPOD_MODEL
import com.example.data.ai.SumopodReceiptParserClient
import com.example.data.ai.resolveEffectiveSumopodApiKey
import com.example.data.ai.resolveEffectiveTavilyApiKey
import com.example.data.api.AuthSession
import com.example.data.api.KasirApiClient
import com.example.ui.theme.BackdropSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "backoffice_prefs")

private const val LEGACY_PLACEHOLDER_URL = "https://api.kasir-toko.local/v2"
const val DEFAULT_KASIR_SERVER_URL = "https://kasir.sarungtambalan.my.id"

enum class StockOpnameMode(val label: String, val subtitle: String) {
    OPEN("Mode Terbuka", "Lihat stok sistem saat menghitung"),
    BLIND("Hitung Buta", "Sembunyikan stok sistem agar hitungan lebih teliti")
}

data class AppPreferences(
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val language: AppLanguageOption = AppLanguageOption.INDONESIA,
    val isHighContrast: Boolean = false,
    val surfaceMode: BackdropSurface = BackdropSurface.MICA,
    val serverUrl: String = DEFAULT_KASIR_SERVER_URL,
    val authToken: String = "",
    val authUsrId: String = "",
    val authDisplayName: String = "Admin",
    val authRole: String = "Administrator",
    val lastSyncLabel: String = "Belum sinkron",
    val printerSettings: PrinterLabelSettings = PrinterLabelSettings(),
    val loyaltySettings: LoyaltySettings = LoyaltySettings(),
    val masterLookupsJson: String = "",
    val allowedMenuIds: Set<String> = emptySet(),
    val stockOpnameDraftJson: String = "",
    val masterDraftJson: String = "",
    val purchaseDraftJson: String = "",
    val goodsReceiptDraftJson: String = "",
    val aiBaseUrl: String = DEFAULT_SUMOPOD_BASE_URL,
    val aiApiKey: String = "",
    val aiModel: String = DEFAULT_SUMOPOD_MODEL,
    val tavilyApiKey: String = "",
    val homeDashboardCacheJson: String = "",
    val stockOpnameMode: StockOpnameMode = StockOpnameMode.OPEN,
    val lastOpnameAccuracyPercent: Int? = null,
    val lastOpnameCountedCount: Int = 0
) {
    val isDarkMode: Boolean
        get() = themePreference == ThemePreference.DARK

    val labelSize: String
        get() = printerSettings.activeBarcodeSizeSummary

    val printerDpi: String
        get() = printerSettings.printerDpi

    val effectiveAiApiKey: String
        get() = resolveEffectiveSumopodApiKey(aiApiKey, BuildConfig.SUMOPOD_API_KEY)

    val isAiApiKeyFromSecrets: Boolean
        get() = aiApiKey.isBlank() && effectiveAiApiKey.isNotEmpty()

    val effectiveTavilyApiKey: String
        get() = resolveEffectiveTavilyApiKey(tavilyApiKey, BuildConfig.TAVILY_API_KEY)

    val isTavilyKeyFromSecrets: Boolean
        get() = tavilyApiKey.isBlank() && effectiveTavilyApiKey.isNotEmpty()
}

class AppPreferencesStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val THEME_PREF = stringPreferencesKey("theme_preference")
        val LANGUAGE = stringPreferencesKey("app_language")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val SURFACE_MODE = stringPreferencesKey("surface_mode")
        val SERVER_URL = stringPreferencesKey("server_url")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val AUTH_USR_ID = stringPreferencesKey("auth_usr_id")
        val AUTH_DISPLAY_NAME = stringPreferencesKey("auth_display_name")
        val AUTH_ROLE = stringPreferencesKey("auth_role")
        val LAST_SYNC_LABEL = stringPreferencesKey("last_sync_label")
        val PRINTER_JSON = stringPreferencesKey("printer_settings_json")
        val LOYALTY_JSON = stringPreferencesKey("loyalty_settings_json")
        val MASTER_LOOKUPS_JSON = stringPreferencesKey("master_lookups_json")
        val ALLOWED_MENU_IDS = stringPreferencesKey("allowed_menu_ids")
        val STOCK_OPNAME_DRAFT_JSON = stringPreferencesKey("stock_opname_draft_json")
        val MASTER_DRAFT_JSON = stringPreferencesKey("master_draft_json")
        val PURCHASE_DRAFT_JSON = stringPreferencesKey("purchase_draft_json")
        val GOODS_RECEIPT_DRAFT_JSON = stringPreferencesKey("goods_receipt_draft_json")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val TAVILY_API_KEY = stringPreferencesKey("tavily_api_key")
        val HOME_DASHBOARD_CACHE_JSON = stringPreferencesKey("home_dashboard_cache_json")
        val STOCK_OPNAME_MODE = stringPreferencesKey("stock_opname_mode")
        val LAST_OPNAME_ACCURACY_PCT = stringPreferencesKey("last_opname_accuracy_pct")
        val LAST_OPNAME_COUNTED_COUNT = stringPreferencesKey("last_opname_counted_count")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val surfaceStr = prefs[Keys.SURFACE_MODE] ?: BackdropSurface.MICA.name
        val themeStr = prefs[Keys.THEME_PREF]
        val themePref = when (themeStr) {
            ThemePreference.SYSTEM.name -> ThemePreference.SYSTEM
            ThemePreference.DARK.name -> ThemePreference.DARK
            ThemePreference.LIGHT.name -> ThemePreference.LIGHT
            else -> if (prefs[Keys.DARK_MODE] == true) ThemePreference.DARK else ThemePreference.LIGHT
        }
        val langStr = prefs[Keys.LANGUAGE] ?: AppLanguageOption.INDONESIA.code
        val language = AppLanguageOption.entries.firstOrNull { it.code == langStr } ?: AppLanguageOption.INDONESIA
        val rawUrl = prefs[Keys.SERVER_URL]
        val effectiveUrl = when {
            rawUrl.isNullOrBlank() || rawUrl == LEGACY_PLACEHOLDER_URL -> DEFAULT_KASIR_SERVER_URL
            else -> KasirApiClient.normalizeBaseUrl(rawUrl)?.removeSuffix("/") ?: DEFAULT_KASIR_SERVER_URL
        }

        AppPreferences(
            themePreference = themePref,
            language = language,
            isHighContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
            surfaceMode = if (surfaceStr == BackdropSurface.ACRYLIC.name) {
                BackdropSurface.ACRYLIC
            } else {
                BackdropSurface.MICA
            },
            serverUrl = effectiveUrl,
            authToken = prefs[Keys.AUTH_TOKEN] ?: "",
            authUsrId = prefs[Keys.AUTH_USR_ID] ?: "",
            authDisplayName = prefs[Keys.AUTH_DISPLAY_NAME] ?: "Admin",
            authRole = prefs[Keys.AUTH_ROLE] ?: "Administrator",
            lastSyncLabel = prefs[Keys.LAST_SYNC_LABEL] ?: "Belum sinkron",
            printerSettings = decodePrinterSettings(prefs[Keys.PRINTER_JSON]),
            loyaltySettings = decodeLoyaltySettings(prefs[Keys.LOYALTY_JSON]),
            masterLookupsJson = prefs[Keys.MASTER_LOOKUPS_JSON] ?: "",
            allowedMenuIds = (prefs[Keys.ALLOWED_MENU_IDS] ?: "")
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
                .toSet(),
            stockOpnameDraftJson = prefs[Keys.STOCK_OPNAME_DRAFT_JSON] ?: "",
            masterDraftJson = prefs[Keys.MASTER_DRAFT_JSON] ?: "",
            purchaseDraftJson = prefs[Keys.PURCHASE_DRAFT_JSON] ?: "",
            goodsReceiptDraftJson = prefs[Keys.GOODS_RECEIPT_DRAFT_JSON] ?: "",
            aiBaseUrl = SumopodReceiptParserClient.normalizeBaseUrl(prefs[Keys.AI_BASE_URL] ?: DEFAULT_SUMOPOD_BASE_URL)
                ?: DEFAULT_SUMOPOD_BASE_URL,
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiModel = (prefs[Keys.AI_MODEL] ?: DEFAULT_SUMOPOD_MODEL).ifBlank { DEFAULT_SUMOPOD_MODEL },
            tavilyApiKey = prefs[Keys.TAVILY_API_KEY] ?: "",
            homeDashboardCacheJson = prefs[Keys.HOME_DASHBOARD_CACHE_JSON] ?: "",
            stockOpnameMode = StockOpnameMode.entries.firstOrNull {
                it.name == prefs[Keys.STOCK_OPNAME_MODE]
            } ?: StockOpnameMode.OPEN,
            lastOpnameAccuracyPercent = prefs[Keys.LAST_OPNAME_ACCURACY_PCT]?.toIntOrNull()?.coerceIn(0, 100),
            lastOpnameCountedCount = prefs[Keys.LAST_OPNAME_COUNTED_COUNT]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        )
    }.flowOn(Dispatchers.Default)

    suspend fun setThemePreference(pref: ThemePreference) {
        context.dataStore.edit {
            it[Keys.THEME_PREF] = pref.name
            it[Keys.DARK_MODE] = pref == ThemePreference.DARK
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        setThemePreference(if (enabled) ThemePreference.DARK else ThemePreference.LIGHT)
    }

    suspend fun setLanguage(language: AppLanguageOption) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setHighContrast(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
    }

    suspend fun setSurfaceMode(mode: BackdropSurface) {
        context.dataStore.edit { it[Keys.SURFACE_MODE] = mode.name }
    }

    suspend fun setServerUrl(url: String) {
        val clean = KasirApiClient.normalizeBaseUrl(url)?.removeSuffix("/") ?: url.trim()
        context.dataStore.edit { it[Keys.SERVER_URL] = clean }
    }

    suspend fun saveAuthSession(session: AuthSession) {
        context.dataStore.edit {
            it[Keys.AUTH_TOKEN] = session.token
            it[Keys.AUTH_USR_ID] = session.usrId
            it[Keys.AUTH_DISPLAY_NAME] = session.displayName
            it[Keys.AUTH_ROLE] = session.role
        }
    }

    suspend fun clearAuthSession() {
        context.dataStore.edit {
            it.remove(Keys.AUTH_TOKEN)
            it.remove(Keys.AUTH_USR_ID)
            it.remove(Keys.AUTH_DISPLAY_NAME)
            it.remove(Keys.AUTH_ROLE)
            it.remove(Keys.ALLOWED_MENU_IDS)
            it.remove(Keys.HOME_DASHBOARD_CACHE_JSON)
        }
    }

    suspend fun saveHomeDashboardCacheJson(rawJson: String) {
        context.dataStore.edit {
            if (rawJson.isBlank()) it.remove(Keys.HOME_DASHBOARD_CACHE_JSON)
            else it[Keys.HOME_DASHBOARD_CACHE_JSON] = rawJson
        }
    }

    suspend fun saveAllowedMenuIds(menuIds: Set<String>) {
        context.dataStore.edit {
            it[Keys.ALLOWED_MENU_IDS] = menuIds.map { m -> m.trim().uppercase() }
                .filter { m -> m.isNotEmpty() }
                .sorted()
                .joinToString(",")
        }
    }

    suspend fun saveStockOpnameDraftJson(rawJson: String) {
        context.dataStore.edit {
            if (rawJson.isBlank()) it.remove(Keys.STOCK_OPNAME_DRAFT_JSON)
            else it[Keys.STOCK_OPNAME_DRAFT_JSON] = rawJson
        }
    }

    suspend fun setStockOpnameMode(mode: StockOpnameMode) {
        context.dataStore.edit { it[Keys.STOCK_OPNAME_MODE] = mode.name }
    }

    suspend fun saveLastOpnameAccuracy(accuracyPercent: Int, countedCount: Int) {
        context.dataStore.edit {
            it[Keys.LAST_OPNAME_ACCURACY_PCT] = accuracyPercent.coerceIn(0, 100).toString()
            it[Keys.LAST_OPNAME_COUNTED_COUNT] = countedCount.coerceAtLeast(0).toString()
        }
    }

    suspend fun saveMasterDraftJson(rawJson: String) {
        context.dataStore.edit {
            if (rawJson.isBlank()) it.remove(Keys.MASTER_DRAFT_JSON)
            else it[Keys.MASTER_DRAFT_JSON] = rawJson
        }
    }

    suspend fun savePurchaseDraftJson(rawJson: String) {
        context.dataStore.edit {
            if (rawJson.isBlank()) it.remove(Keys.PURCHASE_DRAFT_JSON)
            else it[Keys.PURCHASE_DRAFT_JSON] = rawJson
        }
    }

    suspend fun saveGoodsReceiptDraftJson(rawJson: String) {
        context.dataStore.edit {
            if (rawJson.isBlank()) it.remove(Keys.GOODS_RECEIPT_DRAFT_JSON)
            else it[Keys.GOODS_RECEIPT_DRAFT_JSON] = rawJson
        }
    }

    suspend fun setLastSyncLabel(label: String) {
        context.dataStore.edit { it[Keys.LAST_SYNC_LABEL] = label }
    }

    suspend fun savePrinterSettings(settings: PrinterLabelSettings) {
        context.dataStore.edit { it[Keys.PRINTER_JSON] = encodePrinterSettings(settings) }
    }

    suspend fun saveLoyaltySettings(settings: LoyaltySettings) {
        context.dataStore.edit { it[Keys.LOYALTY_JSON] = encodeLoyaltySettings(settings) }
    }

    suspend fun saveMasterLookupsJson(rawJson: String) {
        context.dataStore.edit { it[Keys.MASTER_LOOKUPS_JSON] = rawJson }
    }

    suspend fun saveAiProviderConfig(
        baseUrl: String,
        apiKey: String,
        model: String,
        tavilyApiKey: String? = null
    ) {
        val cleanUrl = SumopodReceiptParserClient.normalizeBaseUrl(baseUrl) ?: DEFAULT_SUMOPOD_BASE_URL
        val cleanModel = model.trim().ifBlank { DEFAULT_SUMOPOD_MODEL }
        val cleanKey = apiKey.trim()
        context.dataStore.edit {
            it[Keys.AI_BASE_URL] = cleanUrl
            it[Keys.AI_MODEL] = cleanModel
            if (cleanKey.isEmpty()) it.remove(Keys.AI_API_KEY) else it[Keys.AI_API_KEY] = cleanKey
            if (tavilyApiKey != null) {
                val cleanTavily = tavilyApiKey.trim()
                if (cleanTavily.isEmpty()) it.remove(Keys.TAVILY_API_KEY) else it[Keys.TAVILY_API_KEY] = cleanTavily
            }
        }
    }

    private fun encodeProfile(p: BarcodeLabelProfile): JSONObject = JSONObject().apply {
        put("printerTarget", p.printerTarget)
        put("paperMode", p.paperMode)
        put("preset", p.preset)
        put("template", p.template)
        put("labelTopInfo", p.labelTopInfo)
        put("labelWidthMm", p.labelWidthMm.toDouble())
        put("labelHeightMm", p.labelHeightMm.toDouble())
        put("columns", p.columns)
        put("horizontalGapMm", p.horizontalGapMm.toDouble())
        put("verticalGapMm", p.verticalGapMm.toDouble())
        put("pageMarginLeftMm", p.pageMarginLeftMm.toDouble())
        put("pageMarginTopMm", p.pageMarginTopMm.toDouble())
        put("showStoreName", p.showStoreName)
        put("showName", p.showName)
        put("showPrice", p.showPrice)
        put("showUnit", p.showUnit)
        put("showPlu", p.showPlu)
        put("showRackCode", p.showRackCode)
        put("showWholesalePrice", p.showWholesalePrice)
        put("codeSource", p.codeSource)
    }

    private fun decodeProfile(obj: JSONObject?, fallback: BarcodeLabelProfile): BarcodeLabelProfile {
        if (obj == null) return fallback
        return BarcodeLabelProfile(
            printerTarget = obj.optString("printerTarget", fallback.printerTarget),
            paperMode = obj.optString("paperMode", fallback.paperMode),
            preset = obj.optString("preset", fallback.preset),
            template = obj.optString("template", fallback.template),
            labelTopInfo = obj.optString("labelTopInfo", fallback.labelTopInfo),
            labelWidthMm = obj.optDouble("labelWidthMm", fallback.labelWidthMm.toDouble()).toFloat().coerceIn(15f, 210f),
            labelHeightMm = obj.optDouble("labelHeightMm", fallback.labelHeightMm.toDouble()).toFloat().coerceIn(10f, 297f),
            columns = obj.optInt("columns", fallback.columns).coerceIn(1, 6),
            horizontalGapMm = obj.optDouble("horizontalGapMm", fallback.horizontalGapMm.toDouble()).toFloat().coerceIn(0f, 20f),
            verticalGapMm = obj.optDouble("verticalGapMm", fallback.verticalGapMm.toDouble()).toFloat().coerceIn(0f, 20f),
            pageMarginLeftMm = obj.optDouble("pageMarginLeftMm", fallback.pageMarginLeftMm.toDouble()).toFloat().coerceIn(0f, 30f),
            pageMarginTopMm = obj.optDouble("pageMarginTopMm", fallback.pageMarginTopMm.toDouble()).toFloat().coerceIn(0f, 30f),
            showStoreName = obj.optBoolean("showStoreName", fallback.showStoreName),
            showName = obj.optBoolean("showName", fallback.showName),
            showPrice = obj.optBoolean("showPrice", fallback.showPrice),
            showUnit = obj.optBoolean("showUnit", fallback.showUnit),
            showPlu = obj.optBoolean("showPlu", fallback.showPlu),
            showRackCode = obj.optBoolean("showRackCode", fallback.showRackCode),
            showWholesalePrice = obj.optBoolean("showWholesalePrice", fallback.showWholesalePrice),
            codeSource = obj.optString("codeSource", fallback.codeSource)
        )
    }

    private fun encodePrinterSettings(s: PrinterLabelSettings): String = JSONObject().apply {
        put("storeName", s.storeName)
        put("printerDpi", s.printerDpi)
        put("priceTagProfile", encodeProfile(s.priceTagProfile))
        put("barcodeLabelProfile", encodeProfile(s.barcodeLabelProfile))
    }.toString()

    private fun decodePrinterSettings(raw: String?): PrinterLabelSettings {
        if (raw.isNullOrBlank()) return PrinterLabelSettings()
        return runCatching {
            val obj = JSONObject(raw)
            PrinterLabelSettings(
                storeName = obj.optString("storeName", ""),
                printerDpi = obj.optString("printerDpi", "203 DPI"),
                priceTagProfile = decodeProfile(obj.optJSONObject("priceTagProfile"), SettingsCatalog.defaultPriceTagProfile()),
                barcodeLabelProfile = decodeProfile(obj.optJSONObject("barcodeLabelProfile"), SettingsCatalog.defaultBarcodeLabelProfile())
            )
        }.getOrDefault(PrinterLabelSettings())
    }

    private fun encodeLoyaltySettings(l: LoyaltySettings): String = JSONObject().apply {
        put("poinDariTotalJual", l.poinDariTotalJual)
        put("operatorPoin", l.operatorPoin)
        put("nominalPoin", l.nominalPoin)
        put("poinBonus", l.poinBonus)
        put("nilaiPoin", l.nilaiPoin)
        put("minBeliVoucher", l.minBeliVoucher)
        put("promoVcrAktif", l.promoVcrAktif)
        put("promoVcrMinTrans", l.promoVcrMinTrans)
        put("promoVcrNominal", l.promoVcrNominal)
        put("promoVcrMasa", l.promoVcrMasa)
        put("hadiahMember", l.hadiahMember)
        put("aktifLevel", l.aktifLevel)
        put("hrgLevelDgnPersen", l.hrgLevelDgnPersen)
        put("aktifPromo", l.aktifPromo)
        put("ijinUserUpdateDiskon", l.ijinUserUpdateDiskon)
    }.toString()

    private fun decodeLoyaltySettings(raw: String?): LoyaltySettings {
        if (raw.isNullOrBlank()) return LoyaltySettings()
        val d = LoyaltySettings()
        return runCatching {
            val obj = JSONObject(raw)
            LoyaltySettings(
                poinDariTotalJual = obj.optBoolean("poinDariTotalJual", d.poinDariTotalJual),
                operatorPoin = obj.optString("operatorPoin", d.operatorPoin).ifBlank { ">=" },
                nominalPoin = obj.optLong("nominalPoin", d.nominalPoin).coerceAtLeast(0L),
                poinBonus = obj.optInt("poinBonus", d.poinBonus).coerceAtLeast(0),
                nilaiPoin = obj.optLong("nilaiPoin", d.nilaiPoin).coerceAtLeast(0L),
                minBeliVoucher = obj.optLong("minBeliVoucher", d.minBeliVoucher).coerceAtLeast(0L),
                promoVcrAktif = obj.optBoolean("promoVcrAktif", d.promoVcrAktif),
                promoVcrMinTrans = obj.optLong("promoVcrMinTrans", d.promoVcrMinTrans).coerceAtLeast(0L),
                promoVcrNominal = obj.optLong("promoVcrNominal", d.promoVcrNominal).coerceAtLeast(0L),
                promoVcrMasa = obj.optInt("promoVcrMasa", d.promoVcrMasa).coerceAtLeast(1),
                hadiahMember = obj.optBoolean("hadiahMember", d.hadiahMember),
                aktifLevel = obj.optBoolean("aktifLevel", d.aktifLevel),
                hrgLevelDgnPersen = obj.optBoolean("hrgLevelDgnPersen", d.hrgLevelDgnPersen),
                aktifPromo = obj.optBoolean("aktifPromo", d.aktifPromo),
                ijinUserUpdateDiskon = obj.optBoolean("ijinUserUpdateDiskon", d.ijinUserUpdateDiskon)
            )
        }.getOrDefault(d)
    }
}
