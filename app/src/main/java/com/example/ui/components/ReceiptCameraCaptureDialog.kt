package com.example.ui.components

import android.net.Uri
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ai.ReceiptImageHelper
import com.example.ui.theme.FluentBlue

/**
 * Dialog kamera in-app berbasis CameraX (Preview + ImageCapture) yang otomatis
 * memilih lensa belakang (`CameraSelector.DEFAULT_BACK_CAMERA`) untuk memotret struk
 * lalu langsung mengembalikan URI berkas lokal agar segera diproses AI.
 */
@Composable
fun ReceiptCameraCaptureDialog(
    onCapturedUri: (Uri) -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var useBackCamera by remember { mutableStateOf(true) }
    var hasBothCameras by remember { mutableStateOf(false) }
    var activeIsBack by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var isCameraReady by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { boundProvider?.unbindAll() }
        }
    }

    LaunchedEffect(lifecycleOwner, useBackCamera) {
        isCameraReady = false
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                try {
                    val provider = providerFuture.get()
                    boundProvider = provider
                    val hasBack = runCatching {
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    }.getOrDefault(false)
                    val hasFront = runCatching {
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    }.getOrDefault(false)
                    hasBothCameras = hasBack && hasFront

                    val selector = when {
                        useBackCamera && hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                        !useBackCamera && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                        hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                        hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    activeIsBack = selector == CameraSelector.DEFAULT_BACK_CAMERA
                    if (!activeIsBack) torchEnabled = false

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .build()

                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    boundCamera = camera
                    imageCapture = capture
                    isCameraReady = true
                    errorMessage = null
                } catch (e: Exception) {
                    boundCamera = null
                    imageCapture = null
                    isCameraReady = false
                    errorMessage = "Kamera tidak siap (${e.localizedMessage ?: "error"}). Gunakan Galeri sebagai alternatif."
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    LaunchedEffect(torchEnabled, boundCamera, isCameraReady) {
        runCatching {
            val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
            if (hasFlash) {
                boundCamera?.cameraControl?.enableTorch(torchEnabled)
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isCapturing) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B101B))
                .testTag("receipt_camera_dialog")
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Bingkai panduan pemotretan struk di tengah layar
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 128.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 1.5.dp,
                            color = Color.White.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(18.dp)
                        )
                )
            }

            // Bilah Kontrol Atas (Tutup, Label Lensa, Flash & Tukar Lensa opsional)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xFF0B101B).copy(alpha = 0.62f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { if (!isCapturing) onDismiss() },
                    modifier = Modifier.testTag("receipt_camera_close_btn")
                ) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Tutup kamera",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Foto Struk Pembelian",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (activeIsBack) "Kamera Belakang" else "Kamera Depan",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
                    if (hasFlash) {
                        IconButton(
                            onClick = { torchEnabled = !torchEnabled },
                            modifier = Modifier.testTag("receipt_camera_flash_btn")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = if (torchEnabled) "Matikan lampu kilat" else "Nyalakan lampu kilat",
                                tint = if (torchEnabled) Color(0xFFFFD54F) else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (hasBothCameras) {
                        IconButton(
                            onClick = { if (!isCapturing) useBackCamera = !useBackCamera },
                            modifier = Modifier.testTag("receipt_camera_flip_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = "Ganti kamera",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (!hasFlash && !hasBothCameras) {
                        Spacer(modifier = Modifier.width(48.dp))
                    }
                }
            }

            // Bilah Bawah: Petunjuk, Error (jika ada), Tombol Galeri & Shutter
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color(0xFF0B101B).copy(alpha = 0.78f))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF5A1D1D).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color(0xFFFF8A80).copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    Text(
                        text = if (isCapturing) {
                            "Menyimpan foto & mengirim ke AI..."
                        } else {
                            "Posisikan seluruh struk di dalam bingkai lalu tekan tombol foto"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Tombol Galeri
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isCapturing) { onPickFromGallery() }
                            .testTag("receipt_camera_gallery_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Image,
                                contentDescription = "Pilih dari galeri",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Galeri",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }

                    // Tombol Shutter Utama (72.dp > 48.dp minimum target)
                    Surface(
                        shape = CircleShape,
                        color = if (isCameraReady && !isCapturing) FluentBlue else Color.White.copy(alpha = 0.35f),
                        border = BorderStroke(3.dp, Color.White),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(enabled = isCameraReady && !isCapturing) {
                                val capture = imageCapture ?: return@clickable
                                isCapturing = true
                                errorMessage = null
                                val outputFile = ReceiptImageHelper.createTempReceiptFile(context)
                                val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
                                capture.takePicture(
                                    outputOptions,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            isCapturing = false
                                            val resolvedUri = when {
                                                outputFile.exists() && outputFile.length() > 0L -> Uri.fromFile(outputFile)
                                                outputFileResults.savedUri != null -> outputFileResults.savedUri
                                                else -> null
                                            }
                                            if (resolvedUri != null) {
                                                onCapturedUri(resolvedUri)
                                            } else {
                                                runCatching { outputFile.delete() }
                                                errorMessage = "Hasil foto kosong. Silakan ulangi atau pilih dari Galeri."
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            isCapturing = false
                                            runCatching { outputFile.delete() }
                                            errorMessage = "Gagal memotret struk (${exception.imageCaptureError}). Coba lagi atau pilih dari Galeri."
                                        }
                                    }
                                )
                            }
                            .testTag("receipt_camera_shutter_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = "Ambil foto struk",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    // Penyeimbang kanan agar tombol shutter simetris di tengah
                    Box(
                        modifier = Modifier.width(88.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (isCameraReady && !isCapturing) {
                            Text(
                                text = "Auto AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }
    }
}
