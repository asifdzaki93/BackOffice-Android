package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptImageHelper
import com.example.data.ai.ReceiptMode
import com.example.data.ai.ReceiptPageStatus
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlin.math.abs

enum class ReceiptItemFilter(val label: String) {
    ALL("Semua"),
    NEEDS_REVIEW("Perlu Cek"),
    MATCHED("Cocok")
}

// ─── STEP 1: FOTO STRUK & EKSTRAKSI AI ────────────────────────────────────────

@Composable
fun DirectReceiptCaptureStep(
    draft: GoodsReceiptDraft,
    aiModel: String,
    aiApiKey: String,
    aiApiKeyOverride: String,
    aiKeyFromSecrets: Boolean,
    isAiScanning: Boolean,
    aiScanStageLabel: String? = null,
    isBusy: Boolean,
    aiStatusBanner: String?,
    aiNeedsConfig: Boolean,
    onDismissAiBanner: () -> Unit,
    onCaptureCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onAppendPageCamera: (() -> Unit)? = null,
    onAppendPageGallery: (() -> Unit)? = null,
    onRetryPage: ((Int) -> Unit)? = null,
    onOpenAiConfig: () -> Unit,
    onSkipToManual: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val aiStatusText = if (aiApiKey.isNotBlank()) {
        "Siap membaca foto struk panjang (1–${ReceiptImageHelper.MAX_RECEIPT_PAGES} halaman)"
    } else {
        "Koneksi AI belum diatur"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_receipt_step1_capture"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!aiStatusBanner.isNullOrBlank()) {
            item {
                FluentInfoBar(
                    message = aiStatusBanner,
                    severity = if (aiNeedsConfig) InfoBarSeverity.WARNING else InfoBarSeverity.ERROR,
                    onDismiss = onDismissAiBanner
                )
            }
        }

        // Kartu Hero Pindai Struk
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isAiScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.8.dp,
                                color = alias.brandForeground1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isAiScanning) "Membaca Struk Belanja…" else "Pindai Struk Belanja Langsung",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isAiScanning) {
                                aiScanStageLabel?.takeIf { it.isNotBlank() } ?: "Membaca teks, qty & harga struk…"
                            } else {
                                "Foto nota atau struk pemasok agar AI mengisi pemasok, daftar barang, qty, dan harga beli secara otomatis."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAiScanning) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentPrimaryButton(
                            text = if (isAiScanning) "Memindai…" else "Foto Struk",
                            leadingIcon = FluentIcons.BarcodeScanner,
                            enabled = !isAiScanning && !isBusy,
                            onClick = onCaptureCamera,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_receipt_camera_btn")
                        )
                        FluentSecondaryButton(
                            text = "Galeri (1–5)",
                            leadingIcon = FluentIcons.Image,
                            enabled = !isAiScanning && !isBusy,
                            onClick = onPickGallery,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_receipt_gallery_btn")
                        )
                    }

                    HorizontalDivider(color = colors.dividerColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = aiStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (aiApiKey.isNotBlank()) MaterialTheme.colorScheme.onSurfaceVariant else colors.amberText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onOpenAiConfig,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("goods_receipt_ai_config_btn")
                        ) {
                            Text(
                                text = "Atur AI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = alias.brandForeground1
                            )
                        }
                    }
                }
            }
        }

        // Antrean & Status Multi-Halaman Struk (tampil bila ada halaman)
        if (draft.scannedPages.isNotEmpty()) {
            item(key = "capture_pages_queue") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_receipt_pages_queue"),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "HALAMAN STRUK (${draft.scannedPages.size}/${ReceiptImageHelper.MAX_RECEIPT_PAGES})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (draft.scannedPages.size < ReceiptImageHelper.MAX_RECEIPT_PAGES && !isAiScanning && !isBusy && onAppendPageCamera != null) {
                                TextButton(
                                    onClick = onAppendPageCamera,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("direct_receipt_add_page_step1_btn")
                                ) {
                                    Text(
                                        text = "+ Tambah Hal.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = alias.brandForeground1
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            draft.scannedPages.sortedBy { it.pageIndex }.forEach { page ->
                                val (fg, bg) = when (page.status) {
                                    ReceiptPageStatus.DONE -> colors.emeraldText to colors.emeraldBg
                                    ReceiptPageStatus.FAILED -> colors.roseText to colors.roseBg
                                    ReceiptPageStatus.SCANNING -> alias.brandForeground1 to alias.brandBackground2.copy(alpha = 0.7f)
                                    ReceiptPageStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant to colors.inputBackground
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
                                    modifier = Modifier.testTag("direct_receipt_page_chip_${page.pageIndex}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = "Hal. ${page.pageIndex + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = fg
                                            )
                                            Text(
                                                text = if (page.status == ReceiptPageStatus.DONE && page.itemCount > 0) {
                                                    "${page.itemCount} barang"
                                                } else {
                                                    page.status.label
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fg.copy(alpha = 0.9f)
                                            )
                                        }
                                        if (page.status == ReceiptPageStatus.FAILED && !isAiScanning && onRetryPage != null) {
                                            Surface(
                                                onClick = { onRetryPage(page.pageIndex) },
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("direct_receipt_retry_page_${page.pageIndex}")
                                            ) {
                                                Text(
                                                    text = "Ulangi",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = fg,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Ringkasan Hasil Scan (tampil bila sudah pernah memindai / ada baris)
        if (draft.lines.isNotEmpty() || draft.aiConfidence != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.emeraldBg.copy(alpha = if (alias.isDark) 0.22f else 0.55f),
                    border = BorderStroke(1.dp, colors.emeraldText.copy(alpha = 0.28f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Hasil Baca Siap Dicek",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.emeraldText
                            )
                            if (draft.scannedPages.size > 1) {
                                Text(
                                    text = "${draft.scannedPages.size} halaman",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.emeraldText
                                )
                            }
                        }
                        Text(
                            text = buildString {
                                append(draft.supplier.effectiveName.ifBlank { "Pemasok belum dikenali" })
                                append(" • ${draft.lines.size} barang")
                                val total = draft.grandTotalFor(ReceiptMode.ACTUAL)
                                if (total > 0L) append(" • ${FormatUtils.formatRupiah(total)}")
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Fallback Manual Ringan
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = onSkipToManual,
                    enabled = !isAiScanning && !isBusy,
                    modifier = Modifier.testTag("direct_receipt_skip_manual_btn")
                ) {
                    Text(
                        text = "Lewati foto struk & isi manual →",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ─── STEP 2: VERIFIKASI PEMASOK ───────────────────────────────────────────────

@Composable
fun DirectReceiptSupplierStep(
    draft: GoodsReceiptDraft,
    suppliers: List<SupplierEntity>,
    onDraftChange: (GoodsReceiptDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val sup = draft.supplier
    var searchQuery by remember { mutableStateOf("") }

    val (statusLabel, statusFg, statusBg) = when {
        sup.matchedSupplierId != null -> Triple("Cocok", colors.emeraldText, colors.emeraldBg)
        sup.matchStatus == MatchStatus.AMBIGUOUS -> Triple("Perlu Pilih", colors.amberText, colors.amberBg)
        else -> Triple("Baru (Draf)", alias.brandForeground1, alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f))
    }

    val candidateIds = remember(sup.candidates) { sup.candidates.map { it.id }.toSet() }
    val filteredSuppliers = remember(sup.candidates, suppliers, searchQuery) {
        val merged = (sup.candidates + suppliers).distinctBy { it.id }
        val q = searchQuery.trim()
        if (q.isEmpty()) merged
        else merged.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.id.contains(q, ignoreCase = true) ||
                it.contact.contains(q, ignoreCase = true)
        }
    }

    val isCreateNewSelected = sup.matchedSupplierId == null && sup.createNewMaster

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_receipt_step2_supplier"),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
        // Peringatan Dini Nota / Faktur Ganda
        draft.duplicateInvoiceAlert?.let { dup ->
            item(key = "sup_duplicate_warning") {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp)) {
                    FluentInfoBar(
                        message = "Nota mirip sudah ada (${dup.poNumber}, ${FormatUtils.formatRupiah(dup.total)}). ${dup.reason}.",
                        severity = InfoBarSeverity.WARNING,
                        modifier = Modifier.testTag("duplicate_invoice_warning_step2")
                    )
                }
            }
        }

        // Header Pemasok Aktif / Terdeteksi
        item(key = "sup_header_card") {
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
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "PEMASOK TERPILIH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = sup.effectiveName.ifBlank { "Belum ditentukan — pilih di bawah" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(shape = RoundedCornerShape(7.dp), color = statusBg) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Opsi Buat Pemasok Baru (Draf)
        item(key = "sup_create_new_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (isCreateNewSelected) 1.5.dp else 1.dp,
                    color = if (isCreateNewSelected) FluentBlue else colors.cardBorder
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clickable(role = Role.RadioButton) {
                                onDraftChange(
                                    draft.copy(
                                        supplier = sup.copy(
                                            matchStatus = MatchStatus.NEW,
                                            matchedSupplierId = null,
                                            createNewMaster = true
                                        )
                                    )
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("direct_receipt_create_supplier_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.AddSmall,
                                contentDescription = null,
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Buat Pemasok Baru (Draf)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = alias.brandForeground1
                            )
                        }
                        if (isCreateNewSelected) {
                            FluentIcon(
                                resId = FluentIcons.Checkmark,
                                contentDescription = "Aktif",
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (isCreateNewSelected) {
                        HorizontalDivider(color = colors.dividerColor)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FluentTextBox(
                                value = sup.stagingName,
                                onValueChange = { onDraftChange(draft.copy(supplier = sup.copy(stagingName = it))) },
                                placeholder = "Nama pemasok baru (wajib)",
                                modifier = Modifier.testTag("goods_receipt_staging_supplier_name")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FluentTextBox(
                                    value = sup.stagingCode,
                                    onValueChange = { onDraftChange(draft.copy(supplier = sup.copy(stagingCode = it))) },
                                    placeholder = "Kode (opsional)",
                                    modifier = Modifier.weight(0.85f)
                                )
                                FluentTextBox(
                                    value = sup.stagingContact,
                                    onValueChange = { onDraftChange(draft.copy(supplier = sup.copy(stagingContact = it))) },
                                    placeholder = "No. Telp / WA",
                                    modifier = Modifier.weight(1.15f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Kotak Cari Master Pemasok
        item(key = "sup_search_bar") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "PILIH DARI MASTER PEMASOK (${filteredSuppliers.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FluentSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Cari nama atau kode pemasok...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_receipt_supplier_search")
                )
            }
        }

        // Daftar Pemasok Padat Edge-to-Edge
        items(filteredSuppliers, key = { it.id }) { item ->
            val isSelected = sup.matchedSupplierId == item.id
            val isCandidate = item.id in candidateIds
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable(role = Role.RadioButton) {
                                onDraftChange(
                                    draft.copy(
                                        supplier = sup.copy(
                                            matchStatus = MatchStatus.MATCHED,
                                            matchedSupplierId = item.id,
                                            matchedSupplierName = item.name,
                                            createNewMaster = false
                                        )
                                    )
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("direct_receipt_supplier_row_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) alias.brandForeground1 else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(item.id)
                                    if (item.contact.isNotBlank()) append(" • ${item.contact}")
                                    if (item.terms.isNotBlank()) append(" • ${item.terms}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isCandidate) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f)
                            ) {
                                Text(
                                    text = "Saran AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = alias.brandForeground1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (isSelected) {
                            FluentIcon(
                                resId = FluentIcons.Checkmark,
                                contentDescription = "Terpilih",
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(18.dp)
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
    }
}

// ─── STEP 3: CEK & COCOKKAN ITEM (PADAT 3-KOLOM) ──────────────────────────────

@Composable
fun DirectReceiptItemsStep(
    draft: GoodsReceiptDraft,
    onDraftChange: (GoodsReceiptDraft) -> Unit,
    isAiScanning: Boolean = false,
    aiScanStageLabel: String? = null,
    onJumpToSupplier: () -> Unit,
    onOpenWarehousePicker: () -> Unit,
    onOpenPaymentPicker: () -> Unit,
    onOpenAddItemDrawer: () -> Unit,
    onAppendPageCamera: (() -> Unit)? = null,
    onAppendPageGallery: (() -> Unit)? = null,
    onOpenRescan: () -> Unit,
    onSelectLineToEdit: (GoodsReceiptLineDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var activeFilter by remember { mutableStateOf(ReceiptItemFilter.ALL) }

    val totalCount = draft.lines.size
    val matchedCount = draft.lines.count { it.matchedItemId != null && it.matchStatus == MatchStatus.MATCHED }
    val needsReviewCount = (totalCount - matchedCount).coerceAtLeast(0)

    val filteredLines = remember(draft.lines, activeFilter) {
        when (activeFilter) {
            ReceiptItemFilter.ALL -> draft.lines
            ReceiptItemFilter.NEEDS_REVIEW -> draft.lines.filter {
                !(it.matchedItemId != null && it.matchStatus == MatchStatus.MATCHED)
            }
            ReceiptItemFilter.MATCHED -> draft.lines.filter {
                it.matchedItemId != null && it.matchStatus == MatchStatus.MATCHED
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_receipt_step3_items"),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
        // Strip Metadata Ringkas 1-Baris (Pemasok | Gudang | Cara Bayar)
        item(key = "items_metadata_strip") {
            PurchaseMetadataStrip(
                supplier = draft.supplier.effectiveName,
                warehouse = draft.warehouse,
                paymentMethod = draft.paymentMethod,
                onClickSupplier = onJumpToSupplier,
                onClickWarehouse = onOpenWarehousePicker,
                onClickPayment = onOpenPaymentPicker
            )
        }

        if (isAiScanning) {
            item(key = "items_appending_progress") {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = alias.brandForeground1
                            )
                            Text(
                                text = aiScanStageLabel?.takeIf { it.isNotBlank() } ?: "Membaca halaman tambahan…",
                                style = MaterialTheme.typography.labelMedium,
                                color = alias.brandForeground1
                            )
                        }
                    }
                }
            }
        }

        // Banner Peringatan AI / Auto-Math Check Selisih Total Struk
        if (draft.aiWarnings.isNotEmpty()) {
            item(key = "items_ai_warnings") {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp)) {
                    FluentInfoBar(
                        message = draft.aiWarnings.joinToString(" • "),
                        severity = InfoBarSeverity.WARNING
                    )
                }
            }
        }
        draft.receiptTotalDiscrepancy?.let { disc ->
            item(key = "items_discrepancy_banner") {
                val sign = if (disc > 0L) "+" else "-"
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp)) {
                    FluentInfoBar(
                        message = "Selisih $sign${FormatUtils.formatRupiah(abs(disc))} vs total terbaca (${FormatUtils.formatRupiah(draft.reportedReceiptTotal ?: 0L)}). Ketuk item untuk koreksi.",
                        severity = InfoBarSeverity.WARNING,
                        modifier = Modifier.testTag("goods_receipt_discrepancy_warning")
                    )
                }
            }
        }

        if (draft.hasSuspiciousSmallBuyPrices) {
            item(key = "items_small_price_banner") {
                Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp)) {
                    SuspiciousSmallPriceBanner(
                        smallCount = draft.suspiciousSmallPriceLineCount,
                        onMultiplyThousand = {
                            onDraftChange(draft.multiplySuspiciousSmallPricesByThousand())
                        },
                        testTagPrefix = "items"
                    )
                }
            }
        }

        // Filter Status + Aksi Tambah Manual & Foto Ulang (1 Baris Kompak)
        item(key = "items_filter_and_actions") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReceiptFilterPill(
                        label = "Semua ($totalCount)",
                        selected = activeFilter == ReceiptItemFilter.ALL,
                        activeBg = FluentBlue,
                        activeFg = Color.White,
                        onClick = { activeFilter = ReceiptItemFilter.ALL },
                        modifier = Modifier.testTag("direct_receipt_filter_all")
                    )
                    ReceiptFilterPill(
                        label = "Perlu Cek ($needsReviewCount)",
                        selected = activeFilter == ReceiptItemFilter.NEEDS_REVIEW,
                        activeBg = colors.amberBg,
                        activeFg = colors.amberText,
                        borderColor = colors.amberText.copy(alpha = 0.45f),
                        onClick = { activeFilter = ReceiptItemFilter.NEEDS_REVIEW },
                        modifier = Modifier.testTag("direct_receipt_filter_review")
                    )
                    ReceiptFilterPill(
                        label = "Cocok ($matchedCount)",
                        selected = activeFilter == ReceiptItemFilter.MATCHED,
                        activeBg = colors.emeraldBg,
                        activeFg = colors.emeraldText,
                        borderColor = colors.emeraldText.copy(alpha = 0.45f),
                        onClick = { activeFilter = ReceiptItemFilter.MATCHED },
                        modifier = Modifier.testTag("direct_receipt_filter_matched")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ketuk baris atau lencana untuk cocokkan Master / ubah harga",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (draft.scannedPages.size < ReceiptImageHelper.MAX_RECEIPT_PAGES && onAppendPageCamera != null) {
                            Surface(
                                onClick = { if (!isAiScanning) onAppendPageCamera() },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("direct_receipt_append_page_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FluentIcon(
                                        resId = FluentIcons.AddSmall,
                                        contentDescription = "Tambah halaman struk dari kamera",
                                        tint = alias.brandForeground1,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Hal.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = alias.brandForeground1
                                    )
                                }
                            }
                        }
                        if (draft.scannedPages.size < ReceiptImageHelper.MAX_RECEIPT_PAGES && onAppendPageGallery != null) {
                            Surface(
                                onClick = { if (!isAiScanning) onAppendPageGallery() },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("direct_receipt_append_gallery_btn")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    FluentIcon(
                                        resId = FluentIcons.Image,
                                        contentDescription = "Tambah halaman struk dari galeri",
                                        tint = alias.brandForeground1,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = onOpenAddItemDrawer,
                            shape = RoundedCornerShape(8.dp),
                            color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("direct_receipt_add_item_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.AddSmall,
                                    contentDescription = null,
                                    tint = alias.brandForeground1,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Tambah",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = alias.brandForeground1
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenRescan,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("direct_receipt_rescan_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.BarcodeScanner,
                                    contentDescription = "Foto ulang struk",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daftar Baris Padat 3-Kolom
        if (filteredLines.isEmpty()) {
            item(key = "items_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.BoxRegular,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = if (draft.lines.isEmpty()) "Belum ada barang di struk" else "Tidak ada item di filter ini",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (draft.lines.isEmpty()) {
                                "Gunakan tombol + Tambah untuk memasukkan barang secara manual atau foto ulang struk."
                            } else {
                                "Semua item sudah sesuai atau pindah ke tab Semua untuk melihat seluruh daftar."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                items = filteredLines,
                key = { _, line -> line.lineId }
            ) { idx, line ->
                DirectReceiptCompactItemRow(
                    index = idx,
                    line = line,
                    onDecrement = {
                        if (line.qty <= 1) {
                            onDraftChange(draft.copy(lines = draft.lines.filterNot { it.lineId == line.lineId }))
                        } else {
                            onDraftChange(
                                draft.copy(
                                    lines = draft.lines.map {
                                        if (it.lineId == line.lineId) it.copy(qty = it.qty - 1) else it
                                    }
                                )
                            )
                        }
                    },
                    onIncrement = {
                        onDraftChange(
                            draft.copy(
                                lines = draft.lines.map {
                                    if (it.lineId == line.lineId) it.copy(qty = (it.qty + 1).coerceAtMost(99999)) else it
                                }
                            )
                        )
                    },
                    onOpenReconcileDrawer = { onSelectLineToEdit(line) }
                )
            }
        }
    }
}

@Composable
private fun ReceiptFilterPill(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeFg: Color,
    borderColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) activeBg else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) (borderColor ?: activeBg) else (borderColor ?: colors.cardBorder)
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

// ─── STEP 4: FAKTUR, PEMBAYARAN & RINGKASAN SIMPAN ────────────────────────────

@Composable
fun DirectReceiptReviewStep(
    draft: GoodsReceiptDraft,
    onDraftChange: (GoodsReceiptDraft) -> Unit,
    onJumpToSupplier: () -> Unit,
    onJumpToItems: () -> Unit,
    onOpenWarehousePicker: () -> Unit,
    onOpenPaymentPicker: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val subtotal = draft.subtotalActual
    val grandTotal = draft.grandTotalFor(ReceiptMode.ACTUAL)
    val totalUnits = draft.lines.sumOf { it.qty.coerceAtLeast(0) }
    val newMasterItemCount = draft.lines.count { it.createNewMaster && it.matchedItemId == null }
    val isNewSupplier = draft.supplier.createNewMaster && draft.supplier.matchedSupplierId == null
    val typedPaidAmount = draft.paidAmountText.toLongOrNull() ?: 0L

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_receipt_step4_review"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Peringatan Dini Nota / Faktur Ganda
        draft.duplicateInvoiceAlert?.let { dup ->
            item(key = "review_duplicate_warning") {
                FluentInfoBar(
                    message = "Kemungkinan nota ganda (${dup.poNumber}, ${FormatUtils.formatRupiah(dup.total)}). ${dup.reason}.",
                    severity = InfoBarSeverity.WARNING,
                    modifier = Modifier.testTag("duplicate_invoice_warning_step4")
                )
            }
        }

        // 1. Kartu Ringkasan Pemasok & Barang (pintasan ubah cepat)
        item(key = "review_identity_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Pemasok",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = draft.supplier.effectiveName.ifBlank { "Belum dipilih" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isNewSupplier) {
                                Text(
                                    text = "Akan dibuat sebagai Pemasok Baru otomatis",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = alias.brandForeground1
                                )
                            }
                        }
                        TextButton(onClick = onJumpToSupplier) {
                            Text("Ubah", color = alias.brandForeground1)
                        }
                    }
                    HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Rincian Barang",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${draft.lines.size} SKU • $totalUnits unit",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (newMasterItemCount > 0) {
                                Text(
                                    text = "$newMasterItemCount barang baru akan ditambahkan ke Master",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = alias.brandForeground1
                                )
                            }
                        }
                        TextButton(onClick = onJumpToItems) {
                            Text("Cek Item", color = alias.brandForeground1)
                        }
                    }
                }
            }
        }

        // 2. Kartu Faktur, Gudang & Pembayaran Lengkap
        item(key = "review_invoice_payment_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "FAKTUR, GUDANG & PEMBAYARAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Gudang Tujuan")
                            ReviewPickerField(
                                value = draft.warehouse.ifBlank { "Default server" },
                                onClick = onOpenWarehousePicker,
                                modifier = Modifier.testTag("review_warehouse_picker")
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Cara Bayar")
                            ReviewPickerField(
                                value = draft.paymentMethod.ifBlank { "Tunai" },
                                onClick = onOpenPaymentPicker,
                                modifier = Modifier.testTag("review_payment_picker")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("No. Faktur / Struk")
                            FluentTextBox(
                                value = draft.invoiceNumber,
                                onValueChange = { onDraftChange(draft.copy(invoiceNumber = it)) },
                                placeholder = "Otomatis jika kosong",
                                modifier = Modifier.testTag("goods_receipt_invoice_input")
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Tanggal Struk")
                            FluentTextBox(
                                value = draft.invoiceDateIso,
                                onValueChange = { onDraftChange(draft.copy(invoiceDateIso = it)) },
                                placeholder = "YYYY-MM-DD",
                                leadingIcon = FluentIcons.Calendar
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Nominal Dibayar Saat Terima (Rp)")
                        FluentTextBox(
                            value = draft.paidAmountText,
                            onValueChange = { if (it.all(Char::isDigit)) onDraftChange(draft.copy(paidAmountText = it)) },
                            placeholder = "Kosongkan = auto sesuai cara bayar",
                            leadingIcon = FluentIcons.Money,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("goods_receipt_paid_amount_input")
                        )
                    }

                    if (grandTotal > 0L && typedPaidAmount > grandTotal) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Melebihi total (${FormatUtils.formatRupiah(grandTotal)}), otomatis dibatasi saat simpan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.amberText,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onDraftChange(draft.copy(paidAmountText = grandTotal.toString())) },
                                modifier = Modifier.testTag("goods_receipt_sync_paid_btn")
                            ) {
                                Text(
                                    text = "Sesuaikan",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = alias.brandForeground1
                                )
                            }
                        }
                    }

                    FluentCollapsibleSection(
                        title = "Potongan, Pajak/Biaya & Catatan",
                        summaryBadge = if (draft.discount > 0L || draft.otherCost > 0L || draft.dueDateIso.isNotBlank() || draft.notes.isNotBlank()) "Terisi" else "Opsional"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Potongan (Rp)")
                                FluentTextBox(
                                    value = if (draft.discount > 0L) draft.discount.toString() else "",
                                    onValueChange = { raw ->
                                        if (raw.all(Char::isDigit)) {
                                            onDraftChange(draft.copy(discount = raw.toLongOrNull() ?: 0L))
                                        }
                                    },
                                    placeholder = "0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Pajak / Biaya Lain")
                                FluentTextBox(
                                    value = if (draft.otherCost > 0L) draft.otherCost.toString() else "",
                                    onValueChange = { raw ->
                                        if (raw.all(Char::isDigit)) {
                                            onDraftChange(draft.copy(otherCost = raw.toLongOrNull() ?: 0L))
                                        }
                                    },
                                    placeholder = "0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        }
                        FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
                        FluentTextBox(
                            value = draft.dueDateIso,
                            onValueChange = { onDraftChange(draft.copy(dueDateIso = it)) },
                            placeholder = FilterDateUtils.REFERENCE_TODAY_ISO,
                            leadingIcon = FluentIcons.Calendar
                        )
                        FluentFieldLabel("Catatan")
                        FluentTextBox(
                            value = draft.notes,
                            onValueChange = { onDraftChange(draft.copy(notes = it)) },
                            placeholder = "Keterangan tambahan struk..."
                        )
                    }
                }
            }
        }

        // 3. Kartu Ringkasan Total & Audit Selisih
        item(key = "review_summary_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "RINGKASAN BELANJA LANGSUNG",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SummaryMetricRow("Subtotal ($totalUnits unit)", FormatUtils.formatRupiah(subtotal), alias.neutralForeground1)
                    if (draft.discount > 0L) {
                        SummaryMetricRow("Potongan", "-${FormatUtils.formatRupiah(draft.discount)}", colors.emeraldText)
                    }
                    if (draft.otherCost > 0L) {
                        SummaryMetricRow("Pajak / Biaya Lain", "+${FormatUtils.formatRupiah(draft.otherCost)}", alias.neutralForeground2)
                    }
                    HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Realisasi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = FormatUtils.formatRupiah(grandTotal),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = alias.brandForeground1
                        )
                    }

                    draft.receiptTotalDiscrepancy?.let { disc ->
                        val sign = if (disc > 0L) "+" else "-"
                        FluentInfoBar(
                            message = "Selisih $sign${FormatUtils.formatRupiah(abs(disc))} terhadap total dokumen terbaca (${FormatUtils.formatRupiah(draft.reportedReceiptTotal ?: 0L)}).",
                            severity = InfoBarSeverity.WARNING
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewPickerField(
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = colors.inputBackground,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            FluentIcon(
                resId = FluentIcons.ChevronDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SummaryMetricRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}
