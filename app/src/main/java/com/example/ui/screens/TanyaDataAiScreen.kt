package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material.icons.rounded.AddComment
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
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.AnalystPlainResponse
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

private data class WelcomeStarterPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val iconRes: Int
)

/**
 * Layar percakapan Asisten AI (`TanyaDataAiScreen`) bergaya ChatGPT / Fluent 2 yang bersih,
 * ramah pedagang, bebas ruang kosong di atas keyboard, dan merender seluruh jawaban AI.
 */
@OptIn(ExperimentalLayoutApi::class)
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
        val totalItems = (if (messages.isEmpty()) 1 else messages.size) + (if (isAnalyzing) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val welcomeStarters = remember {
        listOf(
            WelcomeStarterPrompt(
                title = "Cek stok menipis",
                subtitle = "Lihat barang yang hampir habis dan saran belanja",
                prompt = "Cek barang yang stoknya menipis dan buatkan saran belanja PO",
                iconRes = FluentIcons.WarningFilled
            ),
            WelcomeStarterPrompt(
                title = "Penjualan & untung hari ini",
                subtitle = "Ringkas omzet, perkiraan laba, dan barang terlaris",
                prompt = "Bagaimana penjualan, omzet, dan untung kotor toko hari ini?",
                iconRes = FluentIcons.Money
            ),
            WelcomeStarterPrompt(
                title = "Piutang & tagihan tempo",
                subtitle = "Pantau tagihan pelanggan, pemasok, dan bilyet giro",
                prompt = "Cek piutang pelanggan, hutang pemasok, dan giro yang jatuh tempo",
                iconRes = FluentIcons.DocumentTable
            ),
            WelcomeStarterPrompt(
                title = "Cek hasil stok opname",
                subtitle = "Lihat barang yang jumlah fisiknya selisih",
                prompt = "Cek selisih stok opname terbaru beserta satuannya",
                iconRes = FluentIcons.DataTrending
            )
        )
    }

    val quickPrompts = remember(messages) {
        buildContextQuickPrompts(messages)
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
            // 1. Top App Bar bersih: ← Asisten AI   [+]  [✦]  [⋮]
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
                            if (!syncMeta.isOnline) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.amberBg
                                ) {
                                    Text(
                                        text = "Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.amberText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearChat,
                                modifier = Modifier.testTag("asisten_ai_new_chat_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddComment,
                                    contentDescription = "Chat Baru",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSkillInfo = true },
                            modifier = Modifier.testTag("asisten_ai_info_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Tentang Asisten AI",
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
                                    text = { Text("Tentang Asisten Toko") },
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

            // 2. Feed Percakapan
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
                        .imeNestedScroll()
                        .testTag("asisten_ai_feed"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (messages.isEmpty()) {
                        item(key = "analyst_welcome_card") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(alias.brandBackground2.copy(alpha = if (alias.isDark) 0.4f else 0.85f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = alias.brandForeground1,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Halo! Ada yang bisa dibantu?",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Tanya stok, omzet, untung, opname, tagihan, atau tanggal & hitungan dagang.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                welcomeStarters.forEach { starter ->
                                    Surface(
                                        onClick = { if (!isAnalyzing) onSendQuestion(starter.prompt) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.cardBackground,
                                        border = BorderStroke(1.dp, colors.cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 54.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            FluentIcon(
                                                resId = starter.iconRes,
                                                contentDescription = null,
                                                tint = alias.brandForeground1,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = starter.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = starter.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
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
                        } else {
                            AnalystPlainResponse(message = msg)
                        }
                    }

                    if (isAnalyzing) {
                        item(key = "analyst_loading_indicator") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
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
                                        text = progressLabel?.ifBlank { "Sedang mengecek..." } ?: "Sedang mengecek...",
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

            // 3. Sticky Bottom Area: Saran Pertanyaan Dinamis + Kolom Ketik (menyatu dgn IME tanpa ruang kosong)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                ) {
                    HorizontalDivider(color = colors.dividerColor)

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
                                contentDescription = "Filter & contoh pertanyaan",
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
                                            text = "Tanya apa saja soal toko Anda...",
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

private fun buildContextQuickPrompts(messages: List<AnalystChatMessage>): List<QuickPromptChipData> {
    val lastUserText = messages.lastOrNull { it.role == AnalystChatRole.USER }?.text?.lowercase().orEmpty()
    val lastAssistantText = messages.lastOrNull { it.role == AnalystChatRole.ASSISTANT }?.let {
        "${it.card?.title.orEmpty()} ${it.text}".lowercase()
    }.orEmpty()
    val context = "$lastUserText $lastAssistantText"

    val base = when {
        context.contains("opname") || context.contains("selisih") -> listOf(
            QuickPromptChipData(
                label = "Saran belanja stok",
                prompt = "Buatkan saran draf belanja PO untuk barang yang stoknya kurang setelah opname",
                iconRes = FluentIcons.CartRegular,
                tag = "analyst_quick_low_stock"
            ),
            QuickPromptChipData(
                label = "Cek stok minus",
                prompt = "Barang apa saja yang stoknya minus atau harga modalnya masih kosong?",
                iconRes = FluentIcons.WarningFilled,
                tag = "analyst_quick_negative"
            ),
            QuickPromptChipData(
                label = "Penjualan hari ini",
                prompt = "Bagaimana omzet dan keuntungan penjualan toko hari ini?",
                iconRes = FluentIcons.Money,
                tag = "analyst_quick_margin"
            ),
            QuickPromptChipData(
                label = "Cek satuan dus & pcs",
                prompt = "Cek barang kemasan dus atau karton yang belum diisi satuan ecerannya",
                iconRes = FluentIcons.DataTrending,
                tag = "analyst_quick_units"
            )
        )
        context.contains("omzet") || context.contains("untung") || context.contains("margin") || context.contains("jual") -> listOf(
            QuickPromptChipData(
                label = "Barang paling laris",
                prompt = "Barang apa saja yang paling laris dan perlu segera kulakan lagi?",
                iconRes = FluentIcons.WarningFilled,
                tag = "analyst_quick_low_stock"
            ),
            QuickPromptChipData(
                label = "Piutang pelanggan",
                prompt = "Cek daftar piutang pelanggan yang belum lunas atau lewat jatuh tempo",
                iconRes = FluentIcons.DocumentTable,
                tag = "analyst_quick_receivables"
            ),
            QuickPromptChipData(
                label = "Barang rugi harga",
                prompt = "Apakah ada barang yang harga jualnya lebih rendah dari harga modal?",
                iconRes = FluentIcons.ShieldKeyhole,
                tag = "analyst_quick_audit"
            ),
            QuickPromptChipData(
                label = "Promo aktif",
                prompt = "Promo apa saja yang sedang aktif di toko saat ini?",
                iconRes = FluentIcons.CartRegular,
                tag = "analyst_quick_promo"
            )
        )
        context.contains("piutang") || context.contains("hutang") || context.contains("giro") || context.contains("pemasok") -> listOf(
            QuickPromptChipData(
                label = "Cek stok menipis",
                prompt = "Cek barang yang stoknya menipis dan perlu segera dibeli lagi",
                iconRes = FluentIcons.WarningFilled,
                tag = "analyst_quick_low_stock"
            ),
            QuickPromptChipData(
                label = "Order belum datang",
                prompt = "Daftar order pembelian ke pemasok yang belum diterima barangnya",
                iconRes = FluentIcons.CartRegular,
                tag = "analyst_quick_purchasing"
            ),
            QuickPromptChipData(
                label = "Hampir kedaluwarsa",
                prompt = "Apakah ada barang atau member yang mendekati tanggal kedaluwarsa?",
                iconRes = FluentIcons.DocumentTable,
                tag = "analyst_quick_expiring"
            ),
            QuickPromptChipData(
                label = "Omzet hari ini",
                prompt = "Berapa total omzet dan transaksi penjualan hari ini?",
                iconRes = FluentIcons.Money,
                tag = "analyst_quick_margin"
            )
        )
        context.contains("tanggal") || context.contains("jam") || context.contains("halo") -> listOf(
            QuickPromptChipData(
                label = "Cek stok menipis",
                prompt = "Cek barang yang stoknya menipis dan saran belanja PO",
                iconRes = FluentIcons.WarningFilled,
                tag = "analyst_quick_low_stock"
            ),
            QuickPromptChipData(
                label = "Penjualan hari ini",
                prompt = "Bagaimana penjualan dan keuntungan toko hari ini?",
                iconRes = FluentIcons.Money,
                tag = "analyst_quick_margin"
            ),
            QuickPromptChipData(
                label = "Piutang & hutang",
                prompt = "Cek piutang pelanggan dan hutang pemasok yang jatuh tempo",
                iconRes = FluentIcons.DocumentTable,
                tag = "analyst_quick_receivables"
            ),
            QuickPromptChipData(
                label = "Hitung untung modal",
                prompt = "Kalau modal beli 15000 lalu dijual 20000, berapa persen untungnya?",
                iconRes = FluentIcons.DataTrending,
                tag = "analyst_quick_calc"
            )
        )
        else -> listOf(
            QuickPromptChipData(
                label = "Cek stok menipis",
                prompt = "Cek barang yang stoknya menipis dan buatkan saran draf belanja PO",
                iconRes = FluentIcons.WarningFilled,
                tag = "analyst_quick_low_stock"
            ),
            QuickPromptChipData(
                label = "Penjualan & untung",
                prompt = "Bagaimana omzet, untung kotor, dan barang paling laris?",
                iconRes = FluentIcons.Money,
                tag = "analyst_quick_margin"
            ),
            QuickPromptChipData(
                label = "Piutang & hutang",
                prompt = "Cek piutang pelanggan, hutang pemasok, dan bilyet giro jatuh tempo",
                iconRes = FluentIcons.DocumentTable,
                tag = "analyst_quick_receivables"
            ),
            QuickPromptChipData(
                label = "Cek stok opname",
                prompt = "Cek hasil stok opname terbaru dan selisih barangnya",
                iconRes = FluentIcons.DataTrending,
                tag = "analyst_quick_opname"
            ),
            QuickPromptChipData(
                label = "Tanggal hari ini",
                prompt = "Sekarang hari apa dan tanggal berapa?",
                iconRes = FluentIcons.ShieldKeyhole,
                tag = "analyst_quick_date"
            )
        )
    }

    val filtered = base.filterNot { lastUserText.isNotBlank() && it.prompt.lowercase() == lastUserText }
    return if (filtered.isNotEmpty()) filtered else base
}
