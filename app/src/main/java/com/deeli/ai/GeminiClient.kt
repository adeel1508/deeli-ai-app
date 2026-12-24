package com.deeli.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object GeminiClient {
    private const val API_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-helium:generateContent"
    private const val SYSTEM_INSTRUCTION = "Tum Deeli AI ho, Adeel ka personal assistant. Hamesha Roman Urdu me jawab do (English script, Urdu script nahi). Jawab mukhtasar, dostana aur kaam ka ho. Agar user English me poochhe tab bhi Roman Urdu me jawab do."

    suspend fun ask(apiKey: String, history: List<Pair<String, String>>, userMessage: String): String {
        if (apiKey.isBlank()) {
            return "Pehle Settings me apna API key add karein."
        }

        return withContext(Dispatchers.IO) {
            try {
                val url = URL(API_URL)
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("x-goog-api-key", apiKey)
                connection.connectTimeout = 30000
                connection.readTimeout = 30000
                connection.doOutput = true

                val body = buildRequestBody(history, userMessage)
                connection.outputStream.use { os ->
                    os.write(body.toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode
                if (responseCode != 200) {
                    return@withContext "Model busy hai ya error aaya (Status: $responseCode). Thodi der baad try karein."
                }

                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonResponse = JSONObject(responseText)
                val candidates = jsonResponse.optJSONArray("candidates")
                
                if (candidates == null || candidates.length() == 0) {
                    return@withContext "Koi jawab nahi mila. Dobara try karein."
                }

                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                
                if (parts == null || parts.length() == 0) {
                    return@withContext "Jawab khali tha. Dobara try karein."
                }

                val textBuilder = StringBuilder()
                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    val text = part.optString("text", "")
                    if (text.isNotEmpty()) {
                        if (textBuilder.isNotEmpty()) textBuilder.append(" ")
                        textBuilder.append(text)
                    }
                }

                if (textBuilder.isEmpty()) {
                    return@withContext "Jawab khali tha. Dobara try karein."
                }

                textBuilder.toString()
            } catch (e: Exception) {
                "Internet masla hai ya connection toot gaya. Apna internet check karein."
            }
        }
    }

    private fun buildRequestBody(history: List<Pair<String, String>>, userMessage: String): String {
        val request = JSONObject()
        
        val systemInstruction = JSONObject()
        val systemParts = JSONArray()
        val systemPart = JSONObject()
        systemPart.put("text", SYSTEM_INSTRUCTION)
        systemParts.put(systemPart)
        systemInstruction.put("parts", systemParts)
        request.put("systemInstruction", systemInstruction)

        val contents = JSONArray()
        for ((role, text) in history) {
            val content = JSONObject()
            content.put("role", role)
            val parts = JSONArray()
            val part = JSONObject()
            part.put("text", text)
            parts.put(part)
            content.put("parts", parts)
            contents.put(content)
        }

        val userContent = JSONObject()
        userContent.put("role", "user")
        val userParts = JSONArray()
        val userPart = JSONObject()
        userPart.put("text", userMessage)
        userParts.put(userPart)
        userContent.put("parts", userParts)
        contents.put(userContent)

        request.put("contents", contents)

        val generationConfig = JSONObject()
        generationConfig.put("temperature", 0.7)
        generationConfig.put("maxOutputTokens", 1024)
        request.put("generationConfig", generationConfig)

        return request.toString()
    }
}
