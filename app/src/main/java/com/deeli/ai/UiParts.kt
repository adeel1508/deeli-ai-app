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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    onStudy: () -> Unit,
    onHistory: () -> Unit = {},
    onReminders: () -> Unit = {},
    onAccount: () -> Unit = {},
    onSettings: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("Mobile Control", "Control your phone by voice", onMobile, Modifier.weight(1f))
            FeatureCard("Accessibility", "Reads screen, taps for you", onAccessibility, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("Document Scan", "Ask about a PDF or photo", onDocument, Modifier.weight(1f))
            FeatureCard("Study", "Flashcards and study help", onStudy, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("History", "Your past chats", onHistory, Modifier.weight(1f))
            FeatureCard("Reminders", "Alarms and reminders", onReminders, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("Account", "Login and your keys", onAccount, Modifier.weight(1f))
            FeatureCard("AI Provider", "Gemini, Groq, OpenRouter", onSettings, Modifier.weight(1f))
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
                Text("Voice (Gemini TTS)", color = CyanGlow, fontWeight = FontWeight.SemiBold)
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
                    Text("Accessibility permission", color = CyanGlow)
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
                Text("Save", color = NavyBg)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = CyanGlow)
            }
        }
    )
}

@Composable
fun ConfirmDialog(message: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text("Confirm action?", color = Color.White) },
        text = { Text(message, color = Color.White) },
        confirmButton = {
            Button(onClick = onYes) { Text("Yes, do it", color = NavyBg) }
        },
        dismissButton = {
            TextButton(onClick = onNo) { Text("No, stop", color = CyanGlow) }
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
            text = { Text("No cards yet.", color = Color.White) },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("Close", color = CyanGlow) }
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
                Text("Tap the card to flip it", color = Color.Gray, fontSize = 12.sp, textAlign = TextAlign.Center)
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
                        Text("Previous", color = CyanGlow)
                    }
                    OutlinedButton(
                        onClick = {
                            index = (index + 1) % cards.size
                            flipped = false
                        },
                        enabled = cards.size > 1
                    ) {
                        Text("Next", color = CyanGlow)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = CyanGlow) }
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
        title = { Text("Accessibility permission", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Android blocks sideloaded apps at first, so you may see \"Restricted setting\". This is a one-time step:",
                    color = Color.White, fontSize = 14.sp
                )
                Text("1. Tap \"Open App Info\" below", color = CyanGlow, fontSize = 14.sp)
                Text("2. Tap the ⋮ menu at the top right", color = CyanGlow, fontSize = 14.sp)
                Text("3. Choose \"Allow restricted settings\"", color = CyanGlow, fontSize = 14.sp)
                Text("4. Then open Accessibility settings and turn Deeli AI on", color = CyanGlow, fontSize = 14.sp)
                OutlinedButton(onClick = onOpenAppInfo, modifier = Modifier.fillMaxWidth()) {
                    Text("Open App Info", color = CyanGlow)
                }
                OutlinedButton(onClick = onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Accessibility settings", color = CyanGlow)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = CyanGlow) }
        }
    )
}

@Composable
private fun ChipRow(options: List<String>, selected: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { opt ->
                    val sel = opt == selected
                    Surface(
                        color = if (sel) CyanGlow else CardBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.clickable { onPick(opt) }
                    ) {
                        Text(opt, color = if (sel) NavyBg else Color.White, fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SecretField(label: String, value: String, onChange: (String) -> Unit, password: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = CyanGlow, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        BasicTextField(
            value = value, onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CardBg).padding(12.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
            singleLine = true, cursorBrush = SolidColor(CyanGlow),
            visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Text)
        )
    }
}

@Composable
fun ProviderSettingsDialog(
    provider: AiProvider, model: String, keyPools: Map<AiProvider, List<ProviderKey>>,
    voice: String, bubbleOn: Boolean, testResult: String, serverMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (AiProvider, String, Map<AiProvider, List<ProviderKey>>, String, Boolean) -> Unit,
    onTest: (AiProvider, ProviderKey, String, (String) -> Unit) -> Unit,
    onAccessibility: () -> Unit, onBubbleToggle: () -> Unit
) {
    var selProvider by remember { mutableStateOf(provider) }
    var selModel by remember { mutableStateOf(model) }
    var pools by remember { mutableStateOf(keyPools) }
    var selVoice by remember { mutableStateOf(voice) }
    var selServerMode by remember { mutableStateOf(serverMode) }
    var newLabel by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }
    val currentKeys = pools[selProvider].orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings", color = Color.White) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                Text("Mode", color = CyanGlow, fontWeight = FontWeight.SemiBold)
                ChipRow(listOf("Server mode (no key needed)", "My own keys"),
                    if (selServerMode) "Server mode (no key needed)" else "My own keys") {
                    selServerMode = it.startsWith("Server")
                }
                Text("Server mode: just log in, no API key needed. If the server is busy, your own keys below are used as backup.",
                    color = Color.Gray, fontSize = 12.sp)
                Text("AI Provider", color = CyanGlow, fontWeight = FontWeight.SemiBold)
                ChipRow(AiProvider.values().map { it.displayName }, selProvider.displayName) { name ->
                    selProvider = AiProvider.values().first { it.displayName == name }
                    selModel = selProvider.defaultModel
                }
                Text("Model (free)", color = CyanGlow, fontWeight = FontWeight.SemiBold)
                ChipRow(selProvider.freeModels, selModel) { selModel = it }
                Text("Free daily limits (approx, per project): Flash-Lite ~500/day, Helium/Flash ~20/day. Chat uses the light model; the agent uses Helium for hard tasks. Local commands use no key at all.",
                    color = Color.Gray, fontSize = 12.sp)
                Text("${selProvider.displayName} API keys (add more than one; if one hits its limit, the next is used automatically)",
                    color = CyanGlow, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                if (currentKeys.isEmpty()) Text("No key yet for ${selProvider.displayName}.", color = Color.Gray, fontSize = 13.sp)
                currentKeys.forEachIndexed { index, pk ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${pk.label}  ${pk.masked}  •  ${pk.status}",
                            color = if (pk.status == "Working") Color.White else Color(0xFFFCA5A5), fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                onTest(selProvider, pk, selModel) { status ->
                                    val updated = currentKeys.toMutableList()
                                    updated[index] = pk.copy(status = status,
                                        cooldownUntil = if (status == "Limit reached") System.currentTimeMillis() + 3600000L else 0L)
                                    pools = pools + (selProvider to updated)
                                }
                            }) { Text("Test", color = CyanGlow, fontSize = 12.sp) }
                            OutlinedButton(onClick = {
                                pools = pools + (selProvider to currentKeys.filterIndexed { i, _ -> i != index })
                            }) { Text("Remove", color = CyanGlow, fontSize = 12.sp) }
                        }
                    }
                }
                SecretField("Label (e.g. My key, Brother key)", newLabel, { newLabel = it }, password = false)
                SecretField("New ${selProvider.displayName} API key", newKey, { newKey = it })
                OutlinedButton(onClick = {
                    if (newKey.isNotBlank()) {
                        val label = newLabel.ifBlank { "Key " + (currentKeys.size + 1) }
                        pools = pools + (selProvider to currentKeys + ProviderKey(label, newKey.trim()))
                        newKey = ""; newLabel = ""
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Add key", color = CyanGlow) }
                if (testResult.isNotBlank()) Text(testResult, color = Color.White, fontSize = 13.sp)
                Text("Voice (Gemini TTS, needs a Gemini key)", color = CyanGlow, fontWeight = FontWeight.SemiBold)
                ChipRow(listOf("Charon", "Puck", "Fenrir"), selVoice) { selVoice = it }
                OutlinedButton(onClick = onAccessibility, modifier = Modifier.fillMaxWidth()) {
                    Text("Accessibility permission", color = CyanGlow)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Floating bubble", color = Color.White)
                    Surface(color = if (bubbleOn) CyanGlow else CardBg, shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.width(56.dp).height(30.dp).clickable { onBubbleToggle() }) {
                        Box(modifier = Modifier.fillMaxSize().padding(3.dp),
                            contentAlignment = if (bubbleOn) Alignment.CenterEnd else Alignment.CenterStart) {
                            Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (bubbleOn) NavyBg else Color.Gray))
                        }
                    }
                }
                Text("Keys are encrypted on this phone, linked to your account, and only the last 4 characters are shown. A key that hits its limit rests for 1 hour while other keys keep working.",
                    color = Color.Gray, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(onClick = {
                var finalPools = pools
                if (newKey.isNotBlank()) {
                    val label = newLabel.ifBlank { "Key " + (currentKeys.size + 1) }
                    finalPools = pools + (selProvider to currentKeys + ProviderKey(label, newKey.trim()))
                }
                onSave(selProvider, selModel, finalPools, selVoice, selServerMode)
            }) { Text("Save", color = NavyBg) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = CyanGlow) } }
    )
}

@Composable
fun AccountDialog(
    account: Account?, message: String,
    onDismiss: () -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onLogout: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var registerMode by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Account", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (account != null) {
                    Text("Logged in as ${account.name}", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(account.email, color = CyanGlow, fontSize = 13.sp)
                    Text("Your API keys, voice and history are saved with this account on this phone. Next login brings them back automatically.",
                        color = Color.Gray, fontSize = 12.sp)
                    OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                        Text("Log out", color = CyanGlow)
                    }
                } else {
                    Text(if (registerMode) "Create your account" else "Log in", color = Color.White, fontWeight = FontWeight.Bold)
                    if (registerMode) SecretField("Name", name, { name = it }, password = false)
                    SecretField("Email", email, { email = it }, password = false)
                    SecretField("Password", password, { password = it })
                    if (message.isNotBlank()) Text(message, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                    Button(onClick = {
                        if (registerMode) onRegister(name, email, password) else onLogin(email, password)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (registerMode) "Create account" else "Log in", color = NavyBg)
                    }
                    TextButton(onClick = { registerMode = !registerMode }) {
                        Text(if (registerMode) "Already have an account? Log in" else "New here? Create account", color = CyanGlow)
                    }
                    Text("Guest mode works without login. Cloud sync across phones needs a Firebase project (coming in a later version); for now your account and keys stay encrypted on this phone.",
                        color = Color.Gray, fontSize = 12.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = CyanGlow) } }
    )
}

@Composable
fun HistoryDialog(history: List<Pair<String, String>>, onDismiss: () -> Unit, onClear: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chat History", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())) {
                if (history.isEmpty()) Text("No saved chats yet.", color = Color.White)
                history.takeLast(40).forEach { (role, text) ->
                    Text((if (role == "user") "You: " else "Deeli: ") + text,
                        color = if (role == "user") CyanGlow else Color.White, fontSize = 13.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClear) { Text("Clear", color = CyanGlow) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = CyanGlow) } }
    )
}

@Composable
fun RemindersDialog(reminders: List<String>, onDismiss: () -> Unit, onAdd: (String) -> Unit, onClear: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reminders", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (reminders.isEmpty()) Text("No reminders yet. Say: \"Remind me to call Ali\" or add one below.", color = Color.White, fontSize = 13.sp)
                reminders.forEach { Text("• $it", color = CyanGlow, fontSize = 14.sp) }
                SecretField("New reminder", text, { text = it }, password = false)
                Button(onClick = { if (text.isNotBlank()) { onAdd(text.trim()); text = "" } },
                    modifier = Modifier.fillMaxWidth()) { Text("Add reminder", color = NavyBg) }
            }
        },
        confirmButton = { TextButton(onClick = onClear) { Text("Clear all", color = CyanGlow) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = CyanGlow) } }
    )
}
