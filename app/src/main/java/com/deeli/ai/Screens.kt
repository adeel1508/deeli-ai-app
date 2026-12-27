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
import androidx.compose.material3.Surface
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
            .background(NavyBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))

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
            color = Color.White,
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

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = CardBg.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Privacy aur Hifazat",
                    color = CyanGlow,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tumhari baatein tumhare phone ya account me rehti hain. Yeh assistant kabhi password nahi mangta, aur paisa ya order se pehle hamesha tum se poochhta hai.",
                    color = TextMuted,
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
            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CardBg.copy(alpha = 0.5f),
                contentColor = IceCyan
            )
        ) {
            Text("Mic ki ijazat do", fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onGoogle,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VioletGlow.copy(alpha = 0.75f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CardBg.copy(alpha = 0.5f),
                contentColor = Color.White
            )
        ) {
            Text("Google se login karo", fontWeight = FontWeight.Medium)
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
                            colors = listOf(CyanGlow, VioletGlow)
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Shuru karo",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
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
            accent = IceCyan,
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
            accent = CyanGlow,
            onClick = onMusic,
            modifier = Modifier.weight(1f)
        )
        QuickActionCard(
            title = "Study",
            subtitle = "Flashcards",
            accent = VioletGlow,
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = CardBg.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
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
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(CyanGlow, VioletGlow)
                        )
                    )
                    .border(2.dp, IceCyan.copy(alpha = 0.65f), CircleShape)
                    .clickable(onClick = onMic),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Mic",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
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
        titleContentColor = Color.White,
        textContentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Memories",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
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
                        Text(
                            text = "Abhi koi memory nahi. Bolo: yaad rakho ke...",
                            color = TextMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        items.forEachIndexed { index, entry ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = CardBg.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            AppPrefs.deleteMemory(ctx, index)
                                            items = AppPrefs.memories(ctx)
                                        }
                                    ) {
                                        Text(
                                            text = "Delete",
                                            color = SoftMagenta,
                                            fontSize = 12.sp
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
                Text("Band karo", color = CyanGlow)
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
        titleContentColor = Color.White,
        textContentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Journal",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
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
                        Text(
                            text = "Abhi journal khali hai. Apni roz ki baat yahan likho.",
                            color = TextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        entries.forEach { item ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = CardBg.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Text(
                                    text = item,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Band karo", color = CyanGlow)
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
        titleContentColor = Color.White,
        textContentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Notifications",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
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
                    reminders.forEach { reminder ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = CardBg.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text(
                                text = reminder,
                                color = IceCyan,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp)
                            )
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
                    notes.forEach { note ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = CardBg.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text(
                                text = note,
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Band karo", color = CyanGlow)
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
        titleContentColor = Color.White,
        textContentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Visual Scan",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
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
                Text("Band karo", color = CyanGlow)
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
        titleContentColor = Color.White,
        textContentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Commands & Guide",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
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
                commands.forEach { (cmd, desc) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CardBg.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = cmd,
                                color = IceCyan,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = desc,
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Samajh gaya", color = CyanGlow)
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
    var screenshotSharing by remember { mutableStateOf(AppPrefs.bool(ctx, "screenshot_sharing", false)) }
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
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = DialogSurface,
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                Text(
                    text = "Settings",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
                Spacer(Modifier.height(10.dp))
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
                    title = "Screenshot sharing (opt-in)",
                    subtitle = "Default band. Android 14+ par support; alag ijazat zaroori",
                    checked = screenshotSharing,
                    onCheckedChange = {
                        screenshotSharing = it
                        AppPrefs.putBool(ctx, "screenshot_sharing", it)
                    }
                )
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
                        border = BorderStroke(1.dp, GlassBorder)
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
                        border = BorderStroke(1.dp, GlassBorder)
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
                        border = BorderStroke(1.dp, GlassBorder)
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
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Text("Clear skills", color = SoftMagenta, fontSize = 11.5.sp)
                    }
                }
                if (skillsExpanded) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = NavyBg.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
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
                    Text(
                        text = statusBanner,
                        color = AuroraMint,
                        fontSize = 12.sp
                    )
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
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = NavyBg.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.35f))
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
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = NavyBg.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, VioletGlow.copy(alpha = 0.4f))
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
                        Text("Band karo", color = CyanGlow)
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
            .background(NavyBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = CardBg.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tumhara mobile assistant",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        DrawerRow(label = "Home", glyph = "⌂", onClick = { onSelect("home") })
        DrawerRow(label = "Visual Scan", glyph = "◎", onClick = { onSelect("scan") })
        DrawerRow(label = "Memories", glyph = "✦", onClick = { onSelect("memories") })
        DrawerRow(label = "Chat", glyph = "☰", onClick = { onSelect("chat") })

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "WORKSPACES",
            color = CyanGlow,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )

        DrawerRow(label = "Study", glyph = "•", onClick = { onSelect("study") })
        DrawerRow(label = "Documents", glyph = "•", onClick = { onSelect("documents") })
        DrawerRow(label = "Notifications", glyph = "•", onClick = { onSelect("notifications") })
        DrawerRow(label = "Settings", glyph = "•", onClick = { onSelect("settings") })
        DrawerRow(label = "Account", glyph = "•", onClick = { onSelect("account") })
    }
}

@Composable
private fun deeliFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyanGlow,
    unfocusedBorderColor = GlassBorder,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = CyanGlow,
    unfocusedLabelColor = TextMuted,
    cursorColor = CyanGlow,
    focusedContainerColor = CardBg.copy(alpha = 0.5f),
    unfocusedContainerColor = CardBg.copy(alpha = 0.38f)
)

@Composable
private fun InfoGlassCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subValue: String = ""
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CardBg.copy(alpha = 0.74f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = label,
                    color = TextMuted,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 13.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subValue.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subValue,
                    color = accent.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = CardBg.copy(alpha = 0.76f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                color = Color.White,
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
    val tint = if (selected) CyanGlow else TextMuted
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = glyph,
            color = tint,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (selected) CyanGlow else Color.Transparent)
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = CardBg.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = CyanGlow,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .background(DialogSurface)
            .padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun GlassDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .height(1.dp)
            .background(GlassBorder)
    )
}

@Composable
private fun SelectionPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) CyanGlow.copy(alpha = 0.22f) else CardBg.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) CyanGlow else GlassBorder
        )
    ) {
        Text(
            text = text,
            color = if (selected) IceCyan else TextMuted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = CardBg.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = TextMuted,
                fontSize = 12.sp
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardBg.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = NavyBg,
                    checkedTrackColor = CyanGlow,
                    uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = NavyBg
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = CardBg.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = glyph,
                color = CyanGlow,
                fontSize = 14.sp,
                modifier = Modifier.width(22.dp)
            )
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
