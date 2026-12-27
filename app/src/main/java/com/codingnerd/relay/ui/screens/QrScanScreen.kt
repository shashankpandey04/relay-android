package com.codingnerd.relay.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.remote.RetrofitClient
import com.codingnerd.relay.data.sms.ClaimRequest
import com.codingnerd.relay.data.sms.QrPayload
import com.codingnerd.relay.ui.theme.RelayBorder
import com.codingnerd.relay.ui.theme.RelayCanvas
import com.codingnerd.relay.ui.theme.RelayObsidian
import com.codingnerd.relay.ui.theme.RelayVermilion
import com.google.gson.Gson
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScanScreen(
    context: Context,
    onBack: () -> Unit,
    onPairingSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val storage = remember { SecureStorage(context) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var scanStatus by remember { mutableStateOf("Scan the QR code on your Relay web dashboard") }
    var isClaiming by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = RelayCanvas,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                border = BorderStroke(0.5.dp, RelayBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = RelayObsidian)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Scan Pairing QR",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = RelayObsidian
                    )
                }
            }
        },
        containerColor = RelayCanvas
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!hasCameraPermission) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Camera permission is required to scan the pairing QR code.")
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = RelayObsidian)
                    ) {
                        Text("Grant Camera Permission")
                    }
                }
            } else {
                val lifecycleOwner = LocalLifecycleOwner.current
                val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                var scannedSuccessfully by remember { mutableStateOf(false) }

                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }

                            val scanner = BarcodeScanning.getClient()
                            val imageAnalysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                if (scannedSuccessfully || isClaiming) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                processImageProxy(scanner, imageProxy) { rawJson ->
                                    if (!scannedSuccessfully && rawJson != null) {
                                        scannedSuccessfully = true
                                        isClaiming = true
                                        scanStatus = "QR Scanned! Claiming pairing token..."

                                        scope.launch {
                                            try {
                                                val qrData = Gson().fromJson(rawJson, QrPayload::class.java)
                                                if (qrData != null && qrData.server_url.isNotBlank() && qrData.pairing_token.isNotBlank()) {
                                                    val api = RetrofitClient.createService(qrData.server_url)
                                                    val request = ClaimRequest(
                                                        session_id = qrData.session_id,
                                                        pairing_token = qrData.pairing_token,
                                                        device_name = storage.deviceName
                                                    )
                                                    val resp = withContext(Dispatchers.IO) {
                                                        api.claimPairing(request)
                                                    }
                                                    if (resp.isSuccessful && resp.body() != null) {
                                                        val body = resp.body()!!
                                                        storage.serverUrl = qrData.server_url
                                                        storage.deviceToken = body.device_token
                                                        scanStatus = "Successfully paired!"
                                                        onPairingSuccess()
                                                    } else {
                                                        scanStatus = "Pairing failed: ${resp.code()}"
                                                        isClaiming = false
                                                        scannedSuccessfully = false
                                                    }
                                                } else {
                                                    scanStatus = "Invalid QR payload format."
                                                    isClaiming = false
                                                    scannedSuccessfully = false
                                                }
                                            } catch (e: Exception) {
                                                Log.e("QrScanScreen", "Claim pairing error", e)
                                                scanStatus = "Error: ${e.localizedMessage}"
                                                isClaiming = false
                                                scannedSuccessfully = false
                                            }
                                        }
                                    }
                                }
                            }

                            try {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis
                                )
                            } catch (e: Exception) {
                                Log.e("QrScanScreen", "Use case binding failed", e)
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, RelayBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isClaiming) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = RelayVermilion)
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Text(
                            text = scanStatus,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = RelayObsidian
                        )
                    }
                }
            }
        }
    }
}

@Suppress("UnsafeOptInUsageError")
private fun processImageProxy(
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    imageProxy: ImageProxy,
    onResult: (String?) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage != null) {
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val barcode = barcodes.firstOrNull { it.format == Barcode.FORMAT_QR_CODE || it.rawValue != null }
                val rawValue = barcode?.rawValue
                if (rawValue != null) {
                    onResult(rawValue)
                } else {
                    onResult(null)
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    } else {
        imageProxy.close()
    }
}
