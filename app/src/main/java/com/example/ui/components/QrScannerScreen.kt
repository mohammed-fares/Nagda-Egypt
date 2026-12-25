package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.QrCodeUtils
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrCodeImage(
    payload: String,
    contentDescription: String,
    size: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(payload) { QrCodeUtils.generateQrBitmap(payload, 512) }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.size(size)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = contentDescription,
                    tint = MonoBlack,
                    modifier = Modifier.size(48.dp)
                )
            }
        }
    }
}

@Composable
fun QrArrivalScannerScreen(
    expectedTicketId: String,
    vehicleLabel: String,
    onQrDecoded: (String) -> Unit,
    onFallbackManualOtp: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    val alreadyHandled = remember { AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            scanError = "يرجى السماح بصلاحية الكاميرا لمسح رمز QR الخاص بالعميل."
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BackHandler { onDismiss() }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val qrReader = remember {
        MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    Surface(
        color = MonoBlack,
        modifier = Modifier
            .fillMaxSize()
            .testTag("qr_scanner_full_screen")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasCameraPermission) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .also { analysis ->
                                        analysis.setAnalyzer(analysisExecutor) { proxy ->
                                            if (alreadyHandled.get()) {
                                                proxy.close()
                                                return@setAnalyzer
                                            }
                                            val decoded = decodeQrFromImageProxy(proxy, qrReader)
                                            proxy.close()
                                            if (!decoded.isNullOrBlank() && alreadyHandled.compareAndSet(false, true)) {
                                                ContextCompat.getMainExecutor(ctx).execute {
                                                    onQrDecoded(decoded)
                                                }
                                            }
                                        }
                                    }

                                cameraProvider.unbindAll()
                                val camera = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis
                                )
                                activeCamera = camera
                            } catch (e: Exception) {
                                scanError = "تعذر تشغيل الكاميرا: ${e.localizedMessage ?: "استخدم الكود اليدوي"}"
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Dark translucent top header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MonoBlack.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("qr_scanner_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق الماسح", tint = MonoWhite)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مسح QR كود العميل",
                        style = MaterialTheme.typography.titleMedium,
                        color = MonoWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = vehicleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonoWhite.copy(alpha = 0.75f)
                    )
                }
                IconButton(
                    onClick = {
                        val next = !torchEnabled
                        torchEnabled = next
                        activeCamera?.cameraControl?.enableTorch(next)
                    },
                    modifier = Modifier.testTag("qr_scanner_torch_button")
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "تشغيل/إطفاء الكشاف",
                        tint = MonoWhite
                    )
                }
            }

            // Center Viewfinder Reticle
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .size(230.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .border(3.dp, MonoWhite, RoundedCornerShape(24.dp))
                            .background(Color.Transparent)
                    )
                    Text(
                        text = "وجّه الكاميرا نحو رمز QR الظاهر على شاشة العميل لتأكيد الوصول",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonoWhite,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Surface(
                        color = MonoWhite.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = MonoWhite,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = scanError ?: "نحتاج صلاحية الكاميرا لمسح QR كود العميل",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MonoWhite,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MonoWhite,
                                    contentColor = MonoBlack
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("تفعيل الكاميرا", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (scanError != null && hasCameraPermission) {
                    Surface(
                        color = EmergencyRed,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = scanError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MonoWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Bottom Action Bar
            Surface(
                color = MonoBlack.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "رقم الطلب: #${expectedTicketId.takeLast(6)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonoWhite.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = onFallbackManualOtp,
                        border = BorderStroke(1.2.dp, MonoWhite.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("qr_fallback_otp_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إدخال كود الوصول (OTP) يدوياً بدلاً من المسح", color = MonoWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun decodeQrFromImageProxy(image: ImageProxy, reader: MultiFormatReader): String? {
    return try {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val source = if (rowStride == width) {
            PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
        } else {
            val tightlyPacked = ByteArray(width * height)
            for (y in 0 until height) {
                val srcOffset = y * rowStride
                val copyLen = minOf(width, data.size - srcOffset)
                if (copyLen > 0) {
                    System.arraycopy(data, srcOffset, tightlyPacked, y * width, copyLen)
                }
            }
            PlanarYUVLuminanceSource(tightlyPacked, width, height, 0, 0, width, height, false)
        }
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap).text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }
}
