package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.InfoBarSeverity
import com.example.ui.theme.FluentTheme

/**
 * Sheet untuk mengatur Stok Minimum, Jumlah Reorder, dan Stok Maksimum secara massal.
 * Kolom yang dibiarkan kosong tidak akan diubah pada barang terpilih.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BulkStockThresholdSheet(
    selectedCount: Int,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (minStock: Int?, maxStock: Int?, reorderQty: Int?) -> Unit
) {
    var minText by remember { mutableStateOf("") }
    var maxText by remember { mutableStateOf("") }
    var reorderText by remember { mutableStateOf("") }

    val minVal = minText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
    val maxVal = maxText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
    val reorderVal = reorderText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()

    val minInvalid = minText.isNotBlank() && (minVal == null || minVal < 0)
    val maxInvalid = maxText.isNotBlank() && (maxVal == null || maxVal < 0)
    val reorderInvalid = reorderText.isNotBlank() && (reorderVal == null || reorderVal < 0)
    val rangeInvalid = minVal != null && maxVal != null && maxVal < minVal
    val hasAnyValue = minVal != null || maxVal != null || reorderVal != null
    val canSubmit = !isSubmitting && hasAnyValue && !minInvalid && !maxInvalid && !reorderInvalid && !rangeInvalid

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
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("bulk_stock_threshold_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Atur Batas Stok Massal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$selectedCount barang terpilih • Kosongkan kolom yang tidak ingin diubah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(text = "Tutup", onClick = onDismiss)
            }

            if (selectedCount > 50) {
                FluentInfoBar(
                    message = "Perubahan langsung tersimpan lokal dan disinkronkan bertahap ke server untuk $selectedCount barang.",
                    severity = InfoBarSeverity.INFO
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                ThresholdInputColumn(
                    label = "Min",
                    iconRes = FluentIcons.WarningFilled,
                    iconTint = colors.amberText,
                    iconBg = colors.amberBg,
                    value = minText,
                    onValueChange = { raw -> minText = raw.filter { it.isDigit() }.take(7) },
                    isError = minInvalid || rangeInvalid,
                    inputTestTag = "bulk_threshold_min_input",
                    modifier = Modifier.weight(1f)
                )

                ThresholdInputColumn(
                    label = "Reorder",
                    iconRes = FluentIcons.ArrowSync,
                    iconTint = colors.accentBlue,
                    iconBg = colors.navPillActiveBg,
                    value = reorderText,
                    onValueChange = { raw -> reorderText = raw.filter { it.isDigit() }.take(7) },
                    isError = reorderInvalid,
                    inputTestTag = "bulk_threshold_reorder_input",
                    modifier = Modifier.weight(1f)
                )

                ThresholdInputColumn(
                    label = "Max",
                    iconRes = FluentIcons.CheckmarkCircleFilled,
                    iconTint = colors.emeraldText,
                    iconBg = colors.emeraldBg,
                    value = maxText,
                    onValueChange = { raw -> maxText = raw.filter { it.isDigit() }.take(7) },
                    isError = maxInvalid || rangeInvalid,
                    inputTestTag = "bulk_threshold_max_input",
                    modifier = Modifier.weight(1f)
                )
            }

            if (rangeInvalid) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentIcon(
                        resId = FluentIcons.ErrorCircleFilled,
                        contentDescription = null,
                        tint = colors.roseText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Stok maksimum tidak boleh kurang dari stok minimum.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.roseText
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FluentSubtleButton(
                    text = "Batal",
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.35f)
                )
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan…" else "Terapkan ($selectedCount)",
                    enabled = canSubmit,
                    onClick = { onSubmit(minVal, maxVal, reorderVal) },
                    modifier = Modifier
                        .weight(0.65f)
                        .testTag("bulk_threshold_submit_btn")
                )
            }
        }
    }
}

@Composable
private fun ThresholdInputColumn(
    label: String,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    inputTestTag: String,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isError) colors.roseBg else iconBg),
                contentAlignment = Alignment.Center
            ) {
                FluentIcon(
                    resId = iconRes,
                    contentDescription = label,
                    tint = if (isError) colors.roseText else iconTint,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isError) colors.roseText else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = "Tetap",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            textStyle = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                fontFeatureSettings = "tnum"
            ),
            singleLine = true,
            isError = isError,
            shape = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = colors.inputBackground,
                errorContainerColor = colors.roseBg.copy(alpha = 0.35f),
                focusedBorderColor = iconTint,
                unfocusedBorderColor = colors.cardBorder,
                errorBorderColor = colors.roseText,
                cursorColor = iconTint
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(inputTestTag)
        )
    }
}
