package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptMode
import com.example.data.api.MasterLookupStore
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme

enum class DirectReceiptStep(
    val number: Int,
    val shortLabel: String,
    val fullLabel: String
) {
    CAPTURE(1, "Foto", "Foto Struk"),
    SUPPLIER(2, "Pemasok", "Pemasok"),
    ITEMS(3, "Item", "Cek Item"),
    REVIEW(4, "Faktur", "Faktur & Bayar"),
    PRICING(5, "Jual", "Penyesuaian Harga Jual")
}

/**
 * Indikator Stepper 4-langkah deterministik khas Fluent 2 yang selalu terjangkar di bawah Top Bar.
 * Setiap langkah dapat diketuk langsung (minimum target sentuh 48dp) dengan semantik aksesibilitas jelas.
 */
@Composable
fun DirectReceiptStepperBar(
    activeStep: DirectReceiptStep,
    completedSteps: Set<DirectReceiptStep>,
    onSelectStep: (DirectReceiptStep) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val steps = DirectReceiptStep.entries

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("direct_receipt_stepper_bar"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEachIndexed { index, step ->
                    val isActive = step == activeStep
                    val isDone = step in completedSteps && !isActive
                    val circleBg = when {
                        isActive -> FluentBlue
                        isDone -> FluentEmerald
                        else -> colors.inputBackground
                    }
                    val circleFg = when {
                        isActive || isDone -> Color.White
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Tab) { onSelectStep(step) }
                            .semantics {
                                role = Role.Tab
                                selected = isActive
                                stateDescription = "Langkah ${step.number} dari ${steps.size}: ${step.fullLabel}"
                            }
                            .padding(horizontal = 3.dp, vertical = 4.dp)
                            .testTag("direct_receipt_step_${step.number}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(circleBg)
                                .border(
                                    width = if (isActive) 0.dp else 1.dp,
                                    color = if (isActive || isDone) Color.Transparent else colors.cardBorder,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isDone) {
                                FluentIcon(
                                    resId = FluentIcons.Checkmark,
                                    contentDescription = "Selesai",
                                    tint = circleFg,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else {
                                Text(
                                    text = step.number.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = circleFg
                                )
                            }
                        }
                        Text(
                            text = step.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isActive -> alias.brandForeground1
                                isDone -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                    }

                    if (index < steps.lastIndex) {
                        val connectorCompleted = step in completedSteps || step.ordinal < activeStep.ordinal
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 16.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(
                                    if (connectorCompleted) FluentBlue.copy(alpha = 0.65f) else colors.dividerColor
                                )
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.dividerColor)
        }
    }
}

/**
 * Baris item datar 3-kolom padat khusus Langkah 3 (Cek Item) Beli Langsung • Foto Struk AI:
 * - Kiri: Nama item + @ Rp harga/satuan (+ teks struk asli jika berbeda)
 * - Tengah: Lencana status dapat diketuk (Cocok / Perlu Pilih / Baru)
 * - Kanan: Stepper gabungan [ − | qty | + ] satuan + Subtotal tebal tabular di bawahnya.
 */
@Composable
fun DirectReceiptCompactItemRow(
    index: Int,
    line: GoodsReceiptLineDraft,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onOpenReconcileDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val unitDisplay = line.stagingUnit.ifBlank { "pcs" }
    val unitPrice = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
    val lineTotal = line.lineTotal(ReceiptMode.ACTUAL)

    val (badgeText, badgeFg, badgeBg) = when {
        line.matchedItemId != null && line.matchStatus == MatchStatus.MATCHED ->
            Triple("Cocok", colors.emeraldText, colors.emeraldBg)
        line.matchStatus == MatchStatus.AMBIGUOUS ->
            Triple("Perlu Cek", colors.amberText, colors.amberBg)
        else ->
            Triple("Baru", alias.brandForeground1, alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f))
    }

    val showRawCue = line.rawName.isNotBlank() &&
        !line.rawName.equals(line.displayName, ignoreCase = true)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("direct_receipt_item_row_${line.lineId}"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenReconcileDrawer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Kolom Kiri: Nama item + harga satuan + teks struk asli + lencana alasan/peringatan
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = line.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (line.isBonusFree) {
                            "Bonus / Gratis"
                        } else {
                            "@ ${if (unitPrice > 0L) FormatUtils.formatRupiah(unitPrice) else "Rp 0"}/$unitDisplay"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (line.isBonusFree) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showRawCue) {
                        Text(
                            text = "Struk: ${line.rawName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val reasonChips = remember(line.matchReason, line.lineFlags, line.aiMatchNote) {
                        buildList {
                            line.lineFlags.forEach { if (it.isNotBlank()) add(it) }
                            val note = line.matchReason.ifBlank { line.aiMatchNote }
                            if (note.isNotBlank() &&
                                note != "Barang baru" &&
                                none { it.equals(note, ignoreCase = true) }
                            ) {
                                add(note)
                            }
                        }.distinct().take(2)
                    }
                    if (reasonChips.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            reasonChips.forEach { chip ->
                                val isWarning = chip.contains("Beda", true) ||
                                    chip.contains("selisih", true) ||
                                    chip.contains("naik", true) ||
                                    chip.contains("cek", true)
                                val isGood = chip.contains("bonus", true) ||
                                    chip.contains("barcode", true) ||
                                    chip.contains("turun", true)
                                val fg = when {
                                    isWarning -> colors.amberText
                                    isGood -> colors.emeraldText
                                    else -> alias.brandForeground1
                                }
                                val bg = when {
                                    isWarning -> colors.amberBg
                                    isGood -> colors.emeraldBg
                                    else -> alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f)
                                }
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = bg
                                ) {
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    } else if (line.createNewMaster && (line.stagingDivision.isNotBlank() || line.stagingGroup.isNotBlank())) {
                        val metaCue = remember(line.stagingDivision, line.stagingGroup) {
                            val lookups = MasterLookupStore.current
                            val divLabel = line.stagingDivision.takeIf { it.isNotBlank() }
                                ?.let { lookups.resolveDivisionName(it, fallback = it) }
                            val grpLabel = line.stagingGroup.takeIf { it.isNotBlank() }
                                ?.let { lookups.resolveGroupName(it, fallback = it) }
                            listOfNotNull(divLabel, grpLabel).joinToString(" • ")
                        }
                        if (metaCue.isNotBlank()) {
                            Text(
                                text = metaCue,
                                style = MaterialTheme.typography.labelSmall,
                                color = alias.brandForeground1.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Kolom Tengah: Lencana Status (tap untuk cocokkan / buat master baru)
                Surface(
                    onClick = onOpenReconcileDrawer,
                    shape = RoundedCornerShape(7.dp),
                    color = badgeBg,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("direct_receipt_item_badge_$index")
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Kolom Kanan: Joined Stepper + satuan + Subtotal tebal
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ReceiptJoinedStepper(
                            index = index,
                            qty = line.qty,
                            onDecrement = onDecrement,
                            onIncrement = onIncrement,
                            onClickQty = onOpenReconcileDrawer
                        )
                        Text(
                            text = unitDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.widthIn(min = 24.dp, max = 38.dp)
                        )
                    }
                    Text(
                        text = FormatUtils.formatRupiah(lineTotal),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
            HorizontalDivider(
                color = colors.dividerColor,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }
    }
}

@Composable
private fun ReceiptJoinedStepper(
    index: Int,
    qty: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onClickQty: () -> Unit
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .border(1.dp, colors.cardBorder, shape)
            .background(MaterialTheme.colorScheme.surface),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(width = 30.dp, height = 30.dp)
                .clickable(role = Role.Button, onClick = onDecrement)
                .testTag("direct_receipt_dec_$index"),
            contentAlignment = Alignment.Center
        ) {
            FluentIcon(
                resId = FluentIcons.SubtractSmall,
                contentDescription = "Kurangi jumlah",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
        VerticalDivider(modifier = Modifier.height(20.dp), color = colors.dividerColor)
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .widthIn(min = 32.dp)
                .height(30.dp)
                .clickable(role = Role.Button, onClick = onClickQty)
                .padding(horizontal = 6.dp)
                .testTag("direct_receipt_qty_$index"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = qty.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
        VerticalDivider(modifier = Modifier.height(20.dp), color = colors.dividerColor)
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(width = 30.dp, height = 30.dp)
                .clickable(role = Role.Button, onClick = onIncrement)
                .testTag("direct_receipt_inc_$index"),
            contentAlignment = Alignment.Center
        ) {
            FluentIcon(
                resId = FluentIcons.AddSmall,
                contentDescription = "Tambah jumlah",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Micro-Drawer Rekonsiliasi & Edit Baris Item:
 * Memungkinkan operator mencocokkan hasil OCR ke Master Katalog ATAU menandai sebagai Barang Baru (Draf),
 * sekaligus mengubah qty, satuan, harga beli aktual, dan harga jual (untuk barang baru).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectReceiptLineReconcileDrawer(
    line: GoodsReceiptLineDraft,
    catalogItems: List<MasterItemEntity>,
    availableUnits: List<String>,
    onApply: (GoodsReceiptLineDraft) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    var createNewMode by remember(line.lineId) {
        mutableStateOf(line.createNewMaster && line.matchedItemId == null)
    }
    var selectedMasterId by remember(line.lineId) { mutableStateOf(line.matchedItemId) }
    var selectedMasterName by remember(line.lineId) { mutableStateOf(line.matchedItemName) }
    var searchQuery by remember(line.lineId) { mutableStateOf("") }

    var stagingName by remember(line.lineId) { mutableStateOf(line.stagingName.ifBlank { line.rawName }) }
    var stagingAlias by remember(line.lineId) { mutableStateOf(line.stagingAlias) }
    var stagingBarcode by remember(line.lineId) { mutableStateOf(line.stagingBarcode) }
    var stagingDivision by remember(line.lineId) { mutableStateOf(line.stagingDivision) }
    var stagingGroup by remember(line.lineId) { mutableStateOf(line.stagingGroup) }
    var stagingRack by remember(line.lineId) { mutableStateOf(line.stagingRack) }
    var unitText by remember(line.lineId) { mutableStateOf(line.stagingUnit.ifBlank { "pcs" }) }
    var qtyText by remember(line.lineId) { mutableStateOf(line.qty.coerceAtLeast(1).toString()) }
    var priceText by remember(line.lineId) {
        val current = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
        mutableStateOf(if (current > 0L) current.toString() else "")
    }
    var sellPriceText by remember(line.lineId) {
        val sell = line.effectiveSellPrice
        mutableStateOf(if (sell > 0L) sell.toString() else "")
    }

    val lookups = MasterLookupStore.current
    val divisionPairs = remember(lookups) { lookups.divisions.allPairs().take(20) }
    val groupPairs = remember(lookups, stagingDivision) {
        lookups.groupsForDivision(stagingDivision).take(20)
    }
    val rackPairs = remember(lookups) { lookups.racks.allPairs().take(16) }

    val unitChoices = remember(unitText, availableUnits) {
        (listOf(unitText, "pcs", "dus", "box", "pack", "karton", "lusin", "kg") + availableUnits)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(8)
    }

    val candidateList = remember(line.candidates, catalogItems, searchQuery) {
        val merged = (line.candidates + catalogItems).distinctBy { it.id }
        val q = searchQuery.trim()
        if (q.isEmpty()) merged.take(15)
        else merged.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.sku.contains(q, ignoreCase = true) ||
                it.id.contains(q, ignoreCase = true)
        }.take(15)
    }

    val candidateIds = remember(line.candidates) { line.candidates.map { it.id }.toSet() }
    val parsedQty = (qtyText.toIntOrNull() ?: 1).coerceIn(1, 99999)
    val parsedPrice = priceText.toLongOrNull() ?: 0L
    val liveSubtotal = parsedQty.toLong() * parsedPrice

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        FluentDrawerStickyLayout(
            modifier = Modifier.testTag("direct_receipt_reconcile_drawer"),
            header = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = line.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (line.rawName.isNotBlank()) {
                            Text(
                                text = "Teks terbaca di struk: \"${line.rawName}\"",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (line.aiMatchNote.isNotBlank()) {
                            Text(
                                text = "AI: ${line.aiMatchNote}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = alias.brandForeground1
                            )
                        }
                    }

                    // Segmented Switch: Cocokkan Master vs Barang Baru (Draf)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = colors.inputBackground
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DrawerModeTab(
                                label = "Cocokkan Master",
                                selected = !createNewMode,
                                onClick = { createNewMode = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reconcile_mode_match")
                            )
                            DrawerModeTab(
                                label = "Barang Baru (Draf)",
                                selected = createNewMode,
                                onClick = {
                                    createNewMode = true
                                    selectedMasterId = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reconcile_mode_new")
                            )
                        }
                    }
                }
            },
            body = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!createNewMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FluentSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Cari nama atau SKU di Master...",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reconcile_catalog_search")
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (candidateList.isEmpty()) {
                                        Text(
                                            text = "Tidak ditemukan di Master. Beralih ke tab \"Barang Baru (Draf)\" untuk mendaftarkannya.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    } else {
                                        candidateList.forEachIndexed { idx, item ->
                                            if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                            val isPicked = selectedMasterId == item.id
                                            val isAiCandidate = item.id in candidateIds
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clickable(role = Role.RadioButton) {
                                                        selectedMasterId = item.id
                                                        selectedMasterName = item.name
                                                        if (item.unit.isNotBlank()) unitText = item.unit
                                                        if (priceText.isBlank() && item.cost > 0L) priceText = item.cost.toString()
                                                        if (item.price > 0L) sellPriceText = item.price.toString()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.name,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = if (isPicked) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (isPicked) alias.brandForeground1 else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "SKU: ${item.sku.ifBlank { item.id }} • ${item.unit.ifBlank { "pcs" }}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (isAiCandidate) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = alias.brandBackground2.copy(alpha = 0.65f)
                                                    ) {
                                                        Text(
                                                            text = "Saran AI",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = alias.brandForeground1,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (isPicked) {
                                                    FluentIcon(
                                                        resId = FluentIcons.Checkmark,
                                                        contentDescription = "Terpilih",
                                                        tint = alias.brandForeground1,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Metadata produk baru sudah diisi AI dari referensi database. Tinjau sebelum disimpan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = alias.brandForeground1
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Nama Master Barang Baru")
                                FluentTextBox(
                                    value = stagingName,
                                    onValueChange = { stagingName = it },
                                    placeholder = "Nama produk di katalog",
                                    modifier = Modifier.testTag("reconcile_new_name_input")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FluentFieldLabel("Alias / Nama Singkat")
                                    FluentTextBox(
                                        value = stagingAlias,
                                        onValueChange = { stagingAlias = it.take(40) },
                                        placeholder = "Contoh: Indomie Grg",
                                        modifier = Modifier.testTag("reconcile_alias_input")
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FluentFieldLabel("Barcode Pabrik")
                                    FluentTextBox(
                                        value = stagingBarcode,
                                        onValueChange = { stagingBarcode = it.take(32) },
                                        placeholder = "Opsional",
                                        modifier = Modifier.testTag("reconcile_barcode_input")
                                    )
                                }
                            }
                            if (divisionPairs.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    FluentFieldLabel("Divisi")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        divisionPairs.forEach { (code, name) ->
                                            val active = stagingDivision.equals(code, ignoreCase = true) ||
                                                stagingDivision.equals(name, ignoreCase = true)
                                            Surface(
                                                onClick = {
                                                    stagingDivision = code
                                                    val validForDiv = lookups.groupsForDivision(code)
                                                    if (validForDiv.none { it.first.equals(stagingGroup, true) }) {
                                                        stagingGroup = validForDiv.firstOrNull()?.first.orEmpty()
                                                    }
                                                },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (active) alias.brandBackground1 else colors.inputBackground,
                                                border = BorderStroke(1.dp, if (active) alias.brandBackground1 else colors.cardBorder),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("reconcile_div_chip_$code")
                                            ) {
                                                Text(
                                                    text = name.ifBlank { code },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (groupPairs.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    FluentFieldLabel("Kelompok")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        groupPairs.forEach { (code, name) ->
                                            val active = stagingGroup.equals(code, ignoreCase = true) ||
                                                stagingGroup.equals(name, ignoreCase = true)
                                            Surface(
                                                onClick = { stagingGroup = code },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (active) alias.brandBackground1 else colors.inputBackground,
                                                border = BorderStroke(1.dp, if (active) alias.brandBackground1 else colors.cardBorder),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("reconcile_grp_chip_$code")
                                            ) {
                                                Text(
                                                    text = name.ifBlank { code },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (rackPairs.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    FluentFieldLabel("Rak (Opsional)")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        rackPairs.forEach { (code, name) ->
                                            val active = stagingRack.equals(code, ignoreCase = true) ||
                                                stagingRack.equals(name, ignoreCase = true)
                                            Surface(
                                                onClick = { stagingRack = if (active) "" else code },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (active) alias.brandBackground1 else colors.inputBackground,
                                                border = BorderStroke(1.dp, if (active) alias.brandBackground1 else colors.cardBorder),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text(
                                                    text = name.ifBlank { code },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Harga Jual Master (Rp, Opsional)")
                                FluentTextBox(
                                    value = sellPriceText,
                                    onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) sellPriceText = it },
                                    placeholder = "0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.testTag("reconcile_sell_price_input")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.dividerColor)

                    // Jumlah & Harga Beli Aktual
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(0.8f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Jumlah")
                            FluentTextBox(
                                value = qtyText,
                                onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) qtyText = it },
                                placeholder = "1",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.testTag("reconcile_qty_input")
                            )
                        }
                        Column(modifier = Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Harga Beli / ${unitText.ifBlank { "pcs" }} (Rp)")
                            FluentTextBox(
                                value = priceText,
                                onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) priceText = it },
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.testTag("reconcile_price_input")
                            )
                        }
                    }

                    // Pilihan Satuan Cepat
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel("Satuan")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            unitChoices.forEach { u ->
                                val active = u.equals(unitText, ignoreCase = true)
                                Surface(
                                    onClick = { unitText = u },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (active) alias.brandBackground1 else colors.inputBackground,
                                    border = BorderStroke(1.dp, if (active) alias.brandBackground1 else colors.cardBorder),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = u,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Ringkasan Subtotal Live
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = colors.inputBackground
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subtotal ($parsedQty ${unitText.ifBlank { "pcs" }})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatRupiah(liveSubtotal),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = alias.brandForeground1
                            )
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
                        text = "Hapus",
                        leadingIcon = FluentIcons.Delete,
                        onClick = onDelete,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("reconcile_delete_button")
                    )
                    FluentPrimaryButton(
                        text = "Terapkan",
                        leadingIcon = FluentIcons.Checkmark,
                        onClick = {
                            val cleanUnit = unitText.trim().ifBlank { "pcs" }
                            val parsedSell = sellPriceText.toLongOrNull() ?: 0L
                            val updated = if (createNewMode || selectedMasterId == null) {
                                val cleanName = stagingName.trim().ifBlank { line.rawName }
                                line.copy(
                                    matchStatus = MatchStatus.NEW,
                                    matchedItemId = null,
                                    matchedItemName = cleanName,
                                    createNewMaster = true,
                                    stagingName = cleanName,
                                    stagingUnit = cleanUnit,
                                    stagingSellPrice = parsedSell,
                                    stagingDivision = stagingDivision.trim(),
                                    stagingGroup = stagingGroup.trim(),
                                    stagingRack = stagingRack.trim(),
                                    stagingAlias = stagingAlias.trim(),
                                    stagingBarcode = stagingBarcode.trim(),
                                    sellPrice = parsedSell,
                                    qty = parsedQty,
                                    actualUnitPrice = parsedPrice
                                )
                            } else {
                                val master = catalogItems.firstOrNull { it.id == selectedMasterId }
                                line.copy(
                                    matchStatus = MatchStatus.MATCHED,
                                    matchedItemId = selectedMasterId,
                                    matchedItemName = master?.name ?: selectedMasterName,
                                    createNewMaster = false,
                                    stagingName = master?.name ?: selectedMasterName,
                                    stagingUnit = cleanUnit,
                                    stagingSellPrice = parsedSell.takeIf { it > 0L } ?: (master?.price ?: line.stagingSellPrice),
                                    previousSellPrice = master?.price ?: line.previousSellPrice,
                                    previousBuyPrice = master?.cost?.takeIf { it > 0L } ?: line.previousBuyPrice,
                                    sellPrice = parsedSell.takeIf { it > 0L } ?: (master?.price ?: line.sellPrice),
                                    qty = parsedQty,
                                    actualUnitPrice = parsedPrice
                                )
                            }
                            onApply(updated)
                        },
                        modifier = Modifier
                            .weight(1.35f)
                            .testTag("reconcile_apply_button")
                    )
                }
            }
        )
    }
}

/**
 * Micro-Drawer Tambah Barang Manual di Langkah 3 (dari Katalog Master atau Barang Baru Draf).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectReceiptAddItemDrawer(
    catalogItems: List<MasterItemEntity>,
    onAddLine: (GoodsReceiptLineDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var newMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newUnit by remember { mutableStateOf("pcs") }
    var newPriceText by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }

    val filtered = remember(catalogItems, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) catalogItems.take(30)
        else catalogItems.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.sku.contains(q, ignoreCase = true) ||
                it.id.contains(q, ignoreCase = true)
        }.take(30)
    }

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
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
                .testTag("direct_receipt_add_item_drawer"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Tambah Barang ke Struk",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.inputBackground
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DrawerModeTab(
                        label = "Dari Katalog",
                        selected = !newMode,
                        onClick = { newMode = false },
                        modifier = Modifier.weight(1f)
                    )
                    DrawerModeTab(
                        label = "Barang Baru (Draf)",
                        selected = newMode,
                        onClick = { newMode = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!newMode) {
                FluentSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Cari nama barang atau SKU...",
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(role = Role.Button) {
                                    onAddLine(
                                        GoodsReceiptLineDraft(
                                            lineId = "manual_${System.nanoTime()}",
                                            rawName = item.name,
                                            matchStatus = MatchStatus.MATCHED,
                                            matchedItemId = item.id,
                                            matchedItemName = item.name,
                                            candidates = listOf(item),
                                            createNewMaster = false,
                                            stagingName = item.name,
                                            stagingUnit = item.unit.ifBlank { "pcs" },
                                            stagingSellPrice = item.price,
                                            qty = 1,
                                            estimatedUnitPrice = item.cost.takeIf { it > 0L },
                                            actualUnitPrice = item.cost.coerceAtLeast(0L),
                                            sellPrice = item.price
                                        )
                                    )
                                    onDismiss()
                                }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "SKU: ${item.sku.ifBlank { item.id }} • ${item.unit.ifBlank { "pcs" }} • Modal ${FormatUtils.formatRupiah(item.cost)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FluentIcon(
                                resId = FluentIcons.AddSmall,
                                contentDescription = "Tambah ${item.name}",
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        HorizontalDivider(color = colors.dividerColor)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Nama Barang Baru", required = true)
                        FluentTextBox(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = "Contoh: Minyak Goreng 2L"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Qty")
                            FluentTextBox(
                                value = qtyText,
                                onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) qtyText = it },
                                placeholder = "1",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Satuan")
                            FluentTextBox(
                                value = newUnit,
                                onValueChange = { newUnit = it },
                                placeholder = "pcs"
                            )
                        }
                        Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Harga Beli (Rp)")
                            FluentTextBox(
                                value = newPriceText,
                                onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) newPriceText = it },
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                    FluentPrimaryButton(
                        text = "Tambah ke Daftar",
                        leadingIcon = FluentIcons.Add,
                        enabled = newName.trim().isNotBlank(),
                        onClick = {
                            val clean = newName.trim()
                            onAddLine(
                                GoodsReceiptLineDraft(
                                    lineId = "manual_${System.nanoTime()}",
                                    rawName = clean,
                                    matchStatus = MatchStatus.NEW,
                                    matchedItemId = null,
                                    matchedItemName = clean,
                                    createNewMaster = true,
                                    stagingName = clean,
                                    stagingUnit = newUnit.trim().ifBlank { "pcs" },
                                    qty = (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1),
                                    actualUnitPrice = newPriceText.toLongOrNull() ?: 0L
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) FluentBlue else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Sticky Footer Wizard (zona ibu jari mobile + navigationBarsPadding & imePadding).
 * Menampilkan total live + tombol Kembali dan Lanjut / Simpan Belanja.
 */
@Composable
fun DirectReceiptWizardFooter(
    activeStep: DirectReceiptStep,
    skuCount: Int,
    totalUnits: Int,
    grandTotal: Long,
    isBusy: Boolean,
    isAiScanning: Boolean,
    submitStepLabel: String?,
    submitError: String?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("direct_receipt_wizard_footer"),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            HorizontalDivider(color = colors.dividerColor)
            if (!submitError.isNullOrBlank()) {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp)) {
                    FluentInfoBar(
                        message = submitError,
                        severity = InfoBarSeverity.ERROR,
                        modifier = Modifier.testTag("goods_receipt_submit_error_banner")
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = if (skuCount > 0) {
                            "Total ($skuCount SKU • $totalUnits unit)"
                        } else {
                            "Langkah ${activeStep.number} dari ${DirectReceiptStep.entries.size}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (skuCount > 0 || grandTotal > 0L) {
                            FormatUtils.formatRupiah(grandTotal)
                        } else {
                            activeStep.fullLabel
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("goods_receipt_total_text")
                    )
                }

                if (activeStep != DirectReceiptStep.CAPTURE) {
                    FluentSecondaryButton(
                        text = "Kembali",
                        enabled = !isBusy && !isAiScanning,
                        onClick = onPrevious,
                        modifier = Modifier.testTag("direct_receipt_prev_btn")
                    )
                }

                if (activeStep == DirectReceiptStep.PRICING) {
                    FluentPrimaryButton(
                        text = when {
                            isBusy -> submitStepLabel?.ifBlank { "Menyimpan..." } ?: "Menyimpan..."
                            !submitError.isNullOrBlank() -> "Coba Ulang"
                            else -> "Simpan Belanja"
                        },
                        leadingIcon = FluentIcons.CheckmarkCircleFilled,
                        enabled = !isBusy && !isAiScanning,
                        containerColor = FluentEmerald,
                        onClick = onSubmit,
                        modifier = Modifier.testTag("goods_receipt_submit_button")
                    )
                } else {
                    FluentPrimaryButton(
                        text = "Lanjut",
                        enabled = !isBusy && !isAiScanning,
                        onClick = onNext,
                        modifier = Modifier.testTag("direct_receipt_next_btn")
                    )
                }
            }
        }
    }
}
