package com.patriziopezzilli.mypantry.ui.screens.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScannerScreen(
    dependencies: AppDependencies,
    onResult: (ScanResult) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val colors = PantryTheme.colors

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequested = true
    }

        LaunchedEffect(Unit) {
            dependencies.analytics.trackScreen(com.patriziopezzilli.mypantry.services.AnalyticsService.Screen.SCANNER)
            if (!hasCameraPermission) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

    var state by remember { mutableStateOf<ScannerState>(ScannerState.Scanning) }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(torchEnabled, cameraRef) {
        cameraRef?.cameraControl?.enableTorch(torchEnabled)
    }

    fun handleBarcode(raw: String) {
        if (state !is ScannerState.Scanning) return
        Haptics.perform(view, Haptics.TAP)
        state = ScannerState.LookingUp(raw)
        scope.launch {
            try {
                val info = dependencies.productLookup.lookup(raw)
                if (info != null) {
                    Haptics.perform(view, Haptics.SUCCESS)
                    state = ScannerState.Found(raw, info)
                } else {
                    Haptics.perform(view, Haptics.SELECT)
                    state = ScannerState.NotFound(raw)
                }
            } catch (_: Exception) {
                Haptics.perform(view, Haptics.ERROR)
                state = ScannerState.Failed(raw)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
            val barcodeClient = remember { BarcodeScanning.getClient() }
            DisposableEffect(Unit) {
                onDispose {
                    analysisExecutor.shutdown()
                    barcodeClient.close()
                }
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val provider = runCatching { cameraProviderFuture.get() }.getOrNull()
                            ?: return@addListener
                        val preview = Preview.Builder().build().apply {
                            setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setTargetResolution(Size(1280, 720))
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null && state is ScannerState.Scanning) {
                                val input = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                barcodeClient.process(input)
                                    .addOnSuccessListener { barcodes ->
                                        val match = barcodes.firstOrNull {
                                            it.format != Barcode.FORMAT_QR_CODE &&
                                                !it.rawValue.isNullOrBlank()
                                        } ?: barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                                        match?.rawValue?.let { code ->
                                            handleBarcode(code.trim())
                                        }
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            } else {
                                imageProxy.close()
                            }
                        }
                        runCatching {
                            provider.unbindAll()
                            cameraRef = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )

            // Viewfinder reticle
            Canvas(modifier = Modifier.fillMaxSize()) {
                val boxW = size.width * 0.72f
                val boxH = boxW * 0.62f
                val left = (size.width - boxW) / 2f
                val top = (size.height - boxH) / 2f - 40.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(boxW, boxH),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        } else {
            PaperBackground(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(PantryTheme.Spacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    LabelCard {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = stringResource(R.string.camera_denied_title),
                                style = PantryTheme.Typography.sectionHeading,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.camera_denied_message),
                                style = PantryTheme.Typography.body,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (permissionRequested) {
                                PastelButton(
                                    title = stringResource(R.string.open_settings),
                                    kind = PastelButtonKind.SECONDARY,
                                    onClick = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            }
                                        )
                                    }
                                )
                            }
                            PastelButton(
                                title = stringResource(R.string.enter_manually),
                                kind = PastelButtonKind.PRIMARY,
                                onClick = { onResult(ScanResult.Manual(null)) }
                            )
                        }
                    }
                }
            }
        }

        // Top controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = PantryTheme.Spacing.md, vertical = PantryTheme.Spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(44.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = Color.White)
            }

            if (hasCameraPermission) {
                IconButton(
                    onClick = {
                        Haptics.perform(view, Haptics.TAP)
                        torchEnabled = !torchEnabled
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (torchEnabled) colors.accent else Color.Black.copy(alpha = 0.5f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = stringResource(R.string.torch),
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom overlay card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(PantryTheme.Spacing.md),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            when (val s = state) {
                ScannerState.Scanning -> {
                    if (hasCameraPermission) {
                        LabelCard {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.scan_product_title),
                                    style = PantryTheme.Typography.bodySemibold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.scan_product_subtitle),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(PantryTheme.Spacing.xs))
                                PastelButton(
                                    title = stringResource(R.string.enter_manually),
                                    kind = PastelButtonKind.SECONDARY,
                                    onClick = { onResult(ScanResult.Manual(null)) }
                                )
                            }
                        }
                    }
                }
                is ScannerState.LookingUp -> {
                    LabelCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.looking_up_product),
                                    style = PantryTheme.Typography.bodySemibold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = s.barcode,
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }
                is ScannerState.Found -> {
                    LabelCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!s.info.brand.isNullOrBlank()) {
                                Text(
                                    text = s.info.brand.uppercase(),
                                    style = PantryTheme.Typography.labelCaps,
                                    color = colors.accent
                                )
                            }
                            Text(
                                text = s.info.name,
                                style = PantryTheme.Typography.sectionHeading,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!s.info.quantity.isNullOrBlank()) {
                                Text(
                                    text = s.info.quantity,
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                PastelButton(
                                    title = stringResource(R.string.retry),
                                    kind = PastelButtonKind.SECONDARY,
                                    modifier = Modifier.weight(1f),
                                    onClick = { state = ScannerState.Scanning }
                                )
                                PastelButton(
                                    title = stringResource(R.string.use_this),
                                    kind = PastelButtonKind.PRIMARY,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onResult(ScanResult.Product(s.info, s.barcode)) }
                                )
                            }
                        }
                    }
                }
                is ScannerState.NotFound -> {
                    LabelCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.unknown_barcode, s.barcode),
                                style = PantryTheme.Typography.body,
                                color = colors.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                PastelButton(
                                    title = stringResource(R.string.retry),
                                    kind = PastelButtonKind.SECONDARY,
                                    modifier = Modifier.weight(1f),
                                    onClick = { state = ScannerState.Scanning }
                                )
                                PastelButton(
                                    title = stringResource(R.string.enter_manually),
                                    kind = PastelButtonKind.PRIMARY,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onResult(ScanResult.Manual(s.barcode)) }
                                )
                            }
                        }
                    }
                }
                is ScannerState.Failed -> {
                    LabelCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.connection_error),
                                style = PantryTheme.Typography.bodySemibold,
                                color = colors.expiredText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                PastelButton(
                                    title = stringResource(R.string.retry),
                                    kind = PastelButtonKind.SECONDARY,
                                    modifier = Modifier.weight(1f),
                                    onClick = { state = ScannerState.Scanning }
                                )
                                PastelButton(
                                    title = stringResource(R.string.enter_manually),
                                    kind = PastelButtonKind.PRIMARY,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onResult(ScanResult.Manual(s.barcode)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
