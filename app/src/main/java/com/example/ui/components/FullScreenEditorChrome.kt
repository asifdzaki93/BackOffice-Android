package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DraftBannerSummary
import com.example.ui.theme.FluentTheme

/**
 * Top App Bar khusus halaman penuh editor (Master, Pembelian/PO, GRN AI, Stok Opname).
 * Menyediakan tombol kembali 48dp yang melewati penjaga perubahan belum tersimpan.
 */
@Composable
fun FullScreenEditorTopBar(
    title: String,
    subtitle: String = "",
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    includeStatusBarsPadding: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = FluentTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (includeStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
                    .heightIn(min = 54.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_topbar_back_button")
                ) {
                    FluentIcon(
                        resId = FluentIcons.ChevronLeft,
                        contentDescription = "Kembali",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    content = actions
                )
            }
            HorizontalDivider(color = colors.dividerColor)
        }
    }
}

/**
 * Drawer konfirmasi keluar standar ketika halaman penuh memiliki perubahan belum disimpan.
 * Menyediakan 3 aksi jelas: Simpan Draf, Buang Perubahan, atau Lanjutkan Edit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnsavedChangesDialog(
    title: String = "Perubahan Belum Disimpan",
    message: String = "Anda memiliki input yang belum disimpan. Ingin menyimpan sebagai draf lokal agar dapat dilanjutkan nanti?",
    saveDraftLabel: String = "Simpan Draf",
    discardLabel: String = "Buang Perubahan",
    continueLabel: String = "Lanjutkan Edit",
    onSaveDraftAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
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
                .testTag("unsaved_changes_drawer"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = colors.dividerColor)
            FluentPrimaryButton(
                text = saveDraftLabel,
                leadingIcon = FluentIcons.Save,
                onClick = onSaveDraftAndExit,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unsaved_dialog_save_draft_button")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentSecondaryButton(
                    text = discardLabel,
                    leadingIcon = FluentIcons.Delete,
                    onClick = onDiscardAndExit,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("unsaved_dialog_discard_button")
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("unsaved_dialog_continue_button")
                ) {
                    Text(
                        text = continueLabel,
                        color = colors.accentBlue,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Banner ringkas di layar utama (Master, Pembelian, Inventori/Lainnya) untuk melanjutkan draf lokal.
 */
@Composable
fun DraftResumeBanner(
    summary: DraftBannerSummary,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "draft_banner"
) {
    val alias = FluentTheme.alias
    val colors = FluentTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_card"),
        shape = RoundedCornerShape(12.dp),
        color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.28f else 0.52f),
        border = BorderStroke(1.dp, alias.brandForeground1.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentIcon(
                resId = FluentIcons.Edit,
                contentDescription = null,
                tint = alias.brandForeground1,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onResume,
                shape = RoundedCornerShape(8.dp),
                color = alias.brandBackground1,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${tagPrefix}_resume_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lanjutkan",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = alias.brandForegroundOnBrand
                    )
                }
            }
            IconButton(
                onClick = onDiscard,
                modifier = Modifier.testTag("${tagPrefix}_discard_button")
            ) {
                FluentIcon(
                    resId = FluentIcons.Dismiss,
                    contentDescription = "Hapus draf",
                    tint = colors.roseText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Drawer mikro ringan untuk mengisi catatan / alasan selisih per baris item
 * tanpa meninggalkan konteks halaman penuh (Stok Opname / Pembelian PO).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineNoteMicroSheet(
    itemTitle: String,
    subtitle: String,
    initialNote: String,
    placeholder: String = "Tulis catatan atau alasan selisih...",
    quickPresets: List<String> = listOf("Kemasan rusak", "Salah rak", "Barang hilang", "Bonus pemasok"),
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialNote) { mutableStateOf(initialNote) }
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
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Catatan Item",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$itemTitle • $subtitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FluentTextBox(
                value = text,
                onValueChange = { text = it },
                placeholder = placeholder,
                singleLine = false,
                modifier = Modifier.testTag("line_note_input")
            )
            if (quickPresets.isNotEmpty()) {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickPresets.forEach { preset ->
                        FluentFilterChip(
                            label = preset,
                            selected = text.equals(preset, ignoreCase = true),
                            onClick = { text = preset }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = if (initialNote.isNotBlank()) "Hapus Catatan" else "Batal",
                    onClick = {
                        if (initialNote.isNotBlank()) onSave("") else onDismiss()
                    },
                    modifier = Modifier.weight(0.95f)
                )
                FluentPrimaryButton(
                    text = "Simpan Catatan",
                    leadingIcon = FluentIcons.Save,
                    onClick = { onSave(text.trim()) },
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("line_note_save_button")
                )
            }
        }
    }
}
