package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.ai.AlderVoiceAssistant
import com.example.ai.LiveVoicePhase
import com.example.ui.theme.NewsreaderFontFamily
import kotlin.math.PI
import kotlin.math.sin

private const val ALDER_VOICE_INTRO_UZ =
    "Assalomu alaykum! Men Alder agentman — sizning aqlli ovozli yordamchingiz. Menga xohlagan savolingizni o'zbek tilida bering, men sizni tinglayapman."

/**
 * Full-screen live animated Voice AI Agent overlay.
 * - Calm rainbow-glowing stationary orb while the USER speaks.
 * - Dynamic pulsing blue orb while Alder AI speaks.
 * - Live Uzbek transcript directly underneath the orb.
 */
@Composable
fun VoiceLiveOverlay(
    voiceAssistant: AlderVoiceAssistant,
    modelName: String,
    onAskVoiceAi: (String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val phase by voiceAssistant.phase.collectAsState()
    val partialUserText by voiceAssistant.partialUserText.collectAsState()
    val aiCaptionText by voiceAssistant.aiCaptionText.collectAsState()
    val rmsLevel by voiceAssistant.rmsLevel.collectAsState()
    val voiceError by voiceAssistant.voiceError.collectAsState()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isMuted by remember { mutableStateOf(false) }

    fun beginListeningLoop() {
        if (!hasMicPermission || isMuted) {
            voiceAssistant.setIdle()
            return
        }
        voiceAssistant.startListening { spokenText ->
            if (spokenText.isBlank()) {
                voiceAssistant.setIdle()
                return@startListening
            }
            voiceAssistant.setThinking("Alder javob tayyorlamoqda...")
            onAskVoiceAi(spokenText) { aiReply ->
                if (!isMuted) {
                    voiceAssistant.speakLive(aiReply) {
                        if (!isMuted && hasMicPermission) {
                            beginListeningLoop()
                        } else {
                            voiceAssistant.setIdle()
                        }
                    }
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            beginListeningLoop()
        }
    }

    LaunchedEffect(Unit) {
        voiceAssistant.speakLive(ALDER_VOICE_INTRO_UZ) {
            if (!isMuted) {
                if (hasMicPermission) {
                    beginListeningLoop()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceAssistant.stopAll()
        }
    }

    val statusText = when {
        !hasMicPermission -> "Mikrofon ruxsati kerak"
        isMuted -> "Ovozli rejim pauzada"
        phase == LiveVoicePhase.SPEAKING -> "Alder gapirmoqda..."
        phase == LiveVoicePhase.LISTENING -> "Sizni tinglayapman..."
        phase == LiveVoicePhase.THINKING -> "Alder o'ylamoqda..."
        else -> "Gapirish uchun dumaloqni bosing"
    }

    val statusColor by animateColorAsState(
        targetValue = when (phase) {
            LiveVoicePhase.LISTENING -> Color(0xFF4ADE80)
            LiveVoicePhase.SPEAKING -> Color(0xFF38BDF8)
            LiveVoicePhase.THINKING -> Color(0xFFFB923C)
            LiveVoicePhase.IDLE -> Color(0xFF94A3B8)
        },
        animationSpec = tween(300),
        label = "voice_status_color"
    )

    val displayTranscript = when (phase) {
        LiveVoicePhase.LISTENING -> partialUserText.ifBlank { "Gapiring, men eshityapman..." }
        LiveVoicePhase.THINKING -> partialUserText.ifBlank { aiCaptionText }
        LiveVoicePhase.SPEAKING -> aiCaptionText.ifBlank { ALDER_VOICE_INTRO_UZ }
        LiveVoicePhase.IDLE -> aiCaptionText.ifBlank { partialUserText.ifBlank { "Suhbatni boshlash uchun mikrofonni bosing." } }
    }

    Dialog(
        onDismissRequest = {
            voiceAssistant.stopAll()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF050B16),
                            Color(0xFF0A162B),
                            Color(0xFF050B16)
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("voice_live_overlay")
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClaudeSparkLogo(size = 24.dp)
                    Column {
                        Text(
                            text = "Alder Live",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = NewsreaderFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White
                        )
                        Text(
                            text = modelName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF93C5FD)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        voiceAssistant.stopAll()
                        onDismiss()
                    },
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                        .testTag("voice_live_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Yopish",
                        tint = Color.White
                    )
                }
            }

            // Center orb + live Uzbek transcript below the orb
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                AnimatedVoiceOrb(
                    phase = phase,
                    rmsLevel = rmsLevel,
                    modifier = Modifier
                        .size(216.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (!hasMicPermission) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (phase == LiveVoicePhase.SPEAKING) {
                                voiceAssistant.stopSpeaking()
                                isMuted = false
                                beginListeningLoop()
                            } else {
                                isMuted = false
                                beginListeningLoop()
                            }
                        }
                        .testTag("voice_live_orb")
                )

                Spacer(modifier = Modifier.height(30.dp))

                // Live transcript panel directly under the orb
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .height(148.dp)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (phase == LiveVoicePhase.LISTENING) {
                            Text(
                                text = "Siz",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFFCD34D)
                            )
                        } else if (phase == LiveVoicePhase.SPEAKING) {
                            Text(
                                text = "Alder agent",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF38BDF8)
                            )
                        }
                        Text(
                            text = displayTranscript,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 19.sp,
                                lineHeight = 27.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White.copy(alpha = 0.94f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("voice_live_transcript")
                        )
                        if (!voiceError.isNullOrBlank()) {
                            Text(
                                text = voiceError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFB923C),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Bottom controls
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isMuted) Color(0xFFEA580C).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .size(60.dp)
                        .clickable {
                            isMuted = !isMuted
                            if (isMuted) {
                                voiceAssistant.stopListening()
                                voiceAssistant.stopSpeaking()
                                voiceAssistant.setIdle()
                            } else if (hasMicPermission) {
                                beginListeningLoop()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .testTag("voice_live_mute_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                            contentDescription = if (isMuted) "Mikrofonni yoqish" else "Mikrofonni o'chirish",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (phase == LiveVoicePhase.SPEAKING) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF2563EB),
                        modifier = Modifier
                            .size(64.dp)
                            .clickable {
                                voiceAssistant.stopSpeaking()
                                isMuted = false
                                beginListeningLoop()
                            }
                            .testTag("voice_live_interrupt_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Stop,
                                contentDescription = "Gapni bo'lib savol berish",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFFDC2626).copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(60.dp)
                        .clickable {
                            voiceAssistant.stopAll()
                            onDismiss()
                        }
                        .testTag("voice_live_end_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Suhbatni tugatish",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedVoiceOrb(
    phase: LiveVoicePhase,
    rmsLevel: Float,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "alder_voice_orb")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blue_pulse"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )

    val rainbowColors = remember {
        listOf(
            Color(0xFFEF4444), // Red
            Color(0xFFF97316), // Orange
            Color(0xFFFACC15), // Yellow
            Color(0xFF22C55E), // Green
            Color(0xFF06B6D4), // Cyan
            Color(0xFF3B82F6), // Blue
            Color(0xFFA855F7), // Violet
            Color(0xFFEF4444)
        )
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.34f

        when (phase) {
            LiveVoicePhase.LISTENING -> {
                // User speaks: STATIONARY glowing calm rainbow orb (NO jumping/scaling motion!)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.28f),
                            Color(0xFFA855F7).copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius * 1.48f
                    ),
                    radius = baseRadius * 1.48f,
                    center = center
                )
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = rainbowColors,
                        center = center
                    ),
                    radius = baseRadius * 1.06f,
                    center = center,
                    style = Stroke(width = 12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFDE68A).copy(alpha = 0.92f),
                            Color(0xFF22C55E).copy(alpha = 0.65f),
                            Color(0xFF3B82F6).copy(alpha = 0.72f),
                            Color(0xFFA855F7).copy(alpha = 0.75f)
                        ),
                        center = center,
                        radius = baseRadius
                    ),
                    radius = baseRadius,
                    center = center
                )
                // Soft inner highlight strictly stationary
                drawCircle(
                    color = Color.White.copy(alpha = 0.24f),
                    radius = baseRadius * 0.42f,
                    center = Offset(center.x - baseRadius * 0.2f, center.y - baseRadius * 0.22f)
                )
            }

            LiveVoicePhase.SPEAKING -> {
                // AI speaks: BRIGHT BLUE orb actively pulsing & breathing dynamically
                val dynamicScale = 1f + 0.14f * pulse + 0.08f * rmsLevel
                val waveRadius = baseRadius * (1.16f + 0.30f * pulse)
                val waveAlpha = (1f - pulse) * 0.45f

                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = waveAlpha),
                    radius = waveRadius,
                    center = center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF60A5FA).copy(alpha = 0.55f),
                            Color(0xFF2563EB).copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius * 1.48f * dynamicScale
                    ),
                    radius = baseRadius * 1.48f * dynamicScale,
                    center = center
                )
                rotate(degrees = spin, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFF1D4ED8),
                                Color(0xFF38BDF8),
                                Color(0xFFE0F2FE),
                                Color(0xFF2563EB),
                                Color(0xFF1D4ED8)
                            ),
                            center = center
                        ),
                        radius = baseRadius * dynamicScale,
                        center = center
                    )
                }
                val wobble = sin(pulse * PI.toFloat()) * baseRadius * 0.08f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE0F2FE).copy(alpha = 0.90f),
                            Color(0xFF38BDF8).copy(alpha = 0.72f),
                            Color(0xFF1D4ED8).copy(alpha = 0.85f)
                        ),
                        center = Offset(center.x, center.y - wobble),
                        radius = baseRadius * 0.88f * dynamicScale
                    ),
                    radius = baseRadius * 0.88f * dynamicScale,
                    center = center
                )
            }

            LiveVoicePhase.THINKING -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2563EB).copy(alpha = 0.40f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius * 1.38f
                    ),
                    radius = baseRadius * 1.38f,
                    center = center
                )
                rotate(degrees = spin * 1.6f, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFF2563EB),
                                Color(0xFF38BDF8),
                                Color(0xFFFB923C),
                                Color(0xFF2563EB)
                            ),
                            center = center
                        ),
                        radius = baseRadius * 1.02f,
                        center = center,
                        style = Stroke(width = 10f)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF38BDF8), Color(0xFF1E3A8A)),
                        center = center,
                        radius = baseRadius * 0.85f
                    ),
                    radius = baseRadius * 0.85f,
                    center = center
                )
            }

            LiveVoicePhase.IDLE -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.32f),
                            Color(0xFF1E3A8A).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius * 1.32f
                    ),
                    radius = baseRadius * 1.32f,
                    center = center
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF2563EB), Color(0xFF38BDF8))
                    ),
                    radius = baseRadius * 0.92f,
                    center = center
                )
            }
        }
    }
}
