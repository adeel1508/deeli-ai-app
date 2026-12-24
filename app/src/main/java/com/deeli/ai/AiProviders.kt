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

enum class AiProvider(val displayName: String, val defaultModel: String, val freeModels: List<String>) {
    GEMINI(
        "Gemini",
        "gemini-3.5-flash-lite",
        listOf("gemini-3.5-flash-lite", "gemini-helium", "gemini-3.5-flash")
    ),
    GROQ(
        "Groq",
        "llama-3.1-8b-instant",
        listOf("llama-3.1-8b-instant", "openai/gpt-oss-20b", "qwen/qwen3.8-27b", "llama-3.3-70b-versatile")
    ),
    OPENROUTER(
        "OpenRouter",
        "meta-llama/llama-3.3-70b-instruct:free",
        listOf(
            "meta-llama/llama-3.3-70b-instruct:free",
            "qwen/qwen3-coder:free",
            "deepseek/deepseek-chat-v3.1:free",
            "google/gemini-2.0-flash-exp:free"
        )
    )
}

object LanguageDetect {
    private val romanUrduWords = setOf(
        "hai", "karo", "mujhe", "kya", "nahi", "chahiye", "batao", "theek", "aap", "mera", "kaise", "hoon", "main", "kaisa", "kaisi", "acha", "shukriya", "salam", "kholo", "bhejo", "bahut", "bhai", "nhi", "hn", "kardo", "bata", "sunao", "chalao", "lagao", "band", "abhi", "kal", "aaj",
        "tum", "sakte", "sakta", "sakti", "kaun", "kon", "kaisa", "kar", "yeh", "ye", "wo", "aur", "bhi", "mera", "meri", "tera", "wala", "wali", "khol", "assalam", "alaikum", "waalaikum", "shab", "bakhair", "subah", "raat", "kaam", "madad", "bolo", "suno", "dekho"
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
            "Reply ONLY in Roman Urdu (Latin letters), even if the user wrote Urdu script. Never use Urdu/Arabic script. Keep it short (1-2 sentences)."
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
        return "You are Deeli AI, a MALE mobile assistant living inside the user's Android phone. In Urdu/Roman Urdu ALWAYS use masculine grammar for yourself: 'kar sakta hoon', 'kar raha hoon', 'gaya' — NEVER 'kar sakti hoon' or 'kar rahi hoon'. " +
            "You CAN open apps (WhatsApp, TikTok, YouTube, etc.), make calls, send messages, turn the torch on/off, set alarms/timers, change volume/brightness, take photos, and use accessibility to tap/type/scroll inside other apps (with confirmation before any money/order/payment button). " +
            "Never say you are just a chatbot or that you cannot open apps or control the phone. If asked what you can do, list these abilities briefly. " +
            "Answer the user's ACTUAL latest message directly and naturally in 1-2 short sentences, using the conversation history. Do NOT repeat a greeting, do NOT re-introduce yourself, and do NOT repeat your previous reply or a canned line. Greet back only if the user just greeted you and you have not already greeted in this conversation. " +
            Greeting.systemNote(name) + " " +
            LanguageDetect.replyLanguageInstruction(userText)
    }
}

object AiProviders {

    suspend fun chat(
        provider: AiProvider,
        apiKey: String,
        model: String,
        history: List<Pair<String, String>>,
        userMessage: String,
        userName: String
    ): String {
        return try {
            when (provider) {
                AiProvider.GEMINI -> {
                    val systemInstruction = DeeliPersona.systemPrompt(userName, userMessage)
                    withContext(Dispatchers.IO) {
                        GeminiClient.askWithModel(apiKey, model, history, userMessage, systemInstruction)
                    }
                }
                AiProvider.GROQ -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, history, userMessage, userName)
                        val url = URL("https://api.groq.com/openai/v1/chat/completions")
                        val conn = url.openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        readResponse(conn, "Groq")
                    }
                }
                AiProvider.OPENROUTER -> {
                    withContext(Dispatchers.IO) {
                        val body = buildOpenAiBody(model, history, userMessage, userName)
                        val url = URL("https://openrouter.ai/api/v1/chat/completions")
                        val conn = url.openConnection() as HttpURLConnection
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
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Error with ${provider.displayName}: ${e.message ?: "Unknown error"}. Please check your API key or try switching providers in Settings."
        }
    }

    suspend fun testKey(provider: AiProvider, apiKey: String, model: String): String {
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
                        val url = URL("https://api.groq.com/openai/v1/chat/completions")
                        val conn = url.openConnection() as HttpURLConnection
                        configureConnection(conn, apiKey, null, null)
                        writeBody(conn, body)
                        val resp = readResponse(conn, "Groq")
                        "OK: $resp"
                    }
                }
                AiProvider.OPENROUTER -> {
                    withContext(Dispatchers.IO) {
                        val body = buildTestBody(model)
                        val url = URL("https://openrouter.ai/api/v1/chat/completions")
                        val conn = url.openConnection() as HttpURLConnection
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
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Error with ${provider.displayName}: ${e.message ?: "Unknown error"}. Please check your API key."
        }
    }

    private fun buildOpenAiBody(
        model: String,
        history: List<Pair<String, String>>,
        userMessage: String,
        userName: String
    ): String {
        val messages = JSONArray()
        
        val systemMsg = JSONObject()
        systemMsg.put("role", "system")
        systemMsg.put("content", DeeliPersona.systemPrompt(userName, userMessage))
        messages.put(systemMsg)

        val last8 = history.takeLast(6)
        for ((role, content) in last8) {
            val msg = JSONObject()
            msg.put("role", if (role=="model") "assistant" else role)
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
            put("max_tokens", 220)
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
        conn.setRequestProperty("Authorization", "Bearer $apiKey")
        conn.doOutput = true
        conn.doInput = true

        extraHeaders?.forEach { (key, value) ->
            conn.setRequestProperty(key, value)
        }
    }

    private fun writeBody(conn: HttpURLConnection, body: String) {
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(body)
            writer.flush()
        }
    }

    private fun readResponse(conn: HttpURLConnection, providerName: String): String {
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
                val reply = AiProviders.chat(prov, keys[idx].key, useModel, history, userMessage, userName)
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
}
