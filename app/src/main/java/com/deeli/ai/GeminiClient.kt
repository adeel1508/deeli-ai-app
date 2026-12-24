package com.deeli.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.Locale

object GeminiClient {

    private const val MODEL = "gemini-helium"
    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_FLASHCARDS = 8

    private const val DEFAULT_SYSTEM_INSTRUCTION =
        "Tum Deeli AI ho, Adeel ke phone ka assistant. Hamesha Roman Urdu me jawab do. Jawab chhota rakho: aam tor par 1-3 jumle, sirf jab Adeel tafseel mange to lamba jawab do. Seedhi baat karo, fazool muqaddima nahi."

    private const val FLASHCARD_SYSTEM_INSTRUCTION =
        "Tum sirf valid JSON array return karte ho. Kisi bhi tarah ka markdown, explanation, heading ya extra text mat likho. Bilkul 8 flashcards Roman Urdu mein banao. Format sirf yeh hoga: [{\"q\":\"Sawal\",\"a\":\"Mukhtasir aur wazeh jawab\"}]."

    private sealed class ApiResult {
        data class Success(val text: String) : ApiResult()
        data class Failure(val message: String) : ApiResult()
    }

    suspend fun ask(
        apiKey: String,
        history: List<Pair<String, String>>,
        userMessage: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext "API key nahi lagi hui. Upar Settings me ja kar apni Gemini API key paste karo, phir main jawab dunga."
            }

            val cleanMessage = userMessage.trim()
            if (cleanMessage.isEmpty()) {
                return@withContext "Meharbani karke apna sawal ya paigham likhein."
            }

            val contents = JSONArray()
            var seenUser = false
            for ((rawRole, rawText) in history.takeLast(8)) {
                val text = rawText.trim()
                if (text.isEmpty()) continue
                val role = when (rawRole.trim().lowercase(Locale.ROOT)) {
                    "model", "assistant", "ai", "bot" -> "model"
                    else -> "user"
                }
                if (role == "user") {
                    seenUser = true
                }
                if (!seenUser) continue
                contents.addTurn(role, JSONObject().put("text", text))
            }
            contents.addTurn("user", JSONObject().put("text", cleanMessage))

            when (val result = executeGenerateContent(cleanKey, DEFAULT_SYSTEM_INSTRUCTION, contents)) {
                is ApiResult.Success -> result.text
                is ApiResult.Failure -> result.message
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            "Kuch ghalat ho gaya. Meharbani karke dobara koshish karein."
        }
    }

    suspend fun askRaw(
        apiKey: String,
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            val cleanPrompt = userPrompt.trim()
            if (cleanKey.isEmpty() || cleanPrompt.isEmpty()) {
                return@withContext ""
            }

            val contents = JSONArray().apply {
                addTurn("user", JSONObject().put("text", cleanPrompt))
            }

            when (val result = executeGenerateContent(cleanKey, systemPrompt.trim(), contents, maxOutputTokens = 2000)) {
                is ApiResult.Success -> result.text
                is ApiResult.Failure -> ""
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            ""
        }
    }

    suspend fun askAboutFile(
        apiKey: String,
        mimeType: String,
        base64Data: String,
        question: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext "API key nahi lagi hui. Upar Settings me ja kar apni Gemini API key paste karo, phir main jawab dunga."
            }

            val cleanMimeType = mimeType.trim()
            if (cleanMimeType.isEmpty()) {
                return@withContext "File ki qism (MIME type) sahi nahi hai."
            }

            val cleanBase64 = sanitizeBase64(base64Data)
            if (cleanBase64.isEmpty()) {
                return@withContext "File ka data khaali ya ghalat hai. Dobara upload karke koshish karein."
            }

            val cleanQuestion = question.trim().ifEmpty {
                "Is file ka khulasa aur ahem nukta Roman Urdu mein samjha dein."
            }

            val inlineDataPart = JSONObject().put(
                "inlineData",
                JSONObject()
                    .put("mimeType", cleanMimeType)
                    .put("data", cleanBase64)
            )
            val textPart = JSONObject().put("text", cleanQuestion)

            val parts = JSONArray()
                .put(inlineDataPart)
                .put(textPart)

            val contents = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", parts)
            )

            when (val result = executeGenerateContent(cleanKey, DEFAULT_SYSTEM_INSTRUCTION, contents, maxOutputTokens = 1500)) {
                is ApiResult.Success -> result.text
                is ApiResult.Failure -> result.message
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            "File parhne ke dauran masla aa gaya. Meharbani karke dobara koshish karein."
        }
    }

    suspend fun makeFlashcards(
        apiKey: String,
        topicOrNotes: String
    ): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        try {
            val cleanTopic = topicOrNotes.trim()
            if (apiKey.isBlank() || cleanTopic.isEmpty()) {
                return@withContext emptyList()
            }

            val userPrompt =
                "Neeche diye gaye topic ya notes par bilkul 8 Roman Urdu flashcards banao. " +
                    "Sirf valid JSON array return karo format [{\"q\":\"..\",\"a\":\"..\"}] mein, " +
                    "bina kisi markdown fence ya izafi text ke.\n\n" +
                    cleanTopic

            val rawResponse = askRaw(apiKey, FLASHCARD_SYSTEM_INSTRUCTION, userPrompt)
            if (rawResponse.isBlank()) {
                return@withContext emptyList()
            }

            parseFlashcards(rawResponse)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun executeGenerateContent(
        apiKey: String,
        systemInstructionText: String,
        contents: JSONArray,
        maxOutputTokens: Int = 700
    ): ApiResult {
        var connection: HttpURLConnection? = null
        return try {
            val payload = JSONObject()
            if (systemInstructionText.isNotEmpty()) {
                payload.put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstructionText))
                    )
                )
            }
            payload.put("contents", contents)
            payload.put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.7)
                    .put("maxOutputTokens", maxOutputTokens)
            )

            val requestBytes = payload.toString().toByteArray(StandardCharsets.UTF_8)
            val url = URL(ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
                setFixedLengthStreamingMode(requestBytes.size)
            }

            connection.outputStream.use { output ->
                output.write(requestBytes)
                output.flush()
            }

            val statusCode = connection.responseCode
            val responseText = if (statusCode in 200..299) {
                readStream(connection.inputStream)
            } else {
                readStream(connection.errorStream)
            }

            if (statusCode !in 200..299) {
                return ApiResult.Failure(mapHttpError(statusCode, responseText))
            }

            parseSuccessResponse(responseText)
        } catch (_: SocketTimeoutException) {
            ApiResult.Failure("Server ne waqt par jawab nahi diya (timeout). Internet check karke dobara koshish karein.")
        } catch (_: UnknownHostException) {
            ApiResult.Failure("Internet connection maujood nahi hai. Meharbani karke apna network check karein.")
        } catch (_: ConnectException) {
            ApiResult.Failure("Server se raabta nahi ho saka. Meharbani karke dobara koshish karein.")
        } catch (_: JSONException) {
            ApiResult.Failure("Jawab ko samajhne mein masla aa gaya. Meharbani karke dobara koshish karein.")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            ApiResult.Failure("Network ya request mein masla aa gaya. Meharbani karke dobara koshish karein.")
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    private fun parseSuccessResponse(responseText: String): ApiResult {
        if (responseText.isBlank()) {
            return ApiResult.Failure("AI ki taraf se khaali jawab mila. Dobara koshish karein.")
        }

        val root = JSONObject(responseText)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason", "") ?: ""
            return if (blockReason.isNotEmpty()) {
                ApiResult.Failure("Safety policy ki wajah se is sawal ka jawab nahi diya ja saka ($blockReason).")
            } else {
                ApiResult.Failure("AI ne koi jawab nahi diya. Apna sawal dobara likh kar koshish karein.")
            }
        }

        val firstCandidate = candidates.optJSONObject(0)
        val parts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
        if (parts == null || parts.length() == 0) {
            val finishReason = firstCandidate?.optString("finishReason", "") ?: ""
            return if (finishReason.equals("SAFETY", ignoreCase = true)) {
                ApiResult.Failure("Safety policy ki wajah se yeh jawab roka gaya hai.")
            } else {
                ApiResult.Failure("AI ka jawab khaali tha. Meharbani karke dobara koshish karein.")
            }
        }

        val primaryText = StringBuilder()
        val fallbackText = StringBuilder()

        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (!part.has("text")) continue
            val text = part.optString("text", "")
            if (text.isEmpty()) continue
            fallbackText.append(text)
            if (!part.optBoolean("thought", false)) {
                primaryText.append(text)
            }
        }

        val finalText = primaryText.toString().trim().ifEmpty { fallbackText.toString().trim() }
        return if (finalText.isNotEmpty()) {
            ApiResult.Success(finalText)
        } else {
            ApiResult.Failure("AI ne parhne ke qabil jawab nahi diya. Dobara koshish karein.")
        }
    }

    private fun mapHttpError(statusCode: Int, errorBody: String): String {
        val serverMessage = extractServerErrorMessage(errorBody)
        return when (statusCode) {
            400 -> if (serverMessage.contains("API key", ignoreCase = true)) {
                "API key durust nahi hai. Meharbani karke sahi Gemini API key darj karein."
            } else {
                "Request ghalat thi ya file support nahi hoti. Meharbani karke dobara check karein."
            }
            401, 403 -> "API key ghalat hai ya is model tak rasai ki ijazat nahi hai."
            404 -> "Model ya endpoint nahi mila ($MODEL). Meharbani karke configuration check karein."
            429 -> "Request limit poori ho gayi hai. Thori der intezar karke dobara koshish karein."
            in 500..599 -> "Gemini server mein aarzi masla hai. Meharbani karke kuch der baad koshish karein."
            else -> "Server se error mila (Code $statusCode). Meharbani karke dobara koshish karein."
        }
    }

    private fun extractServerErrorMessage(errorBody: String): String {
        if (errorBody.isBlank()) return ""
        return try {
            JSONObject(errorBody).optJSONObject("error")?.optString("message", "") ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    private fun parseFlashcards(raw: String): List<Pair<String, String>> {
        val cleaned = stripMarkdownFences(raw)
        val jsonArray = tryParseJsonArray(cleaned) ?: return emptyList()
        val cards = ArrayList<Pair<String, String>>(MAX_FLASHCARDS)

        for (i in 0 until jsonArray.length()) {
            if (cards.size >= MAX_FLASHCARDS) break
            val item = jsonArray.optJSONObject(i) ?: continue
            val question = firstNonBlank(item, "q", "question", "front")
            val answer = firstNonBlank(item, "a", "answer", "back")
            if (question.isNotEmpty() && answer.isNotEmpty()) {
                cards.add(question to answer)
            }
        }
        return cards
    }

    private fun tryParseJsonArray(text: String): JSONArray? {
        if (text.isBlank()) return null

        try {
            return JSONArray(text)
        } catch (_: Throwable) {
        }

        val objStart = text.indexOf('{')
        val objEnd = text.lastIndexOf('}')
        if (objStart != -1 && objEnd > objStart) {
            try {
                val obj = JSONObject(text.substring(objStart, objEnd + 1))
                val preferredKeys = listOf("flashcards", "cards", "items", "data")
                for (key in preferredKeys) {
                    val arr = obj.optJSONArray(key)
                    if (arr != null) return arr
                }
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val arr = obj.optJSONArray(key)
                    if (arr != null) return arr
                }
            } catch (_: Throwable) {
            }
        }

        val arrStart = text.indexOf('[')
        val arrEnd = text.lastIndexOf(']')
        if (arrStart != -1 && arrEnd > arrStart) {
            try {
                return JSONArray(text.substring(arrStart, arrEnd + 1))
            } catch (_: Throwable) {
            }
        }

        return null
    }

    private fun stripMarkdownFences(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            val firstNewline = text.indexOf('\n')
            if (firstNewline != -1) {
                text = text.substring(firstNewline + 1)
            } else {
                text = text.removePrefix("```")
            }
        }
        if (text.endsWith("```")) {
            text = text.removeSuffix("```")
        }
        return text.trim()
    }

    private fun firstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.optString(key, "").trim()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun sanitizeBase64(input: String): String {
        val trimmed = input.trim()
        val withoutPrefix = if (trimmed.startsWith("data:", ignoreCase = true)) {
            val markerIndex = trimmed.indexOf("base64,", ignoreCase = true)
            if (markerIndex != -1) trimmed.substring(markerIndex + 7) else trimmed
        } else {
            trimmed
        }
        return withoutPrefix.replace(Regex("\\s+"), "")
    }

    private fun JSONArray.addTurn(role: String, part: JSONObject) {
        val lastObject = if (length() > 0) optJSONObject(length() - 1) else null
        if (lastObject != null && lastObject.optString("role") == role) {
            val parts = lastObject.optJSONArray("parts") ?: JSONArray().also {
                lastObject.put("parts", it)
            }
            parts.put(part)
        } else {
            put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(part))
            )
        }
    }

    private fun readStream(stream: InputStream?): String {
        if (stream == null) return ""
        return try {
            BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
                val sb = StringBuilder()
                val buffer = CharArray(4096)
                var read: Int
                while (reader.read(buffer).also { read = it } != -1) {
                    sb.append(buffer, 0, read)
                }
                sb.toString()
            }
        } catch (_: Throwable) {
            ""
        }
    }
}
