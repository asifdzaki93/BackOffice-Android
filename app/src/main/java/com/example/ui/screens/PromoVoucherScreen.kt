package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LoyaltySettings
import com.example.data.MasterItemEntity
import com.example.data.api.FlexibleJson
import com.example.data.api.PromoBonusRequest
import com.example.data.api.PromoCategory
import com.example.data.api.PromoGroupRequest
import com.example.data.api.PromoQtyRequest
import com.example.data.api.PromoQtyRow
import com.example.data.api.ServerStoreSettings
import com.example.data.api.VoucherRequest
import com.example.data.api.VoucherRow
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.OperationalUiState
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentCollapsibleSection
import com.example.ui.components.FluentCompactIconButton
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme
import java.util.Locale

private enum class PromoVoucherTab(val label: String) {
    PROMOS("Promo"),
    VOUCHERS("Voucher"),
    RULES("Aturan"),
    REDEMPTIONS("Riwayat")
}

private enum class VoucherStatusFilter(val label: String) {
    ALL("Semua"),
    ACTIVE("Aktif"),
    INACTIVE("Nonaktif")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromoVoucherScreen(
    state: OperationalUiState,
    catalogItems: List<MasterItemEntity>,
    loyaltySettings: LoyaltySettings = LoyaltySettings(),
    serverStoreSettings: ServerStoreSettings = ServerStoreSettings(),
    canEditServerSettings: Boolean = true,
    onLoadServerSettings: () -> Unit = {},
    onSaveRules: (LoyaltySettings, masaAktifMemberBulan: String) -> Unit = { _, _ -> },
    onLoadPromos: () -> Unit,
    onSavePromo: (PromoQtyRequest, () -> Unit) -> Unit,
    onUpdatePromoQty: (kode: String, req: PromoQtyRequest, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onSavePromoGroup: (PromoCategory, editKode: String?, PromoGroupRequest, onSuccess: () -> Unit) -> Unit = { _, _, _, _ -> },
    onSavePromoBonus: (editKode: String?, PromoBonusRequest, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onDeletePromo: (PromoCategory, kode: String) -> Unit = { _, _ -> },
    onLoadVouchers: () -> Unit,
    onSaveVoucher: (VoucherRequest, () -> Unit) -> Unit,
    onUpdateVoucher: (kode: String, req: VoucherRequest, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onDeleteVoucher: (kode: String) -> Unit = {},
    onLoadRedemptions: (from: String?, to: String?) -> Unit = { _, _ -> },
    onSimScanLookup: (String) -> Unit = {},
    onSimCheckCartPromo: (Long) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    var activeTab by rememberSaveable { mutableStateOf(PromoVoucherTab.PROMOS) }
    var selectedPromoCategory by remember { mutableStateOf(PromoCategory.QTY) }
    var promoQuery by remember { mutableStateOf("") }
    var voucherQuery by remember { mutableStateOf("") }
    var voucherStatusFilter by remember { mutableStateOf(VoucherStatusFilter.ALL) }

    var showAddPromo by remember { mutableStateOf(false) }
    var editingPromoQty by remember { mutableStateOf<PromoQtyRow?>(null) }
    var showGroupPromoEditor by remember { mutableStateOf(false) }
    var editingGroupPromo by remember { mutableStateOf<PromoQtyRow?>(null) }
    var promoToDelete by remember { mutableStateOf<PromoQtyRow?>(null) }

    var showAddVoucher by remember { mutableStateOf(false) }
    var editingVoucher by remember { mutableStateOf<VoucherRow?>(null) }
    var voucherToDelete by remember { mutableStateOf<VoucherRow?>(null) }

    var showSimulationSheet by remember { mutableStateOf(false) }

    // Muat ringkasan awal promo & voucher agar KPI strip selalu akurat
    LaunchedEffect(Unit) {
        onLoadPromos()
        onLoadVouchers()
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            PromoVoucherTab.PROMOS -> onLoadPromos()
            PromoVoucherTab.VOUCHERS -> onLoadVouchers()
            PromoVoucherTab.RULES -> onLoadServerSettings()
            PromoVoucherTab.REDEMPTIONS -> Unit // dimuat oleh PromoRedemptionsTab saat periode berubah
        }
    }

    val activePromoCount = remember(state.promos) { state.promos.count { it.isActive } }
    val activeVoucherCount = remember(state.vouchers) { state.vouchers.count { it.isActive } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header terpadu: strip KPI tipis + 4 tab utama Fluent 2
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PromoSummaryKpiStrip(
                    activePromos = activePromoCount,
                    totalPromos = state.promos.size,
                    activeVouchers = activeVoucherCount,
                    totalVouchers = state.vouchers.size,
                    promoEnabled = loyaltySettings.aktifPromo,
                    pointsEnabled = loyaltySettings.poinDariTotalJual,
                    onClickPromos = { activeTab = PromoVoucherTab.PROMOS },
                    onClickVouchers = { activeTab = PromoVoucherTab.VOUCHERS },
                    onClickStatus = { activeTab = PromoVoucherTab.RULES }
                )

                PromoSegmentedTabBar(
                    selectedTab = activeTab,
                    onSelect = { activeTab = it }
                )
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "promo_voucher_tab_content",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                PromoVoucherTab.PROMOS -> {
                    val filteredPromos = remember(state.promos, selectedPromoCategory, promoQuery) {
                        val q = promoQuery.trim().lowercase(Locale.ROOT)
                        state.promos.filter { p ->
                            p.category == selectedPromoCategory && (
                                q.isEmpty() ||
                                    p.namaBarang.lowercase(Locale.ROOT).contains(q) ||
                                    p.kodeBarang.lowercase(Locale.ROOT).contains(q) ||
                                    p.nilaiLabel.lowercase(Locale.ROOT).contains(q)
                                )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PromoCategory.entries.forEach { cat ->
                                        val count = state.promos.count { it.category == cat }
                                        FluentPillButton(
                                            text = "${cat.label} ($count)",
                                            selected = selectedPromoCategory == cat,
                                            onClick = { selectedPromoCategory = cat },
                                            modifier = Modifier.testTag("promo_cat_${cat.name.lowercase()}")
                                        )
                                    }
                                }
                                FluentCompactIconButton(
                                    iconRes = FluentIcons.Calculator,
                                    contentDesc = "Simulasi barcode dan promo keranjang",
                                    onClick = { showSimulationSheet = true },
                                    modifier = Modifier.testTag("promo_open_simulation_btn")
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentSearchField(
                                    value = promoQuery,
                                    onValueChange = { promoQuery = it },
                                    placeholder = "Cari nama atau kode promo...",
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("promo_search_input")
                                )
                                FluentPrimaryButton(
                                    text = "Tambah",
                                    leadingIcon = FluentIcons.Add,
                                    onClick = {
                                        if (selectedPromoCategory == PromoCategory.QTY) {
                                            editingPromoQty = null
                                            showAddPromo = true
                                        } else {
                                            editingGroupPromo = null
                                            showGroupPromoEditor = true
                                        }
                                    },
                                    modifier = Modifier.testTag("promo_add_button")
                                )
                            }
                        }

                        when {
                            state.isPromoLoading -> {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }

                            filteredPromos.isEmpty() -> {
                                item {
                                    FluentCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            FluentIcon(
                                                resId = FluentIcons.Tag,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = if (promoQuery.isBlank()) {
                                                    "Belum ada data ${selectedPromoCategory.label.lowercase()} aktif di server."
                                                } else {
                                                    "Promo \"$promoQuery\" tidak ditemukan."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                item {
                                    FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                                        filteredPromos.forEachIndexed { idx, p ->
                                            if (idx > 0) {
                                                HorizontalDivider(color = colors.dividerColor)
                                            }
                                            DensePromoRow(
                                                promo = p,
                                                onEdit = {
                                                    if (p.category == PromoCategory.QTY) {
                                                        editingPromoQty = p
                                                        showAddPromo = true
                                                    } else {
                                                        editingGroupPromo = p
                                                        showGroupPromoEditor = true
                                                    }
                                                },
                                                onDelete = { promoToDelete = p }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PromoVoucherTab.VOUCHERS -> {
                    val filteredVouchers = remember(state.vouchers, voucherStatusFilter, voucherQuery) {
                        val q = voucherQuery.trim().lowercase(Locale.ROOT)
                        state.vouchers.filter { v ->
                            val statusMatch = when (voucherStatusFilter) {
                                VoucherStatusFilter.ALL -> true
                                VoucherStatusFilter.ACTIVE -> v.isActive
                                VoucherStatusFilter.INACTIVE -> !v.isActive
                            }
                            statusMatch && (q.isEmpty() || v.kodeVoucher.lowercase(Locale.ROOT).contains(q))
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VoucherStatusFilter.entries.forEach { f ->
                                    val count = when (f) {
                                        VoucherStatusFilter.ALL -> state.vouchers.size
                                        VoucherStatusFilter.ACTIVE -> state.vouchers.count { it.isActive }
                                        VoucherStatusFilter.INACTIVE -> state.vouchers.count { !it.isActive }
                                    }
                                    FluentPillButton(
                                        text = "${f.label} ($count)",
                                        selected = voucherStatusFilter == f,
                                        onClick = { voucherStatusFilter = f },
                                        modifier = Modifier.testTag("voucher_filter_${f.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentSearchField(
                                    value = voucherQuery,
                                    onValueChange = { voucherQuery = it },
                                    placeholder = "Cari kode voucher...",
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voucher_search_input")
                                )
                                FluentPrimaryButton(
                                    text = "Tambah",
                                    leadingIcon = FluentIcons.Add,
                                    onClick = { showAddVoucher = true },
                                    modifier = Modifier.testTag("voucher_add_button")
                                )
                            }
                        }

                        when {
                            state.isVoucherLoading -> {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }

                            filteredVouchers.isEmpty() -> {
                                item {
                                    FluentCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            FluentIcon(
                                                resId = FluentIcons.Money,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = if (voucherQuery.isBlank()) {
                                                    "Belum ada kode voucher terdaftar."
                                                } else {
                                                    "Voucher \"$voucherQuery\" tidak ditemukan."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                item {
                                    FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                                        filteredVouchers.forEachIndexed { idx, v ->
                                            if (idx > 0) {
                                                HorizontalDivider(color = colors.dividerColor)
                                            }
                                            DenseVoucherRow(
                                                voucher = v,
                                                onEdit = { editingVoucher = v },
                                                onDelete = { voucherToDelete = v }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PromoVoucherTab.RULES -> {
                    PromoRulesTab(
                        loyaltySettings = loyaltySettings,
                        serverStoreSettings = serverStoreSettings,
                        canEditServerSettings = canEditServerSettings,
                        isStoreSettingsLoading = state.isStoreSettingsLoading,
                        isSaving = state.isSubmitting,
                        onLoadServerSettings = onLoadServerSettings,
                        onSaveRules = onSaveRules
                    )
                }

                PromoVoucherTab.REDEMPTIONS -> {
                    PromoRedemptionsTab(
                        rows = state.p2.loyaltyRedemptions,
                        isLoading = state.p2.isGranularReportLoading,
                        errorMessage = state.p2.granularReportError,
                        onLoad = onLoadRedemptions
                    )
                }
            }
        }
    }

    if (showSimulationSheet) {
        PromoSimulationSheet(
            scannedProduct = state.simScannedProduct,
            isScanLoading = state.isSimScanLoading,
            scanError = state.simScanError,
            cartPromo = state.simCartPromo,
            isCartPromoLoading = state.isSimCartPromoLoading,
            cartPromoError = state.simCartPromoError,
            onScanLookup = onSimScanLookup,
            onCheckCartPromo = onSimCheckCartPromo,
            onDismiss = { showSimulationSheet = false }
        )
    }

    if (showAddPromo) {
        val target = editingPromoQty
        AddPromoQtySheet(
            catalogItems = catalogItems,
            existing = target,
            isSubmitting = state.isSubmitting,
            onDismiss = {
                showAddPromo = false
                editingPromoQty = null
            },
            onSubmit = { req ->
                if (target != null) {
                    onUpdatePromoQty(target.endpointKey, req) {
                        showAddPromo = false
                        editingPromoQty = null
                    }
                } else {
                    onSavePromo(req) { showAddPromo = false }
                }
            }
        )
    }

    if (showGroupPromoEditor) {
        val target = editingGroupPromo
        val cat = target?.category ?: selectedPromoCategory
        PromoGroupEditorSheet(
            category = cat,
            existing = target,
            catalogItems = catalogItems,
            isSubmitting = state.isSubmitting,
            onDismiss = {
                showGroupPromoEditor = false
                editingGroupPromo = null
            },
            onSubmitGroup = { editKode, req ->
                onSavePromoGroup(cat, editKode, req) {
                    showGroupPromoEditor = false
                    editingGroupPromo = null
                }
            },
            onSubmitBonus = { editKode, req ->
                onSavePromoBonus(editKode, req) {
                    showGroupPromoEditor = false
                    editingGroupPromo = null
                }
            }
        )
    }

    promoToDelete?.let { target ->
        FluentConfirmDeleteDialog(
            title = "Hapus ${target.category.label}",
            message = "Hapus promo \"${target.namaBarang.ifBlank { target.endpointKey }}\" dari server?",
            onDismiss = { promoToDelete = null },
            onConfirm = {
                onDeletePromo(target.category, target.endpointKey)
                promoToDelete = null
            }
        )
    }

    if (showAddVoucher) {
        AddVoucherSheet(
            isSubmitting = state.isSubmitting,
            onDismiss = { showAddVoucher = false },
            onSubmit = { req -> onSaveVoucher(req) { showAddVoucher = false } }
        )
    }

    editingVoucher?.let { target ->
        EditVoucherSheet(
            existing = target,
            isSubmitting = state.isSubmitting,
            onDismiss = { editingVoucher = null },
            onSubmit = { req -> onUpdateVoucher(target.kodeVoucher, req) { editingVoucher = null } }
        )
    }

    voucherToDelete?.let { target ->
        FluentConfirmDeleteDialog(
            title = "Hapus Voucher",
            message = "Hapus kode voucher \"${target.kodeVoucher}\" dari server?",
            onDismiss = { voucherToDelete = null },
            onConfirm = {
                onDeleteVoucher(target.kodeVoucher)
                voucherToDelete = null
            }
        )
    }
}

@Composable
private fun PromoSummaryKpiStrip(
    activePromos: Int,
    totalPromos: Int,
    activeVouchers: Int,
    totalVouchers: Int,
    promoEnabled: Boolean,
    pointsEnabled: Boolean,
    onClickPromos: () -> Unit,
    onClickVouchers: () -> Unit,
    onClickStatus: () -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("promo_kpi_strip"),
        shape = RoundedCornerShape(10.dp),
        color = colors.inputBackground,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KpiStripCell(
                label = "Promo Aktif",
                value = if (totalPromos > 0) "$activePromos/$totalPromos" else "$activePromos",
                valueColor = colors.accentBlue,
                onClick = onClickPromos,
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.width(1.dp).height(26.dp).background(colors.dividerColor))
            KpiStripCell(
                label = "Voucher Aktif",
                value = if (totalVouchers > 0) "$activeVouchers/$totalVouchers" else "$activeVouchers",
                valueColor = colors.emeraldText,
                onClick = onClickVouchers,
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.width(1.dp).height(26.dp).background(colors.dividerColor))
            val statusText = when {
                promoEnabled && pointsEnabled -> "Promo & Poin"
                promoEnabled -> "Promo On"
                pointsEnabled -> "Poin On"
                else -> "Nonaktif"
            }
            val statusColor = if (promoEnabled || pointsEnabled) colors.emeraldText else colors.amberText
            KpiStripCell(
                label = "Aturan Global",
                value = statusText,
                valueColor = statusColor,
                onClick = onClickStatus,
                modifier = Modifier.weight(1.25f)
            )
        }
    }
}

@Composable
private fun KpiStripCell(
    label: String,
    value: String,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PromoSegmentedTabBar(
    selectedTab: PromoVoucherTab,
    onSelect: (PromoVoucherTab) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = colors.inputBackground,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PromoVoucherTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val shape = RoundedCornerShape(8.dp)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clip(shape)
                        .clickable { onSelect(tab) }
                        .testTag("promo_tab_${tab.name.lowercase()}"),
                    shape = shape,
                    color = if (isSelected) {
                        if (alias.isHighContrast) alias.brandBackground1 else MaterialTheme.colorScheme.surface
                    } else {
                        Color.Transparent
                    },
                    border = if (isSelected) {
                        BorderStroke(1.dp, if (alias.isHighContrast) colors.accentBlue else colors.cardBorder)
                    } else null
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) {
                                if (alias.isHighContrast) Color.White else colors.accentBlue
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DensePromoRow(
    promo: PromoQtyRow,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = FluentTheme.colors
    val hasActions = promo.endpointKey.isNotBlank() && promo.endpointKey != "-"
    val syaratText = when (promo.category) {
        PromoCategory.QTY -> "${promo.kodeBarang} • Qty ${promo.operator} ${promo.jumlah.toInt()} • ${promo.periodeLabel}"
        PromoCategory.TOTAL -> "Min ${FormatUtils.formatRupiah(promo.jumlah.toLong())} • ${promo.periodeLabel}"
        PromoCategory.BONUS -> "${promo.kodeBarang} • ≥ ${promo.jumlah.toInt()} • ${promo.periodeLabel}"
        PromoCategory.PROMO -> "${promo.kodeBarang} • ${promo.periodeLabel}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = promo.namaBarang.ifBlank { promo.kodeBarang },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                StatusBadge(
                    text = if (promo.isActive) "Aktif" else "Off",
                    textColor = if (promo.isActive) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                    backgroundColor = if (promo.isActive) colors.emeraldBg else colors.inputBackground
                )
            }
            Text(
                text = syaratText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = if (hasActions) 2.dp else 10.dp)
        ) {
            Text(
                text = promo.nilaiLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.accentBlue,
                maxLines = 1
            )
        }

        if (hasActions) {
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("promo_edit_${promo.endpointKey}")
            ) {
                FluentIcon(
                    resId = FluentIcons.Edit,
                    contentDescription = "Edit promo ${promo.endpointKey}",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("promo_delete_${promo.endpointKey}")
            ) {
                FluentIcon(
                    resId = FluentIcons.Delete,
                    contentDescription = "Hapus promo ${promo.endpointKey}",
                    tint = colors.roseText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DenseVoucherRow(
    voucher: VoucherRow,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = FluentTheme.colors
    val ratio = if (voucher.kuota > 0) (voucher.penukaran.toFloat() / voucher.kuota.toFloat()).coerceIn(0f, 1f) else 0f
    val quotaBarColor = when {
        ratio >= 0.9f -> colors.roseText
        ratio >= 0.7f -> colors.amberText
        else -> colors.emeraldText
    }
    val quotaText = "${voucher.penukaran}/${voucher.kuota}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = voucher.kodeVoucher,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                StatusBadge(
                    text = if (voucher.isActive) "Aktif" else "Off",
                    textColor = if (voucher.isActive) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                    backgroundColor = if (voucher.isActive) colors.emeraldBg else colors.inputBackground
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${voucher.tglMulai} – ${voucher.tglAkhir}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "• $quotaText",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (ratio >= 0.9f) colors.roseText else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (voucher.kuota > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.dividerColor)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(ratio)
                            .clip(RoundedCornerShape(2.dp))
                            .background(quotaBarColor)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = 2.dp)
        ) {
            Text(
                text = FormatUtils.formatRupiah(voucher.nilai),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.emeraldText,
                maxLines = 1
            )
        }

        IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag("voucher_edit_${voucher.kodeVoucher}")
        ) {
            FluentIcon(
                resId = FluentIcons.Edit,
                contentDescription = "Edit voucher ${voucher.kodeVoucher}",
                tint = colors.accentBlue,
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("voucher_delete_${voucher.kodeVoucher}")
        ) {
            FluentIcon(
                resId = FluentIcons.Delete,
                contentDescription = "Hapus voucher ${voucher.kodeVoucher}",
                tint = colors.roseText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPromoQtySheet(
    catalogItems: List<MasterItemEntity>,
    existing: PromoQtyRow? = null,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PromoQtyRequest) -> Unit
) {
    var itemSearch by remember { mutableStateOf("") }
    val filteredItems = remember(catalogItems, itemSearch) {
        val q = itemSearch.trim().lowercase()
        if (q.isEmpty()) catalogItems
        else catalogItems.filter {
            it.name.lowercase().contains(q) || it.id.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }
    val itemChoices = remember(filteredItems) {
        filteredItems.take(40).map { "${it.id} - ${it.name}" }
    }
    var selectedItemLabel by remember(itemChoices) {
        mutableStateOf(itemChoices.firstOrNull().orEmpty())
    }
    var kodeBarang by remember(existing) { mutableStateOf(existing?.kodeBarang?.takeIf { it != "-" } ?: catalogItems.firstOrNull()?.id.orEmpty()) }
    var operator by remember(existing) { mutableStateOf(existing?.operator?.ifBlank { ">=" } ?: ">=") }
    var jumlahText by remember(existing) { mutableStateOf(existing?.jumlah?.toString()?.removeSuffix(".0") ?: "5") }
    var jenisDiskon by remember(existing) {
        mutableStateOf(
            when {
                (existing?.hargaSatuan ?: 0.0) > 0.0 -> "HARGA_SATUAN"
                existing?.potonganPersen?.isNotBlank() == true && (existing.potonganPersen.toDoubleOrNull() ?: 0.0) > 0.0 -> "POTONGAN_PERSEN"
                else -> "POTONGAN_RP"
            }
        )
    }
    var nilaiText by remember(existing) {
        mutableStateOf(
            when {
                existing == null -> "1000"
                existing.potonganRp > 0.0 -> existing.potonganRp.toLong().toString()
                existing.hargaSatuan > 0.0 -> existing.hargaSatuan.toLong().toString()
                existing.potonganPersen.isNotBlank() -> existing.potonganPersen
                else -> "1000"
            }
        )
    }
    var dariTgl by remember(existing) { mutableStateOf(existing?.dariTgl.orEmpty()) }
    var sampaiTgl by remember(existing) { mutableStateOf(existing?.sampaiTgl.orEmpty()) }
    var dariJam by remember { mutableStateOf("") }
    var sampaiJam by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val scheduleFilledCount = listOf(dariTgl, sampaiTgl, dariJam, sampaiJam).count { it.isNotBlank() }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (existing != null) "Edit Promo Diskon Qty" else "Tambah Promo Diskon Qty",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection(title = "Aturan Promo") {
                if (catalogItems.isNotEmpty()) {
                    FluentFieldLabel("Cari & Pilih Barang")
                    FluentTextBox(
                        value = itemSearch,
                        onValueChange = { itemSearch = it },
                        placeholder = "Cari nama / kode / barcode...",
                        leadingIcon = FluentIcons.Search
                    )
                    if (itemChoices.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = selectedItemLabel.ifBlank { itemChoices.first() },
                            options = itemChoices,
                            onSelect = { label ->
                                selectedItemLabel = label
                                kodeBarang = label.substringBefore(" - ").trim()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                FluentFieldLabel("Kode Barang", required = true)
                FluentTextBox(value = kodeBarang, onValueChange = { kodeBarang = it }, placeholder = "B0001")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(0.9f)) {
                        FluentFieldLabel("Operator")
                        FluentDropdownChip(operator, listOf(">=", "=", ">"), { operator = it }, Modifier.fillMaxWidth())
                    }
                    Column(Modifier.weight(1.1f)) {
                        FluentFieldLabel("Syarat Qty", required = true)
                        FluentTextBox(
                            value = jumlahText,
                            onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) jumlahText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                }
                FluentFieldLabel("Jenis Potongan")
                FluentDropdownChip(jenisDiskon, listOf("POTONGAN_RP", "POTONGAN_PERSEN", "HARGA_SATUAN"), { jenisDiskon = it }, Modifier.fillMaxWidth())
                FluentFieldLabel("Nilai Potongan / Harga", required = true)
                FluentTextBox(
                    value = nilaiText,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) nilaiText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }

            FluentCollapsibleSection(
                title = "Periode & Jam Berlaku (Opsional)",
                subtitle = "Kosongkan bila promo berlaku sepanjang waktu",
                badgeText = if (scheduleFilledCount > 0) "$scheduleFilledCount terisi" else null,
                toggleTestTag = "promo_qty_schedule_toggle"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Dari Tanggal")
                        FluentTextBox(value = dariTgl, onValueChange = { dariTgl = it }, placeholder = "YYYY-MM-DD")
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Sampai Tanggal")
                        FluentTextBox(value = sampaiTgl, onValueChange = { sampaiTgl = it }, placeholder = "YYYY-MM-DD")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Dari Jam")
                        FluentTextBox(
                            value = dariJam,
                            onValueChange = { dariJam = it },
                            placeholder = "08:00",
                            modifier = Modifier.testTag("promo_qty_dari_jam_input")
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Sampai Jam")
                        FluentTextBox(
                            value = sampaiJam,
                            onValueChange = { sampaiJam = it },
                            placeholder = "21:00",
                            modifier = Modifier.testTag("promo_qty_sampai_jam_input")
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Promo",
                    enabled = !isSubmitting,
                    onClick = {
                        val qty = jumlahText.toDoubleOrNull() ?: 0.0
                        val nilai = nilaiText.toDoubleOrNull() ?: 0.0
                        when {
                            kodeBarang.isBlank() -> errorMsg = "Kode barang wajib diisi."
                            qty <= 0.0 || nilai <= 0.0 -> errorMsg = "Syarat qty dan nilai promo harus lebih dari 0."
                            else -> onSubmit(
                                PromoQtyRequest(
                                    kodeBarang = kodeBarang.trim(),
                                    operator = operator,
                                    jumlah = qty,
                                    jenisDiskon = jenisDiskon,
                                    potonganRp = if (jenisDiskon == "POTONGAN_RP") nilai else 0.0,
                                    potonganPersen = if (jenisDiskon == "POTONGAN_PERSEN") {
                                        nilai.toString().removeSuffix(".0")
                                    } else null,
                                    hargaSatuan = if (jenisDiskon == "HARGA_SATUAN") nilai else 0.0,
                                    jenisPeriode = if (dariTgl.isNotBlank() && sampaiTgl.isNotBlank()) "PERIODE" else "SELALU",
                                    dariTgl = FlexibleJson.toIsoDateTimeOrNull(dariTgl)
                                        ?: "${FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                                    sampaiTgl = FlexibleJson.toIsoDateTimeOrNull(sampaiTgl)
                                        ?: "2099-12-31T23:59:59",
                                    dariJam = dariJam.trim().ifBlank { null },
                                    sampaiJam = sampaiJam.trim().ifBlank { null }
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddVoucherSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (VoucherRequest) -> Unit
) {
    var kode by remember { mutableStateOf("") }
    var nilaiText by remember { mutableStateOf("10000") }
    var kuotaText by remember { mutableStateOf("50") }
    var tglMulai by remember { mutableStateOf(FilterDateUtils.REFERENCE_TODAY_ISO) }
    var tglAkhir by remember { mutableStateOf(FilterDateUtils.plusMonthsIso(months = 1)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Buat Kode Voucher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection(title = "Detail Voucher") {
                FluentFieldLabel("Kode Voucher", required = true)
                FluentTextBox(value = kode, onValueChange = { kode = it.uppercase() }, placeholder = "HEMAT10K")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1.2f)) {
                        FluentFieldLabel("Nominal (Rp)", required = true)
                        FluentTextBox(
                            value = nilaiText,
                            onValueChange = { if (it.all(Char::isDigit)) nilaiText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Column(Modifier.weight(0.8f)) {
                        FluentFieldLabel("Kuota", required = true)
                        FluentTextBox(
                            value = kuotaText,
                            onValueChange = { if (it.all(Char::isDigit)) kuotaText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        FluentFieldLabel("Tgl Mulai", required = true)
                        FluentTextBox(value = tglMulai, onValueChange = { tglMulai = it }, placeholder = "YYYY-MM-DD")
                    }
                    Column(Modifier.weight(1f)) {
                        FluentFieldLabel("Tgl Akhir", required = true)
                        FluentTextBox(value = tglAkhir, onValueChange = { tglAkhir = it }, placeholder = "YYYY-MM-DD")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Voucher",
                    enabled = !isSubmitting,
                    onClick = {
                        val nilai = nilaiText.toDoubleOrNull() ?: 0.0
                        val jml = kuotaText.toIntOrNull() ?: 0
                        when {
                            kode.isBlank() -> errorMsg = "Kode voucher wajib diisi."
                            nilai <= 0.0 || jml <= 0 -> errorMsg = "Nominal dan kuota harus lebih dari 0."
                            else -> onSubmit(
                                VoucherRequest(
                                    kodeVoucher = kode.trim(),
                                    nilai = nilai,
                                    tglMulai = FlexibleJson.toIsoDateTimeOrNull(tglMulai)
                                        ?: "${FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                                    tglAkhir = FlexibleJson.toIsoDateTimeOrNull(tglAkhir)
                                        ?: "2099-12-31T23:59:59",
                                    jml = jml
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}
