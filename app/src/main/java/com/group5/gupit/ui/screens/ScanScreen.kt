package com.group5.gupit.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.group5.gupit.camera.FaceDetectionAnalyzer
import com.group5.gupit.camera.FaceDetectionStatus
import com.group5.gupit.data.DailyScanQuota
import com.group5.gupit.data.HairLengthPreference
import com.group5.gupit.data.MaintenancePreference
import com.group5.gupit.data.ScanPreferences
import com.group5.gupit.ui.components.AnalysisProgressCard
import com.group5.gupit.ui.components.GupitIcons
import com.group5.gupit.ui.theme.GUPITTheme
import com.group5.gupit.ui.theme.GupitBlack
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSoftWhite
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceElevated
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class CapturedPhoto(
    val file: File,
    val bitmap: ImageBitmap
)

/**
 * Face-scan screen with runtime camera permission handling, live front-camera preview,
 * on-device ML Kit face detection gating, and local photo capture preview/retake.
 */
@Composable
fun ScanScreen(
    isAnalyzing: Boolean = false,
    analysisError: String? = null,
    isAnalysisErrorRetryable: Boolean = false,
    dailyQuota: DailyScanQuota? = null,
    isQuotaLoading: Boolean = false,
    preferences: ScanPreferences = ScanPreferences(),
    onPreferencesChange: (ScanPreferences) -> Unit = {},
    onDismissAnalysisError: () -> Unit = {},
    onPhotoConfirmed: (File) -> Unit = {},
    scanResetToken: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isInspectionMode = LocalInspectionMode.current
    val coroutineScope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            if (isInspectionMode) {
                true
            } else {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    var hasRequestedPermission by remember { mutableStateOf(false) }
    var isPermanentlyDenied by remember { mutableStateOf(false) }

    var faceStatus by remember { mutableStateOf(FaceDetectionStatus.NoFace) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var capturedPhoto by remember { mutableStateOf<CapturedPhoto?>(null) }

    val latestCapturedPhoto by rememberUpdatedState(capturedPhoto)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        hasRequestedPermission = true
        if (granted) {
            isPermanentlyDenied = false
        } else {
            val shouldShowRationale = context.findActivity()?.let { activity ->
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.CAMERA
                )
            } ?: false
            isPermanentlyDenied = !shouldShowRationale
        }
    }

    LaunchedEffect(isInspectionMode) {
        if (!isInspectionMode && !hasCameraPermission && !hasRequestedPermission) {
            hasRequestedPermission = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(lifecycleOwner, isInspectionMode) {
        if (isInspectionMode) {
            return@DisposableEffect onDispose {}
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                hasCameraPermission = granted
                if (granted) {
                    isPermanentlyDenied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            latestCapturedPhoto?.file?.delete()
        }
    }

    LaunchedEffect(scanResetToken) {
        if (scanResetToken > 0) {
            capturedPhoto?.file?.delete()
            capturedPhoto = null
            faceStatus = FaceDetectionStatus.NoFace
            captureError = null
            cameraError = null
            isCapturing = false
        }
    }

    val viewfinderShape = RoundedCornerShape(20.dp)
    val isDailyLimitReached = dailyQuota?.isExhausted == true
    val canCapture = hasCameraPermission &&
        capturedPhoto == null &&
        faceStatus == FaceDetectionStatus.SingleFaceReady &&
        !isCapturing &&
        !isDailyLimitReached &&
        imageCapture != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FACE SCAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                DailyQuotaPill(
                    quota = dailyQuota,
                    isLoading = isQuotaLoading
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (capturedPhoto != null) "Review photo" else "Center your face",
                style = MaterialTheme.typography.headlineMedium,
                color = GupitWhite
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (capturedPhoto != null) {
                    "Check framing and lighting before continuing."
                } else {
                    "Align eyes and jawline inside the guide frame."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = viewfinderShape,
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(viewfinderShape),
                contentAlignment = Alignment.Center
            ) {
                val photo = capturedPhoto
                when {
                    photo != null -> {
                        Image(
                            bitmap = photo.bitmap,
                            contentDescription = "Captured face scan photo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        StatusPill(
                            text = when {
                                isAnalyzing -> "Analyzing photo"
                                analysisError != null -> "Analysis interrupted"
                                else -> "Photo captured"
                            },
                            highlighted = isAnalyzing || analysisError == null,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 16.dp)
                        )

                        if (isAnalyzing) {
                            AnalysisLoadingOverlay(
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (analysisError != null && !isDailyLimitReached) {
                            AnalysisErrorCard(
                                message = analysisError,
                                isRetryable = isAnalysisErrorRetryable,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp)
                            )
                        }
                    }

                    !hasCameraPermission -> {
                        CameraPermissionFallback(
                            isPermanentlyDenied = isPermanentlyDenied,
                            onRequestPermission = {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            onOpenSettings = {
                                context.openAppSettings()
                            }
                        )
                    }

                    cameraError != null -> {
                        CameraErrorState(message = cameraError ?: "Camera unavailable.")
                    }

                    else -> {
                        if (!isInspectionMode) {
                            CameraPreviewContent(
                                onFaceStatusChanged = { status ->
                                    faceStatus = status
                                },
                                onImageCaptureReady = { capture ->
                                    imageCapture = capture
                                },
                                onCameraError = { error ->
                                    cameraError = error
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        ViewfinderOverlay(
                            faceStatus = faceStatus,
                            modifier = Modifier.fillMaxSize()
                        )

                        val statusText = when (faceStatus) {
                            FaceDetectionStatus.NoFace -> "Center your face"
                            FaceDetectionStatus.SingleFaceReady -> "Face detected — Ready"
                            FaceDetectionStatus.MultipleFaces -> "Only one face in frame"
                        }
                        StatusPill(
                            text = statusText,
                            highlighted = faceStatus == FaceDetectionStatus.SingleFaceReady,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 16.dp)
                        )

                        captureError?.let { errorMessage ->
                            StatusPill(
                                text = errorMessage,
                                highlighted = false,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 16.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (dailyQuota != null && dailyQuota.isExhausted) {
            DailyLimitReachedCard(quota = dailyQuota)
            Spacer(modifier = Modifier.height(12.dp))
        }

        val activePhoto = capturedPhoto
        if (activePhoto == null && !isDailyLimitReached) {
            PreScanPreferencesCard(
                preferences = preferences,
                onPreferencesChange = onPreferencesChange
            )
            Spacer(modifier = Modifier.height(14.dp))
        } else if (activePhoto != null && preferences.hasActiveFilters) {
            ActivePreferencesSummaryBar(preferences = preferences)
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (activePhoto != null) {
            val primaryLabel = when {
                isDailyLimitReached -> "Limit Reached"
                isAnalyzing -> "Analyzing..."
                analysisError != null && isAnalysisErrorRetryable -> "Retry"
                else -> "Use Photo"
            }
            val primaryEnabled = !isAnalyzing &&
                !isDailyLimitReached &&
                (analysisError == null || isAnalysisErrorRetryable)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismissAnalysisError()
                        activePhoto.file.delete()
                        capturedPhoto = null
                        faceStatus = FaceDetectionStatus.NoFace
                        captureError = null
                        cameraError = null
                    },
                    enabled = !isAnalyzing,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GupitBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GupitSurface,
                        contentColor = GupitWhite,
                        disabledContainerColor = GupitSurface,
                        disabledContentColor = GupitMutedText
                    )
                ) {
                    Text(
                        text = "Retake",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = { onPhotoConfirmed(activePhoto.file) },
                    enabled = primaryEnabled,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GupitWhite,
                        contentColor = GupitBlack,
                        disabledContainerColor = GupitSurfaceElevated,
                        disabledContentColor = GupitMutedText
                    )
                ) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        } else {
            Button(
                onClick = {
                    val captureUseCase = imageCapture ?: return@Button
                    if (isCapturing) return@Button
                    isCapturing = true
                    captureError = null

                    val outputFile = File(
                        context.cacheDir,
                        "gupit_scan_${System.currentTimeMillis()}.jpg"
                    )
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile)
                        .setMetadata(
                            ImageCapture.Metadata().apply {
                                isReversedHorizontal = true
                            }
                        )
                        .build()

                    captureUseCase.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(
                                outputFileResults: ImageCapture.OutputFileResults
                            ) {
                                coroutineScope.launch {
                                    try {
                                        val bitmap = withContext(Dispatchers.IO) {
                                            decodeOrientedImageBitmap(outputFile)
                                        }
                                        if (bitmap != null) {
                                            capturedPhoto = CapturedPhoto(
                                                file = outputFile,
                                                bitmap = bitmap
                                            )
                                        } else {
                                            outputFile.delete()
                                            captureError = "Failed to load captured photo."
                                        }
                                    } catch (e: CancellationException) {
                                        outputFile.delete()
                                        throw e
                                    } finally {
                                        isCapturing = false
                                    }
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                outputFile.delete()
                                captureError = "Unable to capture photo."
                                isCapturing = false
                            }
                        }
                    )
                },
                enabled = canCapture,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GupitWhite,
                    contentColor = GupitBlack,
                    disabledContainerColor = GupitSurfaceElevated,
                    disabledContentColor = GupitMutedText
                )
            ) {
                Text(
                    text = when {
                        isDailyLimitReached -> "Daily Limit Reached"
                        isCapturing -> "Capturing..."
                        else -> "Capture"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun PreScanPreferencesCard(
    preferences: ScanPreferences,
    onPreferencesChange: (ScanPreferences) -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(true) }
    val summaryText = buildPreferencesSummary(preferences)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PREFERENCES",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (preferences.hasActiveFilters) GupitWhite else GupitMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = if (isExpanded) GupitIcons.ChevronUp else GupitIcons.ChevronDown,
                    contentDescription = if (isExpanded) "Collapse preferences" else "Expand preferences",
                    tint = GupitMutedText,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(thickness = 1.dp, color = GupitBorder)

                    PreferenceChipRow(
                        label = "LENGTH",
                        options = HairLengthPreference.entries,
                        selected = preferences.preferredLength,
                        labelOf = { it.label },
                        onSelect = { selected ->
                            onPreferencesChange(preferences.copy(preferredLength = selected))
                        }
                    )

                    PreferenceChipRow(
                        label = "MAINTENANCE",
                        options = MaintenancePreference.entries,
                        selected = preferences.maintenance,
                        labelOf = { it.label },
                        onSelect = { selected ->
                            onPreferencesChange(preferences.copy(maintenance = selected))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> PreferenceChipRow(
    label: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GupitMutedText
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    onClick = { onSelect(option) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) GupitWhite else GupitSurfaceVariant,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) GupitWhite else GupitBorder
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) GupitBlack else GupitSoftWhite,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivePreferencesSummaryBar(
    preferences: ScanPreferences,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FILTERS",
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText
            )
            Text(
                text = buildPreferencesSummary(preferences),
                style = MaterialTheme.typography.labelMedium,
                color = GupitWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun buildPreferencesSummary(preferences: ScanPreferences): String {
    if (!preferences.hasActiveFilters) return "Optional"
    val parts = buildList {
        if (preferences.preferredLength != HairLengthPreference.ANY) {
            add("Length: ${preferences.preferredLength.label}")
        }
        if (preferences.maintenance != MaintenancePreference.ANY) {
            add("Maintenance: ${preferences.maintenance.label}")
        }
    }
    return parts.joinToString(" · ")
}

@Composable
private fun CameraPreviewContent(
    onFaceStatusChanged: (FaceDetectionStatus) -> Unit,
    onImageCaptureReady: (ImageCapture?) -> Unit,
    onCameraError: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnFaceStatusChanged by rememberUpdatedState(onFaceStatusChanged)
    val latestOnImageCaptureReady by rememberUpdatedState(onImageCaptureReady)
    val latestOnCameraError by rememberUpdatedState(onCameraError)

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val analyzer = FaceDetectionAnalyzer { status ->
            latestOnFaceStatusChanged(status)
        }
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var isDisposed = false
        var boundProvider: ProcessCameraProvider? = null
        var boundImageAnalysis: ImageAnalysis? = null
        var boundUseCases: Array<UseCase> = emptyArray()

        cameraProviderFuture.addListener(
            {
                if (isDisposed || lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED) {
                    return@addListener
                }
                try {
                    val provider = cameraProviderFuture.get()
                    boundProvider = provider

                    if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        latestOnImageCaptureReady(null)
                        latestOnCameraError("Front camera is unavailable on this device.")
                        return@addListener
                    }

                    val preview = CameraPreview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also {
                            it.setAnalyzer(analysisExecutor, analyzer)
                        }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()

                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview,
                        imageAnalysis,
                        capture
                    )
                    boundImageAnalysis = imageAnalysis
                    boundUseCases = arrayOf(preview, imageAnalysis, capture)
                    latestOnCameraError(null)
                    latestOnImageCaptureReady(capture)
                } catch (e: Exception) {
                    latestOnImageCaptureReady(null)
                    latestOnCameraError("Unable to start front camera preview.")
                }
            },
            ContextCompat.getMainExecutor(context)
        )

        onDispose {
            isDisposed = true
            latestOnImageCaptureReady(null)
            latestOnFaceStatusChanged(FaceDetectionStatus.NoFace)
            boundImageAnalysis?.clearAnalyzer()
            if (boundUseCases.isNotEmpty()) {
                boundProvider?.unbind(*boundUseCases)
            }
            analyzer.close()
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun CameraPermissionFallback(
    isPermanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Camera access required",
            style = MaterialTheme.typography.titleMedium,
            color = GupitWhite,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "GUPIT uses your front camera for on-device face detection so you can frame a clean portrait before analysis.",
            style = MaterialTheme.typography.bodyMedium,
            color = GupitMutedText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = if (isPermanentlyDenied) onOpenSettings else onRequestPermission,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GupitWhite,
                contentColor = GupitBlack
            )
        ) {
            Text(
                text = if (isPermanentlyDenied) "Open Settings" else "Allow Camera",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun CameraErrorState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Camera unavailable",
            style = MaterialTheme.typography.titleMedium,
            color = GupitWhite,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = GupitMutedText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AnalysisLoadingOverlay(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(GupitBlack.copy(alpha = 0.84f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        AnalysisProgressCard(compact = false)
    }
}

@Composable
private fun AnalysisErrorCard(
    message: String,
    isRetryable: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = GupitBlack.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, GupitSoftWhite.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (isRetryable) "CONNECTION ISSUE" else "PHOTO NEEDS RETAKE",
                style = MaterialTheme.typography.labelSmall,
                color = GupitSoftWhite
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = GupitWhite
            )
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (highlighted) {
            GupitSurfaceElevated.copy(alpha = 0.94f)
        } else {
            GupitBlack.copy(alpha = 0.82f)
        },
        animationSpec = tween(durationMillis = 220),
        label = "statusPillContainerColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) GupitWhite.copy(alpha = 0.75f) else GupitBorder,
        animationSpec = tween(durationMillis = 220),
        label = "statusPillBorderColor"
    )
    val contentColor by animateColorAsState(
        targetValue = if (highlighted) GupitWhite else GupitSoftWhite,
        animationSpec = tween(durationMillis = 220),
        label = "statusPillContentColor"
    )
    val dotColor by animateColorAsState(
        targetValue = if (highlighted) GupitWhite else GupitMutedText,
        animationSpec = tween(durationMillis = 220),
        label = "statusPillDotColor"
    )

    Surface(
        modifier = modifier.animateContentSize(animationSpec = tween(durationMillis = 220)),
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(width = 1.dp, color = borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            AnimatedContent(
                targetState = text,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 4 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 4 }) using
                        SizeTransform(clip = false)
                },
                label = "statusPillText"
            ) { animatedText ->
                Text(
                    text = animatedText,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ViewfinderOverlay(
    faceStatus: FaceDetectionStatus,
    modifier: Modifier = Modifier
) {
    val isReady = faceStatus == FaceDetectionStatus.SingleFaceReady
    val bracketColor by animateColorAsState(
        targetValue = if (isReady) GupitWhite else GupitWhite.copy(alpha = 0.82f),
        animationSpec = tween(durationMillis = 220),
        label = "viewfinderBracketColor"
    )
    val ovalColor by animateColorAsState(
        targetValue = if (isReady) {
            GupitWhite.copy(alpha = 0.88f)
        } else {
            GupitMutedText.copy(alpha = 0.45f)
        },
        animationSpec = tween(durationMillis = 220),
        label = "viewfinderOvalColor"
    )
    val bracketExpansion by animateFloatAsState(
        targetValue = if (isReady) 0f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "viewfinderBracketExpansion"
    )

    Canvas(modifier = modifier.padding(20.dp)) {
        val frameWidth = (size.width * 0.70f).coerceAtMost(size.height * 0.56f)
        val frameHeight = (frameWidth * 1.32f).coerceAtMost(size.height * 0.80f)
        val expandPx = 4.dp.toPx() * bracketExpansion

        val left = ((size.width - frameWidth) / 2f) - expandPx
        val top = ((size.height - frameHeight) / 2f) - expandPx
        val right = left + frameWidth + (expandPx * 2f)
        val bottom = top + frameHeight + (expandPx * 2f)

        val bracketLength = (frameWidth * 0.14f).coerceIn(18.dp.toPx(), 28.dp.toPx())
        val strokeWidth = if (isReady) 2.5.dp.toPx() else 2.dp.toPx()

        val corners = listOf(
            // Top-left bracket around face guide frame
            Offset(left, top + bracketLength) to Offset(left, top),
            Offset(left, top) to Offset(left + bracketLength, top),
            // Top-right bracket around face guide frame
            Offset(right - bracketLength, top) to Offset(right, top),
            Offset(right, top) to Offset(right, top + bracketLength),
            // Bottom-right bracket around face guide frame
            Offset(right, bottom - bracketLength) to Offset(right, bottom),
            Offset(right, bottom) to Offset(right - bracketLength, bottom),
            // Bottom-left bracket around face guide frame
            Offset(left + bracketLength, bottom) to Offset(left, bottom),
            Offset(left, bottom) to Offset(left, bottom - bracketLength)
        )

        corners.forEach { (start, end) ->
            drawLine(
                color = bracketColor,
                start = start,
                end = end,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Square
            )
        }

        val ovalInset = 14.dp.toPx()
        val ovalWidth = (frameWidth - ovalInset * 2f).coerceAtLeast(1f)
        val ovalHeight = (frameHeight - ovalInset * 2f).coerceAtLeast(1f)
        val ovalTopLeft = Offset(
            x = (size.width - ovalWidth) / 2f,
            y = (size.height - ovalHeight) / 2f
        )

        drawOval(
            color = ovalColor,
            topLeft = ovalTopLeft,
            size = Size(ovalWidth, ovalHeight),
            style = Stroke(
                width = if (isReady) 1.5.dp.toPx() else 1.25.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f)
            )
        )
    }
}

private fun decodeOrientedImageBitmap(
    file: File,
    maxDimensionPx: Int = 1920
): ImageBitmap? {
    return try {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            return null
        }

        var sampleSize = 1
        val maxSide = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
        while (maxSide / sampleSize > maxDimensionPx) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null

        val orientation = ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> Unit
        }

        val oriented = if (!matrix.isIdentity) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) {
                    decoded.recycle()
                }
            }
        } else {
            decoded
        }
        oriented.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.openAppSettings() {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}

@Composable
private fun DailyQuotaPill(
    quota: DailyScanQuota?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val isExhausted = quota?.isExhausted == true
    val text = when {
        quota != null -> "${quota.remaining} / ${quota.dailyLimit} scans left today"
        isLoading -> "Checking quota..."
        else -> "${DailyScanQuota.DEFAULT_DAILY_LIMIT} / ${DailyScanQuota.DEFAULT_DAILY_LIMIT} scans left today"
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (isExhausted) GupitSurfaceVariant else GupitSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExhausted) GupitSoftWhite.copy(alpha = 0.35f) else GupitBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isExhausted) GupitMutedText else GupitWhite)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (isExhausted) GupitMutedText else GupitSoftWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyLimitReachedCard(
    quota: DailyScanQuota,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitSoftWhite.copy(alpha = 0.32f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "DAILY SCAN LIMIT REACHED",
                style = MaterialTheme.typography.labelSmall,
                color = GupitWhite
            )
            Text(
                text = "You've used all ${quota.dailyLimit} AI style scans for today. Your quota resets ${formatQuotaResetCopy(quota.resetsAt)}.",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitSoftWhite
            )
        }
    }
}

private fun formatQuotaResetCopy(resetsAtIso: String): String {
    if (resetsAtIso.isBlank()) return "at 12:00 AM PHT (Asia/Manila)"
    return runCatching {
        val manilaTime = OffsetDateTime.parse(resetsAtIso)
            .atZoneSameInstant(ZoneId.of("Asia/Manila"))
        val formatter = DateTimeFormatter.ofPattern("h:mm a 'PHT ('MMM d')'", Locale.US)
        "at ${manilaTime.format(formatter)}"
    }.getOrDefault("at 12:00 AM PHT (Asia/Manila)")
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun ScanScreenPreview() {
    GUPITTheme {
        ScanScreen(
            dailyQuota = DailyScanQuota(
                dailyLimit = 5,
                usedToday = 2,
                remaining = 3,
                resetsAt = "2027-01-02T00:00:00+08:00"
            )
        )
    }
}
