package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.FluentCameraOverlayBg
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/**
 * Dialog pemindai barcode on-device berbasis CameraX + ML Kit Barcode Scanning.
 * Mendukung:
 * 1. Pemindaian kamera real-time (mode Tunggal / Kontinu + kontrol Senter/Flash)
 * 2. Pemindaian dari foto / galeri menggunakan Android Photo Picker tanpa izin storage
 * 3. Input kode manual cepat sebagai fallback
 * 4. Bunyi beep otomatis + getar halus setiap kali barcode terbaca
 */
@Composable
fun BarcodeScannerDialog(
    title: String,
    subtitle: String = "Arahkan barcode barang ke dalam kotak",
    onDismiss: () -> Unit,
    onScanned: (String) -> Unit
) {
    BarcodeScannerDialog(
        initialContinuousMode = false,
        lastScannedSummary = null,
        title = title,
        subtitle = subtitle,
        onBarcodeDetected = { code, _ -> onScanned(code) },
        onDismiss = onDismiss
    )
}

@Composable
fun BarcodeScannerDialog(
    initialContinuousMode: Boolean = false,
    lastScannedSummary: String? = null,
    title: String = "Scan Barcode SO",
    subtitle: String = "Arahkan barcode barang ke dalam kotak",
    showModeToggle: Boolean = true,
    onBarcodeDetected: (code: String, closeAfter: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 92) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { toneGenerator?.release() }
        }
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
    var continuousMode by remember { mutableStateOf(initialContinuousMode) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var manualCode by remember { mutableStateOf("") }
    var lastCode by remember { mutableStateOf("") }
    var lastScanTime by remember { mutableLongStateOf(0L) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusMessage = "Izin kamera ditolak. Gunakan tombol Foto Barcode atau input manual."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        statusMessage = "Membaca barcode dari foto..."
        try {
            val image = InputImage.fromFilePath(context, uri)
            val scanner = BarcodeScanning.getClient()
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val raw = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { v -> v.isNotBlank() } }
                    if (raw != null) {
                        playScanBeep()
                        statusMessage = "Terdeteksi dari foto: $raw"
                        onBarcodeDetected(raw, !continuousMode)
                    } else {
                        statusMessage = "Barcode tidak terdeteksi pada foto tersebut. Coba foto yang lebih jelas."
                    }
                    scanner.close()
                }
                .addOnFailureListener {
                    statusMessage = "Gagal memproses foto barcode: ${it.message ?: "kesalahan tidak diketahui"}"
                    scanner.close()
                }
        } catch (e: Exception) {
            statusMessage = "Tidak dapat membuka foto: ${e.message}"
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
            // Perangkat mungkin tidak memiliki lampu flash
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FluentCameraOverlayBg)
        ) {
            // Live CameraX Preview
            if (hasCameraPermission) {
                CameraBarcodePreview(
                    modifier = Modifier.fillMaxSize(),
                    lifecycleOwner = lifecycleOwner,
                    onCameraBound = { boundCamera = it },
                    onBarcodeRaw = { raw ->
                        val now = System.currentTimeMillis()
                        if (raw != lastCode || (now - lastScanTime) > 1_800L) {
                            lastCode = raw
                            lastScanTime = now
                            playScanBeep()
                            statusMessage = "Terbaca: $raw"
                            onBarcodeDetected(raw, !continuousMode)
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FluentIcon(
                        resId = FluentIcons.BarcodeScanner,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Akses Kamera Diperlukan",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Izinkan kamera untuk scan barcode langsung, atau pilih foto barcode dari galeri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    FluentPrimaryButton(
                        text = "Izinkan Kamera",
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                    )
                }
            }

            // Viewfinder reticle
            if (hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 90.dp)
                        .fillMaxWidth(0.82f)
                        .height(176.dp)
                        .border(2.dp, FluentBlue, RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Top overlay bar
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
                            modifier = Modifier.testTag("scanner_close_button")
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Dismiss,
                                contentDescription = "Tutup pemindai",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = title,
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
                            modifier = Modifier.testTag("scanner_torch_button")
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

            // Bottom control panel
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val banner = lastScannedSummary ?: statusMessage
                    if (!banner.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = FluentEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, FluentEmerald.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = FluentTheme.colors.emeraldText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (showModeToggle) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FluentPillButton(
                                text = "Scan 1x",
                                selected = !continuousMode,
                                onClick = { continuousMode = false },
                                modifier = Modifier.weight(1f)
                            )
                            FluentPillButton(
                                text = "Scan Beruntun (+1)",
                                selected = continuousMode,
                                onClick = { continuousMode = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    FluentSecondaryButton(
                        text = "Scan dari Foto / Galeri Barcode",
                        leadingIcon = FluentIcons.Image,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_pick_photo_button")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentTextBox(
                            value = manualCode,
                            onValueChange = { manualCode = it },
                            placeholder = "Ketik kode/barcode manual...",
                            leadingIcon = FluentIcons.BarcodeScanner,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scanner_manual_input")
                        )
                        FluentPrimaryButton(
                            text = "Cari",
                            enabled = manualCode.isNotBlank(),
                            onClick = {
                                val c = manualCode.trim()
                                manualCode = ""
                                onBarcodeDetected(c, !continuousMode)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
internal fun CameraBarcodePreview(
    modifier: Modifier,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onCameraBound: (Camera?) -> Unit,
    onBarcodeRaw: (String) -> Unit
) {
    val context = LocalContext.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }

    DisposableEffect(Unit) {
        onDispose {
            try {
                scanner.close()
                executor.shutdown()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        modifier = modifier.clip(RoundedCornerShape(0.dp)),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                try {
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()
                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(executor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null) {
                            val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                            scanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    val code = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { v -> v.isNotBlank() } }
                                    if (code != null) {
                                        onBarcodeRaw(code)
                                    }
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }

                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                    onCameraBound(camera)
                } catch (_: Exception) {
                    onCameraBound(null)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}
