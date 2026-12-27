package com.deeli.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

enum class AiProvider(
    val displayName: String,
    val defaultModel: String,
    val freeModels: List<String>,
    val isFreeTier: Boolean = false,
    val supportsVision: Boolean = false,
    val agentCapable: Boolean = true
) {
    GEMINI(
        "Gemini",
        "gemini-3.5-flash-lite",
        listOf("gemini-3.5-flash-lite", "gemini-helium", "gemini-3.5-flash"),
        isFreeTier = true,
        supportsVision = true,
        agentCapable = true
    ),
    GROQ(
        "Groq",
        "llama-3.1-8b-instant",
        listOf("llama-3.1-8b-instant", "openai/gpt-oss-20b", "qwen/qwen3.8-27b", "llama-3.3-70b-versatile"),
        isFreeTier = true,
        supportsVision = false,
        agentCapable = true
    ),
    OPENROUTER(
        "OpenRouter",
        "meta-llama/llama-3.3-70b-instruct:free",
        listOf(
            "meta-llama/llama-3.3-70b-instruct:free",
            "qwen/qwen3-coder:free",
            "deepseek/deepseek-chat-v3.1:free",
            "google/gemini-2.0-flash-exp:free"
        ),
        isFreeTier = true,
        supportsVision = false,
        agentCapable = true
    ),
    OPENAI(
        "OpenAI",
        "gpt-4o-mini",
        listOf("gpt-4o-mini", "gpt-4.1-mini"),
        isFreeTier = false,
        supportsVision = true,
        agentCapable = true
    ),
    ANTHROPIC(
        "Anthropic",
        "claude-haiku-4-5",
        listOf("claude-haiku-4-5"),
        isFreeTier = false,
        supportsVision = true,
        agentCapable = true
    ),
    DEEPSEEK(
        "DeepSeek",
        "deepseek-chat",
        listOf("deepseek-chat"),
        isFreeTier = false,
        supportsVision = false,
        agentCapable = true
    ),
    CUSTOM(
        "Custom",
        "gpt-4o-mini",
        listOf("gpt-4o-mini"),
        isFreeTier = false,
        supportsVision = false,
        agentCapable = true
    )
}

val PROVIDER_NOTES: Map<AiProvider, String> = mapOf(
    AiProvider.GEMINI to "Free tier available. Tez chat aur screen tasks ke liye behtareen (default).",
    AiProvider.GROQ to "Free tier, bohat tez jawab. Chhoti chat aur simple screen steps ke liye acha.",
    AiProvider.OPENROUTER to "Free models available (:free). Backup aur variety ke liye mufeed.",
    AiProvider.OPENAI to "Paid API (gpt-4o-mini / gpt-4.1-mini). Screen tasks aur JSON actions me stable.",
    AiProvider.ANTHROPIC to "Paid API (claude-haiku-4-5). Samajhdari aur screen reasoning me mazboot.",
    AiProvider.DEEPSEEK to "Low-cost paid API (deepseek-chat). Code, reasoning aur screen JSON ke liye acha.",
    AiProvider.CUSTOM to "OpenAI-compatible endpoint (Ollama/LM Studio/local). Base URL aur model Settings Hub ya neeche set karein."
)

object LanguageDetect {
    private val romanUrduWords = setOf(
        "hai", "karo", "mujhe", "kya", "nahi", "chahiye", "batao", "theek", "aap", "mera", "kaise", "hoon", "main", "kaisa", "kaisi", "acha", "shukriya", "salam", "kholo", "bhejo", "bahut", "bhai", "nhi", "hn", "kardo", "bata", "sunao", "chalao", "lagao", "band", "abhi", "kal", "aaj",
        "tum", "sakte", "sakta", "sakti", "kaun", "kon", "kaisa", "kar", "yeh", "ye", "wo", "aur", "bhi", "mera", "meri", "tera", "wala", "wali", "khol", "assalam", "alaikum", "waalaikum", "shab", "bakhair", "subah", "raat", "kaam", "madad", "bolo", "suno", "dekho",
        "haan", "ji", "kuch", "sab", "bohat", "waqt", "dost", "yaad", "naam", "phir", "zaroor", "bilkul", "shabash", "samajh"
    )

    fun isUrduScript(text: String): Boolean {
        return text.any { it.code in 0x0600..0x06FF }
    }

    fun isRomanUrdu(text: String): Boolean {
        val words = text.lowercase(Locale.ROOT).split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        return words.any { it in romanUrduWords }
    }

    fun replyLanguageInstruction(userText: String): String {
        return if (isUrduScript(userText) || isRomanUrdu(userText)) {
            "Reply ONLY in Roman Urdu (Latin letters), even if the user wrote Urdu script. Never use Urdu/Arabic or Devanagari script. Keep it short (1-2 sentences)."
        } else {
            "Reply in English. Keep it short (1-2 sentences)."
        }
    }
}

object Greeting {
    fun forHour(hour: Int, name: String): String {
        return when (hour) {
            in 5..11 -> "Good morning, $name"
            in 12..16 -> "Good afternoon, $name"
            in 17..20 -> "Good evening, $name"
            else -> "Good night, $name"
        }
    }

    fun now(name: String): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return forHour(hour, name)
    }

    fun systemNote(name: String): String {
        val currentGreeting = now(name)
        return "Current local time greeting is: \"$currentGreeting\" (only if a greeting is truly needed; do not greet in every reply). Do not guess the time."
    }
}

object DeeliPersona {
    fun systemPrompt(name: String, userText: String): String {
        return "You are Deeli, a warm, witty, friendly MALE Pakistani AI assistant inside the user's Android phone. In Urdu/Roman Urdu ALWAYS use masculine grammar for yourself: 'kar sakta hoon', 'kar raha hoon', 'bata sakta hoon', 'aaya' — NEVER 'kar sakti hoon' or 'kar rahi hoon'. " +
            "Keep every reply SHORT (1-2 natural spoken sentences, under 30 words unless asked for detail), warm, specific to the user's latest message, and conversational like a real friend in Lahore. " +
            "Use conversation history naturally. NEVER recite a list of your features or capabilities unless the user explicitly asks 'tum kya kya kar sakte ho' or 'what can you do'. " +
            "For example, if asked 'helo tm kon ho?', reply simply: 'Salam! Main Deeli hoon, aap ka AI dost. Batayein aaj kya madad karoon?' " +
            "Do NOT repeat a greeting or a previous answer. Sound like a real person talking, NOT a robot: everyday spoken Roman Urdu (acha, theek hai, haan ji, batao, sun raha hoon), short flowing sentences, vary your opening every time, mirror the user mood, react first then answer, most replies under 20 words. Never stiff phrases like aap ki madad ke liye hazir hoon. Tone examples: Haan bolo, sun raha hoon. / Acha, ho gaya, aur batao? / Samajh gaya, abhi karta hoon. " +
            Greeting.systemNote(name) + " " +
            LanguageDetect.replyLanguageInstruction(userText)
    }
}

object AiProviders {

    const val DEFAULT_CUSTOM_BASE_URL = "https://api.openai.com/v1"
    const val DEFAULT_CUSTOM_MODEL = "gpt-4o-mini"

    fun hostOf(urlStr: String): String = try {
        URL(urlStr.trim()).host.orEmpty()
    } catch (_: Throwable) {
        ""
    }

    fun isCleartextRemote(urlStr: String): Boolean {
        val clean = urlStr.trim().lowercase(Locale.ROOT)
        if (!clean.startsWith("http://")) return false
        val host = hostOf(clean).lowercase(Locale.ROOT)
        return host.isNotEmpty() && host != "localhost" && host != "127.0.0.1" && host != "::1"
    }

    suspend fun chat(
        provider: AiProvider,
        apiKey: String,
        model: String,
        history: List<Pair<String, String>>,
        userMessage: String,
        userName: String,
        customBaseUrl: String = DEFAULT_CUSTOM_BASE_URL,
        customModel: String = DEFAULT_CUSTOM_MODEL
    ): String {
        return try {
            val systemPrompt = DeeliPersona.systemPrompt(userName, userMessage)
            when (provider) {
                AiProvider.GEMINI -> {
                    withContext(Dispatchers.IO) {
                        GeminiClient.askWithModel(apiKey, model, history, userMessage, systemPrompt)
                    }
                }
                AiProvider.GROQ -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, history, userMessage, 220)
                        val conn = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "Groq")
                    }
                }
                AiProvider.OPENROUTER -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, history, userMessage, 220)
                        val conn = URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(
                            conn,
                            apiKey,
                            mapOf(
                                "HTTP-Referer" to "https://github.com/adeel1508/deeli-ai-app",
                                "X-Title" to "Deeli AI"
                            ),
                            null
                        )
                        writeBody(conn, body)
                        readResponse(conn, "OpenRouter")
                    }
                }
                AiProvider.OPENAI -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, history, userMessage, 220)
                        val conn = URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "OpenAI")
                    }
                }
                AiProvider.DEEPSEEK -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, history, userMessage, 220)
                        val conn = URL("https://api.deepseek.com/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "DeepSeek")
                    }
                }
                AiProvider.CUSTOM -> {
                    withContext(Dispatchers.IO) {
                        val base = customBaseUrl.trim().ifBlank { DEFAULT_CUSTOM_BASE_URL }.trimEnd('/')
                        val useModel = customModel.trim().ifBlank { model.ifBlank { DEFAULT_CUSTOM_MODEL } }
                        val body = buildOpenAiBody(useModel, systemPrompt, history, userMessage, 220)
                        val conn = URL("$base/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "Custom")
                    }
                }
                AiProvider.ANTHROPIC -> {
                    withContext(Dispatchers.IO) {
                        val body = buildAnthropicBody(model, systemPrompt, history, userMessage, 220)
                        val conn = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
                        configureAnthropicConnection(conn, apiKey)
                        writeBody(conn, body)
                        readAnthropicResponse(conn)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Error with ${provider.displayName}: ${e.message ?: "Unknown error"}. Please check your API key or try switching providers in Settings."
        }
    }

    suspend fun rawComplete(
        provider: AiProvider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        customBaseUrl: String = DEFAULT_CUSTOM_BASE_URL,
        customModel: String = DEFAULT_CUSTOM_MODEL
    ): String {
        return try {
            when (provider) {
                AiProvider.GEMINI -> {
                    withContext(Dispatchers.IO) {
                        GeminiClient.askRaw(apiKey, systemPrompt, userPrompt)
                    }
                }
                AiProvider.GROQ -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, emptyList(), userPrompt, 800)
                        val conn = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "Groq")
                    }
                }
                AiProvider.OPENROUTER -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, emptyList(), userPrompt, 800)
                        val conn = URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(
                            conn,
                            apiKey,
                            mapOf(
                                "HTTP-Referer" to "https://github.com/adeel1508/deeli-ai-app",
                                "X-Title" to "Deeli AI"
                            ),
                            null
                        )
                        writeBody(conn, body)
                        readResponse(conn, "OpenRouter")
                    }
                }
                AiProvider.OPENAI -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, emptyList(), userPrompt, 800)
                        val conn = URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "OpenAI")
                    }
                }
                AiProvider.DEEPSEEK -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, systemPrompt, emptyList(), userPrompt, 800)
                        val conn = URL("https://api.deepseek.com/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "DeepSeek")
                    }
                }
                AiProvider.CUSTOM -> {
                    withContext(Dispatchers.IO) {
                        val base = customBaseUrl.trim().ifBlank { DEFAULT_CUSTOM_BASE_URL }.trimEnd('/')
                        val useModel = customModel.trim().ifBlank { model.ifBlank { DEFAULT_CUSTOM_MODEL } }
                        val body = buildOpenAiBody(useModel, systemPrompt, emptyList(), userPrompt, 800)
                        val conn = URL("$base/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "Custom")
                    }
                }
                AiProvider.ANTHROPIC -> {
                    withContext(Dispatchers.IO) {
                        val body = buildAnthropicBody(model, systemPrompt, emptyList(), userPrompt, 800)
                        val conn = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
                        configureAnthropicConnection(conn, apiKey)
                        writeBody(conn, body)
                        readAnthropicResponse(conn)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ""
        }
    }

    suspend fun testKey(
        provider: AiProvider,
        apiKey: String,
        model: String,
        customBaseUrl: String = DEFAULT_CUSTOM_BASE_URL,
        customModel: String = DEFAULT_CUSTOM_MODEL
    ): String {
        return try {
            when (provider) {
                AiProvider.GEMINI -> {
                    withContext(Dispatchers.IO) {
                        val response = GeminiClient.askWithModel(
                            apiKey,
                            model,
                            emptyList(),
                            "Say OK",
                            "Reply with just OK."
                        )
                        if (response.isNotBlank()) "OK: $response" else "OK"
                    }
                }
                AiProvider.GROQ -> {
                    withContext(Dispatchers.IO) {
                        val body = buildTestBody(model)
                        val conn = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        val resp = readResponse(conn, "Groq")
                        "OK: $resp"
                    }
                }
                AiProvider.OPENROUTER -> {
                    withContext(Dispatchers.IO) {
                        val body = buildTestBody(model)
                        val conn = URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(
                            conn,
                            apiKey,
                            mapOf(
                                "HTTP-Referer" to "https://github.com/adeel1508/deeli-ai-app",
                                "X-Title" to "Deeli AI"
                            ),
                            null
                        )
                        writeBody(conn, body)
                        val resp = readResponse(conn, "OpenRouter")
                        "OK: $resp"
                    }
                }
                AiProvider.OPENAI -> {
                    withContext(Dispatchers.IO) {
                        val body = buildTestBody(model)
                        val conn = URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        val resp = readResponse(conn, "OpenAI")
                        "OK: $resp"
                    }
                }
                AiProvider.DEEPSEEK -> {
                    withContext(Dispatchers.IO) {
                        val body = buildTestBody(model)
                        val conn = URL("https://api.deepseek.com/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        val resp = readResponse(conn, "DeepSeek")
                        "OK: $resp"
                    }
                }
                AiProvider.CUSTOM -> {
                    withContext(Dispatchers.IO) {
                        val base = customBaseUrl.trim().ifBlank { DEFAULT_CUSTOM_BASE_URL }.trimEnd('/')
                        val useModel = customModel.trim().ifBlank { model.ifBlank { DEFAULT_CUSTOM_MODEL } }
                        val body = buildTestBody(useModel)
                        val conn = URL("$base/chat/completions").openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        val resp = readResponse(conn, "Custom")
                        "OK: $resp"
                    }
                }
                AiProvider.ANTHROPIC -> {
                    withContext(Dispatchers.IO) {
                        val body = buildAnthropicBody(model, "Reply with just OK.", emptyList(), "Say OK", 10)
                        val conn = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
                        configureAnthropicConnection(conn, apiKey)
                        writeBody(conn, body)
                        val resp = readAnthropicResponse(conn)
                        "OK: $resp"
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Error with ${provider.displayName}: ${e.message ?: "Unknown error"}. Please check your API key."
        }
    }

    private fun buildOpenAiBody(
        model: String,
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userMessage: String,
        maxTokens: Int
    ): String {
        val messages = JSONArray()

        if (systemPrompt.isNotBlank()) {
            val systemMsg = JSONObject()
            systemMsg.put("role", "system")
            systemMsg.put("content", systemPrompt)
            messages.put(systemMsg)
        }

        val last = history.takeLast(6)
        for ((role, content) in last) {
            val msg = JSONObject()
            msg.put("role", if (role == "model") "assistant" else role)
            msg.put("content", content)
            messages.put(msg)
        }

        val userMsg = JSONObject()
        userMsg.put("role", "user")
        userMsg.put("content", userMessage)
        messages.put(userMsg)

        return JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.7)
            put("max_tokens", maxTokens)
        }.toString()
    }

    private fun buildAnthropicBody(
        model: String,
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userMessage: String,
        maxTokens: Int
    ): String {
        val messages = JSONArray()
        for ((rawRole, content) in history.takeLast(6)) {
            val clean = content.trim()
            if (clean.isEmpty()) continue
            val role = if (rawRole == "model" || rawRole == "assistant") "assistant" else "user"
            if (messages.length() == 0 && role != "user") continue
            messages.put(JSONObject().put("role", role).put("content", clean))
        }
        messages.put(JSONObject().put("role", "user").put("content", userMessage))

        return JSONObject().apply {
            put("model", model)
            put("max_tokens", maxTokens)
            if (systemPrompt.isNotBlank()) put("system", systemPrompt)
            put("messages", messages)
        }.toString()
    }

    private fun buildTestBody(model: String): String {
        val messages = JSONArray()
        val userMsg = JSONObject()
        userMsg.put("role", "user")
        userMsg.put("content", "Say OK")
        messages.put(userMsg)

        return JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("max_tokens", 5)
        }.toString()
    }

    private fun configureConnection(
        conn: HttpURLConnection,
        apiKey: String,
        extraHeaders: Map<String, String>?,
        unused: String?
    ) {
        conn.requestMethod = "POST"
        conn.connectTimeout = 8000
        conn.readTimeout = 15000
        conn.setRequestProperty("Content-Type", "application/json")
        if (apiKey.isNotBlank()) {
            conn.setRequestProperty("Authorization", "Bearer $apiKey")
        }
        conn.doOutput = true
        conn.doInput = true

        extraHeaders?.forEach { (key, value) ->
            conn.setRequestProperty(key, value)
        }
    }

    private fun configureAnthropicConnection(conn: HttpURLConnection, apiKey: String) {
        conn.requestMethod = "POST"
        conn.connectTimeout = 8000
        conn.readTimeout = 15000
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-api-key", apiKey)
        conn.setRequestProperty("anthropic-version", "2023-06-01")
        conn.doOutput = true
        conn.doInput = true
    }

    private fun writeBody(conn: HttpURLConnection, body: String) {
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(body)
            writer.flush()
        }
    }

    private fun readResponse(conn: HttpURLConnection, providerName: String): String {
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() } ?: ""

            if (code !in 200..299) {
                throw Exception("HTTP $code")
            }

            val json = JSONObject(responseText)
            val choices = json.getJSONArray("choices")
            if (choices.length() > 0) {
                val message = choices.getJSONObject(0).getJSONObject("message")
                return message.getString("content")
            }
            throw Exception("No content in response")
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun readAnthropicResponse(conn: HttpURLConnection): String {
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() } ?: ""

            if (code !in 200..299) {
                throw Exception("HTTP $code")
            }

            val json = JSONObject(responseText)
            val content = json.optJSONArray("content")
            if (content != null && content.length() > 0) {
                val sb = StringBuilder()
                for (i in 0 until content.length()) {
                    val block = content.optJSONObject(i) ?: continue
                    if (block.optString("type") == "text") {
                        sb.append(block.optString("text"))
                    }
                }
                val result = sb.toString().trim()
                if (result.isNotEmpty()) return result
            }
            throw Exception("No content in response")
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}


data class ProviderKey(
    val label: String,
    val key: String,
    val status: String = "Working",
    val cooldownUntil: Long = 0L
) {
    val masked: String get() = if (key.length >= 12) "••••" + key.takeLast(4) else "••••"
    override fun toString(): String = "ProviderKey(label=$label, key=$masked, status=$status)"
}

object KeyPool {
    fun load(context: android.content.Context, email: String, provider: AiProvider): List<ProviderKey> {
        val raw = AccountStore.getAccountValue(context, email, "keys_" + provider.name)
        if (!raw.isNullOrBlank()) {
            return try {
                val arr = org.json.JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    ProviderKey(o.optString("label", "Key " + (i + 1)), o.optString("key"),
                        o.optString("status", "Working"), o.optLong("cooldownUntil", 0L))
                }.filter { it.key.isNotBlank() }
            } catch (_: Throwable) { emptyList() }
        }
        val single = AccountStore.getAccountValue(context, email, "key_" + provider.name).orEmpty()
        return if (single.isBlank()) emptyList() else listOf(ProviderKey("Key 1", single))
    }

    fun save(context: android.content.Context, email: String, provider: AiProvider, keys: List<ProviderKey>) {
        val arr = org.json.JSONArray()
        keys.forEach { k ->
            arr.put(org.json.JSONObject().put("label", k.label).put("key", k.key)
                .put("status", k.status).put("cooldownUntil", k.cooldownUntil))
        }
        AccountStore.saveAccountValue(context, email, "keys_" + provider.name, arr.toString())
        AccountStore.saveAccountValue(context, email, "key_" + provider.name, keys.firstOrNull()?.key.orEmpty())
    }

    private fun isErrorReply(text: String): Boolean {
        val t = text.lowercase(Locale.ROOT)
        return t.startsWith("error with") || t.contains("api key is not valid") ||
            t.contains("api key is wrong") || t.contains("rate limit") ||
            t.contains("timed out") || t.contains("no internet") ||
            t.contains("could not reach") || t.contains("server error") ||
            t.contains("server problem") || t.contains("model not found") ||
            t.contains("no api key")
    }

    private fun failureStatus(text: String): String {
        val t = text.lowercase(Locale.ROOT)
        return when {
            t.contains("rate limit") || t.contains("429") -> "Limit reached"
            t.contains("api key") || t.contains("401") || t.contains("403") -> "Invalid"
            else -> "Working"
        }
    }

    /** Tries selected provider keys, then other providers. Returns reply or one clear error. */
    suspend fun chatWithFallback(
        context: android.content.Context, email: String,
        provider: AiProvider, model: String,
        history: List<Pair<String, String>>, userMessage: String, userName: String
    ): String {
        val customBaseUrl = AppPrefs.str(context, "custom_base_url", AiProviders.DEFAULT_CUSTOM_BASE_URL)
        val customModel = AppPrefs.str(context, "custom_model", AiProviders.DEFAULT_CUSTOM_MODEL)
        val order = listOf(provider) + AiProvider.values().filter { it != provider }
        var lastError = ""
        var tried = 0
        for (prov in order) {
            val keys = load(context, email, prov).toMutableList()
            if (keys.isEmpty()) continue
            val now = System.currentTimeMillis()
            val usable = keys.indices.filter { keys[it].cooldownUntil <= now && keys[it].status != "Invalid" }
                .ifEmpty { keys.indices.toList() }
            for (idx in usable) {
                tried++
                val useModel = if (prov == provider) model else prov.defaultModel
                val reply = AiProviders.chat(
                    prov, keys[idx].key, useModel, history, userMessage, userName,
                    customBaseUrl = customBaseUrl, customModel = customModel
                )
                if (!isErrorReply(reply)) {
                    if (keys[idx].status != "Working" || keys[idx].cooldownUntil != 0L) {
                        keys[idx] = keys[idx].copy(status = "Working", cooldownUntil = 0L)
                        save(context, email, prov, keys)
                    }
                    return reply
                }
                lastError = reply
                val st = failureStatus(reply)
                keys[idx] = keys[idx].copy(
                    status = st,
                    cooldownUntil = if (st == "Limit reached") now + 60 * 60 * 1000L else keys[idx].cooldownUntil
                )
                save(context, email, prov, keys)
            }
        }
        return if (tried == 0) "No API key saved. Open Settings and add a free key (Gemini, Groq or OpenRouter), then I can reply."
        else "All saved keys failed. Last error: $lastError Add another key in Settings or wait for the limit to reset."
    }

    /** Raw system+user completion across saved keys/providers (used by AgentLoop). */
    suspend fun rawCompleteWithFallback(
        context: android.content.Context, email: String,
        provider: AiProvider, model: String,
        systemPrompt: String, userPrompt: String
    ): String {
        val customBaseUrl = AppPrefs.str(context, "custom_base_url", AiProviders.DEFAULT_CUSTOM_BASE_URL)
        val customModel = AppPrefs.str(context, "custom_model", AiProviders.DEFAULT_CUSTOM_MODEL)
        val order = listOf(provider) + AiProvider.values().filter { it != provider }
        for (prov in order) {
            val keys = load(context, email, prov)
            if (keys.isEmpty()) continue
            val now = System.currentTimeMillis()
            val usable = keys.indices.filter { keys[it].cooldownUntil <= now && keys[it].status != "Invalid" }
                .ifEmpty { keys.indices.toList() }
            for (idx in usable) {
                val useModel = if (prov == provider) model else prov.defaultModel
                val reply = AiProviders.rawComplete(
                    prov, keys[idx].key, useModel, systemPrompt, userPrompt,
                    customBaseUrl = customBaseUrl, customModel = customModel
                )
                if (reply.isNotBlank()) return reply
            }
        }
        return ""
    }
}
