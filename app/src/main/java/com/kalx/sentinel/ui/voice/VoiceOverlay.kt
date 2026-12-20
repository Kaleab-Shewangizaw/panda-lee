package com.kalx.sentinel.ui.voice

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kalx.sentinel.di.containerViewModel
import com.kalx.sentinel.ui.SystemActions
import com.kalx.sentinel.ui.applications.rememberAppActions
import com.kalx.sentinel.ui.components.ButtonStyle
import com.kalx.sentinel.ui.components.ControlShape
import com.kalx.sentinel.ui.components.GlassIconButton
import com.kalx.sentinel.ui.components.Icon
import com.kalx.sentinel.ui.components.Icons
import com.kalx.sentinel.ui.components.PillButton
import com.kalx.sentinel.ui.components.SText
import com.kalx.sentinel.ui.components.Space
import com.kalx.sentinel.ui.navigation.LauncherViewModel
import com.kalx.sentinel.ui.navigation.NotificationReason
import com.kalx.sentinel.ui.navigation.go
import com.kalx.sentinel.ui.theme.SentinelTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** The voice layer: a glowing orb that listens, thinks and answers. */
@Composable
fun VoiceOverlay(navigator: LauncherViewModel, systemActions: SystemActions) {
    val reduce = SentinelTheme.reduceMotion
    AnimatedVisibility(
        navigator.voiceOpen,
        enter = fadeIn(tween(if (reduce) 0 else 220)) + scaleIn(tween(if (reduce) 0 else 260), initialScale = 1.04f),
        exit = fadeOut(tween(if (reduce) 0 else 160)) + scaleOut(tween(if (reduce) 0 else 160), targetScale = 1.04f),
    ) {
        VoiceContent(navigator, systemActions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceContent(navigator: LauncherViewModel, systemActions: SystemActions) {
    val vm = containerViewModel { VoiceViewModel(it) }
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val haptics = LocalHapticFeedback.current
    val actions = rememberAppActions()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val speaking by vm.speaking.collectAsStateWithLifecycle()
    val onDevice by vm.onDevice.collectAsStateWithLifecycle()
    val micGranted = navigator.permissions.microphone
    val available = remember { vm.isAvailable() }
    var listenedOnce by rememberSaveable { mutableStateOf(false) }

    fun listen() {
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        listenedOnce = true
        vm.listen()
    }

    // Start listening as soon as the layer opens, if we may.
    LaunchedEffect(Unit) { if (micGranted && available) listen() }
    DisposableEffect(Unit) { onDispose { vm.cancel() } }

    // Actions that need the UI. A short pause lets the answer show before SENTINEL moves.
    LaunchedEffect(vm) {
        vm.effects.collect { e ->
            when (e) {
                is VoiceEffect.Go -> {
                    delay(700)
                    navigator.closeVoice()
                    navigator.go(e.destination, systemActions)
                }
                is VoiceEffect.Launch -> {
                    delay(550)
                    navigator.closeVoice()
                    actions.launch(e.app, null)
                }
                VoiceEffect.TimerStarted -> {
                    delay(1400)
                    navigator.closeVoice()
                    navigator.askNotifications(NotificationReason.TIMER)
                }
            }
        }
    }
    LaunchedEffect(ui.phase) {
        when (ui.phase) {
            VoicePhase.ANSWERED -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            VoicePhase.ERROR -> haptics.performHapticFeedback(HapticFeedbackType.Reject)
            else -> Unit
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.background.copy(alpha = 0.94f))
            .clickable(remember { MutableInteractionSource() }, indication = null) {} // swallow touches
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(Space.xl)) {
            val wide = maxWidth > maxHeight * 1.25f
            val orbSize = if (wide) minOf(maxHeight * 0.72f, 260.dp) else minOf(maxWidth * 0.62f, 260.dp)

            val orb: @Composable () -> Unit = {
                VoiceOrb(
                    phase = ui.phase,
                    level = level,
                    speaking = speaking,
                    size = orbSize,
                    onTap = {
                        when {
                            !micGranted || !available -> Unit
                            ui.phase == VoicePhase.LISTENING -> vm.finishListening()
                            else -> listen()
                        }
                    },
                )
            }
            val text: @Composable () -> Unit = {
                Column(
                    Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
                ) {
                    val align = if (wide) TextAlign.Start else TextAlign.Center
                    when {
                        !available -> {
                            SText("Voice isn't available", style = t.title, color = c.textPrimary, textAlign = align)
                            Spacer(Modifier.height(Space.sm))
                            SText(
                                "This phone has no speech recognition service. Installing or enabling Google's speech services adds one.",
                                style = t.body, color = c.textSecondary, textAlign = align,
                            )
                        }
                        !micGranted -> {
                            SText("Talk to SENTINEL", style = t.title, color = c.textPrimary, textAlign = align)
                            Spacer(Modifier.height(Space.sm))
                            SText(
                                "SENTINEL needs the microphone to hear commands. It listens only while this screen is open, " +
                                    "after you tap the orb, and stops when you finish speaking. Nothing is recorded or sent anywhere by SENTINEL.",
                                style = t.body, color = c.textSecondary, textAlign = align,
                            )
                            Spacer(Modifier.height(Space.lg))
                            PillButton("Allow microphone", { systemActions.requestMicrophone { if (it) listen() } }, icon = Icons.Mic, style = ButtonStyle.ACCENT)
                        }
                        else -> Transcript(ui, align)
                    }
                    if (ui.showExamples && available) {
                        Spacer(Modifier.height(Space.lg))
                        SText("TRY SAYING", style = t.label, color = c.textMuted, textAlign = align)
                        Spacer(Modifier.height(Space.sm))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.sm, if (wide) Alignment.Start else Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            VoiceViewModel.Examples.forEach { ex -> ExampleChip(ex) { vm.handle(ex) } }
                        }
                    }
                    if (listenedOnce && micGranted) {
                        Spacer(Modifier.height(Space.lg))
                        SText(
                            if (onDevice) "On-device recognition: your voice stays on this phone."
                            else "Android's speech service: depending on your phone, audio may be processed online by its provider.",
                            style = t.caption, color = c.textMuted, textAlign = align,
                        )
                    }
                }
            }

            if (wide) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    orb()
                    Spacer(Modifier.size(Space.xl * 2))
                    Box(Modifier.weight(1f, fill = false)) { text() }
                }
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    orb()
                    Spacer(Modifier.height(Space.xl))
                    text()
                }
            }
        }
        GlassIconButton(Icons.Close, "Close voice", navigator::closeVoice, Modifier.align(Alignment.TopEnd).padding(Space.lg))
    }
}

@Composable
private fun Transcript(ui: VoiceUi, align: TextAlign) {
    val c = SentinelTheme.colors
    val t = SentinelTheme.type
    val status = when (ui.phase) {
        VoicePhase.READY -> "Tap the orb and speak"
        VoicePhase.LISTENING -> "Listening…"
        VoicePhase.THINKING -> "Working on it…"
        VoicePhase.ANSWERED -> "You said"
        VoicePhase.ERROR -> if (ui.heard.isEmpty()) "Hmm" else "You said"
    }
    SText(status.uppercase(), style = t.label, color = if (ui.phase == VoicePhase.LISTENING) c.accent else c.textMuted, textAlign = align)
    Spacer(Modifier.height(Space.sm))
    if (ui.heard.isNotEmpty()) {
        SText("“${ui.heard}”", style = t.title, color = c.textPrimary, textAlign = align)
    }
    AnimatedContent(
        ui.reply,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
        label = "reply",
    ) { reply ->
        if (reply.isNotEmpty()) {
            Column {
                Spacer(Modifier.height(Space.md))
                SText(
                    reply,
                    style = t.body,
                    color = if (ui.phase == VoicePhase.ERROR) c.warning else c.accent,
                    textAlign = align,
                )
            }
        }
    }
}

@Composable
private fun ExampleChip(text: String, onClick: () -> Unit) {
    val c = SentinelTheme.colors
    Row(
        Modifier
            .clip(ControlShape)
            .background(c.surfaceRaised)
            .border(1.dp, c.border, ControlShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Mic, null, c.textMuted, size = 14.dp)
        Spacer(Modifier.size(6.dp))
        SText(text, style = SentinelTheme.type.caption, color = c.textPrimary, maxLines = 1)
    }
}

/**
 * The orb. Breathes when idle, swells with your voice while listening (with
 * ripples), spins arcs while thinking and pulses while speaking. The colours
 * come from the theme's accent.
 */
@Composable
fun VoiceOrb(phase: VoicePhase, level: Float, speaking: Boolean, size: Dp, onTap: () -> Unit) {
    val c = SentinelTheme.colors
    val reduce = SentinelTheme.reduceMotion
    val smooth by animateFloatAsState(level, spring(stiffness = 300f), label = "level")
    val transition = rememberInfiniteTransition(label = "orb")
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(if (phase == VoicePhase.THINKING) 1400 else 9000, easing = LinearEasing)), label = "spin")
    val breath by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val ripple by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "ripple")
    val talk by transition.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "talk")

    val second = lerp(c.accent, Color(0xFFB36BFF), 0.55f)
    val third = lerp(c.accent, Color(0xFF3DE0C8), 0.5f)
    val listening = phase == VoicePhase.LISTENING
    val thinking = phase == VoicePhase.THINKING
    val energy = when {
        reduce -> 0f
        listening -> 0.12f + smooth * 0.55f
        speaking -> 0.16f + 0.12f * sin(talk * 2) * sin(talk * 3 + 1)
        else -> 0.06f * breath
    }
    val label = when (phase) {
        VoicePhase.LISTENING -> "Listening. Tap to finish."
        else -> "Tap to speak"
    }

    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onTap, role = Role.Button)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2, this.size.height / 2)
            val base = this.size.minDimension * 0.27f
            val r = base * (1f + energy)

            // Outer glow.
            drawCircle(
                Brush.radialGradient(
                    listOf(c.accent.copy(alpha = 0.45f + energy * 0.4f), second.copy(alpha = 0.18f), Color.Transparent),
                    center = center, radius = r * 2.2f,
                ),
                radius = r * 2.2f, center = center,
            )
            // Ripples while listening.
            if (listening && !reduce) {
                for (i in 0 until 3) {
                    val f = (ripple + i / 3f) % 1f
                    drawCircle(
                        c.accent.copy(alpha = (1f - f) * 0.45f),
                        radius = r * (1.05f + f * 0.95f), center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
            // Core: a slowly turning colour swirl with a bright centre.
            rotate(if (reduce) 0f else spin, center) {
                drawCircle(Brush.sweepGradient(listOf(c.accent, second, third, c.accent), center), radius = r, center = center)
            }
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(center.x - r * 0.25f, center.y - r * 0.3f), radius = r * 0.95f,
                ),
                radius = r, center = center,
            )
            drawCircle(Color.White.copy(alpha = 0.35f), radius = r, center = center, style = Stroke(1.dp.toPx()))
            // Thinking: two counter-rotating arcs.
            if (thinking) {
                val arcR = r * 1.35f
                val topLeft = Offset(center.x - arcR, center.y - arcR)
                val arcSize = androidx.compose.ui.geometry.Size(arcR * 2, arcR * 2)
                drawArc(c.accent, spin, 90f, false, topLeft, arcSize, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                drawArc(second, -spin * 1.3f + 180f, 60f, false, topLeft, arcSize, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        if (!listening && !thinking) {
            Icon(Icons.Mic, null, Color.White.copy(alpha = 0.92f), size = size * 0.14f)
        }
    }
}
