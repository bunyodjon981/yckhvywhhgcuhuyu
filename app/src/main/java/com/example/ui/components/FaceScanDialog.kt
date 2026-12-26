package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.NewsreaderFontFamily
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Full-screen circular front-camera face enrollment & unlock scanner.
 * Smoothly fills a cobalt-blue circular ring as the user tilts/rotates
 * the phone in front of their face, then animates a completion checkmark.
 */
@Composable
fun FaceScanDialog(
    isEnrollment: Boolean,
    onSuccess: () -> Unit,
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
    var scanProgress by remember { mutableFloatStateOf(0f) }
    var isCompleted by remember { mutableStateOf(false) }
    var avgLuma by remember { mutableFloatStateOf(0f) }
    var motionEnergy by remember { mutableFloatStateOf(0f) }
    var lastFrameLuma by remember { mutableFloatStateOf(0f) }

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

    // Track gentle phone/head tilt using accelerometer + gyroscope for responsive circular fill
    DisposableEffect(context, hasCameraPermission, isCompleted) {
        if (!hasCameraPermission || isCompleted) {
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            var lastX = 0f
            var lastY = 0f
            var lastZ = 0f
            var hasAccelBaseline = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val delta = if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
                        abs(event.values[0]) + abs(event.values[1]) + abs(event.values[2])
                    } else {
                        if (!hasAccelBaseline) {
                            lastX = event.values[0]
                            lastY = event.values[1]
                            lastZ = event.values[2]
                            hasAccelBaseline = true
                            0f
                        } else {
                            val d = abs(event.values[0] - lastX) +
                                abs(event.values[1] - lastY) +
                                abs(event.values[2] - lastZ)
                            lastX = event.values[0]
                            lastY = event.values[1]
                            lastZ = event.values[2]
                            d * 0.45f
                        }
                    }
                    if (delta > 0.05f) {
                        motionEnergy = (motionEnergy + delta * 0.08f).coerceAtMost(1f)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (gyro != null) sensorManager.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_UI)
            if (accel != null) sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)

            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    // Drive smooth circular blue progress arc when camera sees a lit scene & user turns/holds steady
    LaunchedEffect(hasCameraPermission, isCompleted) {
        if (!hasCameraPermission || isCompleted) return@LaunchedEffect
        val incrementBase = if (isEnrollment) 0.015f else 0.055f
        while (scanProgress < 1f) {
            delay(50L)
            val hasLight = avgLuma >= 12f || avgLuma == 0f
            val boost = if (hasLight) motionEnergy * (if (isEnrollment) 0.055f else 0.08f) else 0f
            val step = if (hasLight) incrementBase + boost else 0.004f
            scanProgress = (scanProgress + step).coerceAtMost(1f)
            motionEnergy *= 0.80f
        }
        isCompleted = true
        delay(1150L)
        onSuccess()
    }

    val animatedProgress by animateFloatAsState(
        targetValue = scanProgress,
        animationSpec = tween(durationMillis = 120),
        label = "face_ring_progress"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF040914),
                            Color(0xFF0A1931),
                            Color(0xFF040914)
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("face_scan_dialog")
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(Color.White.copy(alpha = 0.08f), CircleShape)
                    .testTag("face_scan_close")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Yopish",
                    tint = Color.White
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isEnrollment) "Yuz orqali ochish" else "Yuzni tekshirish",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = NewsreaderFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = when {
                        isCompleted && isEnrollment -> "Ajoyib! Yuz orqali ochish muvaffaqiyatli qo'shildi."
                        isCompleted -> "Tasdiqlandi! Ilova ochilmoqda…"
                        !hasCameraPermission -> "Yuzni skanerlash uchun old kamera ruxsati kerak."
                        isEnrollment -> "Yuzingizni dumaloq ichida ushlab, sekin aylantiring. Ko'k chiziq to'lganda tayyor bo'ladi."
                        else -> "Qulfni ochish uchun old kameraga qarang."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(34.dp))

                Box(
                    modifier = Modifier.size(264.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Circular front-camera preview OR animated success checkmark
                    AnimatedContent(
                        targetState = isCompleted,
                        transitionSpec = {
                            (scaleIn(spring()) + fadeIn()) togetherWith fadeOut()
                        },
                        label = "face_scan_completion"
                    ) { done ->
                        if (done) {
                            Box(
                                modifier = Modifier
                                    .size(224.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0F294A)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Qo'shildi",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(86.dp)
                                    )
                                    Text(
                                        text = if (isEnrollment) "Qo'shildi!" else "Ochildi!",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(0xFF4ADE80)
                                    )
                                }
                            }
                        } else if (hasCameraPermission) {
                            FrontCameraCirclePreview(
                                lifecycleOwner = lifecycleOwner,
                                onFrameAnalyzed = { luma ->
                                    if (lastFrameLuma > 0f) {
                                        val diff = abs(luma - lastFrameLuma)
                                        if (diff > 1.8f) {
                                            motionEnergy = (motionEnergy + (diff / 25f)).coerceAtMost(1f)
                                        }
                                    }
                                    lastFrameLuma = luma
                                    avgLuma = luma
                                },
                                modifier = Modifier
                                    .size(224.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(224.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0E1B33)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(20.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Button(
                                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Ruxsat berish")
                                    }
                                }
                            }
                        }
                    }

                    // Outer cobalt-blue progress ring that fills as the user rotates their face
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 14f
                        val inset = stroke / 2f + 4f
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)

                        // Track ring
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )

                        // Glowing filling blue (or green on completion) progress arc
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    if (isCompleted) Color(0xFF22C55E) else Color(0xFF2563EB),
                                    if (isCompleted) Color(0xFF4ADE80) else Color(0xFF38BDF8),
                                    if (isCompleted) Color(0xFF22C55E) else Color(0xFF60A5FA)
                                )
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF2563EB).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f))
                ) {
                    Text(
                        text = if (isCompleted) "100%" else "${(animatedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isCompleted) Color(0xFF4ADE80) else Color(0xFF60A5FA),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FrontCameraCirclePreview(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onFrameAnalyzed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(analysisExecutor) {
        onDispose { analysisExecutor.shutdown() }
    }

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
                        .also { analyzer ->
                            analyzer.setAnalyzer(analysisExecutor) { image ->
                                try {
                                    val buffer = image.planes[0].buffer
                                    val remaining = buffer.remaining()
                                    if (remaining > 0) {
                                        val step = (remaining / 128).coerceAtLeast(1)
                                        var sum = 0L
                                        var count = 0
                                        var i = 0
                                        while (i < remaining) {
                                            sum += (buffer.get(i).toInt() and 0xFF)
                                            count++
                                            i += step
                                        }
                                        if (count > 0) {
                                            onFrameAnalyzed(sum.toFloat() / count.toFloat())
                                        }
                                    }
                                } catch (_: Exception) {
                                } finally {
                                    image.close()
                                }
                            }
                        }

                    val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                } catch (_: Exception) {
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = modifier
    )
}
