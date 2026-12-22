package com.patriziopezzilli.mypantry.ui.screens.intake

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.intake.DateCandidate
import com.patriziopezzilli.mypantry.core.intake.ExpirationDateParser
import com.patriziopezzilli.mypantry.services.MLKitTextRecognizer
import com.patriziopezzilli.mypantry.ui.components.ExpirationBadge
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.screens.product.formatLongDate
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalGetImage::class)
@Composable
fun LabelDateScannerScreen(
    dependencies: AppDependencies,
    onResult: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = PantryTheme.colors

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var detectedCandidate by remember { mutableStateOf<DateCandidate?>(null) }
    var noDateFound by remember { mutableStateOf(false) }

    fun evaluateLines(lines: List<String>) {
        val candidates = ExpirationDateParser.candidates(lines, nowMillis = dependencies.clock.now())
        val top = candidates.firstOrNull()
        if (top != null) {
            if (detectedCandidate?.dateMillis != top.dateMillis) {
                Haptics.perform(view, Haptics.SUCCESS)
            }
            detectedCandidate = top
            noDateFound = false
        }
    }

    fun processBitmap(bitmap: Bitmap) {
        scope.launch {
            val recognized = runCatching { dependencies.textRecognizer.recognize(bitmap) }.getOrDefault(emptyList())
            val candidates = ExpirationDateParser.candidates(recognized.map { it.text }, nowMillis = dependencies.clock.now())
            val top = candidates.firstOrNull()
            if (top != null) {
                Haptics.perform(view, Haptics.SUCCESS)
                detectedCandidate = top
                noDateFound = false
            } else {
                Haptics.perform(view, Haptics.ERROR)
                noDateFound = true
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = (dependencies.textRecognizer as? MLKitTextRecognizer)?.decodeUri(context, uri)
            if (bmp != null) processBitmap(bmp)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            val executor = remember { Executors.newSingleThreadExecutor() }
            val textClient = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
            var lastAnalyzedAt by remember { mutableStateOf(0L) }

            DisposableEffect(Unit) {
                onDispose {
                    executor.shutdown()
                    textClient.close()
                }
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener({
                        val provider = runCatching { future.get() }.getOrNull() ?: return@addListener
                        val preview = Preview.Builder().build().apply {
                            setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setTargetResolution(Size(1280, 720))
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(executor) { imageProxy ->
                            val now = System.currentTimeMillis()
                            val mediaImage = imageProxy.image
                            if (mediaImage != null && now - lastAnalyzedAt > 450L) {
                                lastAnalyzedAt = now
                                val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                textClient.process(input)
                                    .addOnSuccessListener { result ->
                                        val lines = result.textBlocks.flatMap { b -> b.lines.map { it.text } }
                                        if (lines.isNotEmpty()) {
                                            evaluateLines(lines)
                                        }
                                    }
                                    .addOnCompleteListener { imageProxy.close() }
                            } else {
                                imageProxy.close()
                            }
                        }
                        runCatching {
                            provider.unbindAll()
                            provider.bindToLifecycle(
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

            Canvas(modifier = Modifier.fillMaxSize()) {
                val boxW = size.width * 0.78f
                val boxH = 120.dp.toPx()
                val left = (size.width - boxW) / 2f
                val top = (size.height - boxH) / 2f - 40.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(boxW, boxH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        } else {
            PaperBackground(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(PantryTheme.Spacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    LabelCard {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                        ) {
                            Text(
                                text = stringResource(R.string.camera_denied_title),
                                style = PantryTheme.Typography.sectionHeading,
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.photograph_expiration_date),
                                style = PantryTheme.Typography.body,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            PastelButton(
                                title = stringResource(R.string.choose_from_library),
                                kind = PastelButtonKind.PRIMARY,
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(PantryTheme.Spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(44.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = Color.White)
            }
            IconButton(
                onClick = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .size(44.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(PantryTheme.Spacing.md)
        ) {
            LabelCard(modifier = Modifier.fillMaxWidth()) {
                val candidate = detectedCandidate
                if (candidate != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = formatLongDate(candidate.dateMillis),
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = candidate.text,
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textMuted
                                )
                            }
                            ExpirationBadge(expirationMillis = candidate.dateMillis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            PastelButton(
                                title = stringResource(R.string.retry),
                                kind = PastelButtonKind.SECONDARY,
                                modifier = Modifier.weight(1f),
                                onClick = { detectedCandidate = null }
                            )
                            PastelButton(
                                title = stringResource(R.string.use_this),
                                kind = PastelButtonKind.PRIMARY,
                                modifier = Modifier.weight(1f),
                                onClick = { onResult(candidate.dateMillis) }
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (noDateFound) {
                                stringResource(R.string.no_date_found)
                            } else {
                                stringResource(R.string.frame_expiration_date)
                            },
                            style = PantryTheme.Typography.bodySemibold,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.photograph_expiration_date),
                            style = PantryTheme.Typography.caption,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
