package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.analyst.AnalystChatMessage
import com.example.data.ai.analyst.AnalystChatRole
import com.example.data.ai.analyst.AnalystContextFilter
import com.example.data.ai.analyst.AnalystStructuredCard
import com.example.data.ai.analyst.DataAnalystSkillManifest
import com.example.data.ai.analyst.SyncFreshnessMeta
import com.example.ui.components.AnalystContextFilterDrawer
import com.example.ui.components.AnalystResponseCard
import com.example.ui.components.AnalystSkillInfoSheet
import com.example.ui.components.AnalystUserBubble
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme

private data class QuickPromptChipData(
    val label: String,
    val prompt: String,
    val iconRes: Int,
    val tag: String
)

/**
 * Layar utama Asisten AI (`TanyaDataAiScreen`) bergaya Microsoft Fluent 2.
 * Menggunakan satu skill tunggal mandiri (`data_analyst_pro` / "Analis Data") dengan
 * akses baca ketat (read-only), KPI strip 3-kolom, tabel multi-satuan, serta tombol aksi draf.
 */
@Composable
fun TanyaDataAiScreen(
    messages: List<AnalystChatMessage>,
    isAnalyzing: Boolean,
    progressLabel: String?,
    syncMeta: SyncFreshnessMeta,
    contextFilter: AnalystContextFilter,
    manifest: DataAnalystSkillManifest?,
    warehouses: List<String>,
    totalProductsCount: Int,
    openPoCount: Int,
    onSendQuestion: (String) -> Unit,
    onUpdateFilter: (AnalystContextFilter) -> Unit,
    onClearChat: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenPoCart: (AnalystStructuredCard) -> Unit,
    onOpenOpnameDetail: () -> Unit,
    onExportCsv: (AnalystStructuredCard) -> Unit,
    onBack: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var inputText by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFilterDrawer by remember { mutableStateOf(false) }
    var showSkillInfo by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    BackHandler(onBack = onBack)

    LaunchedEffect(messages.size, isAnalyzing) {
        val targetIdx = messages.size + (if (isAnalyzing) 1 else 0)
        if (targetIdx > 0) {
            listState.animateScrollToItem(targetIdx)
        }
    }

    val quickPrompts = remember {
        listOf(
            QuickPromptChipData(
                label = "Cek stok kritis",
                prompt = "Cek stok kritis, klasifikasi ABC/Pareto, dan simulasi ROP dengan saran draf PO",
                iconRes = FluentIcons.WarningFilled,
                tag = "analyst_quick_low_stock"
            ),
            QuickPromptChipData(
                label = "Selisih multi-satuan",
                prompt = "Cek SKU selisih opname terbanyak beserta satuan asli dan ekuivalen dasar",
                iconRes = FluentIcons.DataTrending,
                tag = "analyst_quick_opname"
            ),
            QuickPromptChipData(
                label = "Draft PO otomatis",
                prompt = "Buat saran draf PO otomatis untuk SKU di bawah titik pesan ulang (ROP)",
                iconRes = FluentIcons.CartRegular,
                tag = "analyst_quick_draft_po"
            ),
            QuickPromptChipData(
                label = "Audit kualitas data",
                prompt = "Lakukan audit kualitas data lengkap: stok negatif, HPP nol, harga jual < HPP, dan konversi satuan hilang",
                iconRes = FluentIcons.ShieldKeyhole,
                tag = "analyst_quick_audit"
            ),
            QuickPromptChipData(
                label = "Margin & penjualan",
                prompt = "Analisis penjualan, omzet, estimasi HPP, dan margin produk terbaik serta terendah",
                iconRes = FluentIcons.Money,
                tag = "analyst_quick_margin"
            ),
            QuickPromptChipData(
                label = "Anomali harga beli",
                prompt = "Periksa PO belum diterima, sisa hutang pemasok, dan anomali kenaikan harga beli",
                iconRes = FluentIcons.DocumentTable,
                tag = "analyst_quick_purchasing"
            )
        )
    }

    val submitCurrentInput: () -> Unit = {
        val clean = inputText.trim()
        if (clean.isNotEmpty() && !isAnalyzing) {
            inputText = ""
            onSendQuestion(clean)
        }
    }

    if (showFilterDrawer) {
        AnalystContextFilterDrawer(
            currentFilter = contextFilter,
            warehouses = warehouses,
            onApply = onUpdateFilter,
            onRunTemplate = { tpl -> onSendQuestion(tpl) },
            onDismiss = { showFilterDrawer = false }
        )
    }

    if (showSkillInfo) {
        AnalystSkillInfoSheet(
            manifest = manifest,
            onDismiss = { showSkillInfo = false }
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("asisten_ai_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top App Bar Fluent: ← Asisten AI [Analis Data]  ✦  ⋮
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("asisten_ai_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Asisten AI",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f),
                                modifier = Modifier.testTag("asisten_ai_skill_badge")
                            ) {
                                Text(
                                    text = "Analis Data",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = alias.brandForeground1,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSkillInfo = true },
                            modifier = Modifier.testTag("asisten_ai_info_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Info Skill Analis Data",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("asisten_ai_more_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Menu lainnya",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Percakapan Baru") },
                                    onClick = {
                                        showOverflowMenu = false
                                        onClearChat()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Filter Periode & Gudang") },
                                    onClick = {
                                        showOverflowMenu = false
                                        showFilterDrawer = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cakupan Data & Privasi") },
                                    onClick = {
                                        showOverflowMenu = false
                                        showSkillInfo = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Pengaturan AI") },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenAiSettings()
                                    }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = colors.dividerColor)
                }
            }

            // 2. Context & Freshness Strip
            val stripBg = if (syncMeta.isStale || !syncMeta.isOnline) {
                colors.amberBg.copy(alpha = if (alias.isDark) 0.35f else 0.7f)
            } else {
                colors.inputBackground
            }
            val stripFg = if (syncMeta.isStale || !syncMeta.isOnline) {
                colors.amberText
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("asisten_ai_freshness_strip"),
                color = stripBg
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        FluentIcon(
                            resId = if (syncMeta.isStale || !syncMeta.isOnline) FluentIcons.WarningFilled else FluentIcons.InfoFilled,
                            contentDescription = null,
                            tint = stripFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${syncMeta.contextSummaryLine} • ${contextFilter.summaryLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = stripFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = colors.dividerColor)
                }
            }

            // 3. Feed Percakapan (adaptif lebar tablet)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("asisten_ai_feed"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (messages.isEmpty()) {
                        item(key = "analyst_welcome_card") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = colors.cardBackground,
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = alias.brandForeground1,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Text(
                                            text = "Asisten AI • Analis Data Siap Membantu",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "Tanyakan analisis stok, selisih opname, normalisasi multi-satuan, margin penjualan, ABC/Pareto, atau simulasi ROP. Seluruh pembacaan bersifat read-only dan setiap saran PO selalu berupa draf untuk konfirmasi Anda.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.inputBackground
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Katalog: $totalProductsCount SKU",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "PO Terbuka: $openPoCount",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.SemiBold,
                                                color = alias.brandForeground1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        if (msg.role == AnalystChatRole.USER) {
                            AnalystUserBubble(message = msg)
                        } else if (msg.card != null) {
                            AnalystResponseCard(
                                message = msg,
                                card = msg.card,
                                onOpenPoCart = onOpenPoCart,
                                onOpenOpnameDetail = onOpenOpnameDetail,
                                onExportCsv = onExportCsv
                            )
                        }
                    }

                    if (isAnalyzing) {
                        item(key = "analyst_loading_indicator") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = colors.cardBackground,
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.2.dp,
                                        color = alias.brandForeground1
                                    )
                                    Text(
                                        text = progressLabel?.ifBlank { "Menganalisis data operasional..." }
                                            ?: "Menganalisis data operasional...",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = alias.brandForeground1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Sticky Bottom Area: Quick Prompt Rail + Fluent Pill Composer
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(color = colors.dividerColor)

                    // Quick Prompt Rail
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        quickPrompts.forEach { chip ->
                            Surface(
                                onClick = { if (!isAnalyzing) onSendQuestion(chip.prompt) },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(chip.tag)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    FluentIcon(
                                        resId = chip.iconRes,
                                        contentDescription = null,
                                        tint = alias.brandForeground1,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = chip.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.dividerColor.copy(alpha = 0.65f))

                    // Fluent Pill Composer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { showFilterDrawer = true },
                            modifier = Modifier.testTag("asisten_ai_filter_btn")
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Add,
                                contentDescription = "Filter & template cepat",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(22.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = "Tanya stok, selisih, margin, atau PO...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { inputText = it },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(FluentBlue),
                                        maxLines = 3,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        keyboardActions = KeyboardActions(onSend = { submitCurrentInput() }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("asisten_ai_input")
                                    )
                                }
                            }
                        }

                        val canSend = inputText.trim().isNotEmpty() && !isAnalyzing
                        IconButton(
                            onClick = submitCurrentInput,
                            enabled = canSend,
                            modifier = Modifier.testTag("asisten_ai_send_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(
                                        color = if (canSend) FluentBlue else colors.inputBackground,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Kirim pertanyaan",
                                    tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
