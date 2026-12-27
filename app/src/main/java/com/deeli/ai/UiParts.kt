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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ChatMessage(val fromUser: Boolean, val text: String)

// ---------------------------------------------------------------------------
// Quantum Orb Lab v0.13.0 — Unified Design Tokens
// ---------------------------------------------------------------------------
val NavyBg = Color(0xFF050914)
val CyanGlow = Color(0xFF22D3EE)
val VioletGlow = Color(0xFF8B5CF6)
val CardBg = Color(0xFF0A1328)

internal val DialogSurface = Color(0xFF070E20)
internal val DeepNavyTop = Color(0xFF070F24)
internal val DeepNavyBottom = Color(0xFF040612)
internal val GlassSurfaceTop = Color(0xFF102244)
internal val GlassSurfaceBottom = Color(0xFF070F22)
internal val IceCyan = Color(0xFF67E8F9)
internal val SoftMagenta = Color(0xFFC084FC)
internal val AuroraMint = Color(0xFF34D399)
internal val RosePulse = Color(0xFFF472B6)
internal val AmberWarm = Color(0xFFFBBF24)
internal val SkyBlue = Color(0xFF38BDF8)
internal val IndigoGlow = Color(0xFF6366F1)
internal val AlertRed = Color(0xFFFB7185)
internal val TextPrimary = Color(0xFFF0F9FF)
internal val TextSecondary = Color(0xFFCBD5E1)
internal val TextMuted = Color(0xFF7D93B2)
internal val GlassBorder = Color(0x2E67E8F9)
internal val RecessedBg = Color(0xFF040A18)
internal val GridLineTint = Color(0xFF1B3A5E)

private val StarCoords = listOf(
    Triple(0.06f, 0.05f, 1.3f),
    Triple(0.19f, 0.09f, 0.9f),
    Triple(0.35f, 0.04f, 1.0f),
    Triple(0.54f, 0.08f, 1.4f),
    Triple(0.73f, 0.05f, 1.0f),
    Triple(0.90f, 0.10f, 1.5f),
    Triple(0.12f, 0.19f, 0.9f),
    Triple(0.45f, 0.16f, 0.8f),
    Triple(0.82f, 0.21f, 1.2f),
    Triple(0.04f, 0.32f, 1.2f),
    Triple(0.27f, 0.27f, 0.9f),
    Triple(0.67f, 0.29f, 1.0f),
    Triple(0.94f, 0.35f, 1.0f),
    Triple(0.16f, 0.43f, 0.8f),
    Triple(0.50f, 0.41f, 1.2f),
    Triple(0.80f, 0.46f, 0.8f),
    Triple(0.09f, 0.57f, 1.1f),
    Triple(0.34f, 0.60f, 0.8f),
    Triple(0.63f, 0.55f, 1.3f),
    Triple(0.89f, 0.62f, 0.9f),
    Triple(0.06f, 0.74f, 1.0f),
    Triple(0.41f, 0.77f, 1.2f),
    Triple(0.72f, 0.72f, 0.9f),
    Triple(0.91f, 0.80f, 1.3f),
    Triple(0.24f, 0.87f, 1.0f),
    Triple(0.59f, 0.89f, 1.1f),
    Triple(0.84f, 0.93f, 0.8f),
    Triple(0.15f, 0.94f, 0.9f),
    Triple(0.48f, 0.66f, 0.8f),
    Triple(0.77f, 0.38f, 1.1f)
)

// ---------------------------------------------------------------------------
// Shared Scientific Modifiers & Primitives (reused across all screens)
// ---------------------------------------------------------------------------

internal fun DrawScope.drawCornerTicks(
    color: Color,
    tickLenPx: Float,
    strokePx: Float,
    insetPx: Float = 0f
) {
    val l = insetPx
    val t = insetPx
    val r = size.width - insetPx
    val b = size.height - insetPx
    val len = tickLenPx.coerceAtMost(minOf(size.width, size.height) * 0.28f)
    // Top-left
    drawLine(color, Offset(l, t + len), Offset(l, t), strokeWidth = strokePx, cap = StrokeCap.Round)
    drawLine(color, Offset(l, t), Offset(l + len, t), strokeWidth = strokePx, cap = StrokeCap.Round)
    // Top-right
    drawLine(color, Offset(r - len, t), Offset(r, t), strokeWidth = strokePx, cap = StrokeCap.Round)
    drawLine(color, Offset(r, t), Offset(r, t + len), strokeWidth = strokePx, cap = StrokeCap.Round)
    // Bottom-left
    drawLine(color, Offset(l, b - len), Offset(l, b), strokeWidth = strokePx, cap = StrokeCap.Round)
    drawLine(color, Offset(l, b), Offset(l + len, b), strokeWidth = strokePx, cap = StrokeCap.Round)
    // Bottom-right
    drawLine(color, Offset(r - len, b), Offset(r, b), strokeWidth = strokePx, cap = StrokeCap.Round)
    drawLine(color, Offset(r, b), Offset(r, b - len), strokeWidth = strokePx, cap = StrokeCap.Round)
}

internal fun Modifier.quantumGlassPanel(
    accent: Color = CyanGlow,
    secondaryAccent: Color = VioletGlow,
    cornerRadius: Dp = 16.dp,
    fillAlpha: Float = 0.78f,
    borderAlpha: Float = 0.36f,
    showCornerTicks: Boolean = true,
    tickLength: Dp = 9.dp,
    showTopHighlight: Boolean = true
): Modifier = composed {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    this
        .clip(shape)
        .drawWithCache {
            val cr = cornerRadius.toPx()
            val strokePx = 1.dp.toPx()
            val tickPx = tickLength.toPx()
            val bgBrush = Brush.linearGradient(
                colors = listOf(
                    GlassSurfaceTop.copy(alpha = fillAlpha),
                    CardBg.copy(alpha = (fillAlpha + 0.08f).coerceAtMost(0.95f)),
                    GlassSurfaceBottom.copy(alpha = (fillAlpha + 0.12f).coerceAtMost(0.97f))
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
            val borderBrush = Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = borderAlpha),
                    Color.White.copy(alpha = 0.09f),
                    secondaryAccent.copy(alpha = borderAlpha * 0.78f)
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
            val cornerGlow = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.08f, size.height * 0.05f),
                radius = maxOf(size.width, size.height) * 0.75f
            )
            onDrawBehind {
                drawRoundRect(brush = bgBrush, cornerRadius = CornerRadius(cr, cr))
                drawRoundRect(brush = cornerGlow, cornerRadius = CornerRadius(cr, cr))
                if (showTopHighlight) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(cr, strokePx * 0.8f),
                        end = Offset(size.width - cr, strokePx * 0.8f),
                        strokeWidth = strokePx
                    )
                }
                drawRoundRect(
                    brush = borderBrush,
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = strokePx)
                )
                if (showCornerTicks) {
                    drawCornerTicks(
                        color = accent.copy(alpha = 0.72f),
                        tickLenPx = tickPx,
                        strokePx = 1.5.dp.toPx(),
                        insetPx = 1.dp.toPx()
                    )
                }
            }
        }
}

@Composable
internal fun InstrumentLabel(
    text: String,
    accent: Color = CyanGlow,
    showDot: Boolean = true,
    rightTag: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Text(
            text = text.uppercase(),
            color = accent.copy(alpha = 0.92f),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.34f), Color.Transparent)
                    )
                )
        )
        if (!rightTag.isNullOrBlank()) {
            Text(
                text = rightTag.uppercase(),
                color = TextMuted,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.9.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun LabDialogFrame(
    code: String,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accent: Color = CyanGlow,
    secondaryAccent: Color = VioletGlow,
    maxHeightFraction: Float = 0.80f,
    scrollable: Boolean = true,
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val maxH = (LocalConfiguration.current.screenHeightDp * maxHeightFraction).dp.coerceIn(260.dp, 680.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth(0.94f)
                .imePadding()
                .heightIn(max = maxH)
                .quantumGlassPanel(
                    accent = accent,
                    secondaryAccent = secondaryAccent,
                    cornerRadius = 22.dp,
                    fillAlpha = 0.93f,
                    borderAlpha = 0.50f,
                    showCornerTicks = true,
                    tickLength = 14.dp
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Instrument panel header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 34.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Brush.verticalGradient(listOf(accent, secondaryAccent)))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = code.uppercase(),
                            color = accent.copy(alpha = 0.90f),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = title,
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                color = TextMuted,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0E1B36))
                            .border(1.dp, accent.copy(alpha = 0.34f), CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(12.dp)) {
                            drawCloseIcon(IceCyan)
                        }
                    }
                }

                // Hairline holographic divider
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.55f), secondaryAccent.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Body (single scroll surface)
                val bodyMod = if (scrollable) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                } else {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                }
                Column(
                    modifier = bodyMod,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )

                if (footer != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, GlassBorder, Color.Transparent)
                                )
                            )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = footer
                    )
                }
            }
        }
    }
}

@Composable
internal fun LabButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentStart: Color = CyanGlow,
    accentEnd: Color = IndigoGlow,
    contentColor: Color = TextPrimary,
    height: Dp = 44.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "labBtnScale"
    )
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .height(height)
            .scale(scale)
            .clip(shape)
            .background(
                if (enabled) Brush.horizontalGradient(listOf(accentStart, accentEnd))
                else Brush.horizontalGradient(listOf(Color(0xFF13203A), Color(0xFF0E1730)))
            )
            .border(
                1.dp,
                if (enabled) Color.White.copy(alpha = 0.28f) else GlassBorder,
                shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) contentColor else TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun LabOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = CyanGlow,
    height: Dp = 42.dp
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(accent.copy(alpha = if (enabled) 0.08f else 0.03f))
            .border(
                1.dp,
                accent.copy(alpha = if (enabled) 0.42f else 0.16f),
                shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) accent else TextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun LabSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color = CyanGlow,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "labSwitchThumb"
    )
    val trackBg by animateColorAsState(
        targetValue = if (checked) accent.copy(alpha = 0.26f) else Color(0xFF0E1A33),
        animationSpec = tween(220),
        label = "labSwitchBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) accent.copy(alpha = 0.85f) else GlassBorder,
        animationSpec = tween(220),
        label = "labSwitchBorder"
    )
    Box(
        modifier = modifier
            .size(width = 42.dp, height = 24.dp)
            .clip(RoundedCornerShape(50))
            .background(trackBg)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) accent else TextMuted)
        )
    }
}

@Composable
internal fun LabTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    password: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    accent: Color = CyanGlow,
    monospace: Boolean = false
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label.uppercase(),
                color = IceCyan.copy(alpha = 0.85f),
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(RecessedBg)
                .border(
                    1.dp,
                    if (value.isNotEmpty()) accent.copy(alpha = 0.56f) else GlassBorder,
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 12.dp, vertical = 11.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    color = TextMuted.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                    lineHeight = 19.sp
                ),
                singleLine = singleLine,
                maxLines = maxLines,
                cursorBrush = SolidColor(accent),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else KeyboardType.Text
                )
            )
        }
    }
}

@Composable
internal fun LabChipGrid(
    options: List<String>,
    selected: String,
    accent: Color = CyanGlow,
    onPick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        options.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                row.forEach { opt ->
                    val sel = opt == selected
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(
                                if (sel) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.28f), VioletGlow.copy(alpha = 0.22f)))
                                else Brush.horizontalGradient(listOf(CardBg.copy(alpha = 0.8f), RecessedBg))
                            )
                            .border(
                                1.dp,
                                if (sel) accent.copy(alpha = 0.85f) else GlassBorder,
                                shape
                            )
                            .clickable { onPick(opt) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = opt,
                            color = if (sel) IceCyan else TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Cosmic Scientific Lab Background (Single Canvas pass, zero bitmaps)
// ---------------------------------------------------------------------------
@Composable
fun CosmicBackground(modifier: Modifier = Modifier) {
    // Static background: drawn once, no per-frame redraw (itel P55 perf).
    val twinkle = 0.55f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Deep dark navy vertical gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(DeepNavyTop, NavyBg, DeepNavyBottom)
            )
        )

        // Subtle atmospheric cyan/violet aurora pockets
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CyanGlow.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(w * 0.15f, h * 0.12f),
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = Offset(w * 0.15f, h * 0.12f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(VioletGlow.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.28f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.88f, h * 0.28f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(IndigoGlow.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.44f),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(w * 0.50f, h * 0.44f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CyanGlow.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.86f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.50f, h * 0.86f)
        )

        // Scientific blueprint grid + subtle crosshair nodes
        val step = 48.dp.toPx()
        val gridStroke = 0.6.dp.toPx()
        val gridColor = GridLineTint.copy(alpha = 0.22f)
        val crossColor = IceCyan.copy(alpha = 0.18f)
        val crossHalf = 3.dp.toPx()
        var gx = step
        while (gx < w) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = gridStroke)
            gx += step
        }
        var gy = step
        while (gy < h) {
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = gridStroke)
            gy += step
        }
        var ix = step
        var colIdx = 0
        while (ix < w) {
            var iy = step
            var rowIdx = 0
            while (iy < h) {
                if ((colIdx + rowIdx) % 3 == 0) {
                    drawLine(crossColor, Offset(ix - crossHalf, iy), Offset(ix + crossHalf, iy), strokeWidth = 0.9.dp.toPx())
                    drawLine(crossColor, Offset(ix, iy - crossHalf), Offset(ix, iy + crossHalf), strokeWidth = 0.9.dp.toPx())
                }
                iy += step
                rowIdx++
            }
            ix += step
            colIdx++
        }

        // Twinkling lab starfield
        StarCoords.forEachIndexed { i, (sx, sy, sr) ->
            val phase = if (i % 2 == 0) twinkle else 1f - twinkle
            val alpha = 0.12f + 0.38f * phase * ((i % 3 + 1) / 3f)
            val color = when (i % 4) {
                0 -> IceCyan
                1 -> Color.White
                2 -> SoftMagenta
                else -> SkyBlue
            }
            val pos = Offset(w * sx, h * sy)
            val dotR = sr.dp.toPx() * 0.68f
            if (sr >= 1.28f) {
                drawCircle(color = color.copy(alpha = alpha * 0.22f), radius = dotR * 3.0f, center = pos)
            }
            drawCircle(color = color.copy(alpha = alpha), radius = dotR, center = pos)
        }
    }
}

// ---------------------------------------------------------------------------
// Home Header — Top App Bar + Greeting Hero (Quantum Orb Lab reference)
// ---------------------------------------------------------------------------
@Composable
fun HomeHeader(
    greeting: String,
    accountName: String?,
    modeLabel: String,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
    onNotifications: (() -> Unit)? = null,
    hasNotifications: Boolean = false
) {
    val parts = remember(greeting, accountName) {
        val commaIdx = greeting.indexOf(',')
        if (commaIdx > 0) {
            val lead = greeting.substring(0, commaIdx + 1).trim()
            val nm = greeting.substring(commaIdx + 1).trim().ifBlank { accountName?.trim().orEmpty().ifBlank { "Explorer" } }
            lead to nm
        } else {
            greeting to (accountName?.trim().orEmpty().ifBlank { "Explorer" })
        }
    }
    val initial = (accountName?.trim()?.firstOrNull()?.uppercaseChar() ?: parts.second.firstOrNull()?.uppercaseChar() ?: 'D').toString()
    val settingsInteraction = remember { MutableInteractionSource() }
    val settingsPressed by settingsInteraction.collectIsPressedAsState()
    val settingsScale by animateFloatAsState(
        targetValue = if (settingsPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "settingsScale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Unified top bar matching reference layout
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onMenu != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CardBg.copy(alpha = 0.78f))
                        .border(1.dp, GlassBorder, CircleShape)
                        .clickable(onClick = onMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        drawMenuIcon(IceCyan)
                    }
                }
            }

            // Glowing stylized "D" brand emblem
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF10244C), Color(0xFF1E1442))))
                    .border(
                        1.2.dp,
                        Brush.linearGradient(listOf(CyanGlow.copy(alpha = 0.85f), VioletGlow.copy(alpha = 0.85f))),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    drawBrandDIcon()
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Deeli",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = "AI",
                        color = CyanGlow,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.2).sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "VOICE ASSISTANT",
                        color = TextMuted,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.3.sp,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(CyanGlow)
                    )
                    Text(
                        text = modeLabel.uppercase(),
                        color = IceCyan.copy(alpha = 0.85f),
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Notifications bell glass circle
            if (onNotifications != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CardBg.copy(alpha = 0.78f))
                        .border(1.dp, GlassBorder, CircleShape)
                        .clickable(onClick = onNotifications),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        drawBellIcon(IceCyan)
                    }
                    if (hasNotifications) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .align(Alignment.TopEnd)
                                .offset(x = (-6).dp, y = 6.dp)
                                .clip(CircleShape)
                                .background(CyanGlow)
                        )
                    }
                }
            }

            // Avatar ring + Settings gear pill
            Row(
                modifier = Modifier
                    .scale(settingsScale)
                    .clip(RoundedCornerShape(50))
                    .background(CardBg.copy(alpha = 0.82f))
                    .border(
                        1.dp,
                        Brush.horizontalGradient(listOf(VioletGlow.copy(alpha = 0.55f), CyanGlow.copy(alpha = 0.42f))),
                        RoundedCornerShape(50)
                    )
                    .clickable(
                        interactionSource = settingsInteraction,
                        indication = null,
                        onClick = onSettings
                    )
                    .padding(start = 3.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CyanGlow, VioletGlow)))
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0E1B38)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawGearIcon(IceCyan)
                }
            }
        }

        // Greeting Hero Block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = parts.first,
                color = IceCyan.copy(alpha = 0.86f),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = parts.second,
                color = Color.White,
                fontSize = 36.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                lineHeight = 33.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "What shall we explore today?",
                color = IceCyan.copy(alpha = 0.92f),
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Status Pill + Live Waveform Visualizer (truthful voice-reactive strip)
// ---------------------------------------------------------------------------
@Composable
fun OrbStatusPill(
    statusText: String,
    listening: Boolean,
    thinking: Boolean,
    speaking: Boolean,
    modifier: Modifier = Modifier,
    voiceAmp: Float = 0f
) {
    val dotColor by animateColorAsState(
        targetValue = when {
            listening -> AuroraMint
            speaking -> RosePulse
            thinking -> SoftMagenta
            else -> CyanGlow
        },
        animationSpec = tween(280),
        label = "statusDotColor"
    )
    val headline = when {
        listening -> "Deeli is listening..."
        speaking -> "Deeli is speaking..."
        thinking -> "Processing signal..."
        else -> "Quantum Lab Ready"
    }

    val transition = rememberInfiniteTransition(label = "waveAnim")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (listening || speaking || thinking) 1100 else 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = headline,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (statusText.equals("Ready", ignoreCase = true)) "Ask anything. I'm ready to help." else statusText,
            color = if (listening || thinking || speaking) IceCyan else TextMuted,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // Sleek single-Canvas glowing waveform visualizer
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .height(22.dp)
                .padding(top = 2.dp)
        ) {
            val w = size.width
            val h = size.height
            val cy = h * 0.5f
            val bars = 40
            val barSpacing = w / bars
            val barW = (barSpacing * 0.48f).coerceAtLeast(1.5.dp.toPx())
            val activeGain = when {
                listening -> 0.55f + voiceAmp.coerceIn(0f, 1f) * 0.65f
                speaking -> 0.78f
                thinking -> 0.52f
                else -> 0.22f
            }
            // Baseline hairline
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, dotColor.copy(alpha = 0.28f), Color.Transparent)
                ),
                start = Offset(0f, cy),
                end = Offset(w, cy),
                strokeWidth = 0.9.dp.toPx()
            )
            for (i in 0 until bars) {
                val nx = i.toFloat() / (bars - 1)
                val envelope = sin(nx * PI.toFloat())
                val osc = abs(sin(nx * 14f + wavePhase) * cos(nx * 7f - wavePhase * 0.7f))
                val barH = (2.dp.toPx() + (h - 3.dp.toPx()) * envelope * (0.18f + 0.82f * osc) * activeGain).coerceAtMost(h)
                val barColor = lerp(CyanGlow, if (speaking) RosePulse else VioletGlow, nx)
                val bx = i * barSpacing + (barSpacing - barW) * 0.5f
                drawRoundRect(
                    color = barColor.copy(alpha = 0.35f + 0.60f * envelope),
                    topLeft = Offset(bx, cy - barH * 0.5f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Centerpiece Living Quantum Atom Orb (Single Canvas pass, 60fps safe)
// ---------------------------------------------------------------------------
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
        animationSpec = tween(320, easing = EaseInOutCubic),
        label = "orbListenMix"
    )
    val thinkMix by animateFloatAsState(
        targetValue = if (isThinking) 1f else 0f,
        animationSpec = tween(320, easing = EaseInOutCubic),
        label = "orbThinkMix"
    )
    val speakMix by animateFloatAsState(
        targetValue = if (isSpeaking) 1f else 0f,
        animationSpec = tween(320, easing = EaseInOutCubic),
        label = "orbSpeakMix"
    )

    val transition = rememberInfiniteTransition(label = "qOrb")
    val slowPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "slowPulse"
    )
    val fastPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(640, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fastPulse"
    )
    val spinOuter by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(10500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinOuter"
    )
    val spinInner by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinInner"
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple"
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val center = Offset(cx, cy)
        val minDim = minOf(size.width, size.height)
        val twoPi = (PI * 2.0).toFloat()

        val breath = slowPulse * (1f - activeMix) + (0.3f * slowPulse + 0.7f * fastPulse) * activeMix
        val intensity = 0.62f + 0.28f * activeMix + (0.14f + 0.14f * activeMix) * breath

        val baseR = minDim * 0.25f
        val ampBoost = voiceAmp.coerceIn(0f, 1f) * listenMix * 0.15f
        val r = baseR * (1f + ampBoost + (0.03f + 0.035f * activeMix + 0.04f * speakMix) * breath)

        val primaryColor = lerp(
            lerp(lerp(CyanGlow, AuroraMint, listenMix * 0.68f), SoftMagenta, thinkMix * 0.72f),
            RosePulse,
            speakMix * 0.62f
        )
        val secondaryColor = lerp(
            lerp(lerp(VioletGlow, IceCyan, listenMix * 0.55f), IndigoGlow, thinkMix * 0.50f),
            AmberWarm,
            speakMix * 0.36f
        )

        // 1. Deep multi-stop atmospheric plasma halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryColor.copy(alpha = 0.28f * intensity),
                    primaryColor.copy(alpha = 0.12f * intensity),
                    Color.Transparent
                ),
                center = center,
                radius = minDim * 0.50f
            ),
            radius = minDim * 0.50f,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.42f * intensity),
                    secondaryColor.copy(alpha = 0.18f * intensity),
                    Color.Transparent
                ),
                center = center,
                radius = (r * 1.72f).coerceAtMost(minDim * 0.49f)
            ),
            radius = (r * 1.72f).coerceAtMost(minDim * 0.49f),
            center = center
        )

        // 2. Scientific outer measurement ring + degree ticks + crosshair reticle
        val measureR = (minDim * 0.455f)
        if (minDim > 100.dp.toPx()) {
            drawCircle(
                color = IceCyan.copy(alpha = 0.18f),
                radius = measureR,
                center = center,
                style = Stroke(width = 0.9.dp.toPx())
            )
            // 36 degree graduation ticks (major every 3rd)
            val tickTotal = 24
            for (i in 0 until tickTotal) {
                val a = (i.toFloat() / tickTotal) * twoPi
                val isMajor = i % 3 == 0
                val innerM = measureR - (if (isMajor) 5.5.dp.toPx() else 2.8.dp.toPx())
                drawLine(
                    color = (if (isMajor) primaryColor else IceCyan).copy(alpha = if (isMajor) 0.48f else 0.20f),
                    start = Offset(cx + innerM * cos(a), cy + innerM * sin(a)),
                    end = Offset(cx + measureR * cos(a), cy + measureR * sin(a)),
                    strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // Sweeping outer telemetry arcs
            val outerArcRect = Size(measureR * 2f, measureR * 2f)
            val outerArcTL = Offset(cx - measureR, cy - measureR)
            val sweepDeg = spinOuter * 360f
            drawArc(
                color = primaryColor.copy(alpha = 0.72f),
                startAngle = sweepDeg,
                sweepAngle = 56f + 22f * thinkMix,
                useCenter = false,
                topLeft = outerArcTL,
                size = outerArcRect,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = secondaryColor.copy(alpha = 0.62f),
                startAngle = sweepDeg + 180f,
                sweepAngle = 48f + 18f * listenMix,
                useCenter = false,
                topLeft = outerArcTL,
                size = outerArcRect,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )
            // Subtle inner dashed-feel guide circle
            drawCircle(
                color = secondaryColor.copy(alpha = 0.14f),
                radius = measureR * 0.82f,
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )
            // Cardinal reticle ticks
            val retIn = measureR * 0.91f
            val retOut = measureR * 1.04f
            for (k in 0 until 4) {
                val ang = k * (PI.toFloat() * 0.5f)
                drawLine(
                    color = IceCyan.copy(alpha = 0.34f),
                    start = Offset(cx + retIn * cos(ang), cy + retIn * sin(ang)),
                    end = Offset(cx + retOut * cos(ang), cy + retOut * sin(ang)),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        // 3. Expanding energy ripples
        val rippleStrength = (0.20f + 0.38f * activeMix + 0.34f * listenMix + 0.30f * speakMix).coerceAtMost(0.95f)
        for (k in 0 until if (activeMix > 0.05f) 3 else 0) {
            val phase = (ripple + k * 0.333f) % 1f
            val rr = r * (0.96f + 0.78f * phase)
            if (rr < minDim * 0.48f) {
                val fade = (1f - phase) * (1f - phase)
                val ringColor = if (k % 2 == 0) primaryColor else secondaryColor
                drawCircle(
                    color = ringColor.copy(alpha = 0.44f * fade * rippleStrength),
                    radius = rr,
                    center = center,
                    style = Stroke(width = baseR * 0.022f * (1f - 0.3f * phase))
                )
            }
        }

        // 4. Three tilted glowing electron orbital ellipses + particle trails + luminous beads
        val orbitR = r * 1.56f
        val orbitSpeed = 1f + 0.95f * thinkMix + 0.55f * listenMix + 0.55f * speakMix
        val segs = 14
        for (ringIdx in 0 until 3) {
            val tiltDeg = ringIdx * 60f - 28f + spinOuter * 16f * (if (ringIdx % 2 == 0) 1f else -1f)
            val rad = tiltDeg * (PI / 180.0)
            val cosT = cos(rad).toFloat()
            val sinT = sin(rad).toFloat()
            val aR = orbitR * (0.96f + 0.05f * ringIdx)
            val bR = orbitR * (0.33f + 0.045f * ringIdx)
            val ringColor = when (ringIdx) {
                0 -> primaryColor
                1 -> secondaryColor
                else -> IceCyan
            }
            val eAngle = spinInner * twoPi * orbitSpeed + ringIdx * 2.094f

            // Orbital ring with bright glow trailing behind electron
            for (sIdx in 0 until segs) {
                val t0 = (sIdx.toFloat() / segs) * twoPi
                val t1 = ((sIdx + 1).toFloat() / segs) * twoPi
                // angular distance behind electron in [0, twoPi)
                var dist = (eAngle - t0) % twoPi
                if (dist < 0f) dist += twoPi
                val trailBoost = if (dist < 1.8f) (1f - dist / 1.8f) else 0f
                val x0 = aR * cos(t0); val y0 = bR * sin(t0)
                val x1 = aR * cos(t1); val y1 = bR * sin(t1)
                val sx0 = cx + x0 * cosT - y0 * sinT
                val sy0 = cy + x0 * sinT + y0 * cosT
                val sx1 = cx + x1 * cosT - y1 * sinT
                val sy1 = cy + x1 * sinT + y1 * cosT
                val alpha = (0.18f + 0.56f * trailBoost + 0.14f * activeMix).coerceAtMost(0.95f)
                drawLine(
                    color = lerp(ringColor, Color.White, trailBoost * 0.45f).copy(alpha = alpha),
                    start = Offset(sx0, sy0),
                    end = Offset(sx1, sy1),
                    strokeWidth = baseR * (0.018f + 0.028f * trailBoost),
                    cap = StrokeCap.Round
                )
            }

            // Electron luminous core bead
            val exLocal = aR * cos(eAngle)
            val eyLocal = bR * sin(eAngle)
            val ex = cx + exLocal * cosT - eyLocal * sinT
            val ey = cy + exLocal * sinT + eyLocal * cosT
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = 0.72f), Color.Transparent),
                    center = Offset(ex, ey),
                    radius = baseR * 0.18f
                ),
                radius = baseR * 0.18f,
                center = Offset(ex, ey)
            )
            drawCircle(color = Color.White, radius = baseR * 0.044f, center = Offset(ex, ey))

            // Secondary fainter counter-electron for rich quantum density
            val e2Angle = -eAngle + ringIdx * 1.1f
            val e2x = cx + aR * cos(e2Angle) * cosT - bR * sin(e2Angle) * sinT
            val e2y = cy + aR * cos(e2Angle) * sinT + bR * sin(e2Angle) * cosT
            drawCircle(color = ringColor.copy(alpha = 0.50f), radius = baseR * 0.075f, center = Offset(e2x, e2y))
            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = baseR * 0.024f, center = Offset(e2x, e2y))
        }

        // 5. Orbiting harmonic particle dust
        val particleCount = 10
        val pSpin = spinOuter * twoPi * (1f + 0.6f * activeMix)
        for (i in 0 until particleCount) {
            val baseA = (i.toFloat() / particleCount) * twoPi
            val ang = baseA + pSpin * (if (i % 2 == 0) 1f else -0.65f)
            val wave = 0.5f + 0.5f * sin(baseA * 3f + spinInner * twoPi)
            val pr = (r * (1.28f + 0.28f * wave)).coerceAtMost(minDim * 0.46f)
            val dotR = baseR * (0.015f + 0.016f * wave)
            val dotColor = when (i % 3) {
                0 -> primaryColor
                1 -> secondaryColor
                else -> Color.White
            }
            val pos = Offset(cx + pr * cos(ang), cy + pr * sin(ang))
            drawCircle(color = dotColor.copy(alpha = 0.25f + 0.50f * wave), radius = dotR, center = pos)
        }

        // 6. Harmonic voice equalizer ticks right around the core
        val vTicks = 16
        val vGain = 0.24f + 0.56f * listenMix + 0.72f * speakMix + 0.30f * thinkMix
        for (i in 0 until vTicks) {
            val a = (i.toFloat() / vTicks) * twoPi + spinOuter * twoPi * 0.25f
            val wave = 0.5f + 0.5f * sin(a * (5f + 2f * speakMix) - spinInner * twoPi * (1f + speakMix))
            val innerL = r * 1.07f
            val outerL = innerL + baseR * (0.04f + (0.14f + 0.14f * voiceAmp * listenMix) * wave * vGain)
            drawLine(
                color = (if (i % 2 == 0) primaryColor else IceCyan).copy(alpha = (0.16f + 0.52f * wave) * vGain.coerceAtMost(1f)),
                start = Offset(cx + innerL * cos(a), cy + innerL * sin(a)),
                end = Offset(cx + outerL * cos(a), cy + outerL * sin(a)),
                strokeWidth = baseR * 0.018f,
                cap = StrokeCap.Round
            )
        }

        // 7. Living plasma glass nucleus sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    secondaryColor.copy(alpha = 0.18f * intensity),
                    primaryColor.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.85f),
                    Color.Transparent
                ),
                center = Offset(cx - r * 0.09f, cy - r * 0.09f),
                radius = r * 0.98f
            ),
            radius = r * 0.98f,
            center = center
        )

        // Hollow dark center (reference plasma ring)
        drawCircle(color = Color(0xFF020617).copy(alpha = 0.72f), radius = r * 0.52f, center = center)
        drawCircle(
            brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, IceCyan, primaryColor), center),
            radius = r * 0.80f, center = center,
            style = Stroke(width = baseR * 0.16f)
        )
        // Internal swirling plasma clouds
        val swirlA = spinInner * twoPi
        val p1 = Offset(cx + cos(swirlA) * r * 0.20f, cy + sin(swirlA) * r * 0.20f)
        val p2 = Offset(cx - cos(swirlA * 1.3f) * r * 0.18f, cy + sin(swirlA * 1.3f) * r * 0.18f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.30f), Color.Transparent),
                center = p1,
                radius = r * 0.56f
            ),
            radius = r * 0.56f,
            center = p1
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.26f), Color.Transparent),
                center = p2,
                radius = r * 0.50f
            ),
            radius = r * 0.50f,
            center = p2
        )

        // Inner energy lattice arcs inside nucleus
        val coreArcSize = Size(r * 1.48f, r * 1.48f)
        val coreArcTL = Offset(cx - r * 0.74f, cy - r * 0.74f)
        drawArc(
            color = Color.White.copy(alpha = 0.58f),
            startAngle = spinInner * 360f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = coreArcTL,
            size = coreArcSize,
            style = Stroke(width = baseR * 0.022f, cap = StrokeCap.Round)
        )
        drawArc(
            color = IceCyan.copy(alpha = 0.62f),
            startAngle = -spinOuter * 360f * 2f + 120f,
            sweepAngle = 86f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.58f, cy - r * 0.58f),
            size = Size(r * 1.16f, r * 1.16f),
            style = Stroke(width = baseR * 0.020f, cap = StrokeCap.Round)
        )

        // Glass specular sheen + glowing core hotspot
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.90f), IceCyan.copy(alpha = 0.35f), Color.Transparent),
                center = Offset(cx - r * 0.24f, cy - r * 0.26f),
                radius = r * 0.48f
            ),
            radius = r * 0.48f,
            center = Offset(cx - r * 0.24f, cy - r * 0.26f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.White.copy(alpha = 0.68f + 0.22f * breath), Color.Transparent),
                center = center,
                radius = r * (0.16f + 0.05f * breath)
            ),
            radius = r * (0.16f + 0.05f * breath),
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = (0.38f + 0.22f * breath) * intensity),
            radius = r * 0.90f,
            center = center,
            style = Stroke(width = baseR * 0.018f)
        )
    }
}

// ---------------------------------------------------------------------------
// Scientific Section Header
// ---------------------------------------------------------------------------
@Composable
fun SectionHeader(
    title: String,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    InstrumentLabel(
        text = title,
        accent = CyanGlow,
        showDot = true,
        rightTag = badge,
        modifier = modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    )
}

// ---------------------------------------------------------------------------
// Scientific Chat Empty State, Bubbles & Typing Indicator
// ---------------------------------------------------------------------------
@Composable
fun EmptyChatCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .quantumGlassPanel(
                accent = CyanGlow,
                secondaryAccent = VioletGlow,
                cornerRadius = 16.dp,
                fillAlpha = 0.72f,
                borderAlpha = 0.34f,
                showCornerTicks = true,
                tickLength = 10.dp
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InstrumentLabel(text = "CH.01 // Standby", accent = IceCyan, rightTag = "READY")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(CyanGlow.copy(alpha = 0.24f), VioletGlow.copy(alpha = 0.30f))))
                    .border(1.dp, CyanGlow.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    drawSparkleIcon(IceCyan)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Awaiting voice or text command",
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap the center Mic orb or type below. Try \"WhatsApp kholo\", \"18 x 4\", or ask anything.",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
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
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp, top = 4.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF0E2348), Color(0xFF211648))))
                    .border(1.dp, Brush.linearGradient(listOf(CyanGlow, VioletGlow)), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(13.dp)) {
                    drawSparkleIcon(IceCyan)
                }
            }
        }

        Column(
            modifier = Modifier.widthIn(max = 286.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (isUser) "USER // TX" else "DEELI // RX",
                color = if (isUser) SkyBlue.copy(alpha = 0.85f) else IceCyan.copy(alpha = 0.85f),
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            if (isUser) {
                val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0891B2).copy(alpha = 0.90f), Color(0xFF4F46E5).copy(alpha = 0.90f))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(listOf(IceCyan.copy(alpha = 0.55f), VioletGlow.copy(alpha = 0.45f))),
                            shape
                        )
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = message.text,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .quantumGlassPanel(
                            accent = CyanGlow,
                            secondaryAccent = VioletGlow,
                            cornerRadius = 15.dp,
                            fillAlpha = 0.82f,
                            borderAlpha = 0.36f,
                            showCornerTicks = true,
                            tickLength = 7.dp
                        )
                        .padding(start = 10.dp, end = 13.dp, top = 9.dp, bottom = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .width(2.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(Brush.verticalGradient(listOf(CyanGlow, VioletGlow)))
                    )
                    Text(
                        text = message.text,
                        color = TextPrimary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
fun TypingIndicatorBubble(
    label: String = "Synthesizing response...",
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "typingPulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "typingPhase"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF0E2348), Color(0xFF211648))))
                .border(1.dp, SoftMagenta.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(13.dp)) {
                drawSparkleIcon(SoftMagenta)
            }
        }
        Row(
            modifier = Modifier
                .quantumGlassPanel(
                    accent = SoftMagenta,
                    secondaryAccent = CyanGlow,
                    cornerRadius = 14.dp,
                    fillAlpha = 0.80f,
                    borderAlpha = 0.42f,
                    showCornerTicks = true,
                    tickLength = 6.dp
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Canvas(modifier = Modifier.size(width = 30.dp, height = 10.dp)) {
                for (i in 0 until 3) {
                    val p = ((phase - i * 0.22f) + 1f) % 1f
                    val boost = sin(p * PI.toFloat()).coerceAtLeast(0f)
                    val cx = 5.dp.toPx() + i * 10.dp.toPx()
                    val r = 2.4.dp.toPx() + boost * 1.4.dp.toPx()
                    drawCircle(
                        color = lerp(CyanGlow, SoftMagenta, i / 2f).copy(alpha = 0.35f + 0.65f * boost),
                        radius = r,
                        center = Offset(cx, size.height * 0.5f)
                    )
                }
            }
            Text(
                text = label.uppercase(),
                color = IceCyan.copy(alpha = 0.9f),
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.9.sp
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Capabilities Grid — Scientific Instrument Modules
// ---------------------------------------------------------------------------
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
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeatureCard("01", "Mobile Control", "Voice phone actions", FeatureGlyph.MIC, CyanGlow, onMobile, Modifier.weight(1f))
            FeatureCard("02", "Accessibility", "Screen read & tap", FeatureGlyph.ACCESS, AuroraMint, onAccessibility, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeatureCard("03", "Document Scan", "Analyze PDF or photo", FeatureGlyph.DOCUMENT, AmberWarm, onDocument, Modifier.weight(1f))
            FeatureCard("04", "Study Lab", "Flashcards & notes", FeatureGlyph.STUDY, VioletGlow, onStudy, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeatureCard("05", "History", "Past transcripts", FeatureGlyph.HISTORY, SkyBlue, onHistory, Modifier.weight(1f))
            FeatureCard("06", "Reminders", "Alarms & alerts", FeatureGlyph.BELL, RosePulse, onReminders, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeatureCard("07", "Account", "Google & login", FeatureGlyph.USER, Color(0xFF2DD4BF), onAccount, Modifier.weight(1f))
            FeatureCard("08", "AI Providers", "Models & key pool", FeatureGlyph.PROVIDER, SoftMagenta, onSettings, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FeatureCard(
    code: String,
    title: String,
    subtitle: String,
    glyph: FeatureGlyph,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "modScale"
    )
    Column(
        modifier = modifier
            .scale(scale)
            .quantumGlassPanel(
                accent = accent,
                secondaryAccent = IndigoGlow,
                cornerRadius = 15.dp,
                fillAlpha = 0.76f,
                borderAlpha = if (pressed) 0.72f else 0.30f,
                showCornerTicks = true,
                tickLength = 7.dp
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        drawFeatureGlyph(glyph, accent)
                    }
                }
                Text(
                    text = "M.$code",
                    color = accent.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )
            }
            Canvas(modifier = Modifier.size(11.dp)) {
                drawChevronIcon(accent.copy(alpha = 0.80f))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = TextMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Dock Controls: Toggle Pill, Glowing Mic Button, Gradient Send Button
// ---------------------------------------------------------------------------
@Composable
fun GlassTogglePill(
    label: String,
    checked: Boolean,
    accent: Color = CyanGlow,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 14.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pillThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) accent.copy(alpha = 0.28f) else Color(0xFF0E1B36),
        animationSpec = tween(220),
        label = "pillTrack"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF0A152C).copy(alpha = 0.82f))
            .border(
                1.dp,
                if (checked) accent.copy(alpha = 0.56f) else GlassBorder,
                RoundedCornerShape(50)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(start = 10.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (checked) accent else TextMuted.copy(alpha = 0.5f))
        )
        Text(
            text = label.uppercase(),
            color = if (checked) TextPrimary else TextMuted,
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .size(width = 32.dp, height = 18.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .border(1.dp, if (checked) accent.copy(alpha = 0.72f) else GlassBorder, RoundedCornerShape(50))
                .padding(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (checked) accent else TextMuted)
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
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "micScale"
    )
    val transition = rememberInfiniteTransition(label = "micPulse")
    val ringPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (listening) 1050 else 2300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "micRingPhase"
    )

    Box(
        modifier = modifier
            .size(52.dp)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxR = size.minDimension * 0.5f
            val ringColor = if (listening) RosePulse else CyanGlow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = if (listening) 0.55f else 0.30f), Color.Transparent),
                    center = c,
                    radius = maxR
                ),
                radius = maxR,
                center = c
            )
            if (listening) {
                for (k in 0 until 2) {
                    val p = (ringPhase + k * 0.5f) % 1f
                    drawCircle(
                        color = ringColor.copy(alpha = (1f - p) * 0.68f),
                        radius = maxR * (0.68f + 0.30f * p),
                        center = c,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (listening) Brush.linearGradient(listOf(RosePulse, VioletGlow))
                    else Brush.linearGradient(listOf(CyanGlow, IndigoGlow))
                )
                .border(1.4.dp, Color.White.copy(alpha = if (listening) 0.80f else 0.42f), CircleShape)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(20.dp)) {
                if (listening) drawStopSquareIcon(Color.White) else drawMicIcon(NavyBg)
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
            .size(44.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                if (enabled) Brush.linearGradient(listOf(CyanGlow, VioletGlow))
                else Brush.linearGradient(listOf(Color(0xFF10203E), Color(0xFF0A1428)))
            )
            .border(
                1.dp,
                if (enabled) IceCyan.copy(alpha = 0.60f) else GlassBorder,
                CircleShape
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            drawSendIcon(if (enabled) Color.White else TextMuted)
        }
    }
}

// ---------------------------------------------------------------------------
// Google Brand Mark
// ---------------------------------------------------------------------------
@Composable
internal fun GoogleLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.19f
        val pad = strokeW * 0.55f
        val arcSize = Size(w - pad * 2f, h - pad * 2f)
        val tl = Offset(pad, pad)
        val style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        drawArc(Color(0xFFEA4335), 215f, 105f, false, tl, arcSize, style = style)
        drawArc(Color(0xFFFBBC05), 135f, 82f, false, tl, arcSize, style = style)
        drawArc(Color(0xFF34A853), 40f, 97f, false, tl, arcSize, style = style)
        drawArc(Color(0xFF4285F4), -5f, 47f, false, tl, arcSize, style = style)
        drawLine(Color(0xFF4285F4), Offset(w * 0.50f, h * 0.50f), Offset(w - pad * 0.5f, h * 0.50f), strokeW, StrokeCap.Butt)
    }
}

// ---------------------------------------------------------------------------
// Redesigned Quantum Lab Dialogs (ZERO plain AlertDialogs)
// ---------------------------------------------------------------------------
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
    LabDialogFrame(
        code = "SYS.02 // Quick Config",
        title = "Settings",
        subtitle = "Voice profile, key & overlay",
        onDismiss = onDismiss,
        footer = {
            LabOutlinedButton("Close", onDismiss, modifier = Modifier.weight(1f))
            LabButton("Save", { onSave(key, selectedVoice) }, modifier = Modifier.weight(1f))
        }
    ) {
        LabTextField(value = key, onValueChange = { key = it }, label = "API Key", password = true, monospace = true)
        InstrumentLabel("Voice (Gemini TTS)", accent = SoftMagenta)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            voices.forEach { v ->
                val sel = selectedVoice == v
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) CyanGlow.copy(alpha = 0.24f) else CardBg)
                        .border(1.dp, if (sel) CyanGlow else GlassBorder, RoundedCornerShape(12.dp))
                        .clickable { selectedVoice = v }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = v,
                        color = if (sel) IceCyan else TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
        LabOutlinedButton("Accessibility permission", onAccessibility, modifier = Modifier.fillMaxWidth(), accent = AuroraMint)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .quantumGlassPanel(cornerRadius = 14.dp, showCornerTicks = false, fillAlpha = 0.70f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Floating bubble", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            LabSwitch(checked = bubbleOn, onCheckedChange = { onBubbleToggle() })
        }
    }
}

@Composable
fun ConfirmDialog(message: String, onYes: () -> Unit, onNo: () -> Unit) {
    LabDialogFrame(
        code = "SEC.01 // Action Gate",
        title = "Confirm Action",
        subtitle = "Safety verification required",
        accent = AmberWarm,
        secondaryAccent = RosePulse,
        onDismiss = onNo,
        footer = {
            LabOutlinedButton("No, stop", onNo, accent = RosePulse, modifier = Modifier.weight(1f))
            LabButton("Yes, proceed", onYes, accentStart = AmberWarm, accentEnd = Color(0xFFEA580C), contentColor = NavyBg, modifier = Modifier.weight(1f))
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .quantumGlassPanel(accent = AmberWarm, secondaryAccent = RosePulse, cornerRadius = 14.dp, fillAlpha = 0.75f, showCornerTicks = true, tickLength = 8.dp)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AmberWarm.copy(alpha = 0.16f))
                    .border(1.dp, AmberWarm.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    drawShieldIcon(AmberWarm)
                }
            }
            Text(
                text = message,
                color = TextPrimary,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun FlashcardsDialog(cards: List<Pair<String, String>>, onDismiss: () -> Unit) {
    var index by remember { mutableStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    if (cards.isEmpty()) {
        LabDialogFrame(
            code = "EDU.01 // Flashcards",
            title = "Flashcards",
            accent = VioletGlow,
            onDismiss = onDismiss,
            footer = { LabOutlinedButton("Close", onDismiss) }
        ) {
            Text("No cards generated yet.", color = TextMuted, fontSize = 13.sp)
        }
        return
    }
    val card = cards[index]
    val progress = (index + 1).toFloat() / cards.size.toFloat()
    LabDialogFrame(
        code = "EDU.01 // Study Deck",
        title = "Flashcards",
        subtitle = "Card ${index + 1} of ${cards.size}",
        accent = if (flipped) AuroraMint else VioletGlow,
        secondaryAccent = CyanGlow,
        onDismiss = onDismiss,
        footer = {
            LabOutlinedButton(
                "Prev",
                {
                    index = (index - 1 + cards.size) % cards.size
                    flipped = false
                },
                enabled = cards.size > 1,
                modifier = Modifier.weight(1f)
            )
            LabOutlinedButton(
                "Next",
                {
                    index = (index + 1) % cards.size
                    flipped = false
                },
                enabled = cards.size > 1,
                modifier = Modifier.weight(1f)
            )
            LabButton("Close", onDismiss, modifier = Modifier.weight(1f))
        }
    ) {
        // Progress telemetry strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF10203E))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(CyanGlow, VioletGlow)))
            )
        }
        // Holographic flip card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 168.dp)
                .quantumGlassPanel(
                    accent = if (flipped) AuroraMint else VioletGlow,
                    secondaryAccent = CyanGlow,
                    cornerRadius = 18.dp,
                    fillAlpha = 0.88f,
                    borderAlpha = 0.65f,
                    showCornerTicks = true,
                    tickLength = 14.dp
                )
                .clickable { flipped = !flipped }
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (flipped) "ANSWER // VERIFIED" else "PROMPT // TAP TO FLIP",
                    color = if (flipped) AuroraMint else SoftMagenta,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = if (flipped) card.second else card.first,
                    color = TextPrimary,
                    fontSize = 16.5.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun AccessibilityGuideDialog(
    onOpenAppInfo: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val steps = listOf(
        "Tap \"Open App Info\" below",
        "Tap the 3-dot menu at the top right",
        "Choose \"Allow restricted settings\"",
        "Open Accessibility settings and enable Deeli AI"
    )
    LabDialogFrame(
        code = "ACC.01 // Permission",
        title = "Accessibility Access",
        subtitle = "One-time setup for screen control",
        accent = AuroraMint,
        secondaryAccent = CyanGlow,
        onDismiss = onDismiss,
        footer = {
            LabOutlinedButton("Close", onDismiss, modifier = Modifier.weight(1f))
            LabButton("Open Settings", onOpenAccessibilitySettings, accentStart = AuroraMint, accentEnd = CyanGlow, contentColor = NavyBg, modifier = Modifier.weight(1.3f))
        }
    ) {
        Text(
            "Android restricts sideloaded accessibility services initially. Follow these 4 steps once:",
            color = TextSecondary,
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        )
        steps.forEachIndexed { idx, step ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .quantumGlassPanel(accent = AuroraMint, cornerRadius = 13.dp, showCornerTicks = false, fillAlpha = 0.72f, borderAlpha = 0.28f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(AuroraMint.copy(alpha = 0.18f))
                        .border(1.dp, AuroraMint.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${idx + 1}",
                        color = AuroraMint,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(step, color = TextPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            }
        }
        LabOutlinedButton("Open App Info", onOpenAppInfo, modifier = Modifier.fillMaxWidth(), accent = IceCyan)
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

    LabDialogFrame(
        code = "NET.02 // AI Providers",
        title = "Providers & Keys",
        subtitle = if (selServerMode) "Server mode active" else "Own-keys fallback mode",
        accent = SoftMagenta,
        secondaryAccent = CyanGlow,
        onDismiss = onDismiss,
        maxHeightFraction = 0.86f,
        footer = {
            LabOutlinedButton("Close", onDismiss, modifier = Modifier.weight(1f))
            LabButton(
                "Save",
                {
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
                modifier = Modifier.weight(1.2f)
            )
        }
    ) {
        InstrumentLabel("Execution Mode", accent = CyanGlow)
        LabChipGrid(
            options = listOf("Server mode (no key)", "My own keys"),
            selected = if (selServerMode) "Server mode (no key)" else "My own keys",
            accent = CyanGlow
        ) { selServerMode = it.startsWith("Server") }
        Text(
            "Server mode works with login only. If busy, your own backup keys below take over automatically.",
            color = TextMuted,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )

        InstrumentLabel("AI Provider", accent = SoftMagenta)
        LabChipGrid(AiProvider.values().map { it.displayName }, selProvider.displayName, accent = SoftMagenta) { name ->
            selProvider = AiProvider.values().first { it.displayName == name }
            selModel = selProvider.defaultModel
        }
        PROVIDER_NOTES[selProvider]?.let { note ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .quantumGlassPanel(accent = IceCyan, cornerRadius = 11.dp, showCornerTicks = false, fillAlpha = 0.55f, borderAlpha = 0.25f)
                    .padding(10.dp)
            ) {
                Text(note, color = IceCyan.copy(alpha = 0.88f), fontSize = 11.sp, lineHeight = 15.sp)
            }
        }

        if (selProvider == AiProvider.CUSTOM) {
            LabTextField(
                value = customBaseUrl,
                onValueChange = {
                    customBaseUrl = it
                    AppPrefs.putStr(ctx, "custom_base_url", it)
                },
                label = "Custom Base URL",
                placeholder = "http://localhost:11434/v1",
                monospace = true
            )
            LabTextField(
                value = customModel,
                onValueChange = {
                    customModel = it
                    AppPrefs.putStr(ctx, "custom_model", it)
                    selModel = it.ifBlank { AiProviders.DEFAULT_CUSTOM_MODEL }
                },
                label = "Custom Model",
                placeholder = "llama3.2",
                monospace = true
            )
        }

        InstrumentLabel("Model", accent = SkyBlue)
        LabChipGrid(selProvider.freeModels, selModel, accent = SkyBlue) { selModel = it }
        Text(
            "Free tier stays default. Local phone commands use zero API quota.",
            color = TextMuted,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )

        InstrumentLabel("${selProvider.displayName} Key Pool", accent = AuroraMint, rightTag = "${currentKeys.size} keys")
        if (currentKeys.isEmpty()) {
            Text("No saved key for ${selProvider.displayName}.", color = TextMuted, fontSize = 12.sp)
        }
        currentKeys.forEachIndexed { index, pk ->
            val ok = pk.status == "Working"
            val statusColor = when {
                ok -> AuroraMint
                pk.status.contains("Limit", true) -> AmberWarm
                else -> AlertRed
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .quantumGlassPanel(accent = statusColor, cornerRadius = 13.dp, showCornerTicks = true, tickLength = 6.dp, fillAlpha = 0.72f)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(statusColor))
                        Text(pk.label, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "${pk.masked} • ${pk.status.uppercase()}",
                        color = statusColor,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabOutlinedButton(
                        "Test",
                        {
                            onTest(selProvider, pk, selModel) { status ->
                                val updated = currentKeys.toMutableList()
                                updated[index] = pk.copy(
                                    status = status,
                                    cooldownUntil = if (status == "Limit reached") System.currentTimeMillis() + 3600000L else 0L
                                )
                                pools = pools + (selProvider to updated)
                            }
                        },
                        height = 34.dp,
                        accent = CyanGlow,
                        modifier = Modifier.weight(1f)
                    )
                    LabOutlinedButton(
                        "Remove",
                        { pools = pools + (selProvider to currentKeys.filterIndexed { i, _ -> i != index }) },
                        height = 34.dp,
                        accent = RosePulse,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        LabTextField(value = newLabel, onValueChange = { newLabel = it }, label = "Key Label", placeholder = "Primary key")
        LabTextField(value = newKey, onValueChange = { newKey = it }, label = "New ${selProvider.displayName} API Key", password = true, monospace = true)
        LabOutlinedButton(
            "Add Key to Pool",
            {
                if (newKey.isNotBlank()) {
                    val label = newLabel.ifBlank { "Key " + (currentKeys.size + 1) }
                    pools = pools + (selProvider to currentKeys + ProviderKey(label, newKey.trim()))
                    newKey = ""
                    newLabel = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
            accent = AuroraMint
        )

        if (testResult.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(RecessedBg)
                    .border(1.dp, CyanGlow.copy(alpha = 0.42f), RoundedCornerShape(11.dp))
                    .padding(10.dp)
            ) {
                Text(testResult, color = IceCyan, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
            }
        }

        InstrumentLabel("Voice Engine", accent = RosePulse, rightTag = "GEMINI TTS")
        LabChipGrid(listOf("Charon", "Puck", "Fenrir"), selVoice, accent = RosePulse) { selVoice = it }

        LabOutlinedButton("Accessibility Permission", onAccessibility, modifier = Modifier.fillMaxWidth(), accent = AuroraMint)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .quantumGlassPanel(cornerRadius = 13.dp, showCornerTicks = false, fillAlpha = 0.68f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Floating bubble overlay", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            LabSwitch(checked = bubbleOn, onCheckedChange = { onBubbleToggle() })
        }

        Text(
            "Keys are encrypted on device; only the last 4 characters are shown. Rate-limited keys rest 1 hour while backups continue.",
            color = TextMuted,
            fontSize = 10.5.sp,
            lineHeight = 15.sp
        )
    }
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

    LabDialogFrame(
        code = "AUTH.01 // Identity",
        title = "Account",
        subtitle = if (account != null) "Authenticated session" else "Sign in for Server Mode",
        accent = if (account != null) AuroraMint else CyanGlow,
        secondaryAccent = VioletGlow,
        onDismiss = onDismiss,
        footer = {
            LabOutlinedButton("Close", onDismiss)
        }
    ) {
        if (account != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .quantumGlassPanel(accent = AuroraMint, cornerRadius = 16.dp, fillAlpha = 0.80f, tickLength = 10.dp)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CyanGlow, VioletGlow)))
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0E1B38)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (account.name.trim().firstOrNull()?.uppercaseChar() ?: 'U').toString(),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(account.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(account.email, color = IceCyan, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(AuroraMint))
                        Text("SESSION ACTIVE", color = AuroraMint, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }
            Text(
                "Your API keys, voice preference, and chat history stay linked with this account securely on this phone.",
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            LabOutlinedButton("Log out", onLogout, accent = RosePulse, modifier = Modifier.fillMaxWidth())
        } else {
            InstrumentLabel(if (registerMode) "New Operator" else "Operator Login", accent = CyanGlow)
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(13.dp))
                    .clickable(onClick = onGoogleLogin)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    GoogleLogoMark(modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Continue with Google", color = Color(0xFF1F2937), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f).height(1.dp).background(GlassBorder))
                Text("OR", color = TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.2.sp)
                Box(modifier = Modifier.weight(1f).height(1.dp).background(GlassBorder))
            }
            if (registerMode) LabTextField(value = name, onValueChange = { name = it }, label = "Name", placeholder = "Your name")
            LabTextField(value = email, onValueChange = { email = it }, label = "Email", placeholder = "you@example.com")
            LabTextField(value = password, onValueChange = { password = it }, label = "Password", password = true)
            if (message.isNotBlank()) {
                val info = message.contains("setting up", true) || message.contains("Opening", true)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (info) CyanGlow.copy(alpha = 0.12f) else AlertRed.copy(alpha = 0.14f))
                        .border(1.dp, if (info) CyanGlow.copy(alpha = 0.4f) else AlertRed.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(message, color = if (info) IceCyan else Color(0xFFFDA4AF), fontSize = 12.sp)
                }
            }
            LabButton(
                text = if (registerMode) "Create account" else "Log in",
                onClick = { if (registerMode) onRegister(name, email, password) else onLogin(email, password) },
                modifier = Modifier.fillMaxWidth()
            )
            LabOutlinedButton(
                text = if (registerMode) "Already have an account? Log in" else "New here? Create account",
                onClick = { registerMode = !registerMode },
                modifier = Modifier.fillMaxWidth(),
                accent = IceCyan,
                height = 38.dp
            )
            Text(
                "Guest mode works without login. Server mode uses encrypted local token storage; own API keys never leave this device.",
                color = TextMuted,
                fontSize = 10.5.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
fun HistoryDialog(history: List<Pair<String, String>>, onDismiss: () -> Unit, onClear: () -> Unit) {
    LabDialogFrame(
        code = "LOG.02 // Transcript",
        title = "Chat History",
        subtitle = "${history.size} saved turns",
        accent = SkyBlue,
        secondaryAccent = VioletGlow,
        onDismiss = onDismiss,
        footer = {
            if (history.isNotEmpty()) LabOutlinedButton("Clear", onClear, accent = RosePulse, modifier = Modifier.weight(1f))
            LabButton("Close", onDismiss, modifier = Modifier.weight(1f))
        }
    ) {
        if (history.isEmpty()) {
            Text("No saved conversations yet.", color = TextMuted, fontSize = 13.sp)
        }
        history.takeLast(40).forEachIndexed { idx, (role, text) ->
            val isUser = role == "user"
            val accent = if (isUser) CyanGlow else SoftMagenta
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .quantumGlassPanel(accent = accent, cornerRadius = 12.dp, showCornerTicks = false, fillAlpha = 0.72f, borderAlpha = 0.30f)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (isUser) "USER // TX" else "DEELI // RX",
                        color = accent,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        "#${(idx + 1).toString().padStart(2, '0')}",
                        color = TextMuted,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(text, color = TextPrimary, fontSize = 12.5.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
fun RemindersDialog(
    reminders: List<String>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onClear: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    LabDialogFrame(
        code = "TMR.01 // Scheduler",
        title = "Reminders",
        subtitle = "${reminders.size} active",
        accent = RosePulse,
        secondaryAccent = VioletGlow,
        onDismiss = onDismiss,
        footer = {
            if (reminders.isNotEmpty()) LabOutlinedButton("Clear all", onClear, accent = RosePulse, modifier = Modifier.weight(1f))
            LabButton("Close", onDismiss, modifier = Modifier.weight(1f))
        }
    ) {
        if (reminders.isEmpty()) {
            Text(
                "No reminders queued. Say \"Remind me to call Ali\" or add one below.",
                color = TextMuted,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
        }
        reminders.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .quantumGlassPanel(accent = RosePulse, cornerRadius = 12.dp, showCornerTicks = false, fillAlpha = 0.72f, borderAlpha = 0.34f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(RosePulse))
                Text(item, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("#${idx + 1}", color = TextMuted, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
            }
        }
        LabTextField(value = text, onValueChange = { text = it }, label = "New Reminder", placeholder = "Call Ali at 8 PM", accent = RosePulse)
        LabButton(
            text = "Add Reminder",
            onClick = {
                if (text.isNotBlank()) {
                    onAdd(text.trim())
                    text = ""
                }
            },
            accentStart = RosePulse,
            accentEnd = VioletGlow,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------------------------------------------------------------------
// Crisp Canvas Vector Icons (internal — shared with Screens.kt & MainActivity.kt)
// Zero emojis, zero material-icons-extended dependency!
// ---------------------------------------------------------------------------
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

internal fun DrawScope.drawBrandDIcon() {
    val w = size.width
    val h = size.height
    val brush = Brush.linearGradient(listOf(CyanGlow, SoftMagenta))
    val sw = w * 0.14f
    val path = Path().apply {
        moveTo(w * 0.24f, h * 0.18f)
        lineTo(w * 0.50f, h * 0.18f)
        cubicTo(w * 0.84f, h * 0.18f, w * 0.84f, h * 0.82f, w * 0.50f, h * 0.82f)
        lineTo(w * 0.24f, h * 0.82f)
        close()
    }
    drawPath(path = path, brush = brush, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(color = IceCyan, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.50f))
}

internal fun DrawScope.drawMenuIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = h * 0.11f
    drawLine(color, Offset(w * 0.12f, h * 0.25f), Offset(w * 0.88f, h * 0.25f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.12f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.12f, h * 0.75f), Offset(w * 0.88f, h * 0.75f), strokeWidth = sw, cap = StrokeCap.Round)
}

internal fun DrawScope.drawCloseIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.14f
    drawLine(color, Offset(w * 0.18f, h * 0.18f), Offset(w * 0.82f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.82f, h * 0.18f), Offset(w * 0.18f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
}

internal fun DrawScope.drawHomeIcon(color: Color, filled: Boolean = false) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    val roof = Path().apply {
        moveTo(w * 0.12f, h * 0.48f)
        lineTo(w * 0.50f, h * 0.14f)
        lineTo(w * 0.88f, h * 0.48f)
        lineTo(w * 0.78f, h * 0.48f)
        lineTo(w * 0.78f, h * 0.86f)
        lineTo(w * 0.58f, h * 0.86f)
        lineTo(w * 0.58f, h * 0.62f)
        lineTo(w * 0.42f, h * 0.62f)
        lineTo(w * 0.42f, h * 0.86f)
        lineTo(w * 0.22f, h * 0.86f)
        lineTo(w * 0.22f, h * 0.48f)
        close()
    }
    if (filled) {
        drawPath(path = roof, color = color)
    } else {
        drawPath(path = roof, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

internal fun DrawScope.drawScanIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawCornerTicks(color = color, tickLenPx = w * 0.28f, strokePx = sw, insetPx = w * 0.12f)
    drawLine(color.copy(alpha = 0.85f), Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
}

internal fun DrawScope.drawChatIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    val p = Path().apply {
        moveTo(w * 0.16f, h * 0.20f)
        lineTo(w * 0.84f, h * 0.20f)
        lineTo(w * 0.84f, h * 0.68f)
        lineTo(w * 0.44f, h * 0.68f)
        lineTo(w * 0.22f, h * 0.86f)
        lineTo(w * 0.22f, h * 0.68f)
        lineTo(w * 0.16f, h * 0.68f)
        close()
    }
    drawPath(path = p, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.36f, h * 0.44f))
    drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.44f))
    drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.64f, h * 0.44f))
}

internal fun DrawScope.drawBatteryIcon(pct: Int, charging: Boolean, color: Color) {
    val w = size.width
    val h = size.height
    val sw = h * 0.10f
    // Battery shell
    drawRoundRect(
        color = color.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.06f, h * 0.18f),
        size = Size(w * 0.78f, h * 0.64f),
        cornerRadius = CornerRadius(h * 0.14f, h * 0.14f),
        style = Stroke(width = sw)
    )
    // Terminal cap
    drawRoundRect(
        color = color.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.86f, h * 0.36f),
        size = Size(w * 0.10f, h * 0.28f),
        cornerRadius = CornerRadius(h * 0.06f, h * 0.06f)
    )
    // Fill level
    val ratio = if (pct < 0) 0.5f else (pct.coerceIn(0, 100) / 100f)
    val fillW = (w * 0.64f * ratio).coerceAtLeast(w * 0.06f)
    drawRoundRect(
        color = if (charging) AuroraMint else color,
        topLeft = Offset(w * 0.13f, h * 0.28f),
        size = Size(fillW, h * 0.44f),
        cornerRadius = CornerRadius(h * 0.08f, h * 0.08f)
    )
}

internal fun DrawScope.drawWeatherIcon(color: Color) {
    val w = size.width
    val h = size.height
    // Crescent moon + small star (clean night/lab look)
    drawCircle(color = color, radius = w * 0.32f, center = Offset(w * 0.46f, h * 0.52f))
    drawCircle(color = Color(0xFF0A1429), radius = w * 0.26f, center = Offset(w * 0.58f, h * 0.42f))
    drawCircle(color = IceCyan, radius = w * 0.065f, center = Offset(w * 0.76f, h * 0.26f))
}

internal fun DrawScope.drawWifiIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawArc(color, 225f, 90f, false, Offset(w * 0.08f, h * 0.18f), Size(w * 0.84f, h * 0.84f), style = Stroke(sw, cap = StrokeCap.Round))
    drawArc(color, 225f, 90f, false, Offset(w * 0.24f, h * 0.36f), Size(w * 0.52f, h * 0.52f), style = Stroke(sw, cap = StrokeCap.Round))
    drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.76f))
}

internal fun DrawScope.drawSignalBarsIcon(activeBars: Int, activeColor: Color, dimColor: Color) {
    val w = size.width
    val h = size.height
    val count = 4
    val barW = w / 6f
    val gap = (w - barW * count) / (count - 1)
    for (i in 0 until count) {
        val frac = (i + 1).toFloat() / count
        val bh = h * (0.28f + 0.70f * frac)
        drawRoundRect(
            color = if (i < activeBars) activeColor else dimColor,
            topLeft = Offset(i * (barW + gap), h - bh),
            size = Size(barW, bh),
            cornerRadius = CornerRadius(barW * 0.35f, barW * 0.35f)
        )
    }
}

internal fun DrawScope.drawMusicIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawLine(color, Offset(w * 0.38f, h * 0.72f), Offset(w * 0.38f, h * 0.22f), sw, StrokeCap.Round)
    drawLine(color, Offset(w * 0.78f, h * 0.64f), Offset(w * 0.78f, h * 0.14f), sw, StrokeCap.Round)
    drawLine(color, Offset(w * 0.38f, h * 0.22f), Offset(w * 0.78f, h * 0.14f), sw * 1.1f, StrokeCap.Round)
    drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.28f, h * 0.74f))
    drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.68f, h * 0.66f))
}

internal fun DrawScope.drawShieldIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    val p = Path().apply {
        moveTo(w * 0.50f, h * 0.10f)
        lineTo(w * 0.84f, h * 0.24f)
        lineTo(w * 0.84f, h * 0.52f)
        cubicTo(w * 0.84f, h * 0.74f, w * 0.66f, h * 0.86f, w * 0.50f, h * 0.92f)
        cubicTo(w * 0.34f, h * 0.86f, w * 0.16f, h * 0.74f, w * 0.16f, h * 0.52f)
        lineTo(w * 0.16f, h * 0.24f)
        close()
    }
    drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(color, Offset(w * 0.50f, h * 0.36f), Offset(w * 0.50f, h * 0.56f), sw, StrokeCap.Round)
    drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.69f))
}

internal fun DrawScope.drawCameraIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.12f, h * 0.28f),
        size = Size(w * 0.76f, h * 0.54f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
        style = Stroke(width = sw)
    )
    drawLine(color, Offset(w * 0.34f, h * 0.28f), Offset(w * 0.42f, h * 0.16f), sw, StrokeCap.Round)
    drawLine(color, Offset(w * 0.42f, h * 0.16f), Offset(w * 0.58f, h * 0.16f), sw, StrokeCap.Round)
    drawLine(color, Offset(w * 0.58f, h * 0.16f), Offset(w * 0.66f, h * 0.28f), sw, StrokeCap.Round)
    drawCircle(color, radius = w * 0.15f, center = Offset(w * 0.50f, h * 0.55f), style = Stroke(sw))
}

internal fun DrawScope.drawTerminalIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    val p = Path().apply {
        moveTo(w * 0.20f, h * 0.30f)
        lineTo(w * 0.46f, h * 0.50f)
        lineTo(w * 0.20f, h * 0.70f)
    }
    drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(color, Offset(w * 0.52f, h * 0.70f), Offset(w * 0.80f, h * 0.70f), sw, StrokeCap.Round)
}

internal fun DrawScope.drawMicIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.34f, h * 0.10f),
        size = Size(w * 0.32f, h * 0.48f),
        cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
    )
    drawArc(
        color = color,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.20f, h * 0.26f),
        size = Size(w * 0.60f, h * 0.46f),
        style = Stroke(width = sw, cap = StrokeCap.Round)
    )
    drawLine(color, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.89f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.33f, h * 0.89f), Offset(w * 0.67f, h * 0.89f), strokeWidth = sw, cap = StrokeCap.Round)
}

internal fun DrawScope.drawStopSquareIcon(color: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.24f, h * 0.24f),
        size = Size(w * 0.52f, h * 0.52f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
    )
}

internal fun DrawScope.drawAccessIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawCircle(color, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(sw))
    drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.30f))
    drawLine(color, Offset(w * 0.28f, h * 0.46f), Offset(w * 0.72f, h * 0.46f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.5f, h * 0.46f), Offset(w * 0.5f, h * 0.62f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.5f, h * 0.62f), Offset(w * 0.37f, h * 0.77f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.5f, h * 0.62f), Offset(w * 0.63f, h * 0.77f), strokeWidth = sw, cap = StrokeCap.Round)
}

internal fun DrawScope.drawDocumentIcon(color: Color) {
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
    drawLine(color, Offset(w * 0.34f, h * 0.34f), Offset(w * 0.66f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.34f, h * 0.52f), Offset(w * 0.66f, h * 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.34f, h * 0.70f), Offset(w * 0.54f, h * 0.70f), strokeWidth = sw, cap = StrokeCap.Round)
}

internal fun DrawScope.drawStudyIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    drawRoundRect(
        color = color.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.26f, h * 0.12f),
        size = Size(w * 0.58f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        style = Stroke(width = sw * 0.85f)
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.14f, h * 0.28f),
        size = Size(w * 0.60f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        style = Stroke(width = sw)
    )
    drawLine(color, Offset(w * 0.28f, h * 0.50f), Offset(w * 0.60f, h * 0.50f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.28f, h * 0.66f), Offset(w * 0.48f, h * 0.66f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
}

internal fun DrawScope.drawHistoryIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    val c = Offset(w * 0.5f, h * 0.5f)
    drawCircle(color, radius = w * 0.39f, center = c, style = Stroke(sw))
    drawLine(color, c, Offset(w * 0.5f, h * 0.29f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(color, c, Offset(w * 0.66f, h * 0.58f), strokeWidth = sw, cap = StrokeCap.Round)
}

internal fun DrawScope.drawBellIcon(color: Color) {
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
    drawPath(bellPath, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawArc(color, 0f, 180f, false, Offset(w * 0.40f, h * 0.70f), Size(w * 0.20f, h * 0.16f), style = Stroke(sw, cap = StrokeCap.Round))
}

internal fun DrawScope.drawUserIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.50f, h * 0.32f), style = Stroke(sw))
    drawArc(color, 200f, 140f, false, Offset(w * 0.16f, h * 0.54f), Size(w * 0.68f, h * 0.56f), style = Stroke(sw, cap = StrokeCap.Round))
}

internal fun DrawScope.drawSparkleIcon(color: Color) {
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

internal fun DrawScope.drawSendIcon(color: Color) {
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

internal fun DrawScope.drawChevronIcon(color: Color) {
    val w = size.width
    val h = size.height
    val p = Path().apply {
        moveTo(w * 0.32f, h * 0.18f)
        lineTo(w * 0.68f, h * 0.50f)
        lineTo(w * 0.32f, h * 0.82f)
    }
    drawPath(p, color, style = Stroke(w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

internal fun DrawScope.drawGearIcon(color: Color) {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.5f)
    val sw = w * 0.12f
    drawCircle(color, radius = w * 0.25f, center = c, style = Stroke(sw))
    for (i in 0 until 8) {
        val a = (i * 45.0 * PI / 180.0).toFloat()
        drawLine(
            color = color,
            start = Offset(c.x + w * 0.29f * cos(a), c.y + h * 0.29f * sin(a)),
            end = Offset(c.x + w * 0.44f * cos(a), c.y + h * 0.44f * sin(a)),
            strokeWidth = sw * 1.05f,
            cap = StrokeCap.Round
        )
    }
}

internal fun DrawScope.drawTrashIcon(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    drawLine(color, Offset(w * 0.18f, h * 0.26f), Offset(w * 0.82f, h * 0.26f), sw, StrokeCap.Round)
    drawLine(color, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), sw, StrokeCap.Round)
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.26f, h * 0.26f),
        size = Size(w * 0.48f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        style = Stroke(sw)
    )
    drawLine(color, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.42f, h * 0.70f), sw * 0.8f, StrokeCap.Round)
    drawLine(color, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.58f, h * 0.70f), sw * 0.8f, StrokeCap.Round)
}
