package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.MasterDraftKind
import com.example.data.MasterDraftPayload
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.ui.ActiveSheet
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.MasterEditorSession
import com.example.ui.components.CustomerEditorSheetContent
import com.example.ui.components.EmployeeEditorSheetContent
import com.example.ui.components.FullScreenEditorTopBar
import com.example.ui.components.ItemEditorSheetContent
import com.example.ui.components.SupplierEditorSheetContent
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.FluentTheme

@Composable
fun MasterEditorScreen(
    session: MasterEditorSession,
    uiState: MainUiState,
    viewModel: MainViewModel,
    items: List<MasterItemEntity>,
    customers: List<CustomerEntity>,
    suppliers: List<SupplierEntity>,
    employees: List<EmployeeEntity>
) {
    val colors = FluentTheme.colors
    val supplierNames = remember(suppliers) {
        suppliers.map { it.name }.filter { it.isNotBlank() }.distinct().sorted()
    }

    var latestDraft by remember(session.sessionKey) {
        mutableStateOf(
            session.draftPrefill ?: MasterDraftPayload(
                kind = session.kind,
                editingId = session.item?.id ?: session.customer?.id ?: session.supplier?.id ?: session.employee?.id
            )
        )
    }
    var isDirty by remember(session.sessionKey) { mutableStateOf(session.draftPrefill != null) }
    var showExitDialog by remember(session.sessionKey) { mutableStateOf(false) }

    val handleRequestExit = {
        if (isDirty) {
            showExitDialog = true
        } else {
            viewModel.closeMasterEditor(saveDraft = false)
        }
    }

    BackHandler(enabled = uiState.activeSheet == null) {
        handleRequestExit()
    }

    if (showExitDialog) {
        UnsavedChangesDialog(
            title = "Keluar dari Form ${session.kind.label}?",
            message = "Anda memiliki input yang belum disimpan. Simpan sebagai draf lokal agar dapat dilanjutkan nanti, atau buang perubahan?",
            onSaveDraftAndExit = {
                showExitDialog = false
                viewModel.closeMasterEditor(saveDraft = true, draftPayload = latestDraft)
            },
            onDiscardAndExit = {
                showExitDialog = false
                viewModel.closeMasterEditor(saveDraft = false)
            },
            onDismiss = { showExitDialog = false }
        )
    }

    val isEdit = when (session.kind) {
        MasterDraftKind.ITEM -> session.item != null
        MasterDraftKind.CUSTOMER -> session.customer != null
        MasterDraftKind.SUPPLIER -> session.supplier != null
        MasterDraftKind.EMPLOYEE -> session.employee != null
    }
    val topTitle = "${if (isEdit) "Edit" else "Tambah"} ${session.kind.label}"
    val topSubtitle = when (session.kind) {
        MasterDraftKind.ITEM -> session.item?.let { "${it.id} • ${it.name}" } ?: "Form lengkap 4 tab • Auto-save draf"
        MasterDraftKind.CUSTOMER -> session.customer?.let { "${it.id} • ${it.name}" } ?: "Profil member, poin & batas piutang"
        MasterDraftKind.SUPPLIER -> session.supplier?.let { "${it.id} • ${it.name}" } ?: "Kontak, termin bayar & batas kredit"
        MasterDraftKind.EMPLOYEE -> session.employee?.let { "${it.id} • ${it.name}" } ?: "Profil karyawan, shift & komisi"
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("master_editor_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FullScreenEditorTopBar(
                title = topTitle,
                subtitle = topSubtitle,
                onBack = handleRequestExit,
                actions = {
                    if (isDirty) {
                        TextButton(
                            onClick = {
                                viewModel.closeMasterEditor(saveDraft = true, draftPayload = latestDraft)
                            },
                            modifier = Modifier.testTag("master_editor_save_draft_button")
                        ) {
                            Text(
                                text = "Simpan Draf",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accentBlue
                            )
                        }
                    }
                }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                key(session.sessionKey) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        when (session.kind) {
                            MasterDraftKind.ITEM -> ItemEditorSheetContent(
                                item = session.item,
                                supplierOptions = supplierNames,
                                catalogItems = items,
                                isBusy = uiState.isBulkBusy,
                                onGenerateCode = { div, grp -> viewModel.fetchNextItemPlu(div, grp) },
                                onLoadAdvancedDetail = { kode -> viewModel.fetchItemAdvancedDetail(kode) },
                                onSavePricing = { kode, req, onDone -> viewModel.saveItemPricing(kode, req, onDone) },
                                onUpsertUnit = { kode, req, onDone -> viewModel.upsertItemUnit(kode, req, onDone) },
                                onDeleteUnit = { kode, sat, onDone -> viewModel.deleteItemUnit(kode, sat, onDone) },
                                onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                                onUploadPhoto = { ctx, entity, kode, uri, onDone -> viewModel.uploadEntityImage(ctx, entity, kode, uri, onDone) },
                                onDeletePhoto = { entity, kode, onDone -> viewModel.deleteEntityImage(entity, kode, onDone) },
                                onViewKartuStok = { code -> viewModel.openKartuStokForItem(code) },
                                onOpenBundleEditor = session.item?.let { target ->
                                    { adv ->
                                        viewModel.openSheet(
                                            ActiveSheet.BundleEditor(
                                                item = target,
                                                initialDetail = adv,
                                                returnToItemEditor = true
                                            )
                                        )
                                    }
                                },
                                initialDraft = session.draftPrefill,
                                onDraftSnapshot = { payload, dirty ->
                                    latestDraft = payload
                                    isDirty = dirty
                                    if (dirty) {
                                        viewModel.autoSaveMasterDraft(payload)
                                    }
                                },
                                onCancel = handleRequestExit,
                                onSave = { entity, saveAndNew ->
                                    viewModel.saveItem(entity, isEdit = session.item != null, saveAndNew = saveAndNew)
                                }
                            )

                            MasterDraftKind.CUSTOMER -> CustomerEditorSheetContent(
                                customer = session.customer,
                                suggestedCode = viewModel.nextCode("C", customers.map { it.id }),
                                isBusy = uiState.isBulkBusy,
                                onGenerateCode = { viewModel.fetchNextPartnerCode("customers", "C", customers.map { it.id }) },
                                onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                                onUploadPhoto = { ctx, entity, kode, uri, onDone -> viewModel.uploadEntityImage(ctx, entity, kode, uri, onDone) },
                                onDeletePhoto = { entity, kode, onDone -> viewModel.deleteEntityImage(entity, kode, onDone) },
                                onOpenLoyalty = { cust -> viewModel.openSheet(ActiveSheet.CustomerLoyaltyHistorySheet(cust)) },
                                initialDraft = session.draftPrefill,
                                onDraftSnapshot = { payload, dirty ->
                                    latestDraft = payload
                                    isDirty = dirty
                                    if (dirty) {
                                        viewModel.autoSaveMasterDraft(payload)
                                    }
                                },
                                onCancel = handleRequestExit,
                                onSave = { entity -> viewModel.saveCustomer(entity) }
                            )

                            MasterDraftKind.SUPPLIER -> SupplierEditorSheetContent(
                                supplier = session.supplier,
                                suggestedCode = viewModel.nextCode("S", suppliers.map { it.id }),
                                onGenerateCode = { viewModel.fetchNextPartnerCode("suppliers", "S", suppliers.map { it.id }) },
                                initialDraft = session.draftPrefill,
                                onDraftSnapshot = { payload, dirty ->
                                    latestDraft = payload
                                    isDirty = dirty
                                    if (dirty) {
                                        viewModel.autoSaveMasterDraft(payload)
                                    }
                                },
                                onCancel = handleRequestExit,
                                onSave = { entity -> viewModel.saveSupplier(entity) }
                            )

                            MasterDraftKind.EMPLOYEE -> EmployeeEditorSheetContent(
                                employee = session.employee,
                                suggestedCode = viewModel.nextCode("E", employees.map { it.id }),
                                isBusy = uiState.isBulkBusy,
                                onGenerateCode = { viewModel.fetchNextPartnerCode("employees", "E", employees.map { it.id }) },
                                onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                                onUploadPhoto = { ctx, entity, kode, uri, onDone -> viewModel.uploadEntityImage(ctx, entity, kode, uri, onDone) },
                                onDeletePhoto = { entity, kode, onDone -> viewModel.deleteEntityImage(entity, kode, onDone) },
                                onAdjustPoints = { emp -> viewModel.openSheet(ActiveSheet.EmployeePointAdjust(emp)) },
                                initialDraft = session.draftPrefill,
                                onDraftSnapshot = { payload, dirty ->
                                    latestDraft = payload
                                    isDirty = dirty
                                    if (dirty) {
                                        viewModel.autoSaveMasterDraft(payload)
                                    }
                                },
                                onCancel = handleRequestExit,
                                onSave = { entity -> viewModel.saveEmployee(entity) }
                            )
                        }
                    }
                }
            }
        }
    }
}
