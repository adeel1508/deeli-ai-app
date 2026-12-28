package com.deeli.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject

object AppPrefs {
    private const val PREFS_NAME = "deeli_prefs"
    private const val KEY_ONBOARDING_DONE = "onboarding_done"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_ASSISTANT_NAME = "assistant_name"
    private const val KEY_MOOD = "mood"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_CUSTOM_INSTRUCTIONS = "custom_instructions"
    private const val KEY_FAST_VOICE = "fast_voice"
    private const val KEY_CONFIRM_CALL = "confirm_before_calling"
    private const val KEY_PAYMENT_SHIELD = "payment_shield"
    private const val KEY_MEMORIES = "memories"
    private const val KEY_JOURNAL = "journal"
    private const val KEY_NOTIFICATIONS = "notifications"
    private const val KEY_PHRASES = "my_phrases"
    private const val KEY_SKILLS = "skills"
    private const val KEY_LEARNED_ROUTES = "learned_routes"
    private const val MAX_LEARNED_ROUTES = 30

    var onboardingDone: Boolean = false
    var userName: String = ""
    var assistantName: String = "Deeli"
    var mood: String = "Assistant"
    var language: String = "Roman Urdu"
    var customInstructions: String = ""
    var fastVoice: Boolean = false
    var confirmBeforeCalling: Boolean = true
    var paymentShield: Boolean = true

    fun get(context: Context): SharedPreferences? {
        return try {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            try {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            } catch (_: Exception) {
                null
            }
        }
    }

    fun bool(ctx: Context, key: String, def: Boolean): Boolean {
        return try {
            get(ctx)?.getBoolean(key, def) ?: def
        } catch (_: Exception) {
            def
        }
    }

    fun str(ctx: Context, key: String, def: String): String {
        return try {
            get(ctx)?.getString(key, def) ?: def
        } catch (_: Exception) {
            def
        }
    }

    fun int(ctx: Context, key: String, def: Int): Int {
        return try {
            get(ctx)?.getInt(key, def) ?: def
        } catch (_: Exception) {
            def
        }
    }

    fun putInt(ctx: Context, key: String, value: Int) {
        try {
            get(ctx)?.edit()?.putInt(key, value)?.apply()
        } catch (_: Exception) {
        }
    }

    fun putBool(ctx: Context, key: String, value: Boolean) {
        try {
            get(ctx)?.edit()?.putBoolean(key, value)?.apply()
            when (key) {
                KEY_ONBOARDING_DONE -> onboardingDone = value
                KEY_FAST_VOICE -> fastVoice = value
                KEY_CONFIRM_CALL -> confirmBeforeCalling = value
                KEY_PAYMENT_SHIELD -> paymentShield = value
            }
        } catch (_: Exception) {
        }
    }

    fun putStr(ctx: Context, key: String, value: String) {
        try {
            get(ctx)?.edit()?.putString(key, value)?.apply()
            when (key) {
                KEY_USER_NAME -> userName = value
                KEY_ASSISTANT_NAME -> assistantName = value
                KEY_MOOD -> mood = value
                KEY_LANGUAGE -> language = value
                KEY_CUSTOM_INSTRUCTIONS -> customInstructions = value
            }
        } catch (_: Exception) {
        }
    }

    fun memories(ctx: Context): List<String> {
        return try {
            str(ctx, KEY_MEMORIES, "")
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addMemory(ctx: Context, text: String) {
        try {
            val clean = text.replace("\n", " ").trim()
            if (clean.isEmpty()) return
            val updated = memories(ctx).toMutableList().apply { add(clean) }
            putStr(ctx, KEY_MEMORIES, updated.joinToString("\n"))
        } catch (_: Exception) {
        }
    }

    fun deleteMemory(ctx: Context, index: Int) {
        try {
            val updated = memories(ctx).toMutableList()
            if (index in updated.indices) {
                updated.removeAt(index)
                putStr(ctx, KEY_MEMORIES, updated.joinToString("\n"))
            }
        } catch (_: Exception) {
        }
    }

    fun journal(ctx: Context): List<String> {
        return try {
            str(ctx, KEY_JOURNAL, "")
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addJournal(ctx: Context, text: String) {
        try {
            val clean = text.replace("\n", " ").trim()
            if (clean.isEmpty()) return
            val updated = journal(ctx).toMutableList().apply { add(clean) }
            putStr(ctx, KEY_JOURNAL, updated.joinToString("\n"))
        } catch (_: Exception) {
        }
    }

    fun notifications(ctx: Context): List<String> {
        return try {
            str(ctx, KEY_NOTIFICATIONS, "")
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        } catch (_: Exception) {
        emptyList()
        }
    }

    fun addNotification(ctx: Context, text: String) {
        try {
            val clean = text.replace("\n", " ").trim()
            if (clean.isEmpty()) return
            val updated = notifications(ctx).toMutableList().apply { add(clean) }
            putStr(ctx, KEY_NOTIFICATIONS, updated.joinToString("\n"))
        } catch (_: Exception) {
        }
    }

    fun phrases(ctx: Context): Map<String, String> {
        return try {
            val raw = str(ctx, KEY_PHRASES, "")
            if (raw.isBlank()) return emptyMap()
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotBlank()) {
                    result[k] = v
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun savePhrase(ctx: Context, phrase: String, command: String) {
        try {
            val key = phrase.trim().lowercase()
            val cmd = command.trim()
            if (key.isEmpty() || cmd.isEmpty()) return
            val map = phrases(ctx).toMutableMap()
            map[key] = cmd
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            putStr(ctx, KEY_PHRASES, obj.toString())
        } catch (_: Exception) {
        }
    }

    fun deletePhrase(ctx: Context, phrase: String): Boolean {
        return try {
            val key = phrase.trim().lowercase()
            val map = phrases(ctx).toMutableMap()
            val removed = map.remove(key) != null
            if (removed) {
                val obj = JSONObject()
                map.forEach { (k, v) -> obj.put(k, v) }
                putStr(ctx, KEY_PHRASES, obj.toString())
            }
            removed
        } catch (_: Exception) {
            false
        }
    }

    fun clearPhrases(ctx: Context) {
        putStr(ctx, KEY_PHRASES, "")
    }

    fun skills(ctx: Context): List<Pair<String, String>> {
        return try {
            val raw = str(ctx, KEY_SKILLS, "")
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            val out = ArrayList<Pair<String, String>>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim()
                val inst = o.optString("instructions", "").trim()
                if (title.isNotEmpty() && inst.isNotEmpty()) {
                    out.add(title to inst)
                }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addSkill(ctx: Context, title: String, instructions: String) {
        try {
            val cleanTitle = title.trim()
            val cleanInst = instructions.trim()
            if (cleanTitle.isEmpty() || cleanInst.isEmpty()) return
            val list = skills(ctx).filterNot { it.first.equals(cleanTitle, ignoreCase = true) }.toMutableList()
            list.add(cleanTitle to cleanInst)
            val arr = JSONArray()
            list.takeLast(40).forEach { (t, ins) ->
                arr.put(JSONObject().put("title", t).put("instructions", ins))
            }
            putStr(ctx, KEY_SKILLS, arr.toString())
        } catch (_: Exception) {
        }
    }

    fun clearSkills(ctx: Context) {
        putStr(ctx, KEY_SKILLS, "")
    }

    fun learnedRoutes(ctx: Context): List<String> {
        return try {
            val raw = str(ctx, KEY_LEARNED_ROUTES, "")
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            val out = ArrayList<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty()) out.add(item)
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addLearnedRoute(ctx: Context, route: String) {
        try {
            val clean = route.replace("\n", " ").trim()
            if (clean.isEmpty()) return
            val list = learnedRoutes(ctx).filterNot { it == clean }.toMutableList()
            list.add(clean)
            val capped = if (list.size > MAX_LEARNED_ROUTES) list.takeLast(MAX_LEARNED_ROUTES) else list
            val arr = JSONArray()
            capped.forEach { arr.put(it) }
            putStr(ctx, KEY_LEARNED_ROUTES, arr.toString())
        } catch (_: Exception) {
        }
    }

    fun clearLearnedRoutes(ctx: Context) {
        putStr(ctx, KEY_LEARNED_ROUTES, "")
    }
}

@Composable
fun OnboardingScreen(
    onDone: (name: String, assistant: String) -> Unit,
    onGoogle: () -> Unit,
    onMicPermission: () -> Unit
) {
    val ctx = LocalContext.current
    var userName by remember {
        mutableStateOf(AppPrefs.str(ctx, "user_name", AppPrefs.userName))
    }
    var assistantName by remember {
        val saved = AppPrefs.str(ctx, "assistant_name", AppPrefs.assistantName)
        mutableStateOf(if (saved.isBlank()) "Deeli" else saved)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DeepNavyTop, NavyBg, DeepNavyBottom)
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        InstrumentLabel(
            text = "// SYS.INIT // Operator Setup",
            accent = IceCyan,
            rightTag = "LAB v0.13"
        )

        Spacer(modifier = Modifier.height(18.dp))

        GlowingOrb(
            active = true,
            modifier = Modifier.size(180.dp),
            listening = false,
            thinking = false,
            speaking = false
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Assalam o alaikum!",
            color = TextPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Main tumhara mobile assistant hoon. App khol sakta hoon, call aur message kar sakta hoon, torch, alarm, aur screen par kaam me madad kar sakta hoon.",
            color = IceCyan.copy(alpha = 0.88f),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .quantumGlassPanel(
                    accent = AuroraMint,
                    secondaryAccent = CyanGlow,
                    cornerRadius = 18.dp,
                    fillAlpha = 0.82f,
                    borderAlpha = 0.42f,
                    tickLength = 10.dp
                )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                InstrumentLabel(
                    text = "SEC // Privacy Shield",
                    accent = AuroraMint,
                    rightTag = "LOCAL"
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Privacy aur Hifazat",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tumhari baatein tumhare phone ya account me rehti hain. Yeh assistant kabhi password nahi mangta, aur paisa ya order se pehle hamesha tum se poochhta hai.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedTextField(
            value = userName,
            onValueChange = { userName = it },
            label = { Text("Tumhara naam") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = deeliFieldColors()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = assistantName,
            onValueChange = { assistantName = it },
            label = { Text("Assistant ka naam") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = deeliFieldColors()
        )

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedButton(
            onClick = onMicPermission,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = RecessedBg.copy(alpha = 0.55f),
                contentColor = IceCyan
            )
        ) {
            Text(
                "Mic ki ijazat do",
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.6.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onGoogle,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VioletGlow.copy(alpha = 0.60f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = RecessedBg.copy(alpha = 0.55f),
                contentColor = TextPrimary
            )
        ) {
            Text(
                "Google se login karo",
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.6.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = {
                val finalAssistant = assistantName.trim().ifBlank { "Deeli" }
                onDone(userName.trim(), finalAssistant)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = Color.White
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(CyanGlow, VioletGlow, SoftMagenta)
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .border(1.dp, IceCyan.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Shuru karo",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        TextButton(
            onClick = {
                val finalAssistant = assistantName.trim().ifBlank { "Deeli" }
                onDone(userName.trim(), finalAssistant)
            }
        ) {
            Text(
                text = "Baghair login ke chalao",
                color = TextMuted,
                fontSize = 13.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun InfoCardsRow(
    batteryPct: Int,
    weatherText: String,
    networkLabel: String,
    networkSub: String = "",
    batteryCharging: Boolean = false,
    serverOnline: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InfoGlassCard(
            label = "BATTERY",
            value = if (batteryPct >= 0) "$batteryPct%" else "--",
            subValue = if (batteryCharging) "Charging" else "Discharging",
            accent = if (batteryCharging) AuroraMint else CyanGlow,
            modifier = Modifier.weight(1f)
        )
        InfoGlassCard(
            label = "WEATHER",
            value = weatherText.ifBlank { "--" },
            subValue = "Lahore",
            accent = AmberWarm,
            modifier = Modifier.weight(1f)
        )
        InfoGlassCard(
            label = "NETWORK",
            value = networkLabel.ifBlank { "Offline" },
            subValue = networkSub.ifBlank { if (serverOnline) "Server OK" else "No link" },
            accent = if (serverOnline) AuroraMint else RosePulse,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun QuickCardsRow(
    onMusic: () -> Unit,
    onStudy: () -> Unit,
    onJournal: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickActionCard(
            title = "Music",
            subtitle = "Gaane chalao",
            accent = RosePulse,
            onClick = onMusic,
            modifier = Modifier.weight(1f)
        )
        QuickActionCard(
            title = "Study",
            subtitle = "Flashcards",
            accent = SkyBlue,
            onClick = onStudy,
            modifier = Modifier.weight(1f)
        )
        QuickActionCard(
            title = "Journal",
            subtitle = "Roz ki baat likho",
            accent = SoftMagenta,
            onClick = onJournal,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun BottomNavBar(
    selected: String,
    onSelect: (String) -> Unit,
    onMic: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(
                label = "Home",
                glyph = "⌂",
                selected = selected == "home",
                onClick = { onSelect("home") },
                modifier = Modifier.weight(1f)
            )
            NavItem(
                label = "Scan",
                glyph = "◎",
                selected = selected == "scan",
                onClick = { onSelect("scan") },
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(RecessedBg.copy(alpha = 0.72f))
                    .border(
                        1.5.dp,
                        Brush.linearGradient(listOf(IceCyan, VioletGlow, SoftMagenta)),
                        CircleShape
                    )
                    .clickable(onClick = onMic),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(CyanGlow, VioletGlow)
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "\uD83C\uDF99",
                        color = Color.White,
                        fontSize = 22.sp
                    )
                }
            }

            NavItem(
                label = "Memories",
                glyph = "✦",
                selected = selected == "memories",
                onClick = { onSelect("memories") },
                modifier = Modifier.weight(1f)
            )
            NavItem(
                label = "Chat",
                glyph = "☰",
                selected = selected == "chat",
                onClick = { onSelect("chat") },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun MemoriesDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf(AppPrefs.memories(ctx)) }
    var draft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(26.dp),
        title = {
            LabDialogTitle(
                code = "// MEM.BANK // Saved Data",
                title = "Memories",
                accent = SoftMagenta,
                rightTag = "${items.size} SAVED"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Nayi memory likho...", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = deeliFieldColors()
                    )
                    Button(
                        onClick = {
                            if (draft.isNotBlank()) {
                                AppPrefs.addMemory(ctx, draft)
                                items = AppPrefs.memories(ctx)
                                draft = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = NavyBg
                        ),
                        border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text("ADD", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (items.isEmpty()) {
                        LabEmptyState(
                            text = "Abhi koi memory nahi. Bolo: yaad rakho ke...",
                            accent = SoftMagenta
                        )
                    } else {
                        items.forEachIndexed { index, entry ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .quantumGlassPanel(
                                        accent = SoftMagenta,
                                        secondaryAccent = VioletGlow,
                                        cornerRadius = 15.dp,
                                        fillAlpha = 0.74f,
                                        borderAlpha = 0.34f,
                                        tickLength = 7.dp
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = (index + 1).toString().padStart(2, '0'),
                                        color = SoftMagenta,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(SoftMagenta, VioletGlow)
                                                )
                                            )
                                    )
                                    Text(
                                        text = entry,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            AppPrefs.deleteMemory(ctx, index)
                                            items = AppPrefs.memories(ctx)
                                        }
                                    ) {
                                        Text(
                                            text = "DELETE",
                                            color = RosePulse,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 0.7.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Band karo", color = IceCyan, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
            }
        }
    )
}

@Composable
fun JournalDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf(AppPrefs.journal(ctx)) }
    var draft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(26.dp),
        title = {
            LabDialogTitle(
                code = "// LOG.BOOK // Daily Entries",
                title = "Journal",
                accent = SkyBlue,
                rightTag = "${entries.size} LOGGED"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Aaj ki baat likho...", color = TextMuted) },
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = deeliFieldColors()
                    )
                    Button(
                        onClick = {
                            if (draft.isNotBlank()) {
                                AppPrefs.addJournal(ctx, draft)
                                entries = AppPrefs.journal(ctx)
                                draft = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = NavyBg
                        ),
                        border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text("ADD", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (entries.isEmpty()) {
                        LabEmptyState(
                            text = "Abhi journal khali hai. Apni roz ki baat yahan likho.",
                            accent = SkyBlue
                        )
                    } else {
                        entries.forEachIndexed { index, item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .quantumGlassPanel(
                                        accent = SkyBlue,
                                        secondaryAccent = CyanGlow,
                                        cornerRadius = 15.dp,
                                        fillAlpha = 0.74f,
                                        borderAlpha = 0.34f,
                                        tickLength = 7.dp
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "LOG." + (index + 1).toString().padStart(2, '0'),
                                        color = SkyBlue,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Band karo", color = IceCyan, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
            }
        }
    )
}

@Composable
fun NotificationsDialog(
    reminders: List<String>,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val notes = remember { AppPrefs.notifications(ctx) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(26.dp),
        title = {
            LabDialogTitle(
                code = "// SIG.FEED // Alerts",
                title = "Notifications",
                accent = AmberWarm,
                rightTag = "LIVE"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionLabel("Reminders")
                if (reminders.isEmpty()) {
                    Text(
                        text = "Abhi koi reminder nahi hai.",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                } else {
                    reminders.forEachIndexed { index, reminder ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .quantumGlassPanel(
                                    accent = AmberWarm,
                                    secondaryAccent = RosePulse,
                                    cornerRadius = 15.dp,
                                    fillAlpha = 0.74f,
                                    borderAlpha = 0.36f,
                                    tickLength = 7.dp
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "T-" + (index + 1).toString().padStart(2, '0'),
                                    color = AmberWarm,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = reminder,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                SectionLabel("Recent Notifications")
                if (notes.isEmpty()) {
                    Text(
                        text = "Abhi koi notification nahi aayi.",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                } else {
                    notes.forEachIndexed { index, note ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .quantumGlassPanel(
                                    accent = SkyBlue,
                                    secondaryAccent = VioletGlow,
                                    cornerRadius = 15.dp,
                                    fillAlpha = 0.74f,
                                    borderAlpha = 0.32f,
                                    tickLength = 7.dp
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(SkyBlue)
                                )
                                Text(
                                    text = note,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = (index + 1).toString().padStart(2, '0'),
                                    color = TextMuted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Band karo", color = IceCyan, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
            }
        }
    )
}

@Composable
fun ScanDialog(
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(26.dp),
        title = {
            LabDialogTitle(
                code = "// OPTIC.SCAN // Vision",
                title = "Visual Scan",
                accent = CyanGlow,
                rightTag = "CAM READY"
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScanModeRow(
                    title = "Document scan",
                    subtitle = "Camera se safai ke sath page ya receipt scan karo",
                    accent = CyanGlow,
                    onClick = onCamera
                )
                ScanModeRow(
                    title = "Photo / gallery se scan",
                    subtitle = "Gallery ki tasveer se text aur tafseel nikalo",
                    accent = VioletGlow,
                    onClick = onGallery
                )
                ScanModeRow(
                    title = "Sawal poochho tasveer par",
                    subtitle = "Kisi bhi photo ko chuno aur us ke baare me poochho",
                    accent = SoftMagenta,
                    onClick = onGallery
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Band karo", color = IceCyan, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
            }
        }
    )
}

@Composable
fun CommandsGuideDialog(onDismiss: () -> Unit) {
    val commands = remember {
        listOf(
            "WhatsApp kholo" to "WhatsApp ya koi bhi app foran kholne ke liye",
            "Torch on karo" to "Mobile flashlight on ya off karne ke liye",
            "Falan ko call karo" to "Naam bol kar call lagane ke liye (pehle poochh kar)",
            "Alarm lagao" to "Subah ya kisi waqt ka alarm set karne ke liye",
            "Volume barhao" to "Media ya ring volume kam ya zyada karne ke liye",
            "Yaad rakho ke..." to "Koi zaroori baat memory me mehfooz karne ke liye",
            "Flashcards banao" to "Study aur revision ke cards tayyar karne ke liye",
            "Document scan karo" to "Camera se document ya note parhne ke liye",
            "18 x 4 / 15 + 27" to "Local calculator (bina internet safe calculation)",
            "10 km to miles / 5 kg to pounds" to "Unit conversion (km/miles, kg/lbs, C/F, L/gal)",
            "Tokyo me kya time hai" to "World clock (Tokyo, London, Dubai, New York, Riyadh, Delhi, Karachi, UTC)",
            "Storage kitni free hai / Uptime" to "Phone status: storage, uptime, Android version, charging state",
            "Maps par Lahore search karo" to "Google Maps search open karne ke liye",
            "Calendar kholo" to "Aaj ki date ke sath calendar open karne ke liye",
            "Display / Sound / Battery settings" to "Seedha wifi, bluetooth, sound, display, apps, battery, storage settings",
            "Phrase sikhao: chai = youtube kholo" to "Apna custom shortcut phrase sikhane ke liye ('mere phrases' se dekhein)",
            "Skill sikhao: title — hidayat" to "Assistant ko custom skill sikhane ke liye",
            "Email draft banao leave request" to "Local email template tayyar karne ke liye (kabhi auto-send nahi)",
            "Bas (ruk jao)" to "Assistant aur agent ko foran rokne ya khamosh karne ke liye"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(26.dp),
        title = {
            LabDialogTitle(
                code = "// CMD.INDEX // Voice Ops",
                title = "Commands & Guide",
                accent = VioletGlow,
                rightTag = "${commands.size} CMDS"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                commands.forEachIndexed { index, (cmd, desc) ->
                    val accent = listOf(
                        CyanGlow, VioletGlow, SoftMagenta, SkyBlue, AuroraMint
                    )[index % 5]
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .quantumGlassPanel(
                                accent = accent,
                                secondaryAccent = VioletGlow,
                                cornerRadius = 15.dp,
                                fillAlpha = 0.74f,
                                borderAlpha = 0.32f,
                                tickLength = 7.dp
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = ">" + (index + 1).toString().padStart(2, '0'),
                                color = accent,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cmd,
                                    color = IceCyan,
                                    fontSize = 13.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = desc,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Samajh gaya", color = IceCyan, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
            }
        }
    )
}

@Composable
fun SettingsHubDialog(
    onDismiss: () -> Unit,
    onProvider: () -> Unit,
    onAccount: () -> Unit,
    onAccessibility: () -> Unit,
    onMemories: () -> Unit,
    onCommands: () -> Unit,
    onBubble: () -> Unit,
    bubbleOn: Boolean,
    onClearHistory: () -> Unit = {}
) {
    val ctx = LocalContext.current

    var userName by remember {
        mutableStateOf(AppPrefs.str(ctx, "user_name", AppPrefs.userName))
    }
    var assistantName by remember {
        val saved = AppPrefs.str(ctx, "assistant_name", AppPrefs.assistantName)
        mutableStateOf(if (saved.isBlank()) "Deeli" else saved)
    }
    var mood by remember {
        mutableStateOf(AppPrefs.str(ctx, "mood", AppPrefs.mood))
    }
    var language by remember {
        mutableStateOf(AppPrefs.str(ctx, "language", AppPrefs.language))
    }
    var instructions by remember {
        mutableStateOf(AppPrefs.str(ctx, "custom_instructions", AppPrefs.customInstructions))
    }
    var fastVoice by remember {
        mutableStateOf(AppPrefs.bool(ctx, "fast_voice", AppPrefs.fastVoice))
    }
    var paymentShield by remember {
        mutableStateOf(AppPrefs.bool(ctx, "payment_shield", AppPrefs.paymentShield))
    }
    var confirmCall by remember {
        mutableStateOf(AppPrefs.bool(ctx, "confirm_before_calling", AppPrefs.confirmBeforeCalling))
    }
    var offlineSpeech by remember {
        mutableStateOf(AppPrefs.bool(ctx, "offline_speech", false))
    }
    var wakePhrase by remember {
        mutableStateOf(AppPrefs.bool(ctx, "wake_phrase", false))
    }
    var offlineStatus by remember {
        mutableStateOf(
            if (OfflineSpeech.isModelReady(ctx)) "Model tayyar hai — baghair internet sunega"
            else "Pehli dafa ~42 MB model download hoga"
        )
    }
    val settingsScope = rememberCoroutineScope()
    var defaultAssistantExpanded by remember { mutableStateOf(false) }
    var privacyExpanded by remember { mutableStateOf(false) }
    var agentMode by remember { mutableStateOf(AppPrefs.bool(ctx, "agent_mode", true)) }
    var agentPreview by remember { mutableStateOf(AppPrefs.bool(ctx, "agent_preview", false)) }
    var excludedApps by remember { mutableStateOf(AppPrefs.str(ctx, "excluded_apps", "")) }
    var temporaryChat by remember { mutableStateOf(AppPrefs.bool(ctx, "temporary_chat", false)) }
    var screenshotSharing by remember { mutableStateOf(JarvisGuard.screenLookEnabled(ctx)) }
    var allowlistEnabled by remember { mutableStateOf(AppPrefs.bool(ctx, "allowlist_enabled", false)) }
    var allowedApps by remember { mutableStateOf(AppPrefs.str(ctx, "allowed_apps", "")) }
    var selfCheckResults by remember { mutableStateOf<List<JarvisGuard.CheckResult>>(emptyList()) }
    var selfCheckRunning by remember { mutableStateOf(false) }
    var customBaseUrl by remember {
        mutableStateOf(AppPrefs.str(ctx, "custom_base_url", AiProviders.DEFAULT_CUSTOM_BASE_URL))
    }
    var customModel by remember {
        mutableStateOf(AppPrefs.str(ctx, "custom_model", AiProviders.DEFAULT_CUSTOM_MODEL))
    }
    var appearance by remember { mutableStateOf(AppPrefs.str(ctx, "appearance", "Dark")) }
    var skillsList by remember { mutableStateOf(AppPrefs.skills(ctx)) }
    var routesCount by remember { mutableStateOf(AppPrefs.learnedRoutes(ctx).size) }
    var skillsExpanded by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf("") }

    val moods = listOf("Assistant", "Dost (friendly)", "Teacher", "Professional")
    val languages = listOf("Roman Urdu", "English", "Urdu")
    val appearances = listOf("Dark", "Light", "System")

    // Own Dialog + one scroll area. AlertDialog's built-in text slot also
    // scrolls, and the double scroll made headings draw over the cards.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
                .quantumGlassPanel(
                    accent = CyanGlow,
                    secondaryAccent = VioletGlow,
                    cornerRadius = 26.dp,
                    fillAlpha = 0.94f,
                    borderAlpha = 0.50f,
                    tickLength = 14.dp
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                LabDialogTitle(
                    code = "// SYS.CONFIG // Control Deck",
                    title = "Settings",
                    accent = CyanGlow,
                    rightTag = "LAB"
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                SectionLabel("Identity")
                OutlinedTextField(
                    value = userName,
                    onValueChange = {
                        userName = it
                        AppPrefs.putStr(ctx, "user_name", it)
                    },
                    label = { Text("Tumhara naam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = deeliFieldColors()
                )
                OutlinedTextField(
                    value = assistantName,
                    onValueChange = {
                        assistantName = it
                        AppPrefs.putStr(ctx, "assistant_name", it)
                    },
                    label = { Text("Assistant ka naam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = deeliFieldColors()
                )

                SectionLabel("Mood & Personality")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moods.forEach { option ->
                        SelectionPill(
                            text = option,
                            selected = mood == option,
                            onClick = {
                                mood = option
                                AppPrefs.putStr(ctx, "mood", option)
                            }
                        )
                    }
                }

                SectionLabel("Voice & Language")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    languages.forEach { option ->
                        SelectionPill(
                            text = option,
                            selected = language == option,
                            onClick = {
                                language = option
                                AppPrefs.putStr(ctx, "language", option)
                            }
                        )
                    }
                }

                SectionLabel("Custom Instructions")
                OutlinedTextField(
                    value = instructions,
                    onValueChange = {
                        instructions = it
                        AppPrefs.putStr(ctx, "custom_instructions", it)
                    },
                    placeholder = { Text("Assistant ke liye khaas hidayat...", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = deeliFieldColors()
                )

                GlassDivider()

                SettingsRow(
                    title = "AI Provider & Model",
                    subtitle = "Model aur API settings chuno",
                    onClick = onProvider
                )
                SettingsRow(
                    title = "Account / Google login",
                    subtitle = "Apna Google account joro",
                    onClick = onAccount
                )

                GlassDivider()

                SettingsSwitchRow(
                    title = "Fast Live Voice Mode",
                    subtitle = "Tez jawab ke liye live voice",
                    checked = fastVoice,
                    onCheckedChange = {
                        fastVoice = it
                        AppPrefs.putBool(ctx, "fast_voice", it)
                    }
                )
                SettingsSwitchRow(
                    title = "Payment Shield",
                    subtitle = "Confirm before money",
                    checked = paymentShield,
                    onCheckedChange = {
                        paymentShield = it
                        AppPrefs.putBool(ctx, "payment_shield", it)
                    }
                )
                SettingsSwitchRow(
                    title = "Confirm Before Calling",
                    subtitle = "Call milane se pehle poochhe",
                    checked = confirmCall,
                    onCheckedChange = {
                        confirmCall = it
                        AppPrefs.putBool(ctx, "confirm_before_calling", it)
                    }
                )
                SettingsSwitchRow(
                    title = "Offline Sunna (tez)",
                    subtitle = offlineStatus,
                    checked = offlineSpeech,
                    onCheckedChange = { enabled ->
                        offlineSpeech = enabled
                        AppPrefs.putBool(ctx, "offline_speech", enabled)
                        if (enabled && !OfflineSpeech.isModelReady(ctx)) {
                            offlineStatus = "Model download ho raha hai... 0%"
                            settingsScope.launch {
                                val ok = OfflineSpeech.downloadModel(ctx) { pct ->
                                    settingsScope.launch(Dispatchers.Main) {
                                        offlineStatus = "Model download ho raha hai... $pct%"
                                    }
                                }
                                withContext(Dispatchers.Main) {
                                    offlineStatus = if (ok)
                                        "Model tayyar hai — baghair internet sunega"
                                    else
                                        "Download fail — internet check karke dobara on karo"
                                    if (!ok) {
                                        offlineSpeech = false
                                        AppPrefs.putBool(ctx, "offline_speech", false)
                                    }
                                }
                            }
                        }
                    }
                )
                SettingsSwitchRow(
                    title = "Hey Deeli (wake phrase)",
                    subtitle = "Bol kar jagao — offline model chahiye, battery thodi lagegi",
                    checked = wakePhrase,
                    onCheckedChange = { enabled ->
                        if (enabled && !OfflineSpeech.isModelReady(ctx)) {
                            offlineStatus = "Wake phrase ke liye pehle Offline Sunna on karke model download karo"
                        } else {
                            wakePhrase = enabled
                            AppPrefs.putBool(ctx, "wake_phrase", enabled)
                            if (enabled) WakeWordService.start(ctx) else WakeWordService.stop(ctx)
                        }
                    }
                )
                SettingsSwitchRow(
                    title = "Floating Bubble",
                    subtitle = "Screen par chhota assistant bubble",
                    checked = bubbleOn,
                    onCheckedChange = { onBubble() }
                )

                GlassDivider()

                SectionLabel("Appearance")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    appearances.forEach { option ->
                        SelectionPill(
                            text = option,
                            selected = appearance == option,
                            onClick = {
                                appearance = option
                                AppPrefs.putStr(ctx, "appearance", option)
                            }
                        )
                    }
                }

                GlassDivider()

                SectionLabel("Agent / Screen Control")
                SettingsSwitchRow(
                    title = "Agent mode",
                    subtitle = "Off hone par agent screen control nahi karega",
                    checked = agentMode,
                    onCheckedChange = {
                        agentMode = it
                        AppPrefs.putBool(ctx, "agent_mode", it)
                    }
                )
                SettingsSwitchRow(
                    title = "Preview har step",
                    subtitle = "Click, type ya open_app se pehle highlight aur confirm poochhe",
                    checked = agentPreview,
                    onCheckedChange = {
                        agentPreview = it
                        AppPrefs.putBool(ctx, "agent_preview", it)
                    }
                )
                OutlinedTextField(
                    value = excludedApps,
                    onValueChange = {
                        excludedApps = it
                        AppPrefs.putStr(ctx, "excluded_apps", it)
                    },
                    label = { Text("Excluded apps (comma separated)") },
                    placeholder = { Text("com.example.bank, JazzCash", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = deeliFieldColors()
                )
                SettingsSwitchRow(
                    title = "Temporary chat",
                    subtitle = "On hone par chat history save aur load nahi hogi",
                    checked = temporaryChat,
                    onCheckedChange = {
                        temporaryChat = it
                        AppPrefs.putBool(ctx, "temporary_chat", it)
                    }
                )
                SettingsSwitchRow(
                    title = "Screen sirf kehne par dekho",
                    subtitle = "Default band. \"Screen dekho\" bolne par hi on-device text snapshot AI ko jayega, tasveer upload nahi hoti. Private/bank apps par band rahega.",
                    checked = screenshotSharing,
                    onCheckedChange = {
                        screenshotSharing = it
                        AppPrefs.putBool(ctx, "screen_look_enabled", it)
                        AppPrefs.putBool(ctx, "screenshot_sharing", it)
                    }
                )
                SettingsSwitchRow(
                    title = "Allowed apps only (allowlist)",
                    subtitle = "On ho to agent sirf neeche likhi apps kholega/chalayega. Delete/rename/move/uninstall hamesha band hai.",
                    checked = allowlistEnabled,
                    onCheckedChange = {
                        allowlistEnabled = it
                        AppPrefs.putBool(ctx, "allowlist_enabled", it)
                    }
                )
                OutlinedTextField(
                    value = allowedApps,
                    onValueChange = {
                        allowedApps = it
                        AppPrefs.putStr(ctx, "allowed_apps", it)
                    },
                    label = { Text("Allowed apps (comma separated)") },
                    placeholder = { Text("WhatsApp, YouTube, Chrome, Calculator", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = deeliFieldColors()
                )
                SettingsRow(
                    title = if (selfCheckRunning) "Self Check chal raha hai..." else "Self Check",
                    subtitle = "Mic, speaker, server, API, accessibility, overlay, battery, offline model — asal test se PASS/FAIL",
                    onClick = {
                        if (!selfCheckRunning) {
                            selfCheckRunning = true
                            settingsScope.launch {
                                val results = try {
                                    JarvisGuard.selfCheck(ctx)
                                } catch (_: Throwable) {
                                    emptyList()
                                }
                                withContext(Dispatchers.Main) {
                                    selfCheckResults = results
                                    selfCheckRunning = false
                                }
                            }
                        }
                    }
                )
                selfCheckResults.forEach { result ->
                    Text(
                        text = (if (result.pass) "PASS" else "FAIL") + "  " + result.name + " — " + result.detail,
                        color = if (result.pass) IceCyan else Color(0xFFFF8A80),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    )
                }
                OutlinedTextField(
                    value = customBaseUrl,
                    onValueChange = {
                        customBaseUrl = it
                        AppPrefs.putStr(ctx, "custom_base_url", it)
                    },
                    label = { Text("Custom provider base URL") },
                    placeholder = { Text("https://api.openai.com/v1", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = deeliFieldColors()
                )
                OutlinedTextField(
                    value = customModel,
                    onValueChange = {
                        customModel = it
                        AppPrefs.putStr(ctx, "custom_model", it)
                    },
                    label = { Text("Custom provider model") },
                    placeholder = { Text("gpt-4o-mini", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = deeliFieldColors()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onClearHistory()
                            statusBanner = "Chat history saaf ho gayi."
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.38f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = RecessedBg.copy(alpha = 0.50f),
                            contentColor = IceCyan
                        )
                    ) {
                        Text("Clear history", color = IceCyan, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            AppPrefs.clearLearnedRoutes(ctx)
                            routesCount = 0
                            statusBanner = "Learned routes saaf ho gaye."
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.38f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = RecessedBg.copy(alpha = 0.50f),
                            contentColor = IceCyan
                        )
                    ) {
                        Text("Clear routes ($routesCount)", color = IceCyan, fontSize = 11.5.sp)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { skillsExpanded = !skillsExpanded },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.38f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = RecessedBg.copy(alpha = 0.50f),
                            contentColor = IceCyan
                        )
                    ) {
                        Text("Skills dekho (${skillsList.size})", color = IceCyan, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            AppPrefs.clearSkills(ctx)
                            skillsList = emptyList()
                            statusBanner = "Skills saaf ho gayi hain."
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.38f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = RecessedBg.copy(alpha = 0.50f),
                            contentColor = IceCyan
                        )
                    ) {
                        Text("Clear skills", color = SoftMagenta, fontSize = 11.5.sp)
                    }
                }
                if (skillsExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .quantumGlassPanel(
                                accent = SoftMagenta,
                                secondaryAccent = VioletGlow,
                                cornerRadius = 14.dp,
                                fillAlpha = 0.66f,
                                borderAlpha = 0.34f,
                                tickLength = 7.dp
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            InstrumentLabel(
                                text = "SKL // Installed Skills",
                                accent = SoftMagenta,
                                rightTag = "${skillsList.size}"
                            )
                            if (skillsList.isEmpty()) {
                                Text(
                                    text = "Koi skill saved nahi. Bolo: skill sikhao: title — hidayat",
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                            } else {
                                skillsList.forEach { (title, inst) ->
                                    Text(
                                        text = "• $title: $inst",
                                        color = IceCyan,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }
                if (statusBanner.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .quantumGlassPanel(
                                accent = AuroraMint,
                                secondaryAccent = CyanGlow,
                                cornerRadius = 12.dp,
                                fillAlpha = 0.62f,
                                borderAlpha = 0.42f,
                                showCornerTicks = false
                            )
                    ) {
                        Text(
                            text = "// " + statusBanner,
                            color = AuroraMint,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }

                GlassDivider()

                SettingsRow(
                    title = "Accessibility",
                    subtitle = "Screen control ki ijazat kholo",
                    onClick = onAccessibility
                )

                SettingsRow(
                    title = "Default Assistant",
                    subtitle = "Tap karo guide dekhne ke liye",
                    onClick = { defaultAssistantExpanded = !defaultAssistantExpanded }
                )
                if (defaultAssistantExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .quantumGlassPanel(
                                accent = CyanGlow,
                                secondaryAccent = SkyBlue,
                                cornerRadius = 14.dp,
                                fillAlpha = 0.66f,
                                borderAlpha = 0.38f,
                                tickLength = 7.dp
                            )
                    ) {
                        Text(
                            text = "Settings > Apps > Default apps > Digital assistant app > Deeli AI",
                            color = IceCyan,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                SettingsRow(
                    title = "Memories",
                    subtitle = "Saved baatein dekho ya delete karo",
                    onClick = onMemories
                )
                SettingsRow(
                    title = "Commands & Guide",
                    subtitle = "Voice commands ki list dekho",
                    onClick = onCommands
                )

                SettingsRow(
                    title = "Privacy",
                    subtitle = "Tap karo tafseel ke liye",
                    onClick = { privacyExpanded = !privacyExpanded }
                )
                if (privacyExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .quantumGlassPanel(
                                accent = AuroraMint,
                                secondaryAccent = VioletGlow,
                                cornerRadius = 14.dp,
                                fillAlpha = 0.66f,
                                borderAlpha = 0.38f,
                                tickLength = 7.dp
                            )
                    ) {
                        Text(
                            text = "Screen text model ko tab jata hai jab Agent mode on ho. Screenshot sharing alag opt-in hai (default band, Android 14+). Tumhari API keys encrypted phone par mehfooz rehti hain. Server mode me keys server par rehti hain. Assistant tumhara password kabhi nahi mangta.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Band karo", color = IceCyan, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun DrawerContent(
    assistantName: String,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(290.dp)
            .background(
                Brush.verticalGradient(
                    listOf(DeepNavyTop, NavyBg, DeepNavyBottom)
                )
            )
            .border(1.dp, GlassBorder)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .quantumGlassPanel(
                    accent = CyanGlow,
                    secondaryAccent = SoftMagenta,
                    cornerRadius = 20.dp,
                    fillAlpha = 0.86f,
                    borderAlpha = 0.46f,
                    tickLength = 11.dp
                )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                InstrumentLabel(
                    text = "// Operator Console",
                    accent = IceCyan,
                    rightTag = "ONLINE"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlowingOrb(
                        active = true,
                        modifier = Modifier.size(52.dp),
                        listening = false,
                        thinking = false,
                        speaking = false
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = assistantName.ifBlank { "Deeli" },
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tumhara mobile assistant",
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        InstrumentLabel(text = "Navigation", accent = CyanGlow, rightTag = "// NAV")
        Spacer(modifier = Modifier.height(4.dp))

        DrawerRow(label = "Home", glyph = "⌂", onClick = { onSelect("home") })
        DrawerRow(label = "Visual Scan", glyph = "◎", onClick = { onSelect("scan") })
        DrawerRow(label = "Memories", glyph = "✦", onClick = { onSelect("memories") })
        DrawerRow(label = "Chat", glyph = "☰", onClick = { onSelect("chat") })

        Spacer(modifier = Modifier.height(12.dp))
        GlassDivider()
        Spacer(modifier = Modifier.height(6.dp))
        InstrumentLabel(text = "Workspaces", accent = VioletGlow, rightTag = "// MODS")
        Spacer(modifier = Modifier.height(4.dp))

        DrawerRow(label = "Study", glyph = "•", onClick = { onSelect("study") })
        DrawerRow(label = "Documents", glyph = "•", onClick = { onSelect("documents") })
        DrawerRow(label = "Notifications", glyph = "•", onClick = { onSelect("notifications") })
        DrawerRow(label = "Settings", glyph = "•", onClick = { onSelect("settings") })
        DrawerRow(label = "Account", glyph = "•", onClick = { onSelect("account") })
    }
}

@Composable
private fun deeliFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = IceCyan,
    unfocusedBorderColor = GlassBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = CyanGlow,
    unfocusedLabelColor = TextMuted,
    focusedPlaceholderColor = TextMuted,
    unfocusedPlaceholderColor = TextMuted.copy(alpha = 0.75f),
    cursorColor = CyanGlow,
    focusedContainerColor = RecessedBg.copy(alpha = 0.72f),
    unfocusedContainerColor = RecessedBg.copy(alpha = 0.55f)
)

/** Scientific dialog header: monospace instrument code, bold title, holographic rule. */
@Composable
private fun LabDialogTitle(
    code: String,
    title: String,
    accent: Color,
    rightTag: String? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        InstrumentLabel(text = code, accent = accent, rightTag = rightTag)
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            letterSpacing = (-0.2).sp
        )
        Spacer(modifier = Modifier.height(9.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = 0.85f),
                            VioletGlow.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

/** Recessed "no data" readout used by the list dialogs. */
@Composable
private fun LabEmptyState(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .quantumGlassPanel(
                accent = accent,
                secondaryAccent = VioletGlow,
                cornerRadius = 14.dp,
                fillAlpha = 0.58f,
                borderAlpha = 0.30f,
                tickLength = 7.dp
            )
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = "// NO DATA",
                color = accent,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = text,
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun InfoGlassCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subValue: String = ""
) {
    Box(
        modifier = modifier.quantumGlassPanel(
            accent = accent,
            secondaryAccent = VioletGlow,
            cornerRadius = 18.dp,
            fillAlpha = 0.62f,
            borderAlpha = 0.42f,
            tickLength = 7.dp
        )
    ) {
        Column(modifier = Modifier.heightIn(min = 104.dp).padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
                )
                Text(
                    text = label,
                    color = accent.copy(alpha = 0.92f),
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = value,
                color = TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subValue.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subValue,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            // Telemetry tick strip
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(5) { i ->
                    Box(
                        modifier = Modifier
                            .width(9.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(accent.copy(alpha = 0.25f + i * 0.16f))
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tag = when (title) {
        "Music" -> "AUD.01"
        "Study" -> "MEM.02"
        "Journal" -> "LOG.03"
        else -> "MOD"
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .quantumGlassPanel(
                accent = accent,
                secondaryAccent = VioletGlow,
                cornerRadius = 18.dp,
                fillAlpha = 0.82f,
                borderAlpha = 0.42f,
                tickLength = 9.dp
            )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "// $tag",
                    color = accent,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.horizontalGradient(listOf(accent, VioletGlow))
                    )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextMuted,
                fontSize = 11.sp,
                maxLines = 2,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun NavItem(
    label: String,
    glyph: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) IceCyan else TextMuted
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) {
                    Brush.verticalGradient(
                        listOf(
                            CyanGlow.copy(alpha = 0.26f),
                            VioletGlow.copy(alpha = 0.16f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent)
                    )
                }
            )
            .border(
                1.dp,
                if (selected) CyanGlow.copy(alpha = 0.50f) else Color.Transparent,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = glyph,
            color = tint,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(if (selected) 5.dp else 4.dp)
                .clip(CircleShape)
                .background(if (selected) CyanGlow else Color.Transparent)
                .border(
                    1.dp,
                    if (selected) IceCyan.copy(alpha = 0.7f) else Color.Transparent,
                    CircleShape
                )
        )
    }
}

@Composable
private fun ScanModeRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val tag = when {
        title.startsWith("Document") -> "CAM.01"
        title.startsWith("Photo") -> "IMG.02"
        else -> "ASK.03"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .quantumGlassPanel(
                accent = accent,
                secondaryAccent = VioletGlow,
                cornerRadius = 18.dp,
                fillAlpha = 0.80f,
                borderAlpha = 0.42f,
                tickLength = 9.dp
            )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "// $tag",
                    color = accent,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Text(
                text = "›",
                color = accent,
                fontSize = 20.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val accent = when (text) {
        "Identity" -> IceCyan
        "Mood & Personality" -> SoftMagenta
        "Voice & Language" -> SkyBlue
        "Custom Instructions" -> VioletGlow
        "Appearance" -> RosePulse
        "Agent / Screen Control" -> AuroraMint
        "Reminders" -> AmberWarm
        "Recent Notifications" -> SkyBlue
        else -> CyanGlow
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp)
    ) {
        InstrumentLabel(text = text, accent = accent, rightTag = "// MOD")
    }
}

@Composable
private fun GlassDivider() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, CyanGlow.copy(alpha = 0.45f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(IceCyan)
                .border(1.dp, CyanGlow.copy(alpha = 0.55f), CircleShape)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(VioletGlow.copy(alpha = 0.45f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun SelectionPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) {
                    Brush.horizontalGradient(
                        listOf(
                            CyanGlow.copy(alpha = 0.34f),
                            VioletGlow.copy(alpha = 0.30f)
                        )
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            RecessedBg.copy(alpha = 0.60f),
                            RecessedBg.copy(alpha = 0.45f)
                        )
                    )
                }
            )
            .border(
                1.dp,
                if (selected) {
                    Brush.horizontalGradient(listOf(IceCyan, SoftMagenta))
                } else {
                    Brush.horizontalGradient(listOf(GlassBorder, GlassBorder))
                },
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (selected) IceCyan else TextMuted.copy(alpha = 0.55f))
            )
            Text(
                text = text,
                color = if (selected) TextPrimary else TextMuted,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val accent = when (title) {
        "AI Provider & Model" -> VioletGlow
        "Account / Google login" -> AuroraMint
        "Accessibility" -> SkyBlue
        "Default Assistant" -> CyanGlow
        "Memories" -> SoftMagenta
        "Commands & Guide" -> AmberWarm
        "Privacy" -> RosePulse
        else -> CyanGlow
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .quantumGlassPanel(
                accent = accent,
                secondaryAccent = VioletGlow,
                cornerRadius = 16.dp,
                fillAlpha = 0.74f,
                borderAlpha = 0.34f,
                tickLength = 8.dp
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.verticalGradient(listOf(accent, VioletGlow)))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Text(
                text = "›",
                color = accent,
                fontSize = 20.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accent = if (checked) AuroraMint else CyanGlow
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .quantumGlassPanel(
                accent = accent,
                secondaryAccent = VioletGlow,
                cornerRadius = 16.dp,
                fillAlpha = 0.74f,
                borderAlpha = if (checked) 0.46f else 0.30f,
                tickLength = 8.dp
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accent.copy(alpha = if (checked) 1f else 0.45f),
                                VioletGlow.copy(alpha = if (checked) 0.9f else 0.35f)
                            )
                        )
                    )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (checked) "// STATE: ON" else "// STATE: OFF",
                    color = accent.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = NavyBg,
                    checkedTrackColor = AuroraMint,
                    checkedBorderColor = IceCyan.copy(alpha = 0.65f),
                    uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = RecessedBg,
                    uncheckedBorderColor = GlassBorder
                )
            )
        }
    }
}

@Composable
private fun DrawerRow(
    label: String,
    glyph: String,
    onClick: () -> Unit
) {
    val accent = when (label) {
        "Home" -> CyanGlow
        "Visual Scan" -> SkyBlue
        "Memories" -> SoftMagenta
        "Chat" -> VioletGlow
        "Study" -> AuroraMint
        "Documents" -> AmberWarm
        "Notifications" -> RosePulse
        "Settings" -> IceCyan
        "Account" -> AuroraMint
        else -> CyanGlow
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .quantumGlassPanel(
                accent = accent,
                secondaryAccent = VioletGlow,
                cornerRadius = 16.dp,
                fillAlpha = 0.66f,
                borderAlpha = 0.30f,
                tickLength = 8.dp
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.13f))
                    .border(1.dp, accent.copy(alpha = 0.50f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = glyph,
                    color = accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = label,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "›",
                color = accent.copy(alpha = 0.85f),
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
