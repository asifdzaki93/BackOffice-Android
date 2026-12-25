package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AndroidPrinterTarget
import com.example.data.AppLanguageOption
import com.example.data.AppPreferences
import com.example.data.LabelPdfExporter
import com.example.data.LoyaltySettings
import com.example.data.PrinterLabelSettings
import com.example.data.ReportExporter
import com.example.data.SettingsCatalog
import com.example.data.StockOpnameMode
import com.example.data.ThemePreference
import com.example.data.ai.DEFAULT_SUMOPOD_BASE_URL
import com.example.data.ai.DEFAULT_SUMOPOD_MODEL
import com.example.data.ai.SumopodBalanceInfo
import com.example.data.ai.SumopodReceiptParserClient
import com.example.data.formatMm
import kotlinx.coroutines.launch
import com.example.ui.components.DimensionGridEditor
import com.example.ui.components.ElementToggleGrid
import com.example.ui.components.ElementToggleSpec
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentLogoBadge
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.FluentToggleSwitch
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.LiveBarcodeLabelPreview
import com.example.ui.components.LivePriceTagPreview
import com.example.ui.components.SettingsAccordionCard
import com.example.ui.components.SettingsMiniTabBar
import com.example.ui.components.SettingsRowTile
import com.example.ui.components.SettingsTab
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BackdropSurface
import com.example.ui.theme.FluentTheme
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    initialTabIndex: Int = 0,
    onConsumedInitialTab: () -> Unit = {},
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (AppLanguageOption) -> Unit,
    onToggleHighContrast: () -> Unit,
    onSelectSurface: (BackdropSurface) -> Unit,
    onSelectOpnameMode: (StockOpnameMode) -> Unit = {},
    onSaveServerUrl: (String) -> Unit,
    onSaveAiConfig: (baseUrl: String, apiKey: String, model: String) -> Unit = { _, _, _ -> },
    onSaveTavilyApiKey: (String) -> Unit = {},
    onCheckSumopodBalance: (suspend (baseUrl: String, apiKey: String, model: String) -> Result<SumopodBalanceInfo>)? = null,
    onSavePrinterSettings: (PrinterLabelSettings) -> Unit,
    onSaveLoyaltySettings: (LoyaltySettings) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var activeTab by rememberSaveable {
        mutableStateOf(SettingsTab.entries.getOrNull(initialTabIndex) ?: SettingsTab.APPEARANCE)
    }
    androidx.compose.runtime.LaunchedEffect(initialTabIndex) {
        if (initialTabIndex > 0) {
            SettingsTab.entries.getOrNull(initialTabIndex)?.let { activeTab = it }
            onConsumedInitialTab()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            SettingsMiniTabBar(
                selectedTab = activeTab,
                onSelect = { activeTab = it }
            )
        }

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "settings_tab_content",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                SettingsTab.APPEARANCE -> AppearanceSettingsTab(
                    prefs = prefs,
                    onSelectTheme = onSelectTheme,
                    onSelectLanguage = onSelectLanguage,
                    onToggleHighContrast = onToggleHighContrast,
                    onSelectSurface = onSelectSurface,
                    onSelectOpnameMode = onSelectOpnameMode,
                    onSaveServerUrl = onSaveServerUrl,
                    onSaveAiConfig = onSaveAiConfig,
                    onSaveTavilyApiKey = onSaveTavilyApiKey,
                    onCheckSumopodBalance = onCheckSumopodBalance
                )

                SettingsTab.PRINTER -> PrinterLabelSettingsTab(
                    savedSettings = prefs.printerSettings,
                    onSave = onSavePrinterSettings,
                    onNotify = onNotify
                )

                SettingsTab.LOYALTY -> LoyaltySettingsTab(
                    savedSettings = prefs.loyaltySettings,
                    onSave = onSaveLoyaltySettings
                )
            }
        }
    }
}

@Composable
private fun AppearanceSettingsTab(
    prefs: AppPreferences,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (AppLanguageOption) -> Unit,
    onToggleHighContrast: () -> Unit,
    onSelectSurface: (BackdropSurface) -> Unit,
    onSelectOpnameMode: (StockOpnameMode) -> Unit,
    onSaveServerUrl: (String) -> Unit,
    onSaveAiConfig: (baseUrl: String, apiKey: String, model: String) -> Unit,
    onSaveTavilyApiKey: (String) -> Unit,
    onCheckSumopodBalance: (suspend (baseUrl: String, apiKey: String, model: String) -> Result<SumopodBalanceInfo>)?
) {
    val colors = FluentTheme.colors
    val scope = rememberCoroutineScope()
    var serverDraft by remember(prefs.serverUrl) { mutableStateOf(prefs.serverUrl) }
    var aiBaseUrlDraft by remember(prefs.aiBaseUrl) { mutableStateOf(prefs.aiBaseUrl) }
    var aiModelDraft by remember(prefs.aiModel) { mutableStateOf(prefs.aiModel) }
    var aiKeyDraft by remember(prefs.aiApiKey) { mutableStateOf(prefs.aiApiKey) }
    var tavilyKeyDraft by remember(prefs.tavilyApiKey) { mutableStateOf(prefs.tavilyApiKey) }
    var showAiKey by remember { mutableStateOf(false) }
    var showTavilyKey by remember { mutableStateOf(false) }
    var isCheckingBalance by remember { mutableStateOf(false) }
    var aiBalanceMessage by remember { mutableStateOf<Pair<InfoBarSeverity, String>?>(null) }
    var languageChangedBanner by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_appearance_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (languageChangedBanner) {
            item {
                FluentInfoBar(
                    title = "Bahasa diperbarui",
                    message = "Preferensi bahasa disimpan (${prefs.language.label}). Beberapa label sistem menyesuaikan penuh saat aplikasi dibuka ulang.",
                    severity = InfoBarSeverity.INFO,
                    onDismiss = { languageChangedBanner = false }
                )
            }
        }

        item {
            FluentCard(contentPadding = PaddingValues(0.dp)) {
                SectionHeaderLabel("TAMPILAN & AKSESIBILITAS")
                HorizontalDivider(color = colors.dividerColor)

                // Tema 3 opsi: Sistem / Terang / Gelap
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.inputBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            FluentIcon(
                                resId = if (prefs.themePreference == ThemePreference.DARK) FluentIcons.Moon else FluentIcons.Sunny,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Tema Aplikasi", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Ikuti sistem Android, Terang, atau Gelap", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.inputBackground)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ThemePreference.entries.forEach { option ->
                            val isSelected = prefs.themePreference == option
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectTheme(option) }
                                    .testTag("settings_theme_${option.name.lowercase()}"),
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) colors.cardBackground else Color.Transparent,
                                border = if (isSelected) BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.6f)) else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.dividerColor)

                SettingsRowTile(
                    iconRes = FluentIcons.Accessibility,
                    title = "Mode Kontras Tinggi",
                    subtitle = if (prefs.isHighContrast) "Garis tegas & palet kontras tinggi aktif" else "Gunakan palet Fluent 2 standar",
                    trailing = {
                        FluentToggleSwitch(
                            checked = prefs.isHighContrast,
                            onCheckedChange = { onToggleHighContrast() },
                            contentDesc = "Mode Kontras Tinggi",
                            modifier = Modifier.testTag("settings_toggle_high_contrast")
                        )
                    }
                )

                HorizontalDivider(color = colors.dividerColor)

                SettingsRowTile(
                    iconRes = FluentIcons.Layer,
                    title = "Backdrop Surface",
                    subtitle = "Gaya latar Mica / Acrylic",
                    trailing = {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.inputBackground)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(BackdropSurface.MICA to "Mica", BackdropSurface.ACRYLIC to "Acrylic").forEach { (mode, label) ->
                                val selected = prefs.surfaceMode == mode
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { if (!selected) onSelectSurface(mode) }
                                        .testTag("settings_surface_${mode.name.lowercase()}"),
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (selected) colors.cardBackground else Color.Transparent,
                                    border = if (selected) BorderStroke(0.75.dp, colors.cardBorder) else null
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }

        item {
            FluentCard {
                Text(
                    text = "STOK OPNAME",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pilih tampilan stok sistem saat pekerja menghitung barang di rak.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.inputBackground,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StockOpnameMode.entries.forEach { mode ->
                            val selected = prefs.stockOpnameMode == mode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { if (!selected) onSelectOpnameMode(mode) }
                                    .testTag("settings_opname_mode_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) colors.cardBackground else Color.Transparent,
                                border = if (selected) BorderStroke(0.75.dp, colors.cardBorder) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FluentIcon(
                                        resId = if (mode == StockOpnameMode.OPEN) FluentIcons.Eye else FluentIcons.EyeOff,
                                        contentDescription = null,
                                        tint = if (selected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = prefs.stockOpnameMode.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            FluentCard {
                Text(
                    text = "UMUM & KONEKSI API",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(10.dp))
                FluentFieldLabel(text = "Bahasa Aplikasi")
                Spacer(modifier = Modifier.height(6.dp))
                FluentDropdownChip(
                    selectedLabel = prefs.language.label,
                    options = AppLanguageOption.entries.map { it.label },
                    onSelect = { chosen ->
                        val lang = AppLanguageOption.entries.firstOrNull { it.label == chosen } ?: AppLanguageOption.INDONESIA
                        if (lang != prefs.language) {
                            onSelectLanguage(lang)
                            languageChangedBanner = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_language_dropdown")
                )
                Spacer(modifier = Modifier.height(12.dp))
                FluentFieldLabel(text = "Alamat Server Kasir API")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentTextBox(
                        value = serverDraft,
                        onValueChange = { serverDraft = it },
                        placeholder = "https://kasir.sarungtambalan.my.id",
                        leadingIcon = FluentIcons.Server,
                        modifier = Modifier.weight(1f)
                    )
                    FluentSecondaryButton(
                        text = "Simpan",
                        onClick = { onSaveServerUrl(serverDraft.trim()) },
                        modifier = Modifier.testTag("settings_save_server_button")
                    )
                }
            }
        }

        item {
            FluentCard {
                Text(
                    text = "AI SCANNER STRUK (OPENAI-COMPATIBLE / SUMOPOD)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Dipakai untuk ekstraksi otomatis Beli Langsung via Foto Struk AI di menu Pembelian. API key disimpan lokal dan tidak pernah dikirim ke log.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                FluentFieldLabel(text = "Base URL Penyedia AI")
                Spacer(modifier = Modifier.height(4.dp))
                FluentTextBox(
                    value = aiBaseUrlDraft,
                    onValueChange = { aiBaseUrlDraft = it },
                    placeholder = DEFAULT_SUMOPOD_BASE_URL,
                    leadingIcon = FluentIcons.Server,
                    modifier = Modifier.testTag("settings_ai_base_url_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                FluentFieldLabel(text = "Model Vision")
                Spacer(modifier = Modifier.height(4.dp))
                FluentTextBox(
                    value = aiModelDraft,
                    onValueChange = { aiModelDraft = it },
                    placeholder = DEFAULT_SUMOPOD_MODEL,
                    modifier = Modifier.testTag("settings_ai_model_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                val keyStatusLabel = when {
                    prefs.isAiApiKeyFromSecrets ->
                        "API Key SumoPod (Aktif dari Secrets: ${SumopodReceiptParserClient.maskApiKey(prefs.effectiveAiApiKey)})"
                    prefs.aiApiKey.isNotBlank() ->
                        "API Key SumoPod (Override lokal: ${SumopodReceiptParserClient.maskApiKey(prefs.aiApiKey)})"
                    else ->
                        "API Key SumoPod (Belum diatur)"
                }
                FluentFieldLabel(text = keyStatusLabel)
                Spacer(modifier = Modifier.height(4.dp))
                FluentTextBox(
                    value = aiKeyDraft,
                    onValueChange = { aiKeyDraft = it },
                    placeholder = if (prefs.isAiApiKeyFromSecrets) {
                        "Terisi otomatis dari Secrets (isi untuk ganti)"
                    } else {
                        "sk-..."
                    },
                    leadingIcon = FluentIcons.LockClosed,
                    visualTransformation = if (showAiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingContent = {
                        IconButton(onClick = { showAiKey = !showAiKey }) {
                            FluentIcon(
                                resId = if (showAiKey) FluentIcons.EyeOff else FluentIcons.Eye,
                                contentDescription = if (showAiKey) "Sembunyikan API Key" else "Tampilkan API Key",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    },
                    modifier = Modifier.testTag("settings_ai_api_key_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                val tavilyStatusLabel = when {
                    prefs.isTavilyKeyFromSecrets ->
                        "Kunci Pencarian Web Tavily (Aktif dari Secrets: ${SumopodReceiptParserClient.maskApiKey(prefs.effectiveTavilyApiKey)})"
                    prefs.tavilyApiKey.isNotBlank() ->
                        "Kunci Pencarian Web Tavily (Aktif: ${SumopodReceiptParserClient.maskApiKey(prefs.tavilyApiKey)})"
                    else ->
                        "Kunci Pencarian Web Tavily (Opsional)"
                }
                FluentFieldLabel(text = tavilyStatusLabel)
                Spacer(modifier = Modifier.height(4.dp))
                FluentTextBox(
                    value = tavilyKeyDraft,
                    onValueChange = { tavilyKeyDraft = it },
                    placeholder = if (prefs.isTavilyKeyFromSecrets) {
                        "Terisi otomatis dari Secrets (isi untuk ganti)"
                    } else {
                        "tvly-... (opsional untuk cari info internet)"
                    },
                    leadingIcon = FluentIcons.Search,
                    visualTransformation = if (showTavilyKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingContent = {
                        IconButton(onClick = { showTavilyKey = !showTavilyKey }) {
                            FluentIcon(
                                resId = if (showTavilyKey) FluentIcons.EyeOff else FluentIcons.Eye,
                                contentDescription = if (showTavilyKey) "Sembunyikan Kunci Web Search" else "Tampilkan Kunci Web Search",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    },
                    modifier = Modifier.testTag("settings_tavily_api_key_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentPrimaryButton(
                        text = "Simpan Config AI",
                        leadingIcon = FluentIcons.Save,
                        onClick = {
                            onSaveAiConfig(aiBaseUrlDraft, aiKeyDraft, aiModelDraft)
                            onSaveTavilyApiKey(tavilyKeyDraft)
                            aiBalanceMessage = InfoBarSeverity.SUCCESS to "Pengaturan Asisten AI disimpan."
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_save_ai_config_button")
                    )
                    if (onCheckSumopodBalance != null) {
                        FluentSecondaryButton(
                            text = if (isCheckingBalance) "Mengecek..." else "Cek Saldo",
                            enabled = !isCheckingBalance,
                            onClick = {
                                scope.launch {
                                    isCheckingBalance = true
                                    val res = onCheckSumopodBalance(aiBaseUrlDraft, aiKeyDraft, aiModelDraft)
                                    isCheckingBalance = false
                                    aiBalanceMessage = res.fold(
                                        onSuccess = { info ->
                                            val rem = String.format(Locale.US, "%.2f", info.remaining)
                                            val spent = String.format(Locale.US, "%.2f", info.spend)
                                            val budget = String.format(Locale.US, "%.2f", info.maxBudget)
                                            val who = if (info.email.isNotBlank()) " (${info.email})" else ""
                                            InfoBarSeverity.INFO to "Sisa saldo SumoPod: $$rem (terpakai $$spent dari $$budget)$who"
                                        },
                                        onFailure = { err ->
                                            InfoBarSeverity.ERROR to (err.message ?: "Gagal memeriksa saldo SumoPod.")
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("settings_check_ai_balance_button")
                        )
                    }
                }

                aiBalanceMessage?.let { (severity, msg) ->
                    Spacer(modifier = Modifier.height(10.dp))
                    FluentInfoBar(
                        message = msg,
                        severity = severity,
                        onDismiss = { aiBalanceMessage = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun PrinterLabelSettingsTab(
    savedSettings: PrinterLabelSettings,
    onSave: (PrinterLabelSettings) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf(savedSettings) }
    LaunchedEffect(savedSettings) { draft = savedSettings }

    var expandPriceTag by rememberSaveable { mutableStateOf(true) }
    var expandBarcode by rememberSaveable { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!statusMessage.isNullOrBlank()) {
            item {
                FluentInfoBar(
                    message = statusMessage.orEmpty(),
                    severity = InfoBarSeverity.SUCCESS,
                    onDismiss = { statusMessage = null }
                )
            }
        }

        // Identitas Toko & Simpan Profil
        item {
            FluentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(FluentTheme.colors.navPillActiveBg.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentIcon(resId = FluentIcons.BuildingShop, tint = FluentTheme.colors.accentBlue, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Nama Toko & Resolusi Label", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Kosongkan nama toko untuk otomatis memakai SETING.NAMA_PERUSAHAAN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FluentFieldLabel(text = "Nama Toko di Label")
                Spacer(modifier = Modifier.height(6.dp))
                FluentTextBox(
                    value = draft.storeName,
                    onValueChange = { draft = draft.copy(storeName = it) },
                    placeholder = "Otomatis dari database (SETING)...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_store_name_input")
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentFieldLabel(text = "Resolusi Thermal (DPI)")
                        Spacer(modifier = Modifier.height(6.dp))
                        FluentDropdownChip(
                            selectedLabel = draft.printerDpi,
                            options = SettingsCatalog.dpiOptions,
                            onSelect = { draft = draft.copy(printerDpi = it) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FluentPrimaryButton(
                        text = "Simpan Profil",
                        leadingIcon = FluentIcons.Save,
                        onClick = {
                            onSave(draft)
                            val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                            statusMessage = "Pengaturan printer & label tersimpan ($time)."
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_save_printer_button")
                    )
                }
            }
        }

        // Expander 1: Profil Price Tag Rak
        item {
            val pt = draft.priceTagProfile
            SettingsAccordionCard(
                iconRes = FluentIcons.Tag,
                title = "Profil Price Tag Rak",
                subtitle = "Cetak label rak A4 atau printer thermal lebar",
                badgeText = "${formatMm(pt.labelWidthMm)}×${formatMm(pt.labelHeightMm)}",
                expanded = expandPriceTag,
                onToggle = { expandPriceTag = !expandPriceTag },
                modifier = Modifier.testTag("settings_pricetag_expander")
            ) {
                LivePriceTagPreview(
                    storeName = draft.storeName,
                    profile = pt
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel(text = "Target Cetak Android")
                    FluentDropdownChip(
                        selectedLabel = SettingsCatalog.printerTargetByCode(pt.printerTarget).label,
                        options = AndroidPrinterTarget.entries.map { it.label },
                        onSelect = { label ->
                            val target = AndroidPrinterTarget.entries.firstOrNull { it.label == label }
                                ?: AndroidPrinterTarget.ANDROID_PRINT_PDF
                            draft = draft.copy(priceTagProfile = pt.copy(printerTarget = target.code))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel(text = "Desain Price Tag Default")
                    FluentDropdownChip(
                        selectedLabel = SettingsCatalog.templateByCode(pt.template).label,
                        options = SettingsCatalog.priceTagTemplates.map { it.label },
                        onSelect = { label ->
                            val tpl = SettingsCatalog.priceTagTemplates.firstOrNull { it.label == label }
                                ?: SettingsCatalog.priceTagTemplates.first()
                            draft = draft.copy(priceTagProfile = pt.copy(template = tpl.code))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel(text = "Ukuran / Preset Kertas")
                    FluentDropdownChip(
                        selectedLabel = SettingsCatalog.presetByCode(pt.preset).label,
                        options = SettingsCatalog.allLabelPresets.map { it.label },
                        onSelect = { label ->
                            val preset = SettingsCatalog.presetByLabel(label)
                            draft = draft.copy(priceTagProfile = pt.applyPreset(preset))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                DimensionGridEditor(
                    profile = pt,
                    onUpdate = { updated -> draft = draft.copy(priceTagProfile = updated) }
                )

                ElementToggleGrid(
                    title = "Elemen Price Tag",
                    items = listOf(
                        ElementToggleSpec("Nama Toko", pt.showStoreName) {
                            draft = draft.copy(priceTagProfile = pt.copy(showStoreName = it))
                        },
                        ElementToggleSpec("Kode Rak", pt.showRackCode) {
                            draft = draft.copy(priceTagProfile = pt.copy(showRackCode = it))
                        },
                        ElementToggleSpec("Harga Grosir", pt.showWholesalePrice) {
                            draft = draft.copy(priceTagProfile = pt.copy(showWholesalePrice = it))
                        },
                        ElementToggleSpec("PLU / Barcode", pt.showPlu) {
                            draft = draft.copy(priceTagProfile = pt.copy(showPlu = it))
                        }
                    )
                )

                FluentSecondaryButton(
                    text = "Tes Cetak Price Tag (PDF)",
                    leadingIcon = FluentIcons.Print,
                    onClick = {
                        runCatching {
                            val pdf = LabelPdfExporter.generatePriceTagTestPdf(context, draft.storeName, pt)
                            val printed = ReportExporter.printPdf(context, pdf, "Tes Price Tag Rak")
                            if (!printed) {
                                ReportExporter.shareFile(context, pdf, "application/pdf", "Bagikan Tes Price Tag PDF")
                            }
                            onNotify("Dokumen tes cetak Price Tag siap (${pdf.name}).")
                        }.onFailure {
                            onNotify("Gagal membuat PDF tes cetak Price Tag.")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_test_pricetag_button")
                )
            }
        }

        // Expander 2: Profil Label Tempel Barcode
        item {
            val bl = draft.barcodeLabelProfile
            SettingsAccordionCard(
                iconRes = FluentIcons.BarcodeScanner,
                title = "Profil Label Tempel Barcode",
                subtitle = "Stiker tempel barang thermal 1/2/3 kolom & A4 stiker",
                badgeText = "${formatMm(bl.labelWidthMm)}×${formatMm(bl.labelHeightMm)}",
                expanded = expandBarcode,
                onToggle = { expandBarcode = !expandBarcode },
                modifier = Modifier.testTag("settings_barcode_expander")
            ) {
                LiveBarcodeLabelPreview(profile = bl)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel(text = "Target Cetak Android")
                    FluentDropdownChip(
                        selectedLabel = SettingsCatalog.printerTargetByCode(bl.printerTarget).label,
                        options = AndroidPrinterTarget.entries.map { it.label },
                        onSelect = { label ->
                            val target = AndroidPrinterTarget.entries.firstOrNull { it.label == label }
                                ?: AndroidPrinterTarget.THERMAL_BT_80
                            draft = draft.copy(barcodeLabelProfile = bl.copy(printerTarget = target.code))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel(text = "Ukuran / Preset Roll Label")
                    FluentDropdownChip(
                        selectedLabel = SettingsCatalog.presetByCode(bl.preset).label,
                        options = SettingsCatalog.allLabelPresets.map { it.label },
                        onSelect = { label ->
                            val preset = SettingsCatalog.presetByLabel(label)
                            draft = draft.copy(barcodeLabelProfile = bl.applyPreset(preset))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel(text = "Info Atas (Brcd_Info)")
                        FluentDropdownChip(
                            selectedLabel = SettingsCatalog.topInfoByCode(bl.labelTopInfo).label,
                            options = SettingsCatalog.labelTopInfoOptions.map { it.label },
                            onSelect = { label ->
                                val opt = SettingsCatalog.labelTopInfoOptions.firstOrNull { it.label == label }
                                    ?: SettingsCatalog.labelTopInfoOptions.first()
                                draft = draft.copy(barcodeLabelProfile = bl.copy(labelTopInfo = opt.code))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel(text = "Sumber Kode")
                        FluentDropdownChip(
                            selectedLabel = SettingsCatalog.codeSourceByCode(bl.codeSource).label,
                            options = SettingsCatalog.codeSourceOptions.map { it.label },
                            onSelect = { label ->
                                val opt = SettingsCatalog.codeSourceOptions.firstOrNull { it.label == label }
                                    ?: SettingsCatalog.codeSourceOptions.first()
                                draft = draft.copy(barcodeLabelProfile = bl.copy(codeSource = opt.code))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                DimensionGridEditor(
                    profile = bl,
                    onUpdate = { updated -> draft = draft.copy(barcodeLabelProfile = updated) }
                )

                ElementToggleGrid(
                    title = "Elemen Label Barcode",
                    items = listOf(
                        ElementToggleSpec("Nama Barang", bl.showName) {
                            draft = draft.copy(barcodeLabelProfile = bl.copy(showName = it))
                        },
                        ElementToggleSpec("Harga Jual", bl.showPrice) {
                            draft = draft.copy(barcodeLabelProfile = bl.copy(showPrice = it))
                        },
                        ElementToggleSpec("Satuan", bl.showUnit) {
                            draft = draft.copy(barcodeLabelProfile = bl.copy(showUnit = it))
                        },
                        ElementToggleSpec("Teks Kode/PLU", bl.showPlu) {
                            draft = draft.copy(barcodeLabelProfile = bl.copy(showPlu = it))
                        }
                    )
                )

                FluentSecondaryButton(
                    text = "Tes Cetak Label Barcode (PDF)",
                    leadingIcon = FluentIcons.Print,
                    onClick = {
                        runCatching {
                            val pdf = LabelPdfExporter.generateBarcodeLabelTestPdf(context, bl)
                            val printed = ReportExporter.printPdf(context, pdf, "Tes Label Barcode")
                            if (!printed) {
                                ReportExporter.shareFile(context, pdf, "application/pdf", "Bagikan Tes Label Barcode PDF")
                            }
                            onNotify("Dokumen tes cetak Label Barcode siap (${pdf.name}).")
                        }.onFailure {
                            onNotify("Gagal membuat PDF tes cetak Label Barcode.")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_test_print_button")
                )
            }
        }
    }
}

@Composable
private fun LoyaltySettingsTab(
    savedSettings: LoyaltySettings,
    onSave: (LoyaltySettings) -> Unit
) {
    var draft by remember { mutableStateOf(savedSettings) }
    LaunchedEffect(savedSettings) { draft = savedSettings }

    var expandPoints by rememberSaveable { mutableStateOf(true) }
    var expandVoucher by rememberSaveable { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val idFormat = remember { NumberFormat.getNumberInstance(Locale("in", "ID")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!statusMessage.isNullOrBlank()) {
            item {
                FluentInfoBar(
                    message = statusMessage.orEmpty(),
                    severity = InfoBarSeverity.SUCCESS,
                    onDismiss = { statusMessage = null }
                )
            }
        }

        // Expander 1: Aturan Poin Belanja & Nilai Tukar
        item {
            SettingsAccordionCard(
                iconRes = FluentIcons.Money,
                title = "Aturan Poin Belanja & Nilai Tukar",
                subtitle = "Tersinkron dengan tabel SETING kasir (sama dengan KASIR.exe)",
                badgeText = if (draft.poinDariTotalJual) "Aktif" else "Nonaktif",
                expanded = expandPoints,
                onToggle = { expandPoints = !expandPoints },
                modifier = Modifier.testTag("settings_loyalty_points_expander")
            ) {
                LoyaltySwitchRow(
                    title = "Poin dari Total Belanja",
                    subtitle = "Member mendapat poin otomatis berdasarkan total belanja nota",
                    checked = draft.poinDariTotalJual,
                    onCheckedChange = { draft = draft.copy(poinDariTotalJual = it) }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel(text = "Syarat Minimum Belanja Dapat Poin")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentDropdownChip(
                            selectedLabel = draft.operatorPoin,
                            options = SettingsCatalog.pointOperators,
                            onSelect = { draft = draft.copy(operatorPoin = it) },
                            modifier = Modifier.width(86.dp)
                        )
                        FluentTextBox(
                            value = draft.nominalPoin.toString(),
                            onValueChange = { raw ->
                                draft = draft.copy(nominalPoin = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                            },
                            placeholder = "20000",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel(text = "Jumlah Poin Didapat")
                        FluentTextBox(
                            value = draft.poinBonus.toString(),
                            onValueChange = { raw ->
                                draft = draft.copy(poinBonus = raw.filter { it.isDigit() }.toIntOrNull() ?: 0)
                            },
                            placeholder = "1",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel(text = "Nilai Tukar 1 Poin (Rp)")
                        FluentTextBox(
                            value = draft.nilaiPoin.toString(),
                            onValueChange = { raw ->
                                draft = draft.copy(nilaiPoin = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                            },
                            placeholder = "750",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }

                // Simulasi ringkas perhitungan poin
                val sampleSpend = 100_000L
                val earnedPoints = if (draft.poinDariTotalJual && draft.nominalPoin > 0L) {
                    (sampleSpend / draft.nominalPoin).toInt() * draft.poinBonus
                } else 0
                val redeemValue = earnedPoints * draft.nilaiPoin
                FluentInfoBar(
                    title = "Simulasi Nota Rp ${idFormat.format(sampleSpend)}",
                    message = if (draft.poinDariTotalJual) {
                        "Belanja ${draft.operatorPoin} Rp ${idFormat.format(draft.nominalPoin)} → dapat $earnedPoints poin (senilai Rp ${idFormat.format(redeemValue)})."
                    } else {
                        "Pemberian poin otomatis dari total belanja sedang nonaktif."
                    },
                    severity = InfoBarSeverity.INFO
                )
            }
        }

        // Expander 2: Voucher, Member & Diskon Kasir
        item {
            SettingsAccordionCard(
                iconRes = FluentIcons.People,
                title = "Voucher, Member & Diskon Kasir",
                subtitle = "Promo voucher otomatis, hadiah ulang tahun, level harga & izin diskon",
                badgeText = if (draft.promoVcrAktif) "Voucher On" else "Standar",
                expanded = expandVoucher,
                onToggle = { expandVoucher = !expandVoucher },
                modifier = Modifier.testTag("settings_loyalty_voucher_expander")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel(text = "Minimum Belanja Pakai Voucher (Rp)")
                    FluentTextBox(
                        value = draft.minBeliVoucher.toString(),
                        onValueChange = { raw ->
                            draft = draft.copy(minBeliVoucher = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                        },
                        placeholder = "100000",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                LoyaltySwitchRow(
                    title = "Promo Voucher Otomatis",
                    subtitle = "Terbitkan voucher otomatis saat pelanggan mencapai syarat belanja",
                    checked = draft.promoVcrAktif,
                    onCheckedChange = { draft = draft.copy(promoVcrAktif = it) }
                )

                AnimatedVisibility(visible = draft.promoVcrAktif) {
                    FluentFormSection(title = "Rincian Promo Voucher Otomatis") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel(text = "Min. Belanja (Rp)")
                                FluentTextBox(
                                    value = draft.promoVcrMinTrans.toString(),
                                    onValueChange = { raw ->
                                        draft = draft.copy(promoVcrMinTrans = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                                    },
                                    placeholder = "100000",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel(text = "Nominal Voucher (Rp)")
                                FluentTextBox(
                                    value = draft.promoVcrNominal.toString(),
                                    onValueChange = { raw ->
                                        draft = draft.copy(promoVcrNominal = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                                    },
                                    placeholder = "5000",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel(text = "Masa Berlaku Voucher (Hari)")
                            FluentTextBox(
                                value = draft.promoVcrMasa.toString(),
                                onValueChange = { raw ->
                                    draft = draft.copy(promoVcrMasa = (raw.filter { it.isDigit() }.toIntOrNull() ?: 1).coerceAtLeast(1))
                                },
                                placeholder = "30",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }

                HorizontalDivider(color = FluentTheme.colors.dividerColor)

                LoyaltySwitchRow(
                    title = "Hadiah Member Ulang Tahun",
                    subtitle = "Aktifkan pemberian hadiah khusus saat member berulang tahun",
                    checked = draft.hadiahMember,
                    onCheckedChange = { draft = draft.copy(hadiahMember = it) }
                )
                HorizontalDivider(color = FluentTheme.colors.dividerColor)
                LoyaltySwitchRow(
                    title = "Aktifkan Level Harga Member",
                    subtitle = "Gunakan skema harga bertingkat (Level 1–5) sesuai level pelanggan",
                    checked = draft.aktifLevel,
                    onCheckedChange = { draft = draft.copy(aktifLevel = it) }
                )
                HorizontalDivider(color = FluentTheme.colors.dividerColor)
                LoyaltySwitchRow(
                    title = "Harga Level Menggunakan Persen (%)",
                    subtitle = "Hitung harga level sebagai persentase dari harga jual normal",
                    checked = draft.hrgLevelDgnPersen,
                    onCheckedChange = { draft = draft.copy(hrgLevelDgnPersen = it) }
                )
                HorizontalDivider(color = FluentTheme.colors.dividerColor)
                LoyaltySwitchRow(
                    title = "Aktifkan Promo Penjualan",
                    subtitle = "Aktifkan promo diskon jumlah / periode di transaksi penjualan",
                    checked = draft.aktifPromo,
                    onCheckedChange = { draft = draft.copy(aktifPromo = it) }
                )
                HorizontalDivider(color = FluentTheme.colors.dividerColor)
                LoyaltySwitchRow(
                    title = "Izin Kasir Ubah Diskon",
                    subtitle = "Izinkan kasir mengubah diskon manual secara langsung di layar transaksi",
                    checked = draft.ijinUserUpdateDiskon,
                    onCheckedChange = { draft = draft.copy(ijinUserUpdateDiskon = it) }
                )
            }
        }

        item {
            FluentPrimaryButton(
                text = "Simpan Aturan Loyalitas",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    onSave(draft)
                    val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                    statusMessage = "Pengaturan poin, voucher & member tersimpan ke SETING ($time)."
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_save_loyalty_button")
            )
        }
    }
}

@Composable
private fun LoyaltySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FluentToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDesc = title
        )
    }
}

@Composable
private fun SectionHeaderLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { heading() }
    )
}
