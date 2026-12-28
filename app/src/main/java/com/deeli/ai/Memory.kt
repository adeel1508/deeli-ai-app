package com.deeli.ai
import android.content.Context
import android.content.SharedPreferences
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
