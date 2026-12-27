package com.deeli.ai

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

data class ChatMessage(val fromUser: Boolean, val text: String)

val NavyBg = Color(0xFF040817)
val CyanGlow = Color(0xFF22D3EE)
val VioletGlow = Color(0xFF8B5CF6)
val CardBg = Color(0xFF0F1933)

internal val DialogSurface = Color(0xFF0B1429)
internal val DeepNavyTop = Color(0xFF081230)
internal val DeepNavyBottom = Color(0xFF09061E)
internal val IceCyan = Color(0xFF67E8F9)
internal val SoftMagenta = Color(0xFFC084FC)
internal val AuroraMint = Color(0xFF34D399)
internal val RosePulse = Color(0xFFF472B6)
internal val AmberWarm = Color(0xFFFBBF24)
internal val SkyBlue = Color(0xFF38BDF8)
internal val IndigoGlow = Color(0xFF6366F1)
internal val TextMuted = Color(0xFF94A3B8)
internal val TextSecondary = Color(0xFFCBD5E1)
internal val GlassBorder = Color(0x28FFFFFF)

private val StarCoords = listOf(
    Triple(0.08f, 0.06f, 1.4f),
    Triple(0.22f, 0.11f, 0.9f),
    Triple(0.39f, 0.04f, 1.1f),
    Triple(0.57f, 0.09f, 1.5f),
    Triple(0.76f, 0.05f, 1.0f),
    Triple(0.91f, 0.12f, 1.6f),
    Triple(0.14f, 0.21f, 1.0f),
    Triple(0.47f, 0.18f, 0.8f),
    Triple(0.84f, 0.23f, 1.2f),
    Triple(0.05f, 0.34f, 1.3f),
    Triple(0.29f, 0.29f, 0.9f),
    Triple(0.68f, 0.31f, 1.1f),
    Triple(0.94f, 0.37f, 1.0f),
    Triple(0.18f, 0.45f, 0.9f),
    Triple(0.52f, 0.43f, 1.2f),
    Triple(0.80f, 0.48f, 0.8f),
    Triple(0.11f, 0.59f, 1.1f),
    Triple(0.36f, 0.62f, 0.8f),
    Triple(0.64f, 0.57f, 1.3f),
    Triple(0.89f, 0.64f, 0.9f),
    Triple(0.07f, 0.76f, 1.0f),
    Triple(0.43f, 0.79f, 1.2f),
    Triple(0.74f, 0.74f, 0.9f),
    Triple(0.92f, 0.82f, 1.4f),
    Triple(0.25f, 0.89f, 1.0f),
    Triple(0.60f, 0.91f, 1.1f),
    Triple(0.83f, 0.94f, 0.8f)
)

@Composable
fun CosmicBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bgStars")
    val twinkle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4600, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        // Deep navy layered vertical gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(DeepNavyTop, NavyBg, DeepNavyBottom)
            )
        )

        val w = size.width
        val h = size.height

        // Ambient radial aurora glows for depth
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CyanGlow.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * 0.18f, h * 0.14f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.18f, h * 0.14f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(VioletGlow.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.86f, h * 0.22f),
                radius = w * 0.78f
            ),
            radius = w * 0.78f,
            center = Offset(w * 0.86f, h * 0.22f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(IndigoGlow.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.48f),
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.50f, h * 0.48f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(RosePulse.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(w * 0.15f, h * 0.82f),
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = Offset(w * 0.15f, h * 0.82f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CyanGlow.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.90f),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(w * 0.88f, h * 0.90f)
        )

        // Subtle twinkling starfield
        StarCoords.forEachIndexed { i, (sx, sy, sr) ->
            val phase = if (i % 2 == 0) twinkle else 1f - twinkle
            val alpha = 0.14f + 0.34f * phase * ((i % 3 + 1) / 3f)
            val color = when (i % 4) {
                0 -> IceCyan
                1 -> Color.White
                2 -> SoftMagenta
                else -> Color.White
            }
            val pos = Offset(w * sx, h * sy)
            val dotR = sr.dp.toPx() * 0.72f
            if (sr >= 1.35f) {
                drawCircle(
                    color = color.copy(alpha = alpha * 0.25f),
                    radius = dotR * 2.8f,
                    center = pos
                )
            }
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = dotR,
                center = pos
            )
        }
    }
}

@Composable
fun HomeHeader(
    greeting: String,
    accountName: String?,
    modeLabel: String,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initial = (accountName?.trim()?.firstOrNull()?.uppercaseChar() ?: 'D').toString()
    val settingsInteraction = remember { MutableInteractionSource() }
    val settingsPressed by settingsInteraction.collectIsPressedAsState()
    val settingsScale by animateFloatAsState(
        targetValue = if (settingsPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "settingsScale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Avatar badge with glowing gradient ring + online dot
        Box(modifier = Modifier.size(44.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(CyanGlow, IndigoGlow, VioletGlow))
                    )
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF14244A), Color(0xFF1E1B4B)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(NavyBg)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(AuroraMint)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting,
                color = IceCyan.copy(alpha = 0.86f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Deeli AI",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CyanGlow.copy(alpha = 0.14f))
                        .border(1.dp, CyanGlow.copy(alpha = 0.32f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = modeLabel,
                        color = IceCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Glass Settings pill with custom vector gear icon
        Row(
            modifier = Modifier
                .scale(settingsScale)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF132042).copy(alpha = 0.78f))
                .border(1.dp, GlassBorder, RoundedCornerShape(50))
                .clickable(
                    interactionSource = settingsInteraction,
                    indication = null,
                    onClick = onSettings
                )
                .padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(modifier = Modifier.size(15.dp)) {
                drawGearIcon(IceCyan)
            }
            Text(
                text = "Settings",
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun OrbStatusPill(
    statusText: String,
    listening: Boolean,
    thinking: Boolean,
    speaking: Boolean,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = when {
            listening -> AuroraMint
            speaking -> RosePulse
            thinking -> SoftMagenta
            else -> CyanGlow
        },
        animationSpec = tween(320),
        label = "statusDotColor"
    )
    val badgeLabel = when {
        listening -> "LISTENING"
        speaking -> "SPEAKING"
        thinking -> "THINKING"
        else -> "READY"
    }

    val transition = rememberInfiniteTransition(label = "statusPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (listening || speaking || thinking) 650 else 1600, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotPulse"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(dotColor.copy(alpha = 0.12f))
                .border(1.dp, dotColor.copy(alpha = 0.36f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Canvas(modifier = Modifier.size(9.dp)) {
                drawCircle(
                    color = dotColor.copy(alpha = 0.36f * pulse),
                    radius = size.minDimension * 0.56f
                )
                drawCircle(
                    color = dotColor,
                    radius = size.minDimension * 0.32f
                )
            }
            Text(
                text = badgeLabel,
                color = dotColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            )
        }
        Text(
            text = statusText,
            color = if (listening || thinking || speaking) Color.White else TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlowingOrb(
    active: Boolean,
    modifier: Modifier = Modifier,
    listening: Boolean = false,
    thinking: Boolean = false,
    speaking: Boolean = false,
    voiceAmp: Float = 0f
) {
    val isListening = listening
    val isSpeaking = !listening && speaking
    val isThinking = !listening && !speaking && thinking
    val isAlive = active || isListening || isThinking || isSpeaking

    val activeMix by animateFloatAsState(
        targetValue = if (isAlive) 1f else 0f,
        animationSpec = tween(420, easing = EaseInOutCubic),
        label = "orbActiveMix"
    )
    val listenMix by animateFloatAsState(
        targetValue = if (isListening) 1f else 0f,
        animationSpec = tween(360, easing = EaseInOutCubic),
        label = "orbListenMix"
    )
    val thinkMix by animateFloatAsState(
        targetValue = if (isThinking) 1f else 0f,
        animationSpec = tween(360, easing = EaseInOutCubic),
        label = "orbThinkMix"
    )
    val speakMix by animateFloatAsState(
        targetValue = if (isSpeaking) 1f else 0f,
        animationSpec = tween(360, easing = EaseInOutCubic),
        label = "orbSpeakMix"
    )

    val transition = rememberInfiniteTransition(label = "orb")
    val slowPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "slowPulse"
    )
    val fastPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fastPulse"
    )
    val spinOuter by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinOuter"
    )
    val spinInner by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinInner"
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple"
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val minDim = minOf(size.width, size.height)

        val breath = slowPulse * (1f - activeMix) + (0.3f * slowPulse + 0.7f * fastPulse) * activeMix
        val intensity = 0.56f + 0.30f * activeMix + (0.16f + 0.16f * activeMix) * breath

        val baseR = minDim * 0.27f
        val ampBoost = voiceAmp.coerceIn(0f, 1f) * listenMix * 0.14f
        val r = baseR * (1f + ampBoost + (0.03f + 0.035f * activeMix + 0.03f * listenMix + 0.04f * speakMix) * breath)

        val primaryStep1 = lerp(CyanGlow, AuroraMint, listenMix * 0.75f)
        val primaryStep2 = lerp(primaryStep1, SoftMagenta, thinkMix * 0.78f)
        val primaryAccent = lerp(primaryStep2, RosePulse, speakMix * 0.68f)

        val secondaryStep1 = lerp(VioletGlow, IceCyan, listenMix * 0.62f)
        val secondaryStep2 = lerp(secondaryStep1, IndigoGlow, thinkMix * 0.5f)
        val secondaryAccent = lerp(secondaryStep2, AmberWarm, speakMix * 0.42f)

        val twoPi = (Math.PI * 2.0).toFloat()

        // 1. Deep multi-layer ambient halo
        val haloOuterR = minDim * 0.495f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryAccent.copy(alpha = 0.26f * intensity),
                    primaryAccent.copy(alpha = 0.10f * intensity),
                    Color.Transparent
                ),
                center = center,
                radius = haloOuterR
            ),
            radius = haloOuterR,
            center = center
        )

        val haloMidR = (r * 1.56f).coerceAtMost(minDim * 0.49f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryAccent.copy(alpha = 0.38f * intensity),
                    secondaryAccent.copy(alpha = 0.16f * intensity),
                    Color.Transparent
                ),
                center = center,
                radius = haloMidR
            ),
            radius = haloMidR,
            center = center
        )

        // 2. Triple expanding ripple rings
        val rippleStrength = (0.16f + 0.36f * activeMix + 0.38f * listenMix + 0.36f * speakMix).coerceAtMost(0.92f)
        for (k in 0 until 3) {
            val phase = (ripple + k * 0.333f) % 1f
            val rr = r * (0.94f + 0.78f * phase)
            if (rr < minDim * 0.49f) {
                val fade = (1f - phase) * (1f - phase)
                val ringColor = if (k % 2 == 0) primaryAccent else secondaryAccent
                drawCircle(
                    color = ringColor.copy(alpha = 0.46f * fade * rippleStrength),
                    radius = rr,
                    center = center,
                    style = Stroke(width = baseR * (0.024f + 0.016f * (listenMix + speakMix)) * (1f - 0.35f * phase))
                )
            }
        }

        // 2b. Quantum atom orbital rings + moving electron beads (60fps single-Canvas pass)
        val orbitR = r * 1.48f
        val orbitSpeed = 1f + 0.9f * thinkMix + 0.5f * listenMix + 0.6f * speakMix
        for (ringIdx in 0 until 3) {
            val tiltDeg = ringIdx * 60f - 30f + spinOuter * 18f * (if (ringIdx % 2 == 0) 1f else -1f)
            val rad = Math.toRadians(tiltDeg.toDouble())
            val cosT = cos(rad).toFloat()
            val sinT = sin(rad).toFloat()
            val aR = orbitR
            val bR = orbitR * (0.36f + 0.05f * ringIdx)
            val ringColor = when (ringIdx) {
                0 -> primaryAccent
                1 -> secondaryAccent
                else -> IceCyan
            }
            // Draw smooth tilted ellipse ring using lightweight polyline (24 segments)
            val segs = 24
            for (sIdx in 0 until segs) {
                val t0 = (sIdx.toFloat() / segs) * twoPi
                val t1 = ((sIdx + 1).toFloat() / segs) * twoPi
                val x0 = aR * cos(t0); val y0 = bR * sin(t0)
                val x1 = aR * cos(t1); val y1 = bR * sin(t1)
                drawLine(
                    color = ringColor.copy(alpha = 0.24f + 0.24f * activeMix),
                    start = Offset(cx + x0 * cosT - y0 * sinT, cy + x0 * sinT + y0 * cosT),
                    end = Offset(cx + x1 * cosT - y1 * sinT, cy + x1 * sinT + y1 * cosT),
                    strokeWidth = baseR * 0.018f
                )
            }
            // Moving electron bead + glow halo on each orbital
            val eAngle = spinInner * twoPi * orbitSpeed + ringIdx * 2.094f
            val exLocal = aR * cos(eAngle)
            val eyLocal = bR * sin(eAngle)
            val ex = cx + exLocal * cosT - eyLocal * sinT
            val ey = cy + exLocal * sinT + eyLocal * cosT
            drawCircle(
                color = ringColor.copy(alpha = 0.45f),
                radius = baseR * 0.095f,
                center = Offset(ex, ey)
            )
            drawCircle(
                color = Color.White,
                radius = baseR * 0.038f,
                center = Offset(ex, ey)
            )
        }

        // 3. Delicate harmonic voice ticks (visible softly idle, vivid when listening/speaking)
        val tickCount = 28
        val tickBase = 0.18f + 0.55f * listenMix + 0.78f * speakMix + 0.25f * thinkMix
        for (i in 0 until tickCount) {
            val a = (i.toFloat() / tickCount) * twoPi + spinOuter * twoPi * 0.35f
            val wave = 0.5f + 0.5f * sin(a * (4f + 2f * speakMix) - spinInner * twoPi * (1f + speakMix))
            val innerLen = r * 1.13f
            val outerLen = innerLen + baseR * (0.05f + 0.18f * wave * tickBase)
            if (outerLen < minDim * 0.48f) {
                drawLine(
                    color = (if (i % 2 == 0) primaryAccent else Color.White)
                        .copy(alpha = (0.14f + 0.45f * wave) * tickBase.coerceAtMost(1f)),
                    start = Offset(cx + innerLen * cos(a), cy + innerLen * sin(a)),
                    end = Offset(cx + outerLen * cos(a), cy + outerLen * sin(a)),
                    strokeWidth = baseR * 0.020f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 4. Outer orbiting luminous particles
        val outerCount = 18
        val outerSpinAngle = spinOuter * twoPi * (1f + 0.7f * activeMix + 0.4f * thinkMix)
        for (i in 0 until outerCount) {
            val baseAngle = (i.toFloat() / outerCount) * twoPi
            val angle = baseAngle + outerSpinAngle
            val wave = 0.5f + 0.5f * sin(baseAngle * 3f + spinInner * twoPi)
            val pr = (r * (1.38f + 0.11f * wave + 0.04f * listenMix)).coerceAtMost(minDim * 0.475f)
            val dotR = baseR * (0.020f + 0.019f * wave + 0.010f * activeMix)
            val dotColor = when (i % 3) {
                0 -> primaryAccent
                1 -> secondaryAccent
                else -> Color.White
            }
            val dotAlpha = (0.26f + 0.44f * wave) * intensity
            val px = cx + pr * cos(angle)
            val py = cy + pr * sin(angle)

            drawCircle(
                color = dotColor.copy(alpha = dotAlpha * 0.34f),
                radius = dotR * 2.4f,
                center = Offset(px, py)
            )
            drawCircle(
                color = dotColor.copy(alpha = dotAlpha.coerceAtMost(0.96f)),
                radius = dotR,
                center = Offset(px, py)
            )
        }

        // 5. Inner counter-rotating elliptical 3D orbit
        val innerCount = 12
        val innerSpinAngle = -spinInner * twoPi * (1f + 0.65f * thinkMix)
        val tiltRad = 0.42f + 0.28f * thinkMix + 0.12f * speakMix
        val cosT = cos(tiltRad)
        val sinT = sin(tiltRad)
        val rx = r * 1.26f
        val ry = r * (0.58f + 0.14f * breath)
        for (i in 0 until innerCount) {
            val t = (i.toFloat() / innerCount) * twoPi + innerSpinAngle
            val ex = rx * cos(t)
            val ey = ry * sin(t)
            val px = cx + ex * cosT - ey * sinT
            val py = cy + ex * sinT + ey * cosT
            val depth = (sin(t) + 1f) * 0.5f
            val dotR = baseR * (0.016f + 0.024f * depth)
            val alpha = (0.18f + 0.64f * depth) * (0.60f + 0.40f * activeMix)
            val color = if (i % 2 == 0) primaryAccent else Color.White

            drawCircle(
                color = color.copy(alpha = alpha * 0.32f),
                radius = dotR * 2.2f,
                center = Offset(px, py)
            )
            drawCircle(
                color = color.copy(alpha = alpha.coerceAtMost(0.96f)),
                radius = dotR,
                center = Offset(px, py)
            )
        }

        // 6. Crisp orbital rings & counter-rotating scanner arcs
        drawCircle(
            color = secondaryAccent.copy(alpha = (0.24f + 0.24f * breath) * intensity),
            radius = r * 1.28f,
            center = center,
            style = Stroke(width = baseR * 0.018f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = primaryAccent.copy(alpha = (0.42f + 0.34f * breath) * intensity),
            radius = r * 1.07f,
            center = center,
            style = Stroke(width = baseR * (0.026f + 0.014f * listenMix), cap = StrokeCap.Round)
        )

        val arcOuterSize = Size(r * 2.56f, r * 2.56f)
        val arcOuterTL = Offset(cx - r * 1.28f, cy - r * 1.28f)
        val outerDeg = spinInner * 360f * (1f + 0.5f * thinkMix)
        val arcBoost = 0.40f + 0.60f * (activeMix * 0.5f + thinkMix * 0.5f).coerceAtMost(1f)
        drawArc(
            color = primaryAccent.copy(alpha = (0.76f * arcBoost).coerceAtMost(0.96f)),
            startAngle = outerDeg,
            sweepAngle = 62f + 32f * thinkMix,
            useCenter = false,
            topLeft = arcOuterTL,
            size = arcOuterSize,
            style = Stroke(width = baseR * 0.044f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color.White.copy(alpha = (0.58f * arcBoost).coerceAtMost(0.90f)),
            startAngle = outerDeg + 180f,
            sweepAngle = 46f + 28f * thinkMix,
            useCenter = false,
            topLeft = arcOuterTL,
            size = arcOuterSize,
            style = Stroke(width = baseR * 0.032f, cap = StrokeCap.Round)
        )

        val arcInnerSize = Size(r * 1.88f, r * 1.88f)
        val arcInnerTL = Offset(cx - r * 0.94f, cy - r * 0.94f)
        val innerDeg = -spinOuter * 360f * 1.6f
        drawArc(
            color = secondaryAccent.copy(alpha = (0.58f + 0.32f * thinkMix) * intensity),
            startAngle = innerDeg,
            sweepAngle = 78f + 32f * listenMix,
            useCenter = false,
            topLeft = arcInnerTL,
            size = arcInnerSize,
            style = Stroke(width = baseR * 0.030f, cap = StrokeCap.Round)
        )

        // 7. Living glass sphere core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.98f),
                    primaryAccent.copy(alpha = (0.88f + 0.08f * activeMix).coerceAtMost(0.98f)),
                    secondaryAccent.copy(alpha = 0.72f * intensity),
                    IndigoGlow.copy(alpha = 0.32f * intensity),
                    Color.Transparent
                ),
                center = Offset(cx - r * 0.08f, cy - r * 0.08f),
                radius = r * 0.95f
            ),
            radius = r * 0.95f,
            center = center
        )

        // Plasma nebula swirl inside core
        val swirlAngle = spinInner * twoPi
        val plasmaCenter = Offset(
            cx + cos(swirlAngle) * r * 0.16f,
            cy + sin(swirlAngle) * r * 0.16f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryAccent.copy(alpha = 0.55f),
                    Color.Transparent
                ),
                center = plasmaCenter,
                radius = r * 0.55f
            ),
            radius = r * 0.55f,
            center = plasmaCenter
        )

        // Off-center 3D glass sheen
        val sheenCenter = Offset(cx - r * 0.24f, cy - r * 0.26f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    IceCyan.copy(alpha = 0.42f * intensity),
                    Color.Transparent
                ),
                center = sheenCenter,
                radius = r * 0.54f
            ),
            radius = r * 0.54f,
            center = sheenCenter
        )

        // Intense breathing core hotspot
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    Color.White.copy(alpha = 0.72f + 0.22f * breath),
                    Color.Transparent
                ),
                center = center,
                radius = r * (0.30f + 0.10f * breath)
            ),
            radius = r * (0.30f + 0.10f * breath),
            center = center
        )

        // Inner glass rim & curved specular highlight
        drawCircle(
            color = Color.White.copy(alpha = (0.34f + 0.28f * breath) * intensity),
            radius = r * 0.91f,
            center = center,
            style = Stroke(width = baseR * 0.018f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color.White.copy(alpha = 0.72f + 0.20f * breath),
            startAngle = 204f,
            sweepAngle = 58f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
            size = Size(r * 1.56f, r * 1.56f),
            style = Stroke(width = baseR * 0.028f, cap = StrokeCap.Round)
        )
        drawArc(
            color = primaryAccent.copy(alpha = 0.52f),
            startAngle = 28f,
            sweepAngle = 42f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.80f, cy - r * 0.80f),
            size = Size(r * 1.60f, r * 1.60f),
            style = Stroke(width = baseR * 0.022f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.verticalGradient(listOf(CyanGlow, VioletGlow)))
        )
        Text(
            text = title.uppercase(),
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    color = IceCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
fun EmptyChatCard(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF102042).copy(alpha = 0.72f),
                        Color(0xFF191538).copy(alpha = 0.72f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(CyanGlow.copy(alpha = 0.28f), VioletGlow.copy(alpha = 0.24f))
                ),
                RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(CyanGlow.copy(alpha = 0.28f), VioletGlow.copy(alpha = 0.34f))))
                .border(1.dp, CyanGlow.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                drawSparkleIcon(Color.White)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Start a conversation",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tap the mic or type below. Try \"Set a reminder\", \"Scan a PDF\", or ask anything.",
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

private enum class FeatureGlyph {
    MIC, ACCESS, DOCUMENT, STUDY, HISTORY, BELL, USER, PROVIDER
}

@Composable
fun FeatureCards(
    onMobile: () -> Unit,
    onAccessibility: () -> Unit,
    onDocument: () -> Unit,
    onStudy: () -> Unit,
    onHistory: () -> Unit = {},
    onReminders: () -> Unit = {},
    onAccount: () -> Unit = {},
    onSettings: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureCard(
                title = "Mobile Control",
                subtitle = "Control phone by voice",
                glyph = FeatureGlyph.MIC,
                accentStart = Color(0xFF22D3EE),
                accentEnd = Color(0xFF0284C7),
                onClick = onMobile,
                modifier = Modifier.weight(1f)
            )
            FeatureCard(
                title = "Accessibility",
                subtitle = "Reads & taps screen",
                glyph = FeatureGlyph.ACCESS,
                accentStart = Color(0xFF34D399),
                accentEnd = Color(0xFF059669),
                onClick = onAccessibility,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureCard(
                title = "Document Scan",
                subtitle = "Ask about PDF or photo",
                glyph = FeatureGlyph.DOCUMENT,
                accentStart = Color(0xFFFBBF24),
                accentEnd = Color(0xFFEA580C),
                onClick = onDocument,
                modifier = Modifier.weight(1f)
            )
            FeatureCard(
                title = "Study",
                subtitle = "Flashcards & help",
                glyph = FeatureGlyph.STUDY,
                accentStart = Color(0xFFA78BFA),
                accentEnd = Color(0xFF7C3AED),
                onClick = onStudy,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureCard(
                title = "History",
                subtitle = "Your past chats",
                glyph = FeatureGlyph.HISTORY,
                accentStart = Color(0xFF60A5FA),
                accentEnd = Color(0xFF4F46E5),
                onClick = onHistory,
                modifier = Modifier.weight(1f)
            )
            FeatureCard(
                title = "Reminders",
                subtitle = "Alarms & reminders",
                glyph = FeatureGlyph.BELL,
                accentStart = Color(0xFFF472B6),
                accentEnd = Color(0xFFDB2777),
                onClick = onReminders,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureCard(
                title = "Account",
                subtitle = "Login & your keys",
                glyph = FeatureGlyph.USER,
                accentStart = Color(0xFF2DD4BF),
                accentEnd = Color(0xFF0E7490),
                onClick = onAccount,
                modifier = Modifier.weight(1f)
            )
            FeatureCard(
                title = "AI Provider",
                subtitle = "Gemini, Groq & more",
                glyph = FeatureGlyph.PROVIDER,
                accentStart = Color(0xFFE879F9),
                accentEnd = Color(0xFF9333EA),
                onClick = onSettings,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FeatureCard(
    title: String,
    subtitle: String,
    glyph: FeatureGlyph,
    accentStart: Color,
    accentEnd: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.955f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cardScale"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.72f else 0.28f,
        animationSpec = tween(160),
        label = "cardBorder"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF142244).copy(alpha = 0.80f),
                        Color(0xFF0C152B).copy(alpha = 0.84f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentStart.copy(alpha = borderAlpha),
                        Color.White.copy(alpha = 0.08f)
                    )
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        // Subtle corner aura sheen
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentStart.copy(alpha = if (pressed) 0.26f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.14f),
                    radius = size.width * 0.72f
                ),
                radius = size.width * 0.72f,
                center = Offset(size.width * 0.12f, size.height * 0.14f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Gradient icon chip
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.linearGradient(listOf(accentStart, accentEnd)))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        drawFeatureGlyph(glyph, Color.White)
                    }
                }

                // Crisp chevron
                Canvas(modifier = Modifier.size(14.dp)) {
                    drawChevronIcon(accentStart.copy(alpha = 0.85f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MessageBubble(message: ChatMessage) {
    val isUser = message.fromUser
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp, bottom = 2.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(CyanGlow, VioletGlow)))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(13.dp)) {
                    drawSparkleIcon(Color.White)
                }
            }
        }

        val shape = if (isUser) {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 5.dp)
        } else {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 5.dp, bottomEnd = 18.dp)
        }

        Box(
            modifier = Modifier
                .widthIn(max = 282.dp)
                .clip(shape)
                .background(
                    if (isUser) {
                        Brush.linearGradient(listOf(Color(0xFF06B6D4), Color(0xFF6366F1)))
                    } else {
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF142244).copy(alpha = 0.90f),
                                Color(0xFF0E1730).copy(alpha = 0.92f)
                            )
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = if (isUser) {
                        Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(CyanGlow.copy(alpha = 0.26f), VioletGlow.copy(alpha = 0.14f))
                        )
                    },
                    shape = shape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                color = if (isUser) Color.White else Color(0xFFF1F5F9),
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun GlassTogglePill(
    label: String,
    checked: Boolean,
    accent: Color = CyanGlow,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 16.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pillThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) accent else Color(0xFF1E2A4A),
        animationSpec = tween(220),
        label = "pillTrack"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF111D3B).copy(alpha = 0.72f))
            .border(
                1.dp,
                if (checked) accent.copy(alpha = 0.38f) else GlassBorder,
                RoundedCornerShape(50)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(start = 11.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = if (checked) Color.White else TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 20.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .padding(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (checked) NavyBg else Color(0xFF94A3B8))
            )
        }
    }
}

@Composable
fun GlowingMicButton(
    listening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "micScale"
    )

    val transition = rememberInfiniteTransition(label = "micPulse")
    val ringPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (listening) 1100 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "micRingPhase"
    )

    Box(
        modifier = modifier
            .size(66.dp)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        // Animated glow / pulse ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.5f
            val ringColor = if (listening) RosePulse else CyanGlow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = if (listening) 0.48f else 0.28f), Color.Transparent),
                    center = c,
                    radius = maxR
                ),
                radius = maxR,
                center = c
            )
            if (listening) {
                for (k in 0 until 2) {
                    val p = (ringPhase + k * 0.5f) % 1f
                    val rr = maxR * (0.68f + 0.30f * p)
                    drawCircle(
                        color = ringColor.copy(alpha = (1f - p) * 0.65f),
                        radius = rr,
                        center = c,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(
                    if (listening) {
                        Brush.linearGradient(listOf(RosePulse, VioletGlow))
                    } else {
                        Brush.linearGradient(listOf(CyanGlow, IndigoGlow))
                    }
                )
                .border(
                    width = if (listening) 2.dp else 1.dp,
                    color = Color.White.copy(alpha = if (listening) 0.78f else 0.36f),
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(22.dp)) {
                if (listening) {
                    drawStopSquareIcon(Color.White)
                } else {
                    drawMicIcon(NavyBg)
                }
            }
        }
    }
}

@Composable
fun GradientSendButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "sendScale"
    )

    Box(
        modifier = modifier
            .size(46.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                if (enabled) {
                    Brush.linearGradient(listOf(CyanGlow, VioletGlow))
                } else {
                    Brush.linearGradient(listOf(Color(0xFF192748), Color(0xFF141D38)))
                }
            )
            .border(
                1.dp,
                if (enabled) Color.White.copy(alpha = 0.32f) else GlassBorder,
                CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(19.dp)) {
            drawSendIcon(if (enabled) Color.White else TextMuted)
        }
    }
}

@Composable
private fun dialogMaxHeight(): Dp {
    val screenH = LocalConfiguration.current.screenHeightDp
    return (screenH * 0.56f).dp.coerceIn(220.dp, 500.dp)
}

@Composable
private fun ScrollableDialogContent(content: @Composable ColumnScope.() -> Unit) {
    val maxH = dialogMaxHeight()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxH)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun GoogleLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.19f
        val pad = strokeW * 0.55f
        val arcSize = Size(w - pad * 2f, h - pad * 2f)
        val tl = Offset(pad, pad)
        val style = Stroke(width = strokeW, cap = StrokeCap.Butt)

        // Red (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 215f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = style
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = style
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 97f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = style
        )
        // Blue (right arc + crossbar)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 47f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = style
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(w * 0.50f, h * 0.50f),
            end = Offset(w - pad * 0.5f, h * 0.50f),
            strokeWidth = strokeW,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
fun SettingsDialog(
    initialKey: String,
    voice: String,
    bubbleOn: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onAccessibility: () -> Unit,
    onBubbleToggle: () -> Unit
) {
    var key by remember { mutableStateOf(initialKey) }
    var selectedVoice by remember { mutableStateOf(voice) }
    val voices = listOf("Charon", "Puck", "Fenrir")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Settings", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            ScrollableDialogContent {
                SecretField("API Key", key, { key = it })
                Text("Voice (Gemini TTS)", color = IceCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    voices.forEach { v ->
                        val sel = selectedVoice == v
                        Surface(
                            color = if (sel) CyanGlow else CardBg,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .border(1.dp, if (sel) Color.White.copy(alpha = 0.25f) else GlassBorder, RoundedCornerShape(20.dp))
                                .clickable { selectedVoice = v }
                        ) {
                            Text(
                                v,
                                color = if (sel) NavyBg else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onAccessibility,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Accessibility permission", color = IceCyan)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Floating bubble", color = Color.White, fontSize = 14.sp)
                    GlassTogglePill(
                        label = if (bubbleOn) "On" else "Off",
                        checked = bubbleOn,
                        onCheckedChange = { onBubbleToggle() }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(key, selectedVoice) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = IceCyan)
            }
        }
    )
}

@Composable
fun ConfirmDialog(message: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Confirm action?", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            ScrollableDialogContent {
                Text(message, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = onYes,
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Yes, do it", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onNo) { Text("No, stop", color = RosePulse) }
        }
    )
}

@Composable
fun FlashcardsDialog(cards: List<Pair<String, String>>, onDismiss: () -> Unit) {
    var index by remember { mutableStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    if (cards.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = DialogSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Flashcards", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("No cards yet.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("Close", color = IceCyan) }
            }
        )
        return
    }
    val card = cards[index]
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Flashcards", color = Color.White, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(VioletGlow.copy(alpha = 0.22f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        "${index + 1} / ${cards.size}",
                        color = SoftMagenta,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            ScrollableDialogContent {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                if (flipped) listOf(Color(0xFF0E2942), Color(0xFF1A1F47))
                                else listOf(Color(0xFF162246), Color(0xFF211648))
                            )
                        )
                        .border(
                            1.5.dp,
                            Brush.linearGradient(
                                if (flipped) listOf(CyanGlow, AuroraMint)
                                else listOf(VioletGlow, CyanGlow)
                            ),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { flipped = !flipped }
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (flipped) "ANSWER" else "QUESTION",
                            color = if (flipped) AuroraMint else SoftMagenta,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = if (flipped) card.second else card.first,
                            color = Color.White,
                            fontSize = 17.sp,
                            lineHeight = 23.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Text(
                    "Tap the card to flip it",
                    color = TextMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            index = (index - 1 + cards.size) % cards.size
                            flipped = false
                        },
                        enabled = cards.size > 1,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Previous", color = IceCyan)
                    }
                    OutlinedButton(
                        onClick = {
                            index = (index + 1) % cards.size
                            flipped = false
                        },
                        enabled = cards.size > 1,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Next", color = IceCyan)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = IceCyan) }
        }
    )
}

@Composable
fun AccessibilityGuideDialog(
    onOpenAppInfo: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val steps = listOf(
        "Tap \"Open App Info\" below",
        "Tap the menu icon at the top right",
        "Choose \"Allow restricted settings\"",
        "Then open Accessibility settings and turn Deeli AI on"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Accessibility permission", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            ScrollableDialogContent {
                Text(
                    "Android blocks sideloaded apps at first, so you may see \"Restricted setting\". This is a one-time step:",
                    color = TextSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                )
                steps.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBg)
                            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(AuroraMint.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${idx + 1}",
                                color = AuroraMint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(step, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedButton(
                    onClick = onOpenAppInfo,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Open App Info", color = IceCyan)
                }
                Button(
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyBg),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Open Accessibility settings", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = IceCyan) }
        }
    )
}

@Composable
private fun ChipRow(options: List<String>, selected: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { opt ->
                    val sel = opt == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (sel) Brush.linearGradient(listOf(CyanGlow, SkyBlue))
                                else Brush.linearGradient(listOf(CardBg, Color(0xFF0D1730)))
                            )
                            .border(
                                1.dp,
                                if (sel) Color.White.copy(alpha = 0.30f) else GlassBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onPick(opt) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            opt,
                            color = if (sel) NavyBg else Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SecretField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    password: Boolean = true
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = IceCyan, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF070E20))
                .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White, fontSize = 14.sp),
            singleLine = true,
            cursorBrush = SolidColor(CyanGlow),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Text)
        )
    }
}

@Composable
fun ProviderSettingsDialog(
    provider: AiProvider,
    model: String,
    keyPools: Map<AiProvider, List<ProviderKey>>,
    voice: String,
    bubbleOn: Boolean,
    testResult: String,
    serverMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (AiProvider, String, Map<AiProvider, List<ProviderKey>>, String, Boolean) -> Unit,
    onTest: (AiProvider, ProviderKey, String, (String) -> Unit) -> Unit,
    onAccessibility: () -> Unit,
    onBubbleToggle: () -> Unit
) {
    var selProvider by remember { mutableStateOf(provider) }
    var selModel by remember { mutableStateOf(model) }
    var pools by remember { mutableStateOf(keyPools) }
    var selVoice by remember { mutableStateOf(voice) }
    var selServerMode by remember { mutableStateOf(serverMode) }
    var newLabel by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    var customBaseUrl by remember {
        mutableStateOf(AppPrefs.str(ctx, "custom_base_url", AiProviders.DEFAULT_CUSTOM_BASE_URL))
    }
    var customModel by remember {
        mutableStateOf(AppPrefs.str(ctx, "custom_model", AiProviders.DEFAULT_CUSTOM_MODEL))
    }
    val currentKeys = pools[selProvider].orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Settings", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            ScrollableDialogContent {
                Text("Mode", color = IceCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ChipRow(
                    listOf("Server mode (no key needed)", "My own keys"),
                    if (selServerMode) "Server mode (no key needed)" else "My own keys"
                ) {
                    selServerMode = it.startsWith("Server")
                }
                Text(
                    "Server mode: just log in, no API key needed. If the server is busy, your own keys below are used as backup.",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )

                Text("AI Provider", color = IceCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ChipRow(AiProvider.values().map { it.displayName }, selProvider.displayName) { name ->
                    selProvider = AiProvider.values().first { it.displayName == name }
                    selModel = selProvider.defaultModel
                }
                PROVIDER_NOTES[selProvider]?.let { note ->
                    Text(
                        note,
                        color = IceCyan.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }

                if (selProvider == AiProvider.CUSTOM) {
                    SecretField("Custom Base URL (e.g. http://localhost:11434/v1)", customBaseUrl, {
                        customBaseUrl = it
                        AppPrefs.putStr(ctx, "custom_base_url", it)
                    }, password = false)
                    SecretField("Custom Model (e.g. llama3.2)", customModel, {
                        customModel = it
                        AppPrefs.putStr(ctx, "custom_model", it)
                        selModel = it.ifBlank { AiProviders.DEFAULT_CUSTOM_MODEL }
                    }, password = false)
                }

                Text("Model", color = IceCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ChipRow(selProvider.freeModels, selModel) { selModel = it }
                Text(
                    "Free daily limits (approx, per project): Flash-Lite ~500/day, Helium/Flash ~20/day. Chat uses the light model; the agent uses Helium for hard tasks. Local commands use no key at all.",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )

                Text(
                    "${selProvider.displayName} API keys (add more than one; if one hits its limit, the next is used automatically)",
                    color = IceCyan,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                )
                if (currentKeys.isEmpty()) {
                    Text("No key yet for ${selProvider.displayName}.", color = TextMuted, fontSize = 12.5.sp)
                }
                currentKeys.forEachIndexed { index, pk ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBg)
                            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "${pk.label}  ${pk.masked}  •  ${pk.status}",
                            color = if (pk.status == "Working") Color.White else Color(0xFFFCA5A5),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onTest(selProvider, pk, selModel) { status ->
                                        val updated = currentKeys.toMutableList()
                                        updated[index] = pk.copy(
                                            status = status,
                                            cooldownUntil = if (status == "Limit reached") System.currentTimeMillis() + 3600000L else 0L
                                        )
                                        pools = pools + (selProvider to updated)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Test", color = IceCyan, fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = {
                                    pools = pools + (selProvider to currentKeys.filterIndexed { i, _ -> i != index })
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Remove", color = RosePulse, fontSize = 12.sp) }
                        }
                    }
                }

                SecretField("Label (e.g. My key, Brother key)", newLabel, { newLabel = it }, password = false)
                SecretField("New ${selProvider.displayName} API key", newKey, { newKey = it })
                OutlinedButton(
                    onClick = {
                        if (newKey.isNotBlank()) {
                            val label = newLabel.ifBlank { "Key " + (currentKeys.size + 1) }
                            pools = pools + (selProvider to currentKeys + ProviderKey(label, newKey.trim()))
                            newKey = ""
                            newLabel = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Add key", color = IceCyan) }

                if (testResult.isNotBlank()) {
                    Text(
                        testResult,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardBg)
                            .padding(10.dp)
                    )
                }

                Text("Voice (Gemini TTS, needs a Gemini key)", color = IceCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ChipRow(listOf("Charon", "Puck", "Fenrir"), selVoice) { selVoice = it }

                OutlinedButton(
                    onClick = onAccessibility,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Accessibility permission", color = IceCyan)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Floating bubble", color = Color.White, fontSize = 14.sp)
                    GlassTogglePill(
                        label = if (bubbleOn) "On" else "Off",
                        checked = bubbleOn,
                        onCheckedChange = { onBubbleToggle() }
                    )
                }

                Text(
                    "Keys are encrypted on this phone, linked to your account, and only the last 4 characters are shown. A key that hits its limit rests for 1 hour while other keys keep working.",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    var finalPools = pools
                    if (newKey.isNotBlank()) {
                        val label = newLabel.ifBlank { "Key " + (currentKeys.size + 1) }
                        finalPools = pools + (selProvider to currentKeys + ProviderKey(label, newKey.trim()))
                    }
                    if (selProvider == AiProvider.CUSTOM) {
                        AppPrefs.putStr(ctx, "custom_base_url", customBaseUrl.trim().ifBlank { AiProviders.DEFAULT_CUSTOM_BASE_URL })
                        AppPrefs.putStr(ctx, "custom_model", customModel.trim().ifBlank { AiProviders.DEFAULT_CUSTOM_MODEL })
                    }
                    onSave(selProvider, selModel, finalPools, selVoice, selServerMode)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyBg),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = IceCyan) } }
    )
}

@Composable
fun AccountDialog(
    account: Account?,
    message: String,
    onDismiss: () -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onLogout: () -> Unit,
    onGoogleLogin: () -> Unit = {}
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var registerMode by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Account", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            ScrollableDialogContent {
                if (account != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardBg)
                            .border(1.dp, CyanGlow.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(CyanGlow, VioletGlow))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (account.name.trim().firstOrNull()?.uppercaseChar() ?: 'U').toString(),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Logged in as ${account.name}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp
                            )
                            Text(account.email, color = IceCyan, fontSize = 12.5.sp)
                        }
                    }
                    Text(
                        "Your API keys, voice and history are saved with this account on this phone. Next login brings them back automatically.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Log out", color = RosePulse, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        if (registerMode) "Create your account" else "Welcome back",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )

                    // Prominent white Continue with Google button
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(14.dp))
                            .clickable(onClick = onGoogleLogin)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            GoogleLogoMark(modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                color = Color(0xFF1F2937),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp
                            )
                        }
                    }

                    // Clean "or" divider
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.16f))
                        )
                        Text(
                            text = "or",
                            color = TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.16f))
                        )
                    }

                    if (registerMode) SecretField("Name", name, { name = it }, password = false)
                    SecretField("Email", email, { email = it }, password = false)
                    SecretField("Password", password, { password = it })

                    if (message.isNotBlank()) {
                        Text(
                            message,
                            color = if (message.contains("being set up", ignoreCase = true)) IceCyan else Color(0xFFFCA5A5),
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }

                    Button(
                        onClick = {
                            if (registerMode) onRegister(name, email, password) else onLogin(email, password)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyBg),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            if (registerMode) "Create account" else "Log in",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                        )
                    }
                    TextButton(
                        onClick = { registerMode = !registerMode },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (registerMode) "Already have an account? Log in" else "New here? Create account",
                            color = IceCyan,
                            fontSize = 13.sp
                        )
                    }
                    Text(
                        "Guest mode works without login. Server mode uses the Deeli AI Cloudflare server with encrypted local token storage; your own API keys stay encrypted on this phone.",
                        color = TextMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = IceCyan) } }
    )
}

@Composable
fun HistoryDialog(history: List<Pair<String, String>>, onDismiss: () -> Unit, onClear: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Chat History", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            ScrollableDialogContent {
                if (history.isEmpty()) {
                    Text("No saved chats yet.", color = TextMuted, fontSize = 13.5.sp)
                }
                history.takeLast(40).forEach { (role, text) ->
                    val isUser = role == "user"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isUser) CyanGlow.copy(alpha = 0.12f) else CardBg)
                            .border(
                                1.dp,
                                if (isUser) CyanGlow.copy(alpha = 0.25f) else GlassBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isUser) "YOU" else "DEELI",
                            color = if (isUser) IceCyan else SoftMagenta,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = text,
                            color = Color.White,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClear) { Text("Clear", color = RosePulse) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = IceCyan) } }
    )
}

@Composable
fun RemindersDialog(
    reminders: List<String>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onClear: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Reminders", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            ScrollableDialogContent {
                if (reminders.isEmpty()) {
                    Text(
                        "No reminders yet. Say: \"Remind me to call Ali\" or add one below.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
                reminders.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBg)
                            .border(1.dp, RosePulse.copy(alpha = 0.26f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(RosePulse)
                        )
                        Text(item, color = Color.White, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                    }
                }
                SecretField("New reminder", text, { text = it }, password = false)
                Button(
                    onClick = {
                        if (text.isNotBlank()) {
                            onAdd(text.trim())
                            text = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyBg),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Add reminder", fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = { TextButton(onClick = onClear) { Text("Clear all", color = RosePulse) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = IceCyan) } }
    )
}

// -------------------------------------------------------------------------
// Crisp Canvas-drawn vector-style glyphs (no external assets, no emojis)
// -------------------------------------------------------------------------

private fun DrawScope.drawFeatureGlyph(glyph: FeatureGlyph, color: Color) {
    when (glyph) {
        FeatureGlyph.MIC -> drawMicIcon(color)
        FeatureGlyph.ACCESS -> drawAccessIcon(color)
        FeatureGlyph.DOCUMENT -> drawDocumentIcon(color)
        FeatureGlyph.STUDY -> drawStudyIcon(color)
        FeatureGlyph.HISTORY -> drawHistoryIcon(color)
        FeatureGlyph.BELL -> drawBellIcon(color)
        FeatureGlyph.USER -> drawUserIcon(color)
        FeatureGlyph.PROVIDER -> drawSparkleIcon(color)
    }
}

private fun DrawScope.drawMicIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    // Capsule body
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.34f, h * 0.10f),
        size = Size(w * 0.32f, h * 0.48f),
        cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
    )
    // U-shaped cradle
    drawArc(
        color = color,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.20f, h * 0.26f),
        size = Size(w * 0.60f, h * 0.46f),
        style = Stroke(width = sw, cap = StrokeCap.Round)
    )
    // Stand stem & base
    drawLine(
        color = color,
        start = Offset(w * 0.50f, h * 0.72f),
        end = Offset(w * 0.50f, h * 0.89f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(w * 0.33f, h * 0.89f),
        end = Offset(w * 0.67f, h * 0.89f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawStopSquareIcon(color: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.24f, h * 0.24f),
        size = Size(w * 0.52f, h * 0.52f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
    )
}

private fun DrawScope.drawAccessIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    // Outer ring
    drawCircle(
        color = color,
        radius = w * 0.40f,
        center = Offset(w * 0.5f, h * 0.5f),
        style = Stroke(width = sw)
    )
    // Head
    drawCircle(
        color = color,
        radius = w * 0.08f,
        center = Offset(w * 0.5f, h * 0.30f)
    )
    // Arms
    drawLine(
        color = color,
        start = Offset(w * 0.28f, h * 0.46f),
        end = Offset(w * 0.72f, h * 0.46f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
    // Torso
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.46f),
        end = Offset(w * 0.5f, h * 0.62f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
    // Legs
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.62f),
        end = Offset(w * 0.37f, h * 0.77f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.62f),
        end = Offset(w * 0.63f, h * 0.77f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawDocumentIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.20f, h * 0.12f),
        size = Size(w * 0.60f, h * 0.76f),
        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        style = Stroke(width = sw)
    )
    drawLine(
        color = color,
        start = Offset(w * 0.34f, h * 0.34f),
        end = Offset(w * 0.66f, h * 0.34f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(w * 0.34f, h * 0.52f),
        end = Offset(w * 0.66f, h * 0.52f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(w * 0.34f, h * 0.70f),
        end = Offset(w * 0.54f, h * 0.70f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawStudyIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    // Back stacked card
    drawRoundRect(
        color = color.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.26f, h * 0.12f),
        size = Size(w * 0.58f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        style = Stroke(width = sw * 0.85f)
    )
    // Front card
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.14f, h * 0.28f),
        size = Size(w * 0.60f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        style = Stroke(width = sw)
    )
    // Lines on front card
    drawLine(
        color = color,
        start = Offset(w * 0.28f, h * 0.50f),
        end = Offset(w * 0.60f, h * 0.50f),
        strokeWidth = sw * 0.85f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(w * 0.28f, h * 0.66f),
        end = Offset(w * 0.48f, h * 0.66f),
        strokeWidth = sw * 0.85f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawHistoryIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    val c = Offset(w * 0.5f, h * 0.5f)
    drawCircle(
        color = color,
        radius = w * 0.39f,
        center = c,
        style = Stroke(width = sw)
    )
    // Clock hands
    drawLine(
        color = color,
        start = c,
        end = Offset(w * 0.5f, h * 0.29f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = c,
        end = Offset(w * 0.66f, h * 0.58f),
        strokeWidth = sw,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawBellIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    val bellPath = Path().apply {
        moveTo(w * 0.20f, h * 0.72f)
        lineTo(w * 0.80f, h * 0.72f)
        lineTo(w * 0.72f, h * 0.58f)
        lineTo(w * 0.72f, h * 0.40f)
        cubicTo(w * 0.72f, h * 0.22f, w * 0.62f, h * 0.14f, w * 0.50f, h * 0.14f)
        cubicTo(w * 0.38f, h * 0.14f, w * 0.28f, h * 0.22f, w * 0.28f, h * 0.40f)
        lineTo(w * 0.28f, h * 0.58f)
        close()
    }
    drawPath(
        path = bellPath,
        color = color,
        style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawArc(
        color = color,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.40f, h * 0.70f),
        size = Size(w * 0.20f, h * 0.16f),
        style = Stroke(width = sw, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawUserIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawCircle(
        color = color,
        radius = w * 0.18f,
        center = Offset(w * 0.50f, h * 0.32f),
        style = Stroke(width = sw)
    )
    drawArc(
        color = color,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(w * 0.16f, h * 0.54f),
        size = Size(w * 0.68f, h * 0.56f),
        style = Stroke(width = sw, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSparkleIcon(color: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val p = Path().apply {
        moveTo(cx, h * 0.08f)
        quadraticTo(cx, cy, w * 0.92f, cy)
        quadraticTo(cx, cy, cx, h * 0.92f)
        quadraticTo(cx, cy, w * 0.08f, cy)
        quadraticTo(cx, cy, cx, h * 0.08f)
        close()
    }
    drawPath(path = p, color = color)
}

private fun DrawScope.drawSendIcon(color: Color) {
    val w = size.width
    val h = size.height
    val p = Path().apply {
        moveTo(w * 0.12f, h * 0.50f)
        lineTo(w * 0.88f, h * 0.16f)
        lineTo(w * 0.64f, h * 0.86f)
        lineTo(w * 0.44f, h * 0.56f)
        close()
    }
    drawPath(path = p, color = color)
}

private fun DrawScope.drawChevronIcon(color: Color) {
    val w = size.width
    val h = size.height
    val p = Path().apply {
        moveTo(w * 0.32f, h * 0.18f)
        lineTo(w * 0.68f, h * 0.50f)
        lineTo(w * 0.32f, h * 0.82f)
    }
    drawPath(
        path = p,
        color = color,
        style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawGearIcon(color: Color) {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.5f)
    val sw = w * 0.12f
    drawCircle(
        color = color,
        radius = w * 0.25f,
        center = c,
        style = Stroke(width = sw)
    )
    for (i in 0 until 8) {
        val a = (i * 45.0 * Math.PI / 180.0).toFloat()
        drawLine(
            color = color,
            start = Offset(c.x + w * 0.29f * cos(a), c.y + h * 0.29f * sin(a)),
            end = Offset(c.x + w * 0.44f * cos(a), c.y + h * 0.44f * sin(a)),
            strokeWidth = sw * 1.05f,
            cap = StrokeCap.Round
        )
    }
}
