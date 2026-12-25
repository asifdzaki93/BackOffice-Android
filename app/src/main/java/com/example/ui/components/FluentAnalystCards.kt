package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.analyst.AnalystChatMessage
import com.example.data.ai.analyst.AnalystContextFilter
import com.example.data.ai.analyst.AnalystKpiMetric
import com.example.data.ai.analyst.AnalystResponseParser
import com.example.data.ai.analyst.AnalystStructuredCard
import com.example.data.ai.analyst.AnalystTone
import com.example.data.ai.analyst.DataAnalystSkillManifest
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.delay

@Composable
fun AnalystUserBubble(
    message: AnalystChatMessage,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    val bubbleBg = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.34f else 0.78f)
    val bubbleBorder = FluentBlue.copy(alpha = if (alias.isDark) 0.36f else 0.22f)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .testTag("analyst_user_bubble_${message.id}"),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 4.dp,
                bottomStart = 16.dp,
                bottomEnd = 16.dp
            ),
            color = bubbleBg,
            border = BorderStroke(1.dp, bubbleBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

/**
 * Tampilan pesan asisten gaya ChatGPT / Fluent 2 yang bersih dan mudah dibaca pedagang:
 * teks rapi dengan pemformatan ringan (**tebal**, poin, nomor, link) serta
 * kartu angka/tabel selektif yang hanya tampil bila memang relevan.
 */
@Composable
fun AnalystResponseCard(
    message: AnalystChatMessage,
    card: AnalystStructuredCard,
    onOpenPoCart: (AnalystStructuredCard) -> Unit,
    onOpenOpnameDetail: () -> Unit,
    onExportCsv: (AnalystStructuredCard) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val clipboard = LocalClipboardManager.current
    var copiedRecently by remember { mutableStateOf(false) }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1800L)
            copiedRecently = false
        }
    }

    val showKpis = card.kpis.isNotEmpty() &&
        !(card.tableRows.isEmpty() && card.kpis.all { AnalystResponseParser.isZeroOrBlankKpi(it.value) })

    val visibleAlerts = remember(card.dataQualityAlerts) {
        card.dataQualityAlerts.filter {
            it.isNotBlank() &&
                !it.contains("sinkron", ignoreCase = true) &&
                !it.contains("Room DB", ignoreCase = true)
        }
    }

    val copyableText = remember(card, message.text) {
        buildString {
            if (card.verifiedFacts.isNotBlank()) appendLine(card.verifiedFacts)
            if (card.estimatesAndProjections.isNotBlank()) appendLine(card.estimatesAndProjections)
            if (card.recommendation.isNotBlank()) appendLine(card.recommendation)
            if (isBlank()) append(message.text)
        }.trim()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analyst_response_card_${message.id}"),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardBackground,
        border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header bersih ala ChatGPT
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(alias.brandBackground2.copy(alpha = if (alias.isDark) 0.4f else 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = alias.brandForeground1,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "Asisten Toko",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2. Peringatan penting saja (jika ada)
            if (visibleAlerts.isNotEmpty()) {
                val alertSeverity = if (card.isMutationRefused) InfoBarSeverity.ERROR else InfoBarSeverity.WARNING
                FluentInfoBar(
                    message = visibleAlerts.joinToString(" • "),
                    severity = alertSeverity,
                    modifier = Modifier.testTag("analyst_card_quality_alert")
                )
            }

            // 3. Jawaban teks rapi bergaya percakapan
            val bodyText = card.verifiedFacts.ifBlank { message.text }.trim()
            if (bodyText.isNotBlank()) {
                AnalystMarkdownText(text = bodyText)
            }

            // 4. Kartu ringkas angka KPI (hanya bila ada data nyata)
            if (showKpis) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        card.kpis.take(3).forEachIndexed { idx, kpi ->
                            if (idx > 0) {
                                VerticalDivider(
                                    modifier = Modifier.height(34.dp),
                                    color = colors.dividerColor
                                )
                            }
                            AnalystKpiCell(
                                metric = kpi,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 5. Tabel ringkas selektif (hanya bila ada baris)
            if (card.tableHeaders.isNotEmpty() && card.tableRows.isNotEmpty()) {
                AnalystCompactDataTable(
                    headers = card.tableHeaders,
                    rows = card.tableRows
                )
            }

            // 6. Catatan perkiraan (hanya bila diisi)
            if (card.estimatesAndProjections.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(9.dp),
                    color = colors.inputBackground
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Perkiraan",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.brandForeground1
                        )
                        AnalystMarkdownText(
                            text = card.estimatesAndProjections,
                            isCompact = true
                        )
                    }
                }
            }

            // 7. Saran tindak lanjut
            if (card.recommendation.isNotBlank()) {
                AnalystMarkdownText(text = card.recommendation)
            }

            // 8. Tombol aksi + salin teks
            val showPoBtn = card.suggestedPoLines.isNotEmpty() || card.isMutationRefused
            val showOpnameBtn = card.showOpnameAction
            val showCsvBtn = card.tableRows.isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showPoBtn) {
                    AnalystActionPill(
                        label = "Buat Draf Belanja",
                        isPrimary = true,
                        icon = {
                            FluentIcon(
                                resId = FluentIcons.CartRegular,
                                contentDescription = null,
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        onClick = { onOpenPoCart(card) },
                        modifier = Modifier.testTag("analyst_action_open_po_cart")
                    )
                }
                if (showOpnameBtn) {
                    AnalystActionPill(
                        label = "Cek Stok Opname",
                        isPrimary = false,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.FormatListBulleted,
                                contentDescription = null,
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        onClick = onOpenOpnameDetail,
                        modifier = Modifier.testTag("analyst_action_detail_opname")
                    )
                }
                if (showCsvBtn) {
                    AnalystActionPill(
                        label = "Simpan Tabel CSV",
                        isPrimary = false,
                        icon = {
                            FluentIcon(
                                resId = FluentIcons.Download,
                                contentDescription = null,
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        onClick = { onExportCsv(card) },
                        modifier = Modifier.testTag("analyst_action_export_csv")
                    )
                }
                AnalystActionPill(
                    label = if (copiedRecently) "Disalin" else "Salin",
                    isPrimary = false,
                    icon = {
                        Icon(
                            imageVector = if (copiedRecently) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Salin jawaban",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    onClick = {
                        if (copyableText.isNotBlank()) {
                            clipboard.setText(AnnotatedString(copyableText))
                            copiedRecently = true
                        }
                    },
                    modifier = Modifier.testTag("analyst_action_copy")
                )
            }
        }
    }
}

/**
 * Fallback tampilan jawaban teks polos saat pesan asisten belum memiliki kartu terstruktur (`card == null`),
 * sehingga tidak ada jawaban AI yang terlewat dari layar percakapan.
 */
@Composable
fun AnalystPlainResponse(
    message: AnalystChatMessage,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val clipboard = LocalClipboardManager.current
    var copiedRecently by remember { mutableStateOf(false) }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1800L)
            copiedRecently = false
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analyst_plain_response_${message.id}"),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardBackground,
        border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(alias.brandBackground2.copy(alpha = if (alias.isDark) 0.4f else 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = alias.brandForeground1,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "Asisten Toko",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnalystMarkdownText(text = message.text.ifBlank { "Siap membantu." })

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalystActionPill(
                    label = if (copiedRecently) "Disalin" else "Salin",
                    isPrimary = false,
                    icon = {
                        Icon(
                            imageVector = if (copiedRecently) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Salin jawaban",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    onClick = {
                        if (message.text.isNotBlank()) {
                            clipboard.setText(AnnotatedString(message.text))
                            copiedRecently = true
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun AnalystMarkdownText(
    text: String,
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lines = remember(text) { text.lines() }
    val baseStyle = if (isCompact) {
        MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp)
    } else {
        MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)
    }
    val linkColor = FluentTheme.alias.brandForeground1
    val textColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        lines.forEach { rawLine ->
            val line = rawLine.trimEnd()
            if (line.isBlank()) {
                Box(modifier = Modifier.height(2.dp))
            } else {
                val trimmed = line.trimStart()
                val isBullet = trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")
                val numberedMatch = Regex("^(\\d+[.)])\\s+(.+)$").find(trimmed)
                val cleanBody = when {
                    isBullet -> trimmed.drop(2).trimStart()
                    numberedMatch != null -> numberedMatch.groupValues[2]
                    trimmed.startsWith("### ") -> "**${trimmed.removePrefix("### ").trim()}**"
                    trimmed.startsWith("## ") -> "**${trimmed.removePrefix("## ").trim()}**"
                    else -> trimmed
                }
                val annotated = remember(cleanBody, linkColor) {
                    buildMarkdownAnnotatedString(cleanBody, linkColor)
                }

                if (isBullet || numberedMatch != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = numberedMatch?.groupValues?.get(1) ?: "•",
                            style = baseStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = linkColor
                        )
                        Text(
                            text = annotated,
                            style = baseStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = annotated,
                        style = baseStyle,
                        color = textColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun buildMarkdownAnnotatedString(
    raw: String,
    linkColor: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex("(\\*\\*[^*]+\\*\\*|https?://[^\\s)]+)")
    var cursor = 0
    for (m in tokenRegex.findAll(raw)) {
        if (m.range.first > cursor) {
            append(raw.substring(cursor, m.range.first))
        }
        val token = m.value
        if (token.startsWith("**") && token.endsWith("**") && token.length > 4) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append(token.substring(2, token.length - 2))
            }
        } else {
            withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                append(token)
            }
        }
        cursor = m.range.last + 1
    }
    if (cursor < raw.length) {
        append(raw.substring(cursor))
    }
}

@Composable
private fun AnalystKpiCell(
    metric: AnalystKpiMetric,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val valueColor = when (metric.tone) {
        AnalystTone.BRAND -> alias.brandForeground1
        AnalystTone.POSITIVE -> colors.emeraldText
        AnalystTone.WARNING -> colors.amberText
        AnalystTone.DANGER -> colors.roseText
        AnalystTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = metric.value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = metric.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AnalystCompactDataTable(
    headers: List<String>,
    rows: List<com.example.data.ai.analyst.AnalystTableRow>
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.inputBackground)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                headers.forEachIndexed { idx, h ->
                    val weight = when {
                        idx == 0 -> 1.35f
                        idx == headers.lastIndex -> 0.85f
                        else -> 1.0f
                    }
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (idx == headers.lastIndex) TextAlign.End else TextAlign.Start,
                        modifier = Modifier.weight(weight)
                    )
                }
            }
            rows.forEach { row ->
                HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val colCount = maxOf(headers.size, row.cells.size)
                    for (cIdx in 0 until colCount) {
                        val cellText = row.cells.getOrElse(cIdx) { "-" }
                        val weight = when {
                            cIdx == 0 -> 1.35f
                            cIdx == colCount - 1 -> 0.85f
                            else -> 1.0f
                        }
                        if (cIdx == colCount - 1 && row.badgeTone != AnalystTone.NEUTRAL) {
                            val (pillBg, pillFg) = when (row.badgeTone) {
                                AnalystTone.DANGER -> colors.roseBg to colors.roseText
                                AnalystTone.WARNING -> colors.amberBg to colors.amberText
                                AnalystTone.POSITIVE -> colors.emeraldBg to colors.emeraldText
                                AnalystTone.BRAND -> alias.brandBackground2 to alias.brandForeground1
                                AnalystTone.NEUTRAL -> colors.inputBackground to MaterialTheme.colorScheme.onSurface
                            }
                            Box(
                                modifier = Modifier.weight(weight),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Surface(shape = RoundedCornerShape(7.dp), color = pillBg) {
                                    Text(
                                        text = cellText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = pillFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = cellText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (cIdx == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (cIdx == 0) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (cIdx == colCount - 1) TextAlign.End else TextAlign.Start,
                                modifier = Modifier.weight(weight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalystActionPill(
    label: String,
    isPrimary: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isPrimary) 1.4.dp else 1.dp,
            color = if (isPrimary) FluentBlue else colors.cardBorder
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isPrimary) alias.brandForeground1 else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * Pengaturan rentang cek data & pertanyaan cepat (dibuka dari tombol '+' di kolom ketik).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalystContextFilterDrawer(
    currentFilter: AnalystContextFilter,
    warehouses: List<String>,
    onApply: (AnalystContextFilter) -> Unit,
    onRunTemplate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var periodDays by remember(currentFilter) { mutableIntStateOf(currentFilter.periodDays) }
    var leadTimeDays by remember(currentFilter) { mutableIntStateOf(currentFilter.leadTimeDays) }
    var warehouse by remember(currentFilter) { mutableStateOf(currentFilter.warehouse) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
                .testTag("analyst_context_filter_drawer"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pengaturan Cek Data Toko",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Rentang Waktu Data")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 30, 90).forEach { days ->
                        val active = periodDays == days
                        Surface(
                            onClick = { periodDays = days },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) alias.brandBackground1 else colors.inputBackground,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "$days Hari",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Perkiraan Lama Kirim Pemasok")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 5, 7, 14).forEach { lt ->
                        val active = leadTimeDays == lt
                        Surface(
                            onClick = { leadTimeDays = lt },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) alias.brandBackground1 else colors.inputBackground,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "$lt Hari",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            if (warehouses.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel("Pilih Gudang")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (listOf("") + warehouses).distinct().forEach { wh ->
                            val active = warehouse == wh
                            Surface(
                                onClick = { warehouse = wh },
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) alias.brandBackground1 else colors.inputBackground,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = wh.ifBlank { "Semua Gudang" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.dividerColor)

            FluentFieldLabel("Contoh Pertanyaan Cepat")
            val templates = listOf(
                "Cek barang yang stoknya minus atau harga modalnya masih kosong",
                "Cek selisih stok opname berjalan dan barang apa yang perlu dibeli",
                "Barang apa saja yang paling laris dan stoknya hampir habis?",
                "Cek tagihan pemasok dan perubahan harga beli terbaru"
            )
            templates.forEach { tpl ->
                Surface(
                    onClick = {
                        onApply(AnalystContextFilter(periodDays, warehouse, leadTimeDays))
                        onRunTemplate(tpl)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.inputBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = tpl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            FluentPrimaryButton(
                text = "Simpan Pengaturan",
                leadingIcon = FluentIcons.Checkmark,
                onClick = {
                    onApply(AnalystContextFilter(periodDays, warehouse, leadTimeDays))
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalystSkillInfoSheet(
    manifest: DataAnalystSkillManifest?,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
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
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Tentang Asisten Toko",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Asisten membantu Anda mengecek stok, barang hampir habis, hitungan untung-rugi, tagihan utang-piutang, stok opname, tanggal sekarang, hingga hitungan dagang harian. Asisten hanya membaca data sehingga stok dan harga toko tetap aman.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.inputBackground
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "YANG BISA DIBANTU",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForeground1
                    )
                    Text(
                        text = "Stok & gudang • Penjualan & margin • Piutang, hutang & giro • Stok opname • Barang hampir kedaluwarsa • Draf belanja PO • Tanggal & hitungan usaha",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            FluentSecondaryButton(
                text = "Tutup",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
