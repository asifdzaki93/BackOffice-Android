package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.StockPolicy
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme

/**
 * Bottom Sheet Drawer Fluent 2 untuk memfilter produk in-memory secara instan
 * dan memasukkannya massal ke Draft Pembelian tanpa dropdown satu-persatu.
 * Pola mobile-first: Sticky Header (+Reset) -> Compact Scrollable Body -> Sticky Primary CTA.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseCatalogFilterDialog(
    catalogItems: List<MasterItemEntity>,
    initialSupplier: String = "Semua",
    onDismiss: () -> Unit,
    onInsertItems: (Map<String, Int>) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val supplierOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.supplier.trim() }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
            .sorted()
    }
    val categoryOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.category.trim() }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
            .sorted()
    }
    val groupOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.groupName.trim() }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
            .sorted()
    }
    val stockOptions = remember { listOf("Semua", "Menipis", "Habis", "Perlu Restok", "Tersedia", "Over Stok") }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSupplier by remember(initialSupplier, supplierOptions) {
        mutableStateOf(
            if (initialSupplier.isNotBlank() && supplierOptions.any { it.equals(initialSupplier, true) }) {
                supplierOptions.first { it.equals(initialSupplier, true) }
            } else {
                "Semua"
            }
        )
    }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var selectedGroup by remember { mutableStateOf("Semua") }
    var selectedStock by remember { mutableStateOf("Perlu Restok") }

    val matchedItems = remember(
        catalogItems, searchQuery, selectedSupplier, selectedCategory, selectedGroup, selectedStock
    ) {
        val q = searchQuery.trim().lowercase()
        catalogItems.filter { item ->
            val matchQ = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.sku.lowercase().contains(q) ||
                item.id.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.groupName.lowercase().contains(q) ||
                item.supplier.lowercase().contains(q)
            val matchSup = selectedSupplier == "Semua" || item.supplier.equals(selectedSupplier, true)
            val matchCat = selectedCategory == "Semua" || item.category.equals(selectedCategory, true)
            val matchGrp = selectedGroup == "Semua" || item.groupName.equals(selectedGroup, true)
            val matchStock = when (selectedStock) {
                "Perlu Restok" -> StockPolicy.isNeedsReorder(item)
                else -> StockPolicy.matchesStockFilter(item, selectedStock)
            }
            matchQ && matchSup && matchCat && matchGrp && matchStock
        }.sortedBy { it.name.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        FluentDrawerStickyLayout(
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Filter & Isi Produk",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${matchedItems.size} produk cocok • Qty saran reorder / 1",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            searchQuery = ""
                            selectedSupplier = "Semua"
                            selectedCategory = "Semua"
                            selectedGroup = "Semua"
                            selectedStock = "Semua"
                        }
                    ) {
                        Text("Reset", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            body = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentTextBox(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Cari nama, SKU, atau kode barang...",
                        leadingIcon = FluentIcons.Search,
                        modifier = Modifier.testTag("po_filter_dialog_search")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FluentFieldLabel("Pemasok")
                            FluentDropdownChip(
                                selectedLabel = selectedSupplier,
                                options = supplierOptions,
                                onSelect = { selectedSupplier = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FluentFieldLabel("Kategori")
                            FluentDropdownChip(
                                selectedLabel = selectedCategory,
                                options = categoryOptions,
                                onSelect = { selectedCategory = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        FluentFieldLabel("Grup Barang")
                        FluentDropdownChip(
                            selectedLabel = selectedGroup,
                            options = groupOptions,
                            onSelect = { selectedGroup = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        FluentFieldLabel("Status Stok")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stockOptions.forEach { opt ->
                                FluentFilterChip(
                                    label = opt,
                                    selected = selectedStock == opt,
                                    onClick = { selectedStock = opt }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.dividerColor)

                    if (matchedItems.isEmpty()) {
                        Text(
                            text = "Tidak ada produk yang cocok. Ubah status stok ke 'Semua' atau ketuk Reset.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(matchedItems.take(40), key = { it.id }) { item ->
                                val qty = StockPolicy.defaultPurchaseQty(item)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colors.inputBackground,
                                    border = BorderStroke(0.5.dp, alias.neutralStroke2),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onInsertItems(mapOf(item.name to qty)) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Stok ${item.stock}/${item.minStock} • ${if (item.cost > 0L) FormatUtils.formatRupiah(item.cost) else "—"}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = colors.navPillActiveBg.copy(alpha = 0.72f)
                                        ) {
                                            Text(
                                                text = "+$qty",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accentBlue,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (matchedItems.size > 40) {
                                item(key = "more_hint") {
                                    Text(
                                        text = "+ ${matchedItems.size - 40} produk lainnya akan ikut dimasukkan.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            footer = {
                FluentPrimaryButton(
                    text = "Masukkan Semua (${matchedItems.size})",
                    leadingIcon = FluentIcons.Add,
                    containerColor = FluentEmerald,
                    enabled = matchedItems.isNotEmpty(),
                    onClick = {
                        val batch = LinkedHashMap<String, Int>()
                        matchedItems.forEach { item ->
                            batch[item.name] = StockPolicy.defaultPurchaseQty(item)
                        }
                        onInsertItems(batch)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("po_filter_dialog_insert_all_btn")
                )
            }
        )
    }
}
