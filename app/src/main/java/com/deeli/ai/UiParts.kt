package com.deeli.ai

import androidx.compose.animation.core.LinearEasing
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ChatMessage(val fromUser: Boolean, val text: String)

val NavyBg = Color(0xFF050B1E)
val CyanGlow = Color(0xFF22D3EE)
val VioletGlow = Color(0xFF8B5CF6)
val CardBg = Color(0xFF0D1830)

@Composable
fun GlowingOrb(active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 800 else 2000, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 3000 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    val intensity = if (active) 0.65f + 0.35f * pulse else 0.35f + 0.25f * pulse

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val r = minOf(size.width, size.height) * 0.32f * (1f + 0.05f * pulse)

        // Bahir ka naram glow (violet phir cyan)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(VioletGlow.copy(alpha = 0.38f * intensity), Color.Transparent),
                center = center, radius = r * 1.55f
            ),
            radius = r * 1.55f, center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CyanGlow.copy(alpha = 0.45f * intensity), Color.Transparent),
                center = center, radius = r * 1.30f
            ),
            radius = r * 1.30f, center = center
        )

        // Ghoomte hue roshni ke nuqte
        val particles = 28
        for (i in 0 until particles) {
            val angle = (i.toFloat() / particles) * 2f * Math.PI.toFloat() +
                spin * 2f * Math.PI.toFloat()
            val pr = r * 1.42f
            drawCircle(
                color = (if (i % 2 == 0) CyanGlow else VioletGlow)
                    .copy(alpha = (0.20f + 0.45f * pulse) * intensity),
                radius = r * 0.030f,
                center = Offset(cx + pr * cos(angle), cy + pr * sin(angle))
            )
        }

        // Chamakte rings
        drawCircle(
            color = VioletGlow.copy(alpha = (0.30f + 0.35f * pulse) * intensity),
            radius = r * 1.28f, center = center,
            style = Stroke(width = r * 0.022f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = CyanGlow.copy(alpha = (0.45f + 0.45f * pulse) * intensity),
            radius = r * 1.08f, center = center,
            style = Stroke(width = r * 0.035f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = Color.White.copy(alpha = (0.35f + 0.45f * pulse) * intensity),
            radius = r * 0.90f, center = center,
            style = Stroke(width = r * 0.018f, cap = StrokeCap.Round)
        )

        // Andar ka roshan core: safed -> cyan -> ghayab
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.98f),
                    CyanGlow.copy(alpha = 0.90f * intensity),
                    VioletGlow.copy(alpha = 0.35f * intensity),
                    Color.Transparent
                ),
                center = center, radius = r * 0.88f
            ),
            radius = r * 0.88f, center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.White.copy(alpha = 0.55f), Color.Transparent),
                center = center, radius = r * 0.34f
            ),
            radius = r * 0.34f, center = center
        )
    }
}

@Composable
fun FeatureCards(
    onMobile: () -> Unit,
    onAccessibility: () -> Unit,
    onDocument: () -> Unit,
    onStudy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("Mobile Control", "Bol kar phone chalao", onMobile, Modifier.weight(1f))
            FeatureCard("Accessibility", "Screen parh kar kaam karo", onAccessibility, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("Document Scan", "PDF ya tasveer par sawal", onDocument, Modifier.weight(1f))
            FeatureCard("Study", "Flashcards aur parhai", onStudy, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FeatureCard(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, CyanGlow.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = CardBg,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = CyanGlow.copy(alpha = 0.85f), fontSize = 13.sp)
        }
    }
}

@Composable
fun MessageBubble(message: ChatMessage) {
    val isUser = message.fromUser
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) CyanGlow else CardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                text = message.text,
                color = if (isUser) NavyBg else Color.White,
                fontSize = 14.sp,
                modifier = Modifier.padding(12.dp)
            )
        }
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
        title = { Text("Settings", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("API Key", color = CyanGlow, fontWeight = FontWeight.SemiBold)
                BasicTextField(
                    value = key,
                    onValueChange = { key = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBg)
                        .padding(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                    singleLine = true,
                    cursorBrush = SolidColor(CyanGlow),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Text("Awaaz chunein", color = CyanGlow, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    voices.forEach { v ->
                        val sel = selectedVoice == v
                        Surface(
                            color = if (sel) CyanGlow else CardBg,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.clickable { selectedVoice = v }
                        ) {
                            Text(
                                v,
                                color = if (sel) NavyBg else Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                OutlinedButton(onClick = onAccessibility, modifier = Modifier.fillMaxWidth()) {
                    Text("Accessibility ijazat dein", color = CyanGlow)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Floating bubble", color = Color.White)
                    Surface(
                        color = if (bubbleOn) CyanGlow else CardBg,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clickable { onBubbleToggle() }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp),
                            contentAlignment = if (bubbleOn) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (bubbleOn) NavyBg else Color.Gray)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(key, selectedVoice) }) {
                Text("Mehfooz karo", color = NavyBg)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Band karo", color = CyanGlow)
            }
        }
    )
}

@Composable
fun ConfirmDialog(message: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text("Tayyari?", color = Color.White) },
        text = { Text(message, color = Color.White) },
        confirmButton = {
            Button(onClick = onYes) { Text("Haan, karo", color = NavyBg) }
        },
        dismissButton = {
            TextButton(onClick = onNo) { Text("Nahi, roko", color = CyanGlow) }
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
            title = { Text("Flashcards", color = Color.White) },
            text = { Text("Abhi koi card nahi hai.", color = Color.White) },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("Band karo", color = CyanGlow) }
            }
        )
        return
    }
    val card = cards[index]
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Card ${index + 1}/${cards.size}", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    color = CardBg,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clickable { flipped = !flipped }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (flipped) card.second else card.first,
                            color = if (flipped) CyanGlow else Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                Text("Card tap karke flip karo", color = Color.Gray, fontSize = 12.sp, textAlign = TextAlign.Center)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = {
                            index = (index - 1 + cards.size) % cards.size
                            flipped = false
                        },
                        enabled = cards.size > 1
                    ) {
                        Text("Pichla", color = CyanGlow)
                    }
                    OutlinedButton(
                        onClick = {
                            index = (index + 1) % cards.size
                            flipped = false
                        },
                        enabled = cards.size > 1
                    ) {
                        Text("Agla", color = CyanGlow)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Band karo", color = CyanGlow) }
        }
    )
}

@Composable
fun AccessibilityGuideDialog(
    onOpenAppInfo: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Accessibility ijazat", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Android bahir se install ki hui app ko pehle rokta hai, is liye \"Restricted setting\" aata hai. Yeh aik dafa karna hai:",
                    color = Color.White, fontSize = 14.sp
                )
                Text("1. Neeche \"App Info kholo\" dabao", color = CyanGlow, fontSize = 14.sp)
                Text("2. Upar right corner par ⋮ (teen nuqte) dabao", color = CyanGlow, fontSize = 14.sp)
                Text("3. \"Allow restricted settings\" chuno aur ijazat do", color = CyanGlow, fontSize = 14.sp)
                Text("4. Phir \"Accessibility settings\" me ja kar Deeli AI On karo", color = CyanGlow, fontSize = 14.sp)
                OutlinedButton(onClick = onOpenAppInfo, modifier = Modifier.fillMaxWidth()) {
                    Text("App Info kholo", color = CyanGlow)
                }
                OutlinedButton(onClick = onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Accessibility settings kholo", color = CyanGlow)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Band karo", color = CyanGlow) }
        }
    )
}
