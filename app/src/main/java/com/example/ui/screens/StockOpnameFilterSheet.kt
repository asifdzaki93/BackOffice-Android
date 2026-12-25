package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.MasterLookupRegistry
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.theme.FluentTheme

private val PLACEHOLDER_VALUES = setOf("", "-", "--", "null", "n/a", "none")

private fun String.isValidDbLabel(): Boolean {
    val clean = trim().lowercase()
    return clean !in PLACEHOLDER_VALUES
}

data class OpnameDatabaseFilterOptions(
    val warehouses: List<String>,
    val racks: List<String>,
    val divisions: List<String>,
    val groups: List<String>
) {
    val hasAnySecondaryFilter: Boolean
        get() = racks.isNotEmpty() || divisions.isNotEmpty() || groups.isNotEmpty()
}

/**
 * Membangun daftar opsi filter murni dari data valid di database (MasterLookupRegistry)
 * dan katalog barang aktual. Nilai placeholder ("-", "", "Umum" buatan mapper) dikecualikan
 * sehingga filter kosong tidak pernah muncul sebagai dropdown palsu.
 */
fun buildOpnameFilterOptions(
    catalog: List<MasterItemEntity>,
    lookups: MasterLookupRegistry,
    selectedDivision: String = "Semua"
): OpnameDatabaseFilterOptions {
    val warehouses = lookups.warehouseCodeNameOptions()
        .filter { it.isValidDbLabel() }
        .distinct()

    val racks = (lookups.racks.allNames() + catalog.map { it.rack })
        .map { it.trim() }
        .filter { it.isValidDbLabel() }
        .distinct()
        .sortedBy { it.lowercase() }

    val dbDivisionNames = lookups.divisions.allNames().map { it.trim() }.filter { it.isValidDbLabel() }
    val dbHasUmumDivision = dbDivisionNames.any { it.equals("Umum", ignoreCase = true) }
    val divisions = (dbDivisionNames + catalog.map { it.category })
        .map { it.trim() }
        .filter { value ->
            value.isValidDbLabel() && (dbHasUmumDivision || !value.equals("Umum", ignoreCase = true))
        }
        .distinct()
        .sortedBy { it.lowercase() }

    val dbGroupNames = lookups.groups.allNames().map { it.trim() }.filter { it.isValidDbLabel() }
    val dbHasUmumGroup = dbGroupNames.any { it.equals("Umum", ignoreCase = true) }
    val scopedDbGroups = if (selectedDivision != "Semua" && lookups.groupToDivision.isNotEmpty()) {
        lookups.groupsForDivision(selectedDivision).map { it.second.trim() }
    } else {
        dbGroupNames
    }
    val scopedCatalogGroups = catalog
        .filter { selectedDivision == "Semua" || it.category.equals(selectedDivision, ignoreCase = true) }
        .map { it.groupName.trim() }

    val groups = (scopedDbGroups + scopedCatalogGroups)
        .filter { value ->
            value.isValidDbLabel() && (dbHasUmumGroup || !value.equals("Umum", ignoreCase = true))
        }
        .distinct()
        .sortedBy { it.lowercase() }

    return OpnameDatabaseFilterOptions(
        warehouses = warehouses,
        racks = racks,
        divisions = divisions,
        groups = groups
    )
}

/**
 * Sheet Filter Cakupan Stok Opname (Rak, Divisi, Kelompok).
 * Menyembunyikan filter yang datanya kosong di database.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpnameFilterSheet(
    catalog: List<MasterItemEntity>,
    lookups: MasterLookupRegistry,
    initialRack: String,
    initialDivision: String,
    initialGroup: String,
    onApply: (rack: String, division: String, group: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    var draftRack by remember(initialRack) { mutableStateOf(initialRack) }
    var draftDivision by remember(initialDivision) { mutableStateOf(initialDivision) }
    var draftGroup by remember(initialGroup) { mutableStateOf(initialGroup) }

    val options = remember(catalog, lookups, draftDivision) {
        buildOpnameFilterOptions(catalog, lookups, draftDivision)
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
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
                .testTag("so_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Filter Cakupan Stok Opname",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Hanya menampilkan data valid yang tersedia di database toko.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!options.hasAnySecondaryFilter) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("so_filter_empty_notice"),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.inputBackground
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentIcon(
                            resId = FluentIcons.InfoFilled,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Data Rak, Divisi, atau Kelompok belum tersedia di master barang database saat ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                if (options.racks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel("Rak / Lokasi")
                        FluentDropdownChip(
                            selectedLabel = if (draftRack == "Semua") "Semua Rak" else draftRack,
                            options = listOf("Semua") + options.racks,
                            onSelect = { draftRack = it },
                            pickerTitle = "Pilih Rak",
                            isHighlighted = draftRack != "Semua",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("so_filter_rack_dropdown")
                        )
                    }
                }

                if (options.divisions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel("Divisi / Kategori")
                        FluentDropdownChip(
                            selectedLabel = if (draftDivision == "Semua") "Semua Divisi" else draftDivision,
                            options = listOf("Semua") + options.divisions,
                            onSelect = {
                                draftDivision = it
                                draftGroup = "Semua"
                            },
                            pickerTitle = "Pilih Divisi",
                            isHighlighted = draftDivision != "Semua",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("so_filter_division_dropdown")
                        )
                    }
                }

                if (options.groups.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentFieldLabel("Kelompok")
                        FluentDropdownChip(
                            selectedLabel = if (draftGroup == "Semua") "Semua Kelompok" else draftGroup,
                            options = listOf("Semua") + options.groups,
                            onSelect = { draftGroup = it },
                            pickerTitle = "Pilih Kelompok",
                            isHighlighted = draftGroup != "Semua",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("so_filter_group_dropdown")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = "Reset",
                    onClick = {
                        draftRack = "Semua"
                        draftDivision = "Semua"
                        draftGroup = "Semua"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("so_filter_reset_btn")
                )
                FluentPrimaryButton(
                    text = "Terapkan Filter",
                    onClick = {
                        val validRack = if (draftRack in options.racks) draftRack else "Semua"
                        val validDiv = if (draftDivision in options.divisions) draftDivision else "Semua"
                        val validGrp = if (draftGroup in options.groups) draftGroup else "Semua"
                        onApply(validRack, validDiv, validGrp)
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("so_filter_apply_btn")
                )
            }
        }
    }
}
