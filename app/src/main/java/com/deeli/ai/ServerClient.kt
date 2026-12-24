package com.deeli.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Deeli AI server mode: Cloudflare Worker proxy. No API keys in the app. */
object ServerClient {
    const val BASE_URL = "https://deeli-ai-server.adeel-arif0786.workers.dev"

    data class AuthResult(val token: String, val name: String, val email: String)

    suspend fun register(name: String, email: String, password: String): Result<AuthResult> =
        auth("/register", JSONObject().put("name", name).put("email", email).put("password", password))

    suspend fun login(email: String, password: String): Result<AuthResult> =
        auth("/login", JSONObject().put("email", email).put("password", password))

    /** Google Sign-In: server verifies the Google ID token and returns our session. */
    suspend fun googleLogin(idToken: String): Result<AuthResult> =
        auth("/google-login", JSONObject().put("idToken", idToken))

    private suspend fun auth(path: String, body: JSONObject): Result<AuthResult> =
        withContext(Dispatchers.IO) {
            try {
                val (code, text) = post(path, body, null)
                val json = JSONObject(text.ifBlank { "{}" })
                if (code in 200..299 && json.optString("token").isNotBlank()) {
                    Result.success(
                        AuthResult(json.optString("token"), json.optString("name"), json.optString("email"))
                    )
                } else {
                    Result.failure(Exception(json.optString("error", "Server login failed (code $code).")))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                Result.failure(Exception("Could not reach the Deeli server. Check internet."))
            }
        }

    /** Returns reply, or error string starting with "Server:" so caller can fall back to own keys. */
    suspend fun chat(
        token: String, history: List<Pair<String, String>>, message: String, name: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val hist = JSONArray()
            history.takeLast(6).forEach { (role, text) ->
                hist.put(JSONObject().put("role", role).put("text", text))
            }
            val body = JSONObject().put("message", message).put("history", hist)
                .put("name", name).put("hard", false)
            val (code, text) = post("/chat", body, token)
            val json = JSONObject(text.ifBlank { "{}" })
            if (code in 200..299 && json.optString("reply").isNotBlank()) json.optString("reply")
            else "Server: " + json.optString("error", "server error (code $code)")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            "Server: could not reach the Deeli server."
        }
    }

    /** Charon TTS via server. Returns base64 PCM or null (caller uses device voice). */
    suspend fun tts(token: String, text: String, voice: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val (code, resp) = post(
                    "/tts", JSONObject().put("text", text.take(600)).put("voice", voice), token, readTimeoutMs = 30_000
                )
                if (code !in 200..299) return@withContext null
                JSONObject(resp).optString("audioBase64").ifBlank { null }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
        }

    private fun post(path: String, body: JSONObject, token: String?, readTimeoutMs: Int = 20_000): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = readTimeoutMs
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }
}
