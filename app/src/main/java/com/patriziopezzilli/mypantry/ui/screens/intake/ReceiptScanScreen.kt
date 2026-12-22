package com.patriziopezzilli.mypantry.ui.screens.intake

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.RestockAdvisor
import com.patriziopezzilli.mypantry.core.intake.IntakeBuilder
import com.patriziopezzilli.mypantry.core.intake.IntakeItem
import com.patriziopezzilli.mypantry.core.intake.ReceiptParser
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.MLKitTextRecognizer
import com.patriziopezzilli.mypantry.services.ProductSource
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

private sealed class ReceiptStep {
    data object Intro : ReceiptStep()
    data object Camera : ReceiptStep()
    data object Reading : ReceiptStep()
    data object Empty : ReceiptStep()
    data class Review(val items: List<IntakeItem>) : ReceiptStep()
}

@Composable
fun ReceiptScanScreen(
    dependencies: AppDependencies,
    onCompleted: (addedCount: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val colors = PantryTheme.colors
    val lifecycleOwner = LocalLifecycleOwner.current

    val categories by dependencies.store.categoriesFlow.collectAsState()
    val patterns by dependencies.store.patternsFlow.collectAsState()
    val habitMap = remember(patterns) { patterns.associate { RestockAdvisor.key(it.productName) to it.suggestedExpirationDays } }

    var step by remember { mutableStateOf<ReceiptStep>(ReceiptStep.Intro) }
    val builder = remember(categories, habitMap) {
        IntakeBuilder(
            categories = categories,
            matcher = dependencies.categoryMatcher,
            habitDays = { name ->
                val normalized = RestockAdvisor.key(name)
                habitMap[normalized] ?: 0
            },
            now = dependencies.clock.now()
        )
    }

    fun processBitmap(bitmap: Bitmap) {
        step = ReceiptStep.Reading
        scope.launch {
            val lines = runCatching { dependencies.textRecognizer.recognize(bitmap) }.getOrDefault(emptyList())
            val parsed = ReceiptParser.parse(lines)
            if (parsed.isEmpty()) {
                Haptics.perform(view, Haptics.ERROR)
                step = ReceiptStep.Empty
                return@launch
            }
            val sources = parsed.map {
                IntakeBuilder.Source(
                    name = it.name,
                    quantity = it.quantity,
                    count = it.count,
                    price = it.price
                )
            }
            val intakeItems = builder.items(sources)
            Haptics.perform(view, Haptics.SUCCESS)
            step = ReceiptStep.Review(intakeItems)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = (dependencies.textRecognizer as? MLKitTextRecognizer)?.decodeUri(context, uri)
            if (bitmap != null) {
                processBitmap(bitmap)
            } else {
                step = ReceiptStep.Empty
            }
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraPermissionDenied by remember { mutableStateOf(false) }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraPermissionDenied = !granted
        if (granted) step = ReceiptStep.Camera
    }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.RECEIPT_SCAN)
    }
    LaunchedEffect(step) {
        if (step is ReceiptStep.Review) {
            dependencies.analytics.trackScreen(AnalyticsService.Screen.PANTRY_INTAKE)
        }
    }

    when (val current = step) {
        ReceiptStep.Intro, ReceiptStep.Reading, ReceiptStep.Empty -> {
            PaperBackground(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(PantryTheme.Spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = colors.textPrimary)
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    LabelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            when (current) {
                                ReceiptStep.Reading -> {
                                    CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(36.dp))
                                    Text(
                                        text = stringResource(R.string.reading_receipt),
                                        style = PantryTheme.Typography.sectionHeading,
                                        color = colors.textPrimary
                                    )
                                }
                                ReceiptStep.Empty -> {
                                    Icon(
                                        Icons.Rounded.ReceiptLong,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.receipt_read_failed),
                                        style = PantryTheme.Typography.body,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    PastelButton(
                                        title = stringResource(R.string.retry),
                                        kind = PastelButtonKind.PRIMARY,
                                        onClick = { step = ReceiptStep.Intro }
                                    )
                                }
                                else -> {
                                    Icon(
                                        Icons.Rounded.ReceiptLong,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.scan_receipt_title),
                                        style = PantryTheme.Typography.sectionHeading,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = stringResource(R.string.scan_receipt_subtitle),
                                        style = PantryTheme.Typography.body,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (cameraPermissionDenied && !hasCameraPermission) {
                                        Text(
                                            text = stringResource(R.string.camera_denied_title),
                                            style = PantryTheme.Typography.bodySemibold,
                                            color = colors.expiredText,
                                            textAlign = TextAlign.Center
                                        )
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
                                        title = stringResource(R.string.scan_with_camera),
                                        kind = PastelButtonKind.PRIMARY,
                                        onClick = {
                                            Haptics.perform(view, Haptics.TAP)
                                            if (hasCameraPermission) {
                                                step = ReceiptStep.Camera
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        }
                                    )
                                    PastelButton(
                                        title = stringResource(R.string.choose_from_library),
                                        kind = PastelButtonKind.SECONDARY,
                                        onClick = {
                                            galleryLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    )
                                    Text(
                                        text = stringResource(R.string.receipt_privacy),
                                        style = PantryTheme.Typography.caption,
                                        color = colors.textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))
                }
            }
        }

        ReceiptStep.Camera -> {
            var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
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
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                            imageCapture = capture
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(PantryTheme.Spacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { step = ReceiptStep.Intro },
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
                        .navigationBarsPadding()
                        .padding(bottom = 32.dp)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .border(4.dp, Color.White, CircleShape)
                        .clickable {
                            val capture = imageCapture ?: return@clickable
                            Haptics.perform(view, Haptics.PRESS)
                            capture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = imageProxyToBitmap(image)
                                        image.close()
                                        if (bmp != null) {
                                            processBitmap(bmp)
                                        } else {
                                            step = ReceiptStep.Empty
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        step = ReceiptStep.Empty
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }

        is ReceiptStep.Review -> {
            IntakeReviewScreen(
                title = stringResource(R.string.from_receipt),
                items = current.items,
                categories = categories,
                currencyCode = dependencies.currency.effectiveCode,
                onItemsChange = { updated -> step = ReceiptStep.Review(updated) },
                onConfirm = { finalItems ->
                    scope.launch {
                        builder.learnCorrections(finalItems)
                        val reminderDays = dependencies.notificationSettings.defaultReminderDays
                        val drafts = builder.drafts(finalItems, reminderDays).map { (draft, cat) ->
                            draft to cat.entity
                        }
                        val inserted = dependencies.store.addProducts(drafts, ProductSource.RECEIPT_SCAN)
                        dependencies.analytics.trackReceiptScanned(
                            lines = current.items.size,
                            added = inserted.size
                        )
                        onCompleted(inserted.size)
                    }
                },
                onCancel = onDismiss,
                onRetry = { step = ReceiptStep.Intro }
            )
        }
    }
}

internal fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val plane = image.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return raw
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}
