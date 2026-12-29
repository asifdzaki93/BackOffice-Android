package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.theme.FluentTheme

/**
 * Bottom Sheet Fluent 2 untuk tombol Tambah Pembelian (+) pada halaman Pembelian & GRN.
 * Menampilkan 2 jalur masuk pembelian langsung:
 * - Titik Tengah (02): Foto / Upload Struk (AI OCR) — ekstrak otomatis pemasok, item, qty & harga
 * - Titik Bawah (03): Input Manual (Pilih Katalog) — terpusat di Form Input Pembelian
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPurchaseActionSheet(
    onDismiss: () -> Unit,
    onSelectAiReceipt: () -> Unit,
    onSelectDirectManual: () -> Unit,
    onSelectCreatePo: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { FluentSheetHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
                .testTag("add_purchase_action_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Tambah Pembelian",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = alias.neutralForeground1
                    )
                    Text(
                        text = "Pilih jalur pencatatan belanja langsung, scan nota AI, atau rencana pesanan (PO)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("add_purchase_sheet_close_btn")
                ) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Tutup menu tambah pembelian",
                        tint = alias.neutralForeground2,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AddPurchaseOptionCard(
                iconRes = FluentIcons.BoxRegular,
                iconBg = colors.emeraldBg,
                iconTint = colors.emeraldText,
                title = "Katalog Barang",
                subtitle = "Beli langsung: cari, filter & masukkan produk ke keranjang",
                onClick = {
                    onDismiss()
                    onSelectDirectManual()
                },
                testTag = "purchasing_action_direct_manual"
            )

            AddPurchaseOptionCard(
                iconRes = FluentIcons.SparkleFilled,
                iconBg = colors.navPillActiveBg,
                iconTint = colors.accentBlue,
                title = "Scan Nota AI (OCR)",
                subtitle = "Ekstrak otomatis pemasok, barang, qty & harga dari foto nota",
                onClick = {
                    onDismiss()
                    onSelectAiReceipt()
                },
                testTag = "purchasing_action_scan_ai"
            )

            if (onSelectCreatePo != null) {
                AddPurchaseOptionCard(
                    iconRes = FluentIcons.CartRegular,
                    iconBg = colors.amberBg,
                    iconTint = colors.amberText,
                    title = "Buat Rencana PO",
                    subtitle = "Susun pesanan pemasok, multi-satuan & saran stok menipis",
                    onClick = {
                        onDismiss()
                        onSelectCreatePo()
                    },
                    testTag = "purchasing_action_create_po"
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun AddPurchaseOptionCard(
    @DrawableRes iconRes: Int,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = colors.inputBackground.copy(alpha = 0.55f),
        border = BorderStroke(0.75.dp, colors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                FluentIcon(
                    resId = iconRes,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = alias.neutralForeground1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FluentIcon(
                resId = FluentIcons.ChevronRight,
                contentDescription = null,
                tint = alias.neutralForeground2,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplaceCartDraftDrawer(
    activeCount: Int,
    targetLabel: String,
    onSaveAndReplace: () -> Unit,
    onDiscardAndReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val alias = FluentTheme.alias

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { FluentSheetHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 22.dp)
                .testTag("replace_cart_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Apakah Anda akan menyimpan draft?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = alias.neutralForeground1
            )
            Text(
                text = "Keranjang saat ini masih berisi $activeCount barang. Memuat $targetLabel akan mengganti isi keranjang sekarang.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FluentSecondaryButton(
                    text = "Tidak",
                    onClick = onDiscardAndReplace,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("replace_cart_discard_btn")
                )
                FluentPrimaryButton(
                    text = "Iya",
                    onClick = onSaveAndReplace,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("replace_cart_save_btn")
                )
            }
        }
    }
}
