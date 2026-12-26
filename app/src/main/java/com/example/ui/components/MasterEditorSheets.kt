package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.MasterDraftKind
import com.example.data.MasterDraftPayload
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.api.BundleComponentRequest
import com.example.data.api.ItemAdvancedDetail
import com.example.data.api.ItemPricingRequest
import com.example.data.api.MasterLookupStore
import com.example.data.api.UnitConversionRequest
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
private fun EditorActiveStatusSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDesc: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (checked) "Aktif" else "Nonaktif",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (checked) FluentTheme.alias.statusSuccessFg else FluentTheme.alias.neutralForeground2
        )
        FluentToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDesc = contentDesc
        )
    }
}

data class PluLookupResult(
    val code: String? = null,
    val error: String? = null
)

@Composable
fun ItemEditorSheetContent(
    item: MasterItemEntity?,
    supplierOptions: List<String>,
    catalogItems: List<MasterItemEntity> = emptyList(),
    isBusy: Boolean = false,
    onGenerateCode: suspend (divisi: String?, kelompok: String?) -> PluLookupResult,
    onLoadAdvancedDetail: (suspend (String) -> ItemAdvancedDetail?)? = null,
    onSavePricing: ((String, ItemPricingRequest, (Boolean) -> Unit) -> Unit)? = null,
    onUpsertUnit: ((String, UnitConversionRequest, (Boolean) -> Unit) -> Unit)? = null,
    onDeleteUnit: ((String, String, (Boolean) -> Unit) -> Unit)? = null,
    onLoadPhotoBytes: (suspend (String, String) -> ByteArray?)? = null,
    onUploadPhoto: ((Context, String, String, Uri, (Boolean) -> Unit) -> Unit)? = null,
    onDeletePhoto: ((String, String, (Boolean) -> Unit) -> Unit)? = null,
    onViewKartuStok: ((String) -> Unit)? = null,
    onOpenBundleEditor: ((ItemAdvancedDetail?) -> Unit)? = null,
    initialDraft: MasterDraftPayload? = null,
    onDraftSnapshot: ((MasterDraftPayload, Boolean) -> Unit)? = null,
    onCancel: () -> Unit,
    onSave: (MasterItemEntity, Boolean) -> Unit
) {
    val isNew = item == null
    val scope = rememberCoroutineScope()
    val lookups = remember { com.example.data.api.MasterLookupStore.current }

    // Daftar referensi murni dari database (MasterLookupStore + data katalog sinkron), tanpa hardcode
    val divisionPairs = remember(lookups, catalogItems) {
        val dbPairs = lookups.divisions.allPairs()
        if (dbPairs.isNotEmpty()) dbPairs
        else catalogItems.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted().map { it to it }
    }
    val initialCategory = remember(item, divisionPairs) {
        item?.category?.takeIf { it.isNotBlank() } ?: divisionPairs.firstOrNull()?.second.orEmpty()
    }

    var activeTab by remember(item) { mutableIntStateOf(0) }
    var advancedDetail by remember(item) { mutableStateOf<ItemAdvancedDetail?>(null) }
    var isLoadingAdvanced by remember(item) { mutableStateOf(false) }
    var advancedRefreshKey by remember(item) { mutableIntStateOf(0) }

    var category by remember(item) { mutableStateOf(initialCategory) }

    val groupPairs = remember(lookups, category, catalogItems) {
        val dbGroups = lookups.groupsForDivision(category)
        if (dbGroups.isNotEmpty()) {
            dbGroups
        } else {
            val fromCatalog = catalogItems
                .filter { category.isBlank() || it.category.equals(category, ignoreCase = true) }
                .map { it.groupName.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
            if (fromCatalog.isNotEmpty()) fromCatalog.map { it to it }
            else catalogItems.map { it.groupName.trim() }.filter { it.isNotBlank() }.distinct().sorted().map { it to it }
        }
    }
    var groupName by remember(item) {
        mutableStateOf(item?.groupName?.takeIf { it.isNotBlank() } ?: groupPairs.firstOrNull()?.second.orEmpty())
    }

    val unitChoices = remember(lookups, catalogItems, item?.unit) {
        val dbUnits = lookups.units.allNames()
        val fromCatalog = catalogItems.map { it.unit.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        val base = (dbUnits + fromCatalog).distinct()
        val cur = item?.unit?.trim().orEmpty()
        if (cur.isNotBlank() && cur !in base) listOf(cur) + base else base
    }
    val rackPairs = remember(lookups, catalogItems, item?.rack) {
        val dbRacks = lookups.racks.allPairs()
        val base = if (dbRacks.isNotEmpty()) dbRacks
        else catalogItems.map { it.rack.trim() }.filter { it.isNotBlank() && it != "-" }.distinct().sorted().map { it to it }
        val cur = item?.rack?.trim().orEmpty()
        if (cur.isNotBlank() && cur != "-" && base.none { it.second.equals(cur, true) || it.first.equals(cur, true) }) {
            listOf(cur to cur) + base
        } else base
    }
    val itemTypeChoices = remember(lookups, item?.itemType) {
        val base = lookups.enums.itemTypes
            .ifEmpty { lookups.itemTypes.allNames() }
            .ifEmpty { listOf("Barang", "BHP", "Barang Gabungan", "Jasa") }
        val cur = item?.itemType?.trim().orEmpty()
        if (cur.isNotBlank() && base.none { it.equals(cur, ignoreCase = true) }) listOf(cur) + base else base
    }

    var code by remember(item, initialDraft) { mutableStateOf(item?.id ?: initialDraft?.code.orEmpty()) }
    var userEditedCode by remember(item) { mutableStateOf(!isNew) }
    var isFetchingPlu by remember(item) { mutableStateOf(false) }
    var pluStatusMessage by remember(item) { mutableStateOf<String?>(null) }

    var sku by remember(item) { mutableStateOf(item?.sku.orEmpty()) }
    var userEditedSku by remember(item) { mutableStateOf(!isNew && !item?.sku.equals(item?.id, ignoreCase = true)) }
    var factoryBarcode by remember(item) { mutableStateOf(item?.factoryBarcode.orEmpty()) }

    var name by remember(item, initialDraft) { mutableStateOf(item?.name ?: initialDraft?.name.orEmpty()) }
    var alias by remember(item) { mutableStateOf(item?.alias.orEmpty()) }
    var unit by remember(item) { mutableStateOf(item?.unit?.takeIf { it.isNotBlank() } ?: unitChoices.firstOrNull().orEmpty()) }
    var itemType by remember(item) { mutableStateOf(item?.itemType?.takeIf { it.isNotBlank() } ?: itemTypeChoices.firstOrNull() ?: "Barang") }
    var rack by remember(item) { mutableStateOf(item?.rack?.takeIf { it.isNotBlank() } ?: rackPairs.firstOrNull()?.second ?: "-") }
    var supplier by remember(item) { mutableStateOf(item?.supplier?.takeIf { it.isNotBlank() } ?: supplierOptions.firstOrNull().orEmpty().ifBlank { "-" }) }
    var costText by remember(item) { mutableStateOf((item?.cost ?: 0L).toString()) }
    var priceText by remember(item) { mutableStateOf(item?.price?.toString().orEmpty()) }
    var stockText by remember(item) { mutableStateOf((item?.stock ?: 0).toString()) }
    var minStockText by remember(item) { mutableStateOf((item?.minStock ?: 0).toString()) }
    var maxStockText by remember(item) { mutableStateOf((item?.maxStock ?: 0).toString()) }
    var reorderText by remember(item) { mutableStateOf((item?.reorderQty ?: 0).toString()) }
    var activeScannerTarget by remember { mutableStateOf<String?>(null) } // "primary" or "factory"
    var isConsignment by remember(item) { mutableStateOf(item?.isConsignment ?: false) }
    var isActive by remember(item) { mutableStateOf(item?.isActive ?: true) }
    var promoNote by remember(item) { mutableStateOf(item?.promoQtyNote.orEmpty()) }
    var showPromo by remember(item) { mutableStateOf(item?.promoQtyNote?.isNotBlank() == true) }
    var errorMessage by remember(item) { mutableStateOf<String?>(null) }

    LaunchedEffect(
        code, name, sku, factoryBarcode, category, groupName, unit, itemType,
        supplier, costText, priceText, stockText, isActive
    ) {
        val dirty = if (isNew) {
            name.isNotBlank() ||
                sku.isNotBlank() ||
                factoryBarcode.isNotBlank() ||
                priceText.isNotBlank() ||
                (costText.isNotBlank() && costText != "0") ||
                (stockText.isNotBlank() && stockText != "0")
        } else {
            val orig = item
            orig != null && (
                name != orig.name ||
                    code != orig.id ||
                    sku != orig.sku ||
                    factoryBarcode != orig.factoryBarcode ||
                    category != orig.category ||
                    groupName != orig.groupName ||
                    unit != orig.unit ||
                    itemType != orig.itemType ||
                    supplier != orig.supplier ||
                    costText != orig.cost.toString() ||
                    priceText != orig.price.toString() ||
                    stockText != orig.stock.toString() ||
                    isActive != orig.isActive
                )
        }
        onDraftSnapshot?.invoke(
            MasterDraftPayload(
                kind = MasterDraftKind.ITEM,
                editingId = item?.id,
                code = code.trim(),
                name = name.trim(),
                subtitle = category.ifBlank { itemType }
            ),
            dirty
        )
    }

    // Helper: Ambil Auto PLU dari server (wajib online agar urutan nomor aman & sinkron desktop)
    suspend fun requestOnlinePlu(div: String, grp: String) {
        if (div.isBlank() || grp.isBlank()) {
            pluStatusMessage = "Pilih Divisi & Kelompok terlebih dahulu untuk Auto PLU."
            return
        }
        isFetchingPlu = true
        pluStatusMessage = null
        val res = onGenerateCode(div, grp)
        isFetchingPlu = false
        if (!res.code.isNullOrBlank()) {
            code = res.code
            if (!userEditedSku) {
                sku = res.code
            }
            pluStatusMessage = null
        } else {
            pluStatusMessage = res.error ?: "Auto PLU gagal. Pastikan perangkat terhubung online ke server."
        }
    }

    // Otomatis ambil PLU dari server saat form baru dibuka atau Divisi/Kelompok berubah
    LaunchedEffect(isNew, category, groupName) {
        if (isNew && !userEditedCode && category.isNotBlank() && groupName.isNotBlank()) {
            requestOnlinePlu(category, groupName)
        }
    }

    LaunchedEffect(item?.id, advancedRefreshKey) {
        val kode = item?.id?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val loader = onLoadAdvancedDetail ?: return@LaunchedEffect
        isLoadingAdvanced = true
        advancedDetail = loader(kode)
        isLoadingAdvanced = false
    }

    val costVal = costText.toLongOrNull() ?: 0L
    val priceVal = priceText.toLongOrNull() ?: 0L
    val profit = priceVal - costVal
    val pct = if (costVal > 0) (profit.toDouble() / costVal) * 100.0 else 0.0
    val pctText = String.format(Locale.US, "%.1f", pct)

    val divisionDisplayOptions = remember(divisionPairs, category) {
        val base = divisionPairs.map { lookups.formatCodeName(it.first, it.second) }
        val currentLabel = divisionPairs.firstOrNull { it.second.equals(category, true) || it.first.equals(category, true) }
            ?.let { lookups.formatCodeName(it.first, it.second) } ?: category
        if (currentLabel.isNotBlank() && currentLabel !in base) listOf(currentLabel) + base else base
    }
    val selectedDivisionLabel = remember(divisionPairs, category) {
        divisionPairs.firstOrNull { it.second.equals(category, true) || it.first.equals(category, true) }
            ?.let { lookups.formatCodeName(it.first, it.second) } ?: category.ifBlank { "Pilih Divisi" }
    }

    val groupDisplayOptions = remember(groupPairs, groupName) {
        val base = groupPairs.map { lookups.formatCodeName(it.first, it.second) }
        val currentLabel = groupPairs.firstOrNull { it.second.equals(groupName, true) || it.first.equals(groupName, true) }
            ?.let { lookups.formatCodeName(it.first, it.second) } ?: groupName
        if (currentLabel.isNotBlank() && currentLabel !in base) listOf(currentLabel) + base else base
    }
    val selectedGroupLabel = remember(groupPairs, groupName) {
        groupPairs.firstOrNull { it.second.equals(groupName, true) || it.first.equals(groupName, true) }
            ?.let { lookups.formatCodeName(it.first, it.second) } ?: groupName.ifBlank { "Pilih Kelompok" }
    }

    val rackDisplayOptions = remember(rackPairs, rack) {
        val base = listOf("-") + rackPairs.map { lookups.formatCodeName(it.first, it.second) }
        val currentLabel = rackPairs.firstOrNull { it.second.equals(rack, true) || it.first.equals(rack, true) }
            ?.let { lookups.formatCodeName(it.first, it.second) } ?: rack
        if (currentLabel.isNotBlank() && currentLabel !in base) listOf(currentLabel) + base else base.distinct()
    }
    val selectedRackLabel = remember(rackPairs, rack) {
        if (rack.isBlank() || rack == "-") "-"
        else rackPairs.firstOrNull { it.second.equals(rack, true) || it.first.equals(rack, true) }
            ?.let { lookups.formatCodeName(it.first, it.second) } ?: rack
    }

    val itemSupplierChoices = remember(supplierOptions, item?.supplier) {
        (supplierOptions + listOfNotNull(item?.supplier?.takeIf { it.isNotBlank() }) + "-").distinct()
    }

    fun submit(saveAndNew: Boolean) {
        when {
            category.isBlank() -> errorMessage = "Divisi wajib dipilih dari database."
            groupName.isBlank() -> errorMessage = "Kelompok wajib dipilih dari database."
            code.isBlank() -> errorMessage = "PLU / Kode barang wajib diisi (hubungkan ke server untuk Auto PLU)."
            name.isBlank() -> errorMessage = "Nama barang wajib diisi."
            unit.isBlank() -> errorMessage = "Satuan barang wajib dipilih."
            priceVal <= 0L -> errorMessage = "Harga jual harus lebih besar dari Rp 0."
            else -> {
                errorMessage = null
                val finalCode = code.trim()
                val finalSku = sku.trim().ifBlank { finalCode }
                onSave(
                    (item ?: MasterItemEntity(
                        id = finalCode,
                        sku = finalSku,
                        name = name.trim(),
                        category = category,
                        price = priceVal,
                        cost = costVal,
                        stock = stockText.toIntOrNull() ?: 0,
                        createdAtIso = com.example.data.api.FlexibleJson.nowIsoDateTime()
                    )).copy(
                        id = finalCode,
                        sku = finalSku,
                        factoryBarcode = factoryBarcode.trim(),
                        name = name.trim(),
                        alias = alias.trim(),
                        unit = unit.trim(),
                        itemType = itemType.trim(),
                        category = category.trim(),
                        groupName = groupName.trim(),
                        rack = rack.trim().ifBlank { "-" },
                        supplier = supplier.trim().ifBlank { "-" },
                        price = priceVal,
                        cost = costVal,
                        stock = stockText.toIntOrNull() ?: 0,
                        minStock = (minStockText.toIntOrNull() ?: 0).coerceAtLeast(0),
                        maxStock = (maxStockText.toIntOrNull() ?: 0).coerceAtLeast(0),
                        reorderQty = (reorderText.toIntOrNull() ?: 0).coerceAtLeast(0),
                        isConsignment = isConsignment,
                        isActive = isActive,
                        promoQtyNote = promoNote.trim()
                    ),
                    saveAndNew
                )
            }
        }
    }

    if (activeScannerTarget != null) {
        val isFactory = activeScannerTarget == "factory"
        BarcodeScannerDialog(
            title = if (isFactory) "Scan Barcode Pabrik" else "Scan Barcode Utama",
            subtitle = if (isFactory) "Arahkan ke barcode EAN/UPC kemasan pabrik" else "Arahkan kamera ke barcode produk",
            onDismiss = { activeScannerTarget = null },
            onScanned = { scanned ->
                if (isFactory) {
                    factoryBarcode = scanned
                } else {
                    sku = scanned
                    userEditedSku = true
                }
                activeScannerTarget = null
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header Ringkas
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (isNew) "Tambah Barang Baru" else "Edit Data Barang", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Auto PLU sinkron server • tanda * wajib diisi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif barang"
            )
        }

        // 4 Tab Ringkas di Dalam Sheet Editor Barang (Tab 3: Satuan saja; Paket dibuat lewat Mass Action)
        val tabLabels = listOf("Info", "Harga/Level", "Satuan", "Foto")
        val aliasColors = FluentTheme.alias
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabLabels.forEachIndexed { idx, label ->
                val selected = activeTab == idx
                Surface(
                    onClick = { activeTab = idx },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("item_editor_tab_$idx"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) aliasColors.brandBackground1 else aliasColors.neutralBackground3,
                    border = BorderStroke(
                        1.dp,
                        if (selected) aliasColors.brandBackground1 else aliasColors.neutralStroke1
                    )
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) aliasColors.brandForegroundOnBrand else aliasColors.neutralForeground1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (activeTab == 1) {
            ItemPricingLevelTab(
                isNewRecord = isNew,
                costVal = costVal,
                initialPricing = advancedDetail?.pricing ?: ItemPricingRequest(),
                isLoading = isLoadingAdvanced,
                isBusy = isBusy,
                onSavePricing = { req ->
                    val targetCode = item?.id ?: code.trim()
                    onSavePricing?.invoke(targetCode, req) { ok ->
                        if (ok) advancedRefreshKey++
                    }
                }
            )
            FluentSecondaryButton("Tutup", onClick = onCancel, modifier = Modifier.fillMaxWidth())
            return@Column
        }

        if (activeTab == 2) {
            ItemUnitsTab(
                isNewRecord = isNew,
                units = advancedDetail?.units.orEmpty(),
                unitOptions = unitChoices,
                isLoading = isLoadingAdvanced,
                isBusy = isBusy,
                onUpsertUnit = { req ->
                    val targetCode = item?.id ?: code.trim()
                    onUpsertUnit?.invoke(targetCode, req) { ok ->
                        if (ok) advancedRefreshKey++
                    }
                },
                onDeleteUnit = { unitKode ->
                    val targetCode = item?.id ?: code.trim()
                    onDeleteUnit?.invoke(targetCode, unitKode) { ok ->
                        if (ok) advancedRefreshKey++
                    }
                }
            )
            FluentSecondaryButton("Tutup", onClick = onCancel, modifier = Modifier.fillMaxWidth())
            return@Column
        }

        if (activeTab == 3) {
            if (onLoadPhotoBytes != null && onUploadPhoto != null && onDeletePhoto != null) {
                MasterEntityPhotoCard(
                    entityLabel = "Barang",
                    entityApiKey = "items",
                    code = item?.id ?: code.trim(),
                    isNewRecord = isNew,
                    isBusy = isBusy,
                    onLoadBytes = onLoadPhotoBytes,
                    onUploadUri = onUploadPhoto,
                    onDeletePhoto = onDeletePhoto
                )
            }
            FluentSecondaryButton("Tutup", onClick = onCancel, modifier = Modifier.fillMaxWidth())
            return@Column
        }

        if (errorMessage != null) {
            FluentInfoBar(
                message = errorMessage.orEmpty(),
                severity = InfoBarSeverity.ERROR,
                onDismiss = { errorMessage = null }
            )
        }
        if (pluStatusMessage != null) {
            FluentInfoBar(
                message = pluStatusMessage.orEmpty(),
                severity = InfoBarSeverity.WARNING,
                onDismiss = { pluStatusMessage = null }
            )
        }
        if (costVal > 0 && priceVal in 1 until costVal) {
            FluentInfoBar(
                message = "Harga jual lebih rendah dari harga beli (potensi rugi ${FormatUtils.formatRupiah(profit)}).",
                severity = InfoBarSeverity.WARNING
            )
        }

        // Section 1: Divisi, Kelompok & Auto PLU (sinkron BackOffice Desktop)
        FluentFormSection(title = "Divisi, Kelompok & PLU") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Divisi", required = true)
                    if (divisionDisplayOptions.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = selectedDivisionLabel,
                            options = divisionDisplayOptions,
                            onSelect = { chosen ->
                                val matched = divisionPairs.firstOrNull {
                                    lookups.formatCodeName(it.first, it.second) == chosen
                                }
                                val nextDiv = matched?.second ?: chosen.substringAfter(" - ", chosen)
                                category = nextDiv
                                val nextGroups = lookups.groupsForDivision(nextDiv)
                                if (nextGroups.isNotEmpty() && nextGroups.none { it.second.equals(groupName, true) }) {
                                    groupName = nextGroups.first().second
                                }
                                if (isNew) userEditedCode = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = category,
                            onValueChange = { category = it },
                            placeholder = "Sinkronkan referensi divisi..."
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kelompok", required = true)
                    if (groupDisplayOptions.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = selectedGroupLabel,
                            options = groupDisplayOptions,
                            onSelect = { chosen ->
                                val matched = groupPairs.firstOrNull {
                                    lookups.formatCodeName(it.first, it.second) == chosen
                                }
                                groupName = matched?.second ?: chosen.substringAfter(" - ", chosen)
                                if (isNew) userEditedCode = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = groupName,
                            onValueChange = { groupName = it },
                            placeholder = "Sinkronkan referensi kelompok..."
                        )
                    }
                }
            }

            FluentCodeFieldWithAuto(
                label = if (isFetchingPlu) "PLU / Kode * (Mengambil dari server...)" else "PLU / Kode *",
                value = code,
                onValueChange = {
                    code = it
                    userEditedCode = true
                    if (isNew && !userEditedSku) sku = it
                },
                placeholder = "Otomatis: Divisi+Kelompok+5 digit (online)",
                onGenerateAuto = {
                    userEditedCode = false
                    scope.launch { requestOnlinePlu(category, groupName) }
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Barcode Utama", required = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentTextBox(
                            value = sku,
                            onValueChange = {
                                sku = it
                                userEditedSku = true
                            },
                            placeholder = "Sama dgn PLU",
                            modifier = Modifier.weight(1f)
                        )
                        FluentCompactIconButton(
                            iconRes = FluentIcons.BarcodeScanner,
                            contentDesc = "Pindai barcode utama",
                            onClick = { activeScannerTarget = "primary" },
                            modifier = Modifier.testTag("item_editor_scan_barcode")
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Barcode Pabrik (EAN/UPC)")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentTextBox(
                            value = factoryBarcode,
                            onValueChange = { factoryBarcode = it },
                            placeholder = "Scan kemasan...",
                            modifier = Modifier.weight(1f)
                        )
                        FluentCompactIconButton(
                            iconRes = FluentIcons.BarcodeScanner,
                            contentDesc = "Pindai barcode pabrik",
                            onClick = { activeScannerTarget = "factory" },
                            modifier = Modifier.testTag("item_editor_scan_factory_barcode")
                        )
                    }
                }
            }
        }

        // Section 2: Identitas, Satuan & Lokasi Rak (semua dari DB)
        FluentFormSection(title = "Identitas, Satuan & Rak") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FluentFieldLabel("Nama Barang", required = true)
                FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Contoh: Beras Pandan Wangi 5kg")
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FluentFieldLabel("Nama Alias / Pendek")
                FluentTextBox(value = alias, onValueChange = { alias = it }, placeholder = "Opsional untuk struk...")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jenis Barang")
                    FluentDropdownChip(
                        selectedLabel = itemType,
                        options = itemTypeChoices,
                        onSelect = { itemType = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Satuan", required = true)
                    if (unitChoices.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = unit.ifBlank { unitChoices.first() },
                            options = unitChoices,
                            onSelect = { unit = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = unit,
                            onValueChange = { unit = it.uppercase() },
                            placeholder = "Satuan..."
                        )
                    }
                }
            }
            if (!isNew && onOpenBundleEditor != null && com.example.data.api.BundleAndReturnRules.isBundleType(itemType)) {
                val count = advancedDetail?.bundleComponents?.size ?: 0
                FluentSecondaryButton(
                    text = if (count > 0) "Kelola Komponen Paket ($count)" else "Tambah Komponen Paket",
                    leadingIcon = FluentIcons.BoxRegular,
                    onClick = { onOpenBundleEditor(advancedDetail) },
                    modifier = Modifier.fillMaxWidth().testTag("item_editor_manage_bundle_button")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kode Rak")
                    if (rackPairs.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = selectedRackLabel,
                            options = rackDisplayOptions,
                            onSelect = { chosen ->
                                if (chosen == "-") {
                                    rack = "-"
                                } else {
                                    val matched = rackPairs.firstOrNull {
                                        lookups.formatCodeName(it.first, it.second) == chosen
                                    }
                                    rack = matched?.second ?: chosen.substringAfter(" - ", chosen)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = if (rack == "-") "" else rack,
                            onValueChange = { rack = it.ifBlank { "-" } },
                            placeholder = "Pilih / ketik rak..."
                        )
                    }
                }
                Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Pemasok Utama")
                    FluentDropdownChip(
                        selectedLabel = supplier,
                        options = itemSupplierChoices,
                        onSelect = { supplier = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { isConsignment = !isConsignment },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = isConsignment, onCheckedChange = { isConsignment = it }, contentDesc = "Barang Konsinyasi")
                Text("Barang Konsinyasi (titipan pemasok)", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Section 3: Harga, Margin & Stok
        FluentFormSection(title = "Harga, Margin & Stok") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Harga Beli (Rp)")
                    FluentTextBox(
                        value = costText,
                        onValueChange = { if (it.all(Char::isDigit)) costText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Harga Jual (Rp)", required = true)
                    FluentTextBox(
                        value = priceText,
                        onValueChange = { if (it.all(Char::isDigit)) priceText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Margin: ${FormatUtils.formatRupiah(profit)} ($pctText%)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (profit >= 0) FluentTheme.alias.statusSuccessFg else FluentTheme.alias.statusDangerFg
                )
                StatusBadge(
                    text = if (isActive) "Aktif" else "Nonaktif",
                    textColor = if (isActive) FluentTheme.alias.statusSuccessFg else FluentTheme.alias.neutralForeground2,
                    backgroundColor = if (isActive) FluentTheme.alias.statusSuccessBg else FluentTheme.alias.neutralBackground3
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel(if (itemType == "Jasa") "Stok (Non-Stok)" else "Stok")
                    FluentTextBox(
                        value = stockText,
                        onValueChange = { if (it.all(Char::isDigit)) stockText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Stok Min")
                    FluentTextBox(
                        value = minStockText,
                        onValueChange = { if (it.all(Char::isDigit)) minStockText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Stok Maks")
                    FluentTextBox(
                        value = maxStockText,
                        onValueChange = { if (it.all(Char::isDigit)) maxStockText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Reorder")
                    FluentTextBox(
                        value = reorderText,
                        onValueChange = { if (it.all(Char::isDigit)) reorderText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Promo Qty")
                    FluentSecondaryButton(
                        text = if (showPromo) "Tutup Promo" else "Atur Promo Qty",
                        leadingIcon = FluentIcons.Tag,
                        onClick = { showPromo = !showPromo },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            AnimatedVisibility(visible = showPromo) {
                FluentTextBox(
                    value = promoNote,
                    onValueChange = { promoNote = it },
                    placeholder = "Mis: Beli ≥5 disc 3%",
                    leadingIcon = FluentIcons.Tag
                )
            }
        }

        if (!isNew && onViewKartuStok != null && item != null) {
            FluentSecondaryButton(
                text = "Lihat Kartu Stok Barang Ini",
                leadingIcon = FluentIcons.DocumentTable,
                onClick = { onViewKartuStok(item.id) },
                modifier = Modifier.fillMaxWidth().testTag("item_view_kartu_stok_button")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(0.8f))
            if (isNew) {
                FluentSecondaryButton(
                    text = "Simpan & Baru",
                    onClick = { submit(saveAndNew = true) },
                    modifier = Modifier.weight(1.15f).testTag("item_save_new_button")
                )
            }
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = { submit(saveAndNew = false) },
                modifier = Modifier.weight(1f).testTag("item_save_button")
            )
        }
    }
}

@Composable
fun CustomerEditorSheetContent(
    customer: CustomerEntity?,
    suggestedCode: String,
    isBusy: Boolean = false,
    onGenerateCode: suspend () -> String,
    onLoadPhotoBytes: (suspend (String, String) -> ByteArray?)? = null,
    onUploadPhoto: ((Context, String, String, Uri, (Boolean) -> Unit) -> Unit)? = null,
    onDeletePhoto: ((String, String, (Boolean) -> Unit) -> Unit)? = null,
    onOpenLoyalty: ((CustomerEntity) -> Unit)? = null,
    initialDraft: MasterDraftPayload? = null,
    onDraftSnapshot: ((MasterDraftPayload, Boolean) -> Unit)? = null,
    onCancel: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var code by remember(customer, initialDraft) { mutableStateOf(customer?.id ?: initialDraft?.code?.ifBlank { suggestedCode } ?: suggestedCode) }
    var barcode by remember(customer) { mutableStateOf(customer?.cardBarcode.orEmpty()) }
    var name by remember(customer, initialDraft) { mutableStateOf(customer?.name ?: initialDraft?.name.orEmpty()) }
    var address by remember(customer) { mutableStateOf(customer?.address.orEmpty()) }
    var city by remember(customer, initialDraft) { mutableStateOf(customer?.city ?: initialDraft?.subtitle.orEmpty()) }
    var email by remember(customer) { mutableStateOf(customer?.email.orEmpty()) }
    var phone by remember(customer) { mutableStateOf(customer?.phone.orEmpty()) }
    var whatsapp by remember(customer) { mutableStateOf(customer?.whatsapp.orEmpty()) }
    var tier by remember(customer) { mutableStateOf(customer?.tier ?: "Level 1") }
    var pointsText by remember(customer) { mutableStateOf((customer?.points ?: 0).toString()) }
    var creditLimitText by remember(customer) { mutableStateOf((customer?.creditLimit ?: 0L).toString()) }
    var joinDate by remember(customer) { mutableStateOf(customer?.joinDate?.takeIf { it.isNotBlank() } ?: FilterDateUtils.REFERENCE_TODAY_ISO) }
    var expiryDate by remember(customer) { mutableStateOf(customer?.expiryDate?.takeIf { it.isNotBlank() } ?: FilterDateUtils.plusMonthsIso(months = 12)) }
    var birthDate by remember(customer) { mutableStateOf(customer?.birthDate.orEmpty()) }
    var isActive by remember(customer) { mutableStateOf(customer?.isActive ?: true) }
    var discountEnabled by remember(customer) { mutableStateOf(customer?.discountEnabled ?: true) }
    var pointsEnabled by remember(customer) { mutableStateOf(customer?.pointsEnabled ?: false) }
    var errorMessage by remember(customer) { mutableStateOf<String?>(null) }

    LaunchedEffect(code, name, phone, whatsapp, city, address, email, tier, isActive) {
        val dirty = if (customer == null) {
            name.isNotBlank() || phone.isNotBlank() || whatsapp.isNotBlank() || address.isNotBlank() || city.isNotBlank()
        } else {
            name != customer.name || code != customer.id || phone != customer.phone ||
                whatsapp != customer.whatsapp || city != customer.city || address != customer.address ||
                email != customer.email || tier != customer.tier || isActive != customer.isActive
        }
        onDraftSnapshot?.invoke(
            MasterDraftPayload(
                kind = MasterDraftKind.CUSTOMER,
                editingId = customer?.id,
                code = code.trim(),
                name = name.trim(),
                subtitle = city.trim().ifBlank { tier }
            ),
            dirty
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (customer != null) "Edit Pelanggan" else "Tambah Pelanggan", style = MaterialTheme.typography.titleMedium)
                Text("Tanda * wajib diisi • profil member lengkap", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif pelanggan"
            )
        }

        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        // Sakelar Diskon & Poin ala header CustomerEditorDialog
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { discountEnabled = !discountEnabled },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = discountEnabled, onCheckedChange = { discountEnabled = it }, contentDesc = "Aktif Diskon")
                Text("Aktif Diskon", style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { pointsEnabled = !pointsEnabled },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = pointsEnabled, onCheckedChange = { pointsEnabled = it }, contentDesc = "Aktif Poin")
                Text("Aktif Poin", style = MaterialTheme.typography.bodySmall)
            }
        }

        if (onLoadPhotoBytes != null && onUploadPhoto != null && onDeletePhoto != null) {
            MasterEntityPhotoCard(
                entityLabel = "Pelanggan",
                entityApiKey = "customers",
                code = customer?.id ?: code.trim(),
                isNewRecord = customer == null,
                isBusy = isBusy,
                onLoadBytes = onLoadPhotoBytes,
                onUploadUri = onUploadPhoto,
                onDeletePhoto = onDeletePhoto
            )
        }

        FluentFormSection(title = "Identitas & Kontak") {
            FluentCodeFieldWithAuto(
                label = "Kode Member [Auto]",
                value = code,
                onValueChange = { code = it },
                placeholder = "C0005",
                onGenerateAuto = { scope.launch { code = onGenerateCode() } }
            )
            FluentFieldLabel("Barcode Kartu")
            FluentTextBox(value = barcode, onValueChange = { barcode = it }, placeholder = "Opsional scan...", leadingIcon = FluentIcons.BarcodeScanner)
            FluentFieldLabel("Nama Pelanggan", required = true)
            FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Nama lengkap member...", leadingIcon = FluentIcons.Person)
            FluentFieldLabel("Alamat")
            FluentTextBox(value = address, onValueChange = { address = it }, placeholder = "Alamat domisili...", leadingIcon = FluentIcons.Location)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kota")
                    FluentTextBox(value = city, onValueChange = { city = it }, placeholder = "Kota")
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Email")
                    FluentTextBox(value = email, onValueChange = { email = it }, placeholder = "email@mail.id", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. Telepon", required = true)
                    FluentTextBox(value = phone, onValueChange = { phone = it }, placeholder = "024-...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. HP / WA")
                    FluentTextBox(value = whatsapp, onValueChange = { whatsapp = it }, placeholder = "08xx...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            }
        }

        FluentFormSection(title = "Membership, Kredit & Tanggal") {
            FluentFieldLabel("Level Harga Member")
            val memberLevelOptions = remember(tier) {
                val base = MasterLookupStore.current.enums.memberLevels
                    .ifEmpty { listOf("Level 1", "Level 2", "Level 3", "Level 4", "Level 5") }
                if (tier.isNotBlank() && base.none { it.equals(tier, ignoreCase = true) }) listOf(tier) + base else base
            }
            FluentDropdownChip(
                selectedLabel = tier,
                options = memberLevelOptions,
                onSelect = { tier = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(0.8f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Poin")
                    FluentTextBox(value = pointsText, onValueChange = { if (it.all(Char::isDigit)) pointsText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Column(modifier = Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Batas Kredit (Rp)")
                    FluentTextBox(value = creditLimitText, onValueChange = { if (it.all(Char::isDigit)) creditLimitText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tgl. Daftar")
                    FluentTextBox(value = joinDate, onValueChange = { joinDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Expired")
                    FluentTextBox(value = expiryDate, onValueChange = { expiryDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
            }
            FluentFieldLabel("Tgl. Lahir")
            FluentTextBox(value = birthDate, onValueChange = { birthDate = it }, placeholder = "YYYY-MM-DD (opsional)", leadingIcon = FluentIcons.Calendar)
            if (customer != null) {
                val creditLimitVal = creditLimitText.toLongOrNull() ?: 0L
                val isOverLimit = creditLimitVal > 0L && customer.balance > creditLimitVal
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Piutang Berjalan",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = FluentTheme.alias.neutralForeground2
                    )
                    Text(
                        text = FormatUtils.formatRupiah(customer.balance),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isOverLimit -> FluentTheme.alias.statusDangerFg
                            customer.balance > 0L -> FluentTheme.alias.statusWarningFg
                            else -> FluentTheme.alias.statusSuccessFg
                        }
                    )
                }
                if (isOverLimit) {
                    FluentInfoBar(
                        message = "Piutang melebihi batas kredit sebesar ${FormatUtils.formatRupiah(customer.balance - creditLimitVal)}.",
                        severity = InfoBarSeverity.WARNING
                    )
                }
            }
        }

        if (customer != null && onOpenLoyalty != null) {
            FluentSecondaryButton(
                text = "Loyalitas, Poin & Kartu Member",
                leadingIcon = FluentIcons.PersonBadge,
                onClick = { onOpenLoyalty(customer) },
                modifier = Modifier.fillMaxWidth().testTag("customer_open_loyalty_button")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val cleanJoin = joinDate.trim()
                    val cleanExpiry = expiryDate.trim()
                    val cleanBirth = birthDate.trim()
                    when {
                        name.isBlank() || phone.isBlank() -> {
                            errorMessage = "Nama pelanggan dan no. telepon wajib diisi."
                        }
                        cleanJoin.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanJoin) -> {
                            errorMessage = "Format Tgl. Daftar tidak valid. Gunakan YYYY-MM-DD."
                        }
                        cleanExpiry.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanExpiry) -> {
                            errorMessage = "Format Tgl. Expired tidak valid. Gunakan YYYY-MM-DD."
                        }
                        cleanBirth.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanBirth) -> {
                            errorMessage = "Format Tgl. Lahir tidak valid. Gunakan YYYY-MM-DD."
                        }
                        else -> {
                            onSave(
                                CustomerEntity(
                                    id = code.trim().ifBlank { suggestedCode },
                                    cardBarcode = barcode.trim(),
                                    name = name.trim(),
                                    address = address.trim(),
                                    city = city.trim(),
                                    email = email.trim(),
                                    phone = phone.trim(),
                                    whatsapp = whatsapp.trim().ifBlank { phone.trim() },
                                    tier = tier,
                                    points = pointsText.toIntOrNull() ?: 0,
                                    creditLimit = creditLimitText.toLongOrNull() ?: 0L,
                                    balance = customer?.balance ?: 0L,
                                    joinDate = cleanJoin,
                                    expiryDate = cleanExpiry,
                                    birthDate = cleanBirth,
                                    isActive = isActive,
                                    discountEnabled = discountEnabled,
                                    pointsEnabled = pointsEnabled
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun SupplierEditorSheetContent(
    supplier: SupplierEntity?,
    suggestedCode: String,
    onGenerateCode: suspend () -> String,
    initialDraft: MasterDraftPayload? = null,
    onDraftSnapshot: ((MasterDraftPayload, Boolean) -> Unit)? = null,
    onCancel: () -> Unit,
    onSave: (SupplierEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var code by remember(supplier, initialDraft) { mutableStateOf(supplier?.id ?: initialDraft?.code?.ifBlank { suggestedCode } ?: suggestedCode) }
    var name by remember(supplier, initialDraft) { mutableStateOf(supplier?.name ?: initialDraft?.name.orEmpty()) }
    var address by remember(supplier) { mutableStateOf(supplier?.address.orEmpty()) }
    var city by remember(supplier, initialDraft) { mutableStateOf(supplier?.city ?: initialDraft?.subtitle.orEmpty()) }
    var contact by remember(supplier) { mutableStateOf(supplier?.contact.orEmpty()) }
    var whatsapp by remember(supplier) { mutableStateOf(supplier?.whatsapp.orEmpty()) }
    var email by remember(supplier) { mutableStateOf(supplier?.email.orEmpty()) }
    var terms by remember(supplier) { mutableStateOf(supplier?.terms ?: "Tunai") }
    var establishedDate by remember(supplier) { mutableStateOf(supplier?.establishedDate.orEmpty()) }
    var creditLimitText by remember(supplier) { mutableStateOf((supplier?.creditLimit ?: 0L).toString()) }
    var debtText by remember(supplier) { mutableStateOf((supplier?.debt ?: 0L).toString()) }
    var isActive by remember(supplier) { mutableStateOf(supplier?.isActive ?: true) }
    var errorMessage by remember(supplier) { mutableStateOf<String?>(null) }

    LaunchedEffect(code, name, contact, whatsapp, city, address, email, terms, isActive) {
        val dirty = if (supplier == null) {
            name.isNotBlank() || contact.isNotBlank() || whatsapp.isNotBlank() || address.isNotBlank() || city.isNotBlank()
        } else {
            name != supplier.name || code != supplier.id || contact != supplier.contact ||
                whatsapp != supplier.whatsapp || city != supplier.city || address != supplier.address ||
                email != supplier.email || terms != supplier.terms || isActive != supplier.isActive
        }
        onDraftSnapshot?.invoke(
            MasterDraftPayload(
                kind = MasterDraftKind.SUPPLIER,
                editingId = supplier?.id,
                code = code.trim(),
                name = name.trim(),
                subtitle = city.trim().ifBlank { terms }
            ),
            dirty
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (supplier != null) "Edit Pemasok" else "Tambah Pemasok", style = MaterialTheme.typography.titleMedium)
                Text("Tanda * wajib diisi • kontak & batas kredit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif pemasok"
            )
        }

        val creditLimitVal = creditLimitText.toLongOrNull() ?: 0L
        val debtVal = debtText.toLongOrNull() ?: 0L
        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }
        if (creditLimitVal > 0L && debtVal > creditLimitVal) {
            FluentInfoBar(
                message = "Sisa hutang melebihi batas kredit sebesar ${FormatUtils.formatRupiah(debtVal - creditLimitVal)}.",
                severity = InfoBarSeverity.WARNING
            )
        }

        FluentFormSection(title = "Identitas Pemasok") {
            FluentCodeFieldWithAuto(
                label = "Kode Pemasok [Auto]",
                value = code,
                onValueChange = { code = it },
                placeholder = "S0005",
                onGenerateAuto = { scope.launch { code = onGenerateCode() } }
            )
            FluentFieldLabel("Nama Pemasok", required = true)
            FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Nama perusahaan / distributor...", leadingIcon = FluentIcons.BuildingShop)
            FluentFieldLabel("Alamat")
            FluentTextBox(value = address, onValueChange = { address = it }, placeholder = "Jalan, kelurahan, kecamatan...", leadingIcon = FluentIcons.Location)
            FluentFieldLabel("Kota")
            FluentTextBox(value = city, onValueChange = { city = it }, placeholder = "Kota")
        }

        FluentFormSection(title = "Kontak, Termin & Kredit") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. Telepon", required = true)
                    FluentTextBox(value = contact, onValueChange = { contact = it }, placeholder = "024-...", leadingIcon = FluentIcons.Call)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. HP / WA")
                    FluentTextBox(value = whatsapp, onValueChange = { whatsapp = it }, placeholder = "08xx...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            }
            FluentFieldLabel("Email")
            FluentTextBox(value = email, onValueChange = { email = it }, placeholder = "email@supplier.com", leadingIcon = FluentIcons.Mail)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Termin Bayar")
                    val termOptions = remember(terms) {
                        val base = MasterLookupStore.current.enums.purchaseTerms
                            .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
                        if (terms.isNotBlank() && base.none { it.equals(terms, ignoreCase = true) }) listOf(terms) + base else base
                    }
                    FluentDropdownChip(
                        selectedLabel = terms,
                        options = termOptions,
                        onSelect = { terms = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tgl. Berdiri / Lahir")
                    FluentTextBox(value = establishedDate, onValueChange = { establishedDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Batas Kredit (Rp)")
                    FluentTextBox(value = creditLimitText, onValueChange = { if (it.all(Char::isDigit)) creditLimitText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Sisa Hutang (Rp)")
                    FluentTextBox(value = debtText, onValueChange = { if (it.all(Char::isDigit)) debtText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val cleanEstDate = establishedDate.trim()
                    when {
                        name.isBlank() || contact.isBlank() -> {
                            errorMessage = "Nama pemasok dan nomor telepon wajib diisi."
                        }
                        cleanEstDate.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanEstDate) -> {
                            errorMessage = "Format Tgl. Berdiri / Lahir tidak valid. Gunakan YYYY-MM-DD."
                        }
                        else -> {
                            onSave(
                                SupplierEntity(
                                    id = code.trim().ifBlank { suggestedCode },
                                    name = name.trim(),
                                    address = address.trim(),
                                    city = city.trim(),
                                    contact = contact.trim(),
                                    whatsapp = whatsapp.trim(),
                                    email = email.trim(),
                                    terms = terms,
                                    establishedDate = cleanEstDate,
                                    creditLimit = creditLimitText.toLongOrNull() ?: 0L,
                                    debt = debtText.toLongOrNull() ?: 0L,
                                    isActive = isActive
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun EmployeeEditorSheetContent(
    employee: EmployeeEntity?,
    suggestedCode: String,
    isBusy: Boolean = false,
    onGenerateCode: suspend () -> String,
    onLoadPhotoBytes: (suspend (String, String) -> ByteArray?)? = null,
    onUploadPhoto: ((Context, String, String, Uri, (Boolean) -> Unit) -> Unit)? = null,
    onDeletePhoto: ((String, String, (Boolean) -> Unit) -> Unit)? = null,
    onAdjustPoints: ((EmployeeEntity) -> Unit)? = null,
    initialDraft: MasterDraftPayload? = null,
    onDraftSnapshot: ((MasterDraftPayload, Boolean) -> Unit)? = null,
    onCancel: () -> Unit,
    onSave: (EmployeeEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var code by remember(employee, initialDraft) { mutableStateOf(employee?.id ?: initialDraft?.code?.ifBlank { suggestedCode } ?: suggestedCode) }
    var name by remember(employee, initialDraft) { mutableStateOf(employee?.name ?: initialDraft?.name.orEmpty()) }
    var role by remember(employee, initialDraft) { mutableStateOf(employee?.role ?: initialDraft?.subtitle?.ifBlank { "Kasir" } ?: "Kasir") }
    var shift by remember(employee) { mutableStateOf(employee?.shift ?: "Shift Pagi") }
    var address by remember(employee) { mutableStateOf(employee?.address.orEmpty()) }
    var city by remember(employee) { mutableStateOf(employee?.city.orEmpty()) }
    var phone by remember(employee) { mutableStateOf(employee?.phone.orEmpty()) }
    var whatsapp by remember(employee) { mutableStateOf(employee?.whatsapp.orEmpty()) }
    var email by remember(employee) { mutableStateOf(employee?.email.orEmpty()) }
    var birthDate by remember(employee) { mutableStateOf(employee?.birthDate.orEmpty()) }
    var isActive by remember(employee) { mutableStateOf(employee?.isActive ?: true) }
    var commissionEnabled by remember(employee) { mutableStateOf(employee?.commissionEnabled ?: false) }
    var commissionBasis by remember(employee) { mutableStateOf(employee?.commissionBasis ?: "Per Faktur Jual") }
    var commissionPctText by remember(employee) { mutableStateOf((employee?.commissionPct ?: 0.0).toString()) }
    var errorMessage by remember(employee) { mutableStateOf<String?>(null) }

    LaunchedEffect(code, name, role, shift, phone, whatsapp, address, city, isActive) {
        val dirty = if (employee == null) {
            name.isNotBlank() || phone.isNotBlank() || whatsapp.isNotBlank() || address.isNotBlank()
        } else {
            name != employee.name || code != employee.id || role != employee.role ||
                shift != employee.shift || phone != employee.phone || whatsapp != employee.whatsapp ||
                address != employee.address || city != employee.city || isActive != employee.isActive
        }
        onDraftSnapshot?.invoke(
            MasterDraftPayload(
                kind = MasterDraftKind.EMPLOYEE,
                editingId = employee?.id,
                code = code.trim(),
                name = name.trim(),
                subtitle = role.trim()
            ),
            dirty
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (employee != null) "Edit Karyawan" else "Tambah Karyawan", style = MaterialTheme.typography.titleMedium)
                Text("Tanda * wajib diisi • profil & skema komisi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif karyawan"
            )
        }

        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        if (onLoadPhotoBytes != null && onUploadPhoto != null && onDeletePhoto != null) {
            MasterEntityPhotoCard(
                entityLabel = "Karyawan",
                entityApiKey = "employees",
                code = employee?.id ?: code.trim(),
                isNewRecord = employee == null,
                isBusy = isBusy,
                onLoadBytes = onLoadPhotoBytes,
                onUploadUri = onUploadPhoto,
                onDeletePhoto = onDeletePhoto
            )
        }

        FluentFormSection(title = "Identitas & Jabatan") {
            FluentCodeFieldWithAuto(
                label = "Kode Karyawan [Auto]",
                value = code,
                onValueChange = { code = it },
                placeholder = "E0005",
                onGenerateAuto = { scope.launch { code = onGenerateCode() } }
            )
            FluentFieldLabel("Nama Karyawan", required = true)
            FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Nama lengkap...", leadingIcon = FluentIcons.PersonBadge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jabatan")
                    val positionOptions = remember(role) {
                        val base = MasterLookupStore.current.enums.positions
                            .ifEmpty { listOf("Kasir", "Admin", "Gudang", "Supervisor") }
                        if (role.isNotBlank() && base.none { it.equals(role, ignoreCase = true) }) listOf(role) + base else base
                    }
                    FluentDropdownChip(
                        selectedLabel = role,
                        options = positionOptions,
                        onSelect = { role = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Shift")
                    val shiftOptions = remember(shift) {
                        val base = MasterLookupStore.current.enums.shifts
                            .ifEmpty { listOf("Shift 1", "Shift 2", "Shift 3") }
                        if (shift.isNotBlank() && base.none { it.equals(shift, ignoreCase = true) }) listOf(shift) + base else base
                    }
                    FluentDropdownChip(
                        selectedLabel = shift,
                        options = shiftOptions,
                        onSelect = { shift = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            FluentFieldLabel("Alamat")
            FluentTextBox(value = address, onValueChange = { address = it }, placeholder = "Alamat domisili...", leadingIcon = FluentIcons.Location)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kota")
                    FluentTextBox(value = city, onValueChange = { city = it }, placeholder = "Kota")
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tgl. Lahir")
                    FluentTextBox(value = birthDate, onValueChange = { birthDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. Telepon")
                    FluentTextBox(value = phone, onValueChange = { phone = it }, placeholder = "024-...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), leadingIcon = FluentIcons.Call)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. HP / WA")
                    FluentTextBox(value = whatsapp, onValueChange = { whatsapp = it }, placeholder = "08xx...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            }
            FluentFieldLabel("Email")
            FluentTextBox(value = email, onValueChange = { email = it }, placeholder = "email@toko.id", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), leadingIcon = FluentIcons.Mail)
        }

        // Section Komisi Penjualan (persis EmployeeEditorDialog)
        FluentFormSection(title = "Komisi Penjualan") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { commissionEnabled = !commissionEnabled },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = commissionEnabled, onCheckedChange = { commissionEnabled = it }, contentDesc = "Aktifkan Komisi Penjualan")
                Text("Aktifkan Komisi Penjualan (%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (commissionEnabled) 1f else 0.45f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1.35f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Dasar Komisi")
                    FluentDropdownChip(
                        selectedLabel = commissionBasis,
                        options = listOf("Per Faktur Jual", "Per Item Barang"),
                        onSelect = { commissionBasis = it },
                        enabled = commissionEnabled,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Komisi (%)")
                    FluentTextBox(
                        value = commissionPctText,
                        onValueChange = { raw ->
                            if (commissionEnabled && raw.all { c -> c.isDigit() || c == '.' }) {
                                commissionPctText = raw
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            }
        }

        if (employee != null && onAdjustPoints != null) {
            FluentSecondaryButton(
                text = "Sesuaikan Poin Jual Karyawan",
                leadingIcon = FluentIcons.Calculator,
                onClick = { onAdjustPoints(employee) },
                modifier = Modifier.fillMaxWidth().testTag("employee_adjust_points_button")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val pct = (commissionPctText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                    val cleanBirth = birthDate.trim()
                    when {
                        name.isBlank() -> {
                            errorMessage = "Nama karyawan wajib diisi."
                        }
                        cleanBirth.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanBirth) -> {
                            errorMessage = "Format Tgl. Lahir tidak valid. Gunakan YYYY-MM-DD."
                        }
                        else -> {
                            onSave(
                                EmployeeEntity(
                                    id = code.trim().ifBlank { suggestedCode },
                                    name = name.trim(),
                                    role = role,
                                    shift = shift,
                                    address = address.trim(),
                                    city = city.trim(),
                                    phone = phone.trim(),
                                    whatsapp = whatsapp.trim(),
                                    email = email.trim(),
                                    birthDate = cleanBirth,
                                    isActive = isActive,
                                    commissionEnabled = commissionEnabled,
                                    commissionBasis = commissionBasis,
                                    commissionPct = if (commissionEnabled) pct else 0.0
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
