package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.ui.theme.FluentCameraOverlayBg
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.MasterItemEntity
import com.example.data.api.OpnameScanMode
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage

private val scannerNotePresets = listOf(
    "Kemasan rusak",
    "Salah rak",
    "Barang hilang",
    "Expired"
)

data class OpnameScannerLastItem(
    val item: MasterItemEntity,
    val systemStock: Int,
    val previousQty: Int?,
    val newQty: Int
)

/**
 * Pemindai khusus Stok Opname (tombol Scan di bilah atas):
 * - Pratinjau kamera mengisi area atas tanpa ruang kosong
 * - Panel hitung muncul langsung di bawah kamera tanpa menutup pemindai
 * - 2 mode tab: "+1 Beruntun" dan "Input Qty" (dengan tombol cepat -1/+1/+5/+10 & catatan)
 * - Menghormati mode Hitung Buta (menyembunyikan stok sistem di kedua mode)
 */
@Composable
fun OpnameScannerDialog(
    scanMode: OpnameScanMode,
    isBlindMode: Boolean,
    lastScanned: OpnameScannerLastItem?,
    activeQtyItem: MasterItemEntity?,
    activeQtySystemStock: Int,
    activeQtyInitialCount: Int,
    activeQtyInitialNote: String,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    onChangeScanMode: (OpnameScanMode) -> Unit,
    onBarcodeDetected: (String) -> Unit,
    onAdjustLastItem: (itemId: String, newQty: Int) -> Unit,
    onUndoLastItem: () -> Unit,
    onOpenLastInQtyForm: () -> Unit,
    onSaveQtyItem: (itemId: String, qty: Int, note: String) -> Unit,
    onCancelQtyItem: () -> Unit,
    onDismissFeedback: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 92) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGenerator?.release() } }
    }
    val playScanBeep: () -> Unit = remember(toneGenerator, haptic) {
        {
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
            runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var localStatusMessage by remember { mutableStateOf<String?>(null) }
    var localStatusError by remember { mutableStateOf(false) }
    var manualCode by remember { mutableStateOf("") }
    var lastRawCode by remember { mutableStateOf("") }
    var lastScanTime by remember { mutableLongStateOf(0L) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            localStatusMessage = "Izin kamera ditolak. Gunakan Foto Barcode atau input kode manual."
            localStatusError = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        localStatusMessage = "Membaca barcode dari foto..."
        localStatusError = false
        try {
            val image = InputImage.fromFilePath(context, uri)
            val scanner = BarcodeScanning.getClient()
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val raw = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { v -> v.isNotBlank() } }
                    if (raw != null) {
                        playScanBeep()
                        localStatusMessage = null
                        onBarcodeDetected(raw)
                    } else {
                        localStatusMessage = "Barcode tidak ditemukan pada foto tersebut."
                        localStatusError = true
                    }
                    scanner.close()
                }
                .addOnFailureListener {
                    localStatusMessage = "Gagal membaca foto barcode."
                    localStatusError = true
                    scanner.close()
                }
        } catch (_: Exception) {
            localStatusMessage = "Tidak dapat membuka foto yang dipilih."
            localStatusError = true
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        try {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        } catch (_: Exception) {
        }
    }

    val displayMessage = feedbackMessage ?: localStatusMessage
    val displayError = if (feedbackMessage != null) feedbackIsError else localStatusError

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FluentCameraOverlayBg)
                .testTag("opname_scanner_dialog")
        ) {
            // Upper Camera Region — fills all remaining vertical space with NO white gap
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(FluentCameraOverlayBg)
            ) {
                if (hasCameraPermission) {
                    CameraBarcodePreview(
                        modifier = Modifier.fillMaxSize(),
                        lifecycleOwner = lifecycleOwner,
                        onCameraBound = { boundCamera = it },
                        onBarcodeRaw = { raw ->
                            // Pause auto-scan while user is actively editing qty in Input Qty form
                            if (scanMode == OpnameScanMode.QTY_INPUT && activeQtyItem != null) {
                                return@CameraBarcodePreview
                            }
                            val now = System.currentTimeMillis()
                            if (raw != lastRawCode || (now - lastScanTime) > 1_800L) {
                                lastRawCode = raw
                                lastScanTime = now
                                playScanBeep()
                                localStatusMessage = null
                                onBarcodeDetected(raw)
                            }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.8f)
                            .height(148.dp)
                            .border(2.dp, FluentBlue, RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    ) {
                        val hintText = if (scanMode == OpnameScanMode.QTY_INPUT && activeQtyItem != null) {
                            "Simpan jumlah di bawah untuk lanjut scan"
                        } else {
                            "Arahkan barcode barang ke dalam kotak"
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp, start = 8.dp, end = 8.dp)
                                .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FluentIcon(
                            resId = FluentIcons.BarcodeScanner,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Akses Kamera Diperlukan",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Izinkan kamera untuk scan langsung, atau pakai Foto Barcode / input manual di bawah.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FluentPrimaryButton(
                            text = "Izinkan Kamera",
                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                        )
                    }
                }

                // Top Overlay Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("opname_scanner_close_btn")
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.Dismiss,
                                    contentDescription = "Tutup scan stok opname",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Scan Stok Opname",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (hasCameraPermission) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (torchEnabled) FluentBlue else Color.Black.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                        ) {
                            IconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.testTag("opname_scanner_torch_btn")
                            ) {
                                FluentIcon(
                                    resId = if (torchEnabled) FluentIcons.Sunny else FluentIcons.Moon,
                                    contentDescription = if (torchEnabled) "Matikan senter" else "Nyalakan senter",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Inline Counting Panel directly beneath the camera
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 2-Mode Switch: +1 Beruntun vs Input Qty
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentPillButton(
                            text = "+1 Beruntun",
                            selected = scanMode == OpnameScanMode.QUICK_PLUS_ONE,
                            onClick = { onChangeScanMode(OpnameScanMode.QUICK_PLUS_ONE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("opname_scanner_mode_quick")
                        )
                        FluentPillButton(
                            text = "Input Qty",
                            selected = scanMode == OpnameScanMode.QTY_INPUT,
                            onClick = { onChangeScanMode(OpnameScanMode.QTY_INPUT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("opname_scanner_mode_qty")
                        )
                    }

                    // Feedback / Error Banner
                    if (!displayMessage.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (displayError) colors.roseBg else colors.emeraldBg,
                            border = BorderStroke(
                                1.dp,
                                (if (displayError) colors.roseText else colors.emeraldText).copy(alpha = 0.25f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FluentIcon(
                                    resId = if (displayError) FluentIcons.WarningFilled else FluentIcons.CheckmarkCircleFilled,
                                    contentDescription = null,
                                    tint = if (displayError) colors.roseText else colors.emeraldText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = displayMessage,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (displayError) colors.roseText else colors.emeraldText,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        localStatusMessage = null
                                        onDismissFeedback()
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    FluentIcon(
                                        resId = FluentIcons.Dismiss,
                                        contentDescription = "Tutup pesan",
                                        tint = if (displayError) colors.roseText else colors.emeraldText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Inline Active Mode Content
                    if (scanMode == OpnameScanMode.QUICK_PLUS_ONE) {
                        if (lastScanned != null) {
                            ScannerLastCountCard(
                                data = lastScanned,
                                isBlindMode = isBlindMode,
                                onAdjustQty = { newQty -> onAdjustLastItem(lastScanned.item.id, newQty) },
                                onUndo = onUndoLastItem,
                                onSwitchToQtyForm = onOpenLastInQtyForm
                            )
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = colors.inputBackground
                            ) {
                                Text(
                                    text = "Siap scan. Setiap barcode yang terbaca otomatis menambah hitungan +1.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    } else {
                        if (activeQtyItem != null) {
                            ScannerInlineQtyForm(
                                item = activeQtyItem,
                                systemStock = activeQtySystemStock,
                                initialQty = activeQtyInitialCount,
                                initialNote = activeQtyInitialNote,
                                isBlindMode = isBlindMode,
                                onSave = { qty, note -> onSaveQtyItem(activeQtyItem.id, qty, note) },
                                onCancel = onCancelQtyItem
                            )
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = colors.inputBackground
                            ) {
                                Text(
                                    text = "Scan barcode atau ketik kode di bawah untuk langsung mengisi jumlah fisik barang.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.dividerColor)

                    // Compact Secondary Utilities: Photo Picker + Manual Input
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 42.dp)
                                .testTag("opname_scanner_pick_photo_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.Image,
                                    contentDescription = "Scan dari foto atau galeri",
                                    tint = alias.brandForeground1,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        FluentTextBox(
                            value = manualCode,
                            onValueChange = { manualCode = it },
                            placeholder = "Ketik kode / barcode...",
                            leadingIcon = FluentIcons.BarcodeScanner,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("opname_scanner_manual_input")
                        )

                        FluentPrimaryButton(
                            text = "Cari",
                            enabled = manualCode.isNotBlank(),
                            onClick = {
                                val clean = manualCode.trim()
                                manualCode = ""
                                localStatusMessage = null
                                onBarcodeDetected(clean)
                            },
                            modifier = Modifier.testTag("opname_scanner_manual_submit_btn")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerLastCountCard(
    data: OpnameScannerLastItem,
    isBlindMode: Boolean,
    onAdjustQty: (Int) -> Unit,
    onUndo: () -> Unit,
    onSwitchToQtyForm: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("opname_scanner_last_card"),
        shape = RoundedCornerShape(12.dp),
        color = colors.emeraldBg.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, colors.emeraldText.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = data.item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        append(data.item.sku.ifBlank { data.item.id })
                        if (data.item.rack.isNotBlank() && data.item.rack != "-") {
                            append(" • Rak ${data.item.rack}")
                        }
                        if (!isBlindMode) append(" • Sistem ${data.systemStock} ${data.item.unit}")
                        else append(" • ${data.item.unit}")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadge(
                    text = "+1",
                    textColor = colors.emeraldText,
                    backgroundColor = colors.emeraldBg
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(role = Role.Button) {
                                onAdjustQty((data.newQty - 1).coerceAtLeast(0))
                            }
                            .testTag("opname_scanner_last_dec"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.SubtractSmall,
                                    contentDescription = "Kurangi hitungan",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${data.newQty} ${data.item.unit}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(role = Role.Button) {
                                onAdjustQty((data.newQty + 1).coerceAtMost(999_999))
                            }
                            .testTag("opname_scanner_last_inc"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.Add,
                                    contentDescription = "Tambah hitungan",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onUndo,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("opname_scanner_undo_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Batal +1",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.roseText,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        onClick = onSwitchToQtyForm,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, FluentBlue.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("opname_scanner_switch_qty_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Ubah Qty",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = alias.brandForeground1,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerInlineQtyForm(
    item: MasterItemEntity,
    systemStock: Int,
    initialQty: Int,
    initialNote: String,
    isBlindMode: Boolean,
    onSave: (qty: Int, note: String) -> Unit,
    onCancel: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var qtyText by remember(item.id, initialQty) {
        mutableStateOf(initialQty.coerceAtLeast(0).toString())
    }
    var noteText by remember(item.id, initialNote) {
        mutableStateOf(initialNote)
    }
    val parsedQty = qtyText.toIntOrNull()?.coerceIn(0, 999_999) ?: 0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("opname_scanner_qty_form"),
        shape = RoundedCornerShape(12.dp),
        color = colors.inputBackground.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, FluentBlue.copy(alpha = 0.32f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append(item.sku.ifBlank { item.id })
                    if (item.rack.isNotBlank() && item.rack != "-") append(" • Rak ${item.rack}")
                    if (!isBlindMode) append(" • Sistem $systemStock ${item.unit}")
                    else append(" • ${item.unit}")
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Input + Quick step buttons in compact row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, FluentBlue.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .widthIn(min = 84.dp, max = 112.dp)
                        .heightIn(min = 42.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        BasicTextField(
                            value = qtyText,
                            onValueChange = { raw ->
                                if (raw.length <= 6 && raw.all(Char::isDigit)) {
                                    qtyText = raw
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(FluentBlue),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("opname_scanner_qty_input")
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = item.unit.take(4),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                listOf(-1 to "-1", 1 to "+1", 5 to "+5", 10 to "+10").forEach { (delta, label) ->
                    Surface(
                        onClick = {
                            val next = (parsedQty + delta).coerceIn(0, 999_999)
                            qtyText = next.toString()
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 42.dp)
                            .testTag("opname_scanner_step_$delta")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (delta < 0) colors.roseText else alias.brandForeground1,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Quick note presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                scannerNotePresets.forEach { preset ->
                    val selected = noteText.equals(preset, ignoreCase = true)
                    Surface(
                        onClick = { noteText = if (selected) "" else preset },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) alias.brandBackground2 else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) alias.brandForeground1 else colors.cardBorder
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = "Batal",
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("opname_scanner_qty_cancel_btn")
                )
                FluentPrimaryButton(
                    text = "Simpan & Lanjut Scan",
                    leadingIcon = FluentIcons.Checkmark,
                    onClick = { onSave(parsedQty, noteText.trim()) },
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("opname_scanner_qty_save_btn")
                )
            }
        }
    }
}
