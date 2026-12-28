package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.ReceiptMode
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import java.util.Locale

/**
 * Panel terpadu Penyesuaian Harga Jual & Margin yang disatukan ke dalam Tahap 05
 * (Penerimaan Barang & GRN) sesuai alur hasil konfirmasi pengguna.
 *
 * Menggunakan ulang [computeRoundedSellPrice] agar perilaku pembulatan konsisten
 * dengan layar Wizard AI.
 */
@Composable
fun GoodsReceiptSellPricePanel(
    draft: GoodsReceiptDraft,
    onDraftChange: (GoodsReceiptDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var roundingStep by remember { mutableLongStateOf(500L) }

    val activeLines = remember(draft.lines) {
        draft.activeLines.filter { it.qty > 0 }
    }
    val belowCostCount = remember(activeLines) {
        activeLines.count { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            val sell = line.effectiveSellPrice
            !line.isBonusFree && buy > 0L && sell < buy
        }
    }
    val avgMarginPct = remember(activeLines) {
        val margins = activeLines.mapNotNull { line ->
            if (line.isBonusFree) null else line.marginPercent(ReceiptMode.ACTUAL)
        }
        if (margins.isEmpty()) null else margins.average()
    }

    val applyBulkMargin: (Double) -> Unit = { marginPct ->
        val updatedLines = draft.lines.map { line ->
            if (line.isRemovedFromPo || line.isBonusFree || line.qty <= 0) {
                line
            } else {
                val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
                if (buy <= 0L) {
                    line
                } else {
                    val nextSell = computeRoundedSellPrice(buy, marginPct, roundingStep)
                    line.copy(sellPrice = nextSell, stagingSellPrice = nextSell)
                }
            }
        }
        onDraftChange(draft.copy(lines = updatedLines))
    }

    FluentFormSection(
        title = "Penyesuaian Harga Jual & Margin",
        modifier = modifier.testTag("goods_receipt_pricing_panel")
    ) {
        // Ringkasan singkat margin & jumlah produk
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${activeLines.size} produk aktif",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = alias.neutralForeground1
            )
            Text(
                text = avgMarginPct?.let {
                    "Rata-rata margin ${String.format(Locale.US, "%.1f%%", it)}"
                } ?: "Margin belum dihitung",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = when {
                    belowCostCount > 0 -> colors.roseText
                    (avgMarginPct ?: 0.0) >= 10.0 -> colors.emeraldText
                    else -> colors.amberText
                }
            )
        }

        if (belowCostCount > 0) {
            FluentInfoBar(
                message = "$belowCostCount produk memiliki harga jual di bawah harga beli baru (rugi).",
                severity = InfoBarSeverity.WARNING,
                modifier = Modifier.testTag("goods_receipt_below_cost_warning")
            )
        }

        // Preset margin massal cepat (+10%, +15%, +20%, +25%)
        Text(
            text = "Terapkan margin cepat ke semua produk aktif:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(10, 15, 20, 25).forEach { pct ->
                FluentFilterChip(
                    label = "+$pct%",
                    selected = false,
                    onClick = { applyBulkMargin(pct.toDouble()) },
                    modifier = Modifier.testTag("grn_bulk_margin_$pct")
                )
            }
        }

        // Pilihan pembulatan harga jual
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Bulatkan:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            listOf(100L to "Rp100", 500L to "Rp500", 1000L to "Rp1.000").forEach { (step, label) ->
                FluentFilterChip(
                    label = label,
                    selected = roundingStep == step,
                    onClick = { roundingStep = step },
                    modifier = Modifier.testTag("grn_round_step_$step")
                )
            }
        }

        if (activeLines.isEmpty()) {
            Text(
                text = "Belum ada barang aktif untuk penyesuaian harga jual.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            HorizontalDivider(color = colors.dividerColor)
            activeLines.forEachIndexed { index, line ->
                if (index > 0) {
                    HorizontalDivider(color = alias.neutralStroke2)
                }
                SellPriceAdjustLineCard(
                    line = line,
                    onUpdateSellPrice = { newSell ->
                        val nextLines = draft.lines.map { existing ->
                            if (existing.lineId == line.lineId) {
                                existing.copy(sellPrice = newSell, stagingSellPrice = newSell)
                            } else {
                                existing
                            }
                        }
                        onDraftChange(draft.copy(lines = nextLines))
                    }
                )
            }
        }
    }
}

@Composable
private fun SellPriceAdjustLineCard(
    line: GoodsReceiptLineDraft,
    onUpdateSellPrice: (Long) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val newBuy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
    val oldBuy = line.previousBuyPrice
    val buyDelta = if (oldBuy > 0L && newBuy > 0L) newBuy - oldBuy else 0L
    val oldSell = line.previousSellPrice
    val currentSell = line.effectiveSellPrice
    val marginPct = line.marginPercent(ReceiptMode.ACTUAL)
    val isBelowCost = !line.isBonusFree && newBuy > 0L && currentSell < newBuy

    val (badgeBg, badgeFg, badgeText) = when {
        line.isBonusFree -> Triple(colors.navPillActiveBg, colors.accentBlue, "Bonus")
        isBelowCost -> Triple(colors.roseBg, colors.roseText, marginPct?.let {
            String.format(Locale.US, "Rugi %.1f%%", it)
        } ?: "Di Bawah Modal")
        marginPct == null -> Triple(colors.inputBackground, MaterialTheme.colorScheme.onSurfaceVariant, "Margin —")
        marginPct < 10.0 -> Triple(colors.amberBg, colors.amberText, String.format(Locale.US, "+%.1f%%", marginPct))
        else -> Triple(colors.emeraldBg, colors.emeraldText, String.format(Locale.US, "+%.1f%%", marginPct))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("grn_price_row_${line.lineId}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = line.displayName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = alias.neutralForeground1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg,
                border = BorderStroke(0.5.dp, badgeFg.copy(alpha = 0.25f))
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = buildString {
                        append("Beli: ")
                        if (oldBuy > 0L && oldBuy != newBuy) {
                            append(FormatUtils.formatRupiah(oldBuy))
                            append(" → ")
                        }
                        append(if (newBuy > 0L) FormatUtils.formatRupiah(newBuy) else "—")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = when {
                        buyDelta > 0L -> colors.roseText
                        buyDelta < 0L -> colors.emeraldText
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (oldSell > 0L) {
                        "Jual lama: ${FormatUtils.formatRupiah(oldSell)}"
                    } else {
                        "Jual lama: Belum diatur"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                modifier = Modifier.weight(0.95f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Harga Jual Baru (Rp)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FluentTextBox(
                    value = if (currentSell > 0L) currentSell.toString() else "",
                    onValueChange = { raw ->
                        if (raw.all(Char::isDigit)) {
                            onUpdateSellPrice(raw.toLongOrNull() ?: 0L)
                        }
                    },
                    placeholder = "0",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("grn_sell_price_input_${line.lineId}")
                )
            }
        }
    }
}
