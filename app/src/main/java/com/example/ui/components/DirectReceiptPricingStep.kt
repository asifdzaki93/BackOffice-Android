package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.ReceiptMode
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import java.util.Locale
import kotlin.math.abs

enum class PricingBulkScope(val label: String) {
    ALL("Semua Item"),
    NEW_ONLY("Produk Baru Saja")
}

internal fun computeRoundedSellPrice(cost: Long, marginPct: Double, roundingStep: Long): Long {
    if (cost <= 0L) return 0L
    val raw = cost * (1.0 + marginPct / 100.0)
    val step = roundingStep.coerceAtLeast(1L)
    return (((raw + step - 1.0).toLong() / step) * step).coerceAtLeast(cost)
}

/**
 * Langkah 5 Beli Langsung AI: Penyesuaian Harga Jual & Margin sebelum simpan akhir.
 * Menampilkan strip ringkasan margin, preset margin massal + pembulatan, serta daftar padat per item.
 */
@Composable
fun DirectReceiptPricingStep(
    draft: GoodsReceiptDraft,
    onDraftChange: (GoodsReceiptDraft) -> Unit,
    onSelectLineForPriceEdit: (GoodsReceiptLineDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var roundingStep by remember { mutableLongStateOf(500L) }
    var bulkScope by remember { mutableStateOf(PricingBulkScope.ALL) }

    val validLines = remember(draft.lines) { draft.lines.filter { it.qty > 0 } }
    val belowCostCount = remember(validLines) {
        validLines.count { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            val sell = line.effectiveSellPrice
            !line.isBonusFree && buy > 0L && sell < buy
        }
    }
    val priceJumpCount = remember(validLines) {
        validLines.count { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            val prev = line.previousBuyPrice
            !line.isBonusFree && prev > 0L && buy > prev &&
                ((buy - prev).toDouble() / prev.toDouble()) >= 0.10
        }
    }
    val totalEstGrossProfit = remember(validLines) {
        validLines.sumOf { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            val sell = line.effectiveSellPrice
            if (sell > 0L) (sell - buy) * line.qty.toLong() else 0L
        }
    }
    val avgMarginPct = remember(validLines) {
        val margins = validLines.mapNotNull { it.marginPercent(ReceiptMode.ACTUAL) }
        if (margins.isEmpty()) 0.0 else margins.average()
    }

    val applyBulkMargin: (Int) -> Unit = { pct ->
        val updated = draft.lines.map { line ->
            val targeted = when (bulkScope) {
                PricingBulkScope.ALL -> true
                PricingBulkScope.NEW_ONLY -> line.createNewMaster && line.matchedItemId == null
            }
            if (!targeted || line.isBonusFree) {
                line
            } else {
                val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
                val nextSell = computeRoundedSellPrice(buy, pct.toDouble(), roundingStep)
                if (nextSell > 0L) {
                    line.copy(sellPrice = nextSell, stagingSellPrice = nextSell)
                } else {
                    line
                }
            }
        }
        onDraftChange(draft.copy(lines = updated))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_receipt_step5_pricing"),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        // 1. Strip Ringkasan Margin 3-Kolom
        item(key = "pricing_summary_strip") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PricingKpiColumn(
                        value = String.format(Locale.US, "%.1f%%", avgMarginPct),
                        label = "Rata Margin",
                        valueColor = if (avgMarginPct >= 10.0) colors.emeraldText else colors.amberText,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = colors.dividerColor
                    )
                    PricingKpiColumn(
                        value = FormatUtils.formatRupiah(totalEstGrossProfit),
                        label = "Est. Laba",
                        valueColor = if (totalEstGrossProfit >= 0L) alias.brandForeground1 else colors.roseText,
                        modifier = Modifier.weight(1.25f)
                    )
                    VerticalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = colors.dividerColor
                    )
                    PricingKpiColumn(
                        value = "$belowCostCount SKU",
                        label = "Di Bawah HPP",
                        valueColor = if (belowCostCount > 0) colors.roseText else colors.emeraldText,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }
        }

        if (draft.hasSuspiciousSmallBuyPrices) {
            item(key = "pricing_small_price_alert") {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp)) {
                    SuspiciousSmallPriceBanner(
                        smallCount = draft.suspiciousSmallPriceLineCount,
                        onMultiplyThousand = {
                            onDraftChange(draft.multiplySuspiciousSmallPricesByThousand())
                        },
                        testTagPrefix = "pricing"
                    )
                }
            }
        }

        if (priceJumpCount > 0) {
            item(key = "pricing_jump_alert") {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp)) {
                    FluentInfoBar(
                        message = "$priceJumpCount barang mengalami kenaikan harga beli ≥ 10% dari pembelian sebelumnya. Cek harga jual agar untung tetap aman.",
                        severity = InfoBarSeverity.WARNING,
                        modifier = Modifier.testTag("pricing_price_jump_banner")
                    )
                }
            }
        }

        if (belowCostCount > 0) {
            item(key = "pricing_below_cost_alert") {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp)) {
                    FluentInfoBar(
                        message = "$belowCostCount item memiliki harga jual di bawah harga beli (HPP). Ketuk item atau pakai preset margin di bawah.",
                        severity = InfoBarSeverity.WARNING,
                        modifier = Modifier.testTag("pricing_below_cost_banner")
                    )
                }
            }
        }

        // 2. Bar Preset Margin Massal + Pembulatan + Target
        item(key = "pricing_bulk_controls") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TERAPKAN MARGIN CEPAT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PricingBulkScope.entries.forEach { scope ->
                                val active = bulkScope == scope
                                Surface(
                                    onClick = { bulkScope = scope },
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (active) alias.brandBackground2 else colors.inputBackground,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pricing_scope_${scope.name.lowercase()}")
                                ) {
                                    Text(
                                        text = scope.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (active) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(10, 15, 20, 25, 30).forEach { pct ->
                            Surface(
                                onClick = { applyBulkMargin(pct) },
                                shape = RoundedCornerShape(9.dp),
                                color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.7f),
                                border = BorderStroke(1.dp, FluentBlue.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pricing_bulk_margin_$pct")
                            ) {
                                Text(
                                    text = "+$pct%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = alias.brandForeground1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Pembulatan:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(100L to "Rp 100", 500L to "Rp 500", 1000L to "Rp 1.000").forEach { (step, label) ->
                            val active = roundingStep == step
                            Surface(
                                onClick = { roundingStep = step },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) alias.brandBackground1 else colors.inputBackground,
                                border = BorderStroke(1.dp, if (active) alias.brandBackground1 else colors.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pricing_round_$step")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Header Daftar
        item(key = "pricing_list_header") {
            Text(
                text = "DAFTAR HARGA JUAL (${validLines.size} SKU) • KETUK UNTUK UBAH",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)
            )
        }

        // 4. Baris Padat Penyesuaian Harga Jual
        itemsIndexed(
            items = validLines,
            key = { _, line -> line.lineId }
        ) { idx, line ->
            DirectReceiptPricingRow(
                index = idx,
                line = line,
                onEditPrice = { onSelectLineForPriceEdit(line) }
            )
        }
    }
}

@Composable
private fun PricingKpiColumn(
    value: String,
    label: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DirectReceiptPricingRow(
    index: Int,
    line: GoodsReceiptLineDraft,
    onEditPrice: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val buyPrice = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
    val sellPrice = line.effectiveSellPrice
    val marginPct = line.marginPercent(ReceiptMode.ACTUAL)
    val unitProfit = line.unitProfit(ReceiptMode.ACTUAL)
    val isBelowCost = buyPrice > 0L && sellPrice < buyPrice
    val isNew = line.createNewMaster && line.matchedItemId == null
    val buyDelta = if (line.previousBuyPrice > 0L && buyPrice > 0L && buyPrice != line.previousBuyPrice) {
        buyPrice - line.previousBuyPrice
    } else null

    val marginBg = when {
        isBelowCost -> colors.roseBg
        (marginPct ?: 0.0) >= 15.0 -> colors.emeraldBg
        else -> colors.amberBg
    }
    val marginFg = when {
        isBelowCost -> colors.roseText
        (marginPct ?: 0.0) >= 15.0 -> colors.emeraldText
        else -> colors.amberText
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("direct_receipt_pricing_row_$index"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onEditPrice)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Kiri: Nama + Lencana Baru/Master + Harga Beli & Harga Jual Lama
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = line.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (isNew) alias.brandBackground2 else colors.inputBackground
                        ) {
                            Text(
                                text = if (isNew) "Baru" else "Master",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isNew) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append("Beli: ${FormatUtils.formatRupiah(buyPrice)}/${line.stagingUnit.ifBlank { "pcs" }}")
                            if (buyDelta != null) {
                                val sign = if (buyDelta > 0L) "+" else "-"
                                append(" ($sign${FormatUtils.formatRupiah(abs(buyDelta))})")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if ((buyDelta ?: 0L) > 0L) colors.amberText else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (line.previousSellPrice > 0L) {
                        Text(
                            text = "Jual lama: ${FormatUtils.formatRupiah(line.previousSellPrice)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                }

                // Kanan: Pil Harga Jual Baru + Lencana Margin %
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onEditPrice,
                        shape = RoundedCornerShape(9.dp),
                        color = if (isBelowCost) colors.roseBg else alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f),
                        border = BorderStroke(1.dp, if (isBelowCost) colors.roseText.copy(alpha = 0.45f) else FluentBlue.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .widthIn(min = 104.dp)
                            .testTag("pricing_edit_btn_$index")
                    ) {
                        Text(
                            text = if (sellPrice > 0L) FormatUtils.formatRupiah(sellPrice) else "Atur Harga",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (isBelowCost) colors.roseText else alias.brandForeground1,
                            textAlign = TextAlign.End,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (sellPrice > 0L) {
                            Text(
                                text = (if (unitProfit >= 0L) "+" else "-") + FormatUtils.formatRupiah(abs(unitProfit)),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (unitProfit >= 0L) colors.emeraldText else colors.roseText
                            )
                        }
                        if (marginPct != null) {
                            Surface(shape = RoundedCornerShape(6.dp), color = marginBg) {
                                Text(
                                    text = String.format(Locale.US, "%+.1f%%", marginPct),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = marginFg,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                color = colors.dividerColor,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }
    }
}

/**
 * Micro-Drawer Edit Harga Jual untuk satu produk dengan kalkulator margin & pembulatan real-time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectReceiptPriceAdjustDrawer(
    line: GoodsReceiptLineDraft,
    onApply: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val buyPrice = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
    var sellPriceText by remember(line.lineId) {
        val current = line.effectiveSellPrice
        mutableStateOf(if (current > 0L) current.toString() else "")
    }
    var roundingStep by remember { mutableLongStateOf(500L) }

    val parsedSell = sellPriceText.toLongOrNull() ?: 0L
    val profit = if (parsedSell > 0L) parsedSell - buyPrice else 0L
    val marginPct = if (buyPrice > 0L && parsedSell > 0L) {
        ((parsedSell - buyPrice).toDouble() / buyPrice.toDouble()) * 100.0
    } else null
    val isBelowCost = buyPrice > 0L && parsedSell > 0L && parsedSell < buyPrice

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        FluentDrawerStickyLayout(
            modifier = Modifier.testTag("direct_receipt_price_drawer"),
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Sesuaikan Harga Jual",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${line.displayName} • Beli ${FormatUtils.formatRupiah(buyPrice)}/${line.stagingUnit.ifBlank { "pcs" }}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            body = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Harga Jual Baru (Rp)")
                        FluentTextBox(
                            value = sellPriceText,
                            onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) sellPriceText = it },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("pricing_drawer_input")
                        )
                    }

                    // Preset margin cepat
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel("Preset Margin Cepat")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(10, 15, 20, 25, 30).forEach { pct ->
                                Surface(
                                    onClick = {
                                        val next = computeRoundedSellPrice(buyPrice, pct.toDouble(), roundingStep)
                                        if (next > 0L) sellPriceText = next.toString()
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pricing_drawer_margin_$pct")
                                ) {
                                    Text(
                                        text = "+$pct%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = alias.brandForeground1,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Pembulatan
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Bulatkan:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(100L to "Rp 100", 500L to "Rp 500", 1000L to "Rp 1.000").forEach { (step, label) ->
                            val active = roundingStep == step
                            Surface(
                                onClick = {
                                    roundingStep = step
                                    if (parsedSell > 0L) {
                                        val rounded = (((parsedSell + step - 1L) / step) * step)
                                        sellPriceText = rounded.toString()
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) alias.brandBackground1 else colors.inputBackground,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Ringkasan Margin & Laba Live
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isBelowCost) colors.roseBg else colors.inputBackground
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isBelowCost) "Peringatan: Harga di bawah HPP!" else "Laba per ${line.stagingUnit.ifBlank { "pcs" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isBelowCost) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isBelowCost) colors.roseText else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (line.previousSellPrice > 0L) {
                                    Text(
                                        text = "Harga jual lama: ${FormatUtils.formatRupiah(line.previousSellPrice)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (profit >= 0L) "+" else "-") + FormatUtils.formatRupiah(abs(profit)),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (profit >= 0L) colors.emeraldText else colors.roseText
                                )
                                marginPct?.let { pct ->
                                    Text(
                                        text = String.format(Locale.US, "Margin %+.1f%%", pct),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (pct >= 0.0) colors.emeraldText else colors.roseText
                                    )
                                }
                            }
                        }
                    }
                }
            },
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentSecondaryButton(
                        text = "Batal",
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.9f)
                    )
                    FluentPrimaryButton(
                        text = "Terapkan",
                        leadingIcon = FluentIcons.Checkmark,
                        onClick = { onApply(parsedSell.coerceAtLeast(0L)) },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("pricing_drawer_apply")
                    )
                }
            }
        )
    }
}

@Composable
internal fun SuspiciousSmallPriceBanner(
    smallCount: Int,
    onMultiplyThousand: () -> Unit,
    testTagPrefix: String
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_small_price_banner"),
        shape = RoundedCornerShape(12.dp),
        color = colors.amberBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, colors.amberText.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Harga beli sangat kecil (< Rp 500)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.amberText
                )
                Text(
                    text = "$smallCount item mungkin terbaca tanpa tiga nol ribuan (misal Rp20 untuk Rp20.000).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                onClick = onMultiplyThousand,
                shape = RoundedCornerShape(8.dp),
                color = FluentBlue,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTagPrefix}_multiply_thousand_btn")
            ) {
                Text(
                    text = "Kalikan x1.000",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

