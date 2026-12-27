package com.deeli.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

class VoiceEngine(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val generation = AtomicInteger(0)
    private val isShutdown = AtomicBoolean(false)

    private val connectionLock = Any()
    private var activeConnection: HttpURLConnection? = null

    private val trackLock = Any()
    private var currentTrack: AudioTrack? = null

    private val cacheLock = Any()
    private val pcmCache = object : LinkedHashMap<String, ByteArray>(20, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean {
            return size > 20
        }
    }

    private val ttsLock = Any()
    private var tts: TextToSpeech? = null
    private var ttsInitialized = false
    private var activeUtteranceId: String? = null
    private var activeTtsContinuation: CancellableContinuation<Unit>? = null

    var voiceName: String
        get() {
            val saved = prefs.getString(KEY_VOICE_NAME, DEFAULT_VOICE) ?: DEFAULT_VOICE
            // Old female voice settings (e.g. Kore) migrate to male Charon.
            val male = if (saved in MALE_VOICES) saved else DEFAULT_VOICE
            if (male != saved) prefs.edit().putString(KEY_VOICE_NAME, male).apply()
            return male
        }
        set(value) {
            val sanitized = if (value.trim() in MALE_VOICES) value.trim() else DEFAULT_VOICE
            prefs.edit().putString(KEY_VOICE_NAME, sanitized).apply()
        }

    fun setVoice(name: String) {
        voiceName = name
    }

    enum class SpeakResult { CHARON, DEVICE_FALLBACK, FAILED }

    /**
     * Speaks [text] in the male Charon voice.
     * Order: server TTS (server mode, no key needed) -> own Gemini key -> device
     * voice as last resort only. First sentence is fetched and played first while
     * the rest is prefetched, so the wait before speech starts stays short.
     * Returns which voice actually spoke so the UI can say so honestly.
     */
    suspend fun speak(
        apiKey: String?,
        text: String,
        serverToken: String? = null,
        onPlaybackStarted: (() -> Unit)? = null
    ): SpeakResult {
        if (isShutdown.get()) return SpeakResult.FAILED
        val cleaned = cleanText(text)
        if (cleaned.isEmpty()) return SpeakResult.FAILED

        stop()
        val myGen = generation.incrementAndGet()
        val activeVoice = voiceName
        val key = apiKey?.trim().orEmpty()
        val token = serverToken?.trim().orEmpty()
        var usedCharon = false
        var usedDevice = false

        try {
            val chunks = chunkText(cleaned)
            coroutineScope {
                var nextFetch: Deferred<ByteArray?>? = null
                for ((index, chunk) in chunks.withIndex()) {
                    if (isShutdown.get() || generation.get() != myGen) break
                    val fetch = nextFetch ?: async(Dispatchers.IO) {
                        fetchChunkPcm(chunk, key, token, activeVoice, myGen)
                    }
                    val pcmBytes = try {
                        withTimeoutOrNull(TIMEOUT_MS) { fetch.await() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        null
                    }
                    // Agla chunk tab mangao jab pehla aa jaye — parallel
                    // requests Gemini TTS ki kam free limit ko foran 429
                    // par le jati thin, awaz band ho jati thi.
                    nextFetch = if (index + 1 < chunks.size) {
                        async(Dispatchers.IO) {
                            fetchChunkPcm(chunks[index + 1], key, token, activeVoice, myGen)
                        }
                    } else null
                    if (isShutdown.get() || generation.get() != myGen ||
                        !currentCoroutineContext().isActive
                    ) break

                    var played = false
                    if (pcmBytes != null && pcmBytes.isNotEmpty()) {
                        if (!usedCharon) onPlaybackStarted?.invoke()
                        played = playPcmAudio(pcmBytes, myGen)
                        if (played) usedCharon = true
                    }
                    if (!played && !isShutdown.get() && generation.get() == myGen &&
                        currentCoroutineContext().isActive
                    ) {
                        // Retry the male Charon voice once. Device voice is
                        // never used: on this phone it is female/robotic,
                        // which the user has rejected. Fail honestly instead.
                        delay(2500L)
                        val retryPcm = try {
                            withTimeoutOrNull(TIMEOUT_MS) {
                                fetchChunkPcm(chunk, key, token, activeVoice, myGen)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Throwable) {
                            null
                        }
                        if (retryPcm != null && retryPcm.isNotEmpty() &&
                            generation.get() == myGen && !isShutdown.get()
                        ) {
                            if (!usedCharon) onPlaybackStarted?.invoke()
                            if (playPcmAudio(retryPcm, myGen)) usedCharon = true
                        }
                    }
                }
                nextFetch?.cancel()
            }
        } catch (e: CancellationException) {
            stopIfGenerationMatches(myGen)
            throw e
        } catch (_: Throwable) {
            // fall through to result below
        }
        return when {
            usedDevice -> SpeakResult.DEVICE_FALLBACK
            usedCharon -> SpeakResult.CHARON
            else -> SpeakResult.FAILED
        }
    }

    /** Chhota jawab aik hi chunk (aik request, limit bachta hai); lamba
     *  jawab pehla jumla pehle, baqi baad me. */
    private fun chunkText(text: String): List<String> {
        if (text.length <= 240) return listOf(text)
        val sentences = text.split(Regex("(?<=[.!?\u06D4])\\s+"))
            .map { it.trim() }.filter { it.isNotEmpty() }
        if (sentences.size <= 1) return listOf(text.take(MAX_CHUNK_LENGTH))
        val chunks = mutableListOf(sentences.first().take(MAX_CHUNK_LENGTH))
        var rest = sentences.drop(1).joinToString(" ")
        while (rest.isNotEmpty()) {
            if (rest.length <= MAX_CHUNK_LENGTH) {
                chunks.add(rest)
                break
            }
            var cut = rest.lastIndexOf(' ', MAX_CHUNK_LENGTH)
            if (cut < MAX_CHUNK_LENGTH / 2) cut = MAX_CHUNK_LENGTH
            chunks.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trim()
        }
        return chunks.filter { it.isNotEmpty() }
    }

    /** Server Charon first (server mode), then own Gemini key. Null = no audio. */
    private suspend fun fetchChunkPcm(
        chunk: String,
        apiKey: String,
        serverToken: String,
        voice: String,
        myGen: Int
    ): ByteArray? {
        if (generation.get() != myGen || isShutdown.get()) return null
        val cacheKey = if (chunk.length <= 120) "${voice}|${chunk.trim().lowercase(Locale.ROOT)}" else null
        if (cacheKey != null) {
            synchronized(cacheLock) {
                pcmCache[cacheKey]?.let { return it }
            }
            readDiskCache(cacheKey)?.let { diskBytes ->
                synchronized(cacheLock) { pcmCache[cacheKey] = diskBytes }
                return diskBytes
            }
        }
        var result: ByteArray? = null
        if (serverToken.isNotEmpty()) {
            val base64 = try {
                ServerClient.tts(serverToken, chunk, voice)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            if (!base64.isNullOrBlank()) {
                val decoded = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()
                if (decoded != null && decoded.isNotEmpty()) result = decoded
            }
        }
        if (result == null && apiKey.isNotEmpty() && generation.get() == myGen && !isShutdown.get()) {
            result = fetchGeminiTtsPcm(apiKey, chunk, voice, myGen)
        }
        if (result != null && cacheKey != null && result.size <= 400_000) {
            synchronized(cacheLock) {
                pcmCache[cacheKey] = result
            }
            writeDiskCache(cacheKey, result)
        }
        return result
    }

    fun stop() {
        generation.incrementAndGet()
        abortActiveResources()
    }

    fun shutdown() {
        isShutdown.set(true)
        stop()
        val engineToShutdown = synchronized(ttsLock) {
            val old = tts
            tts = null
            ttsInitialized = false
            old
        }
        if (engineToShutdown != null) {
            runCatching { engineToShutdown.shutdown() }
        }
    }

    private fun stopIfGenerationMatches(expectedGen: Int) {
        if (generation.get() == expectedGen) {
            abortActiveResources()
        }
    }

    private fun abortActiveResources() {
        val conn = synchronized(connectionLock) {
            val c = activeConnection
            activeConnection = null
            c
        }
        if (conn != null) {
            runCatching { conn.disconnect() }
        }

        synchronized(trackLock) {
            val track = currentTrack
            if (track != null) {
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.stop() }
            }
        }

        val contToResume: CancellableContinuation<Unit>?
        val engineToStop: TextToSpeech?
        synchronized(ttsLock) {
            contToResume = activeTtsContinuation
            activeTtsContinuation = null
            activeUtteranceId = null
            engineToStop = tts
        }
        if (engineToStop != null) {
            runCatching { engineToStop.stop() }
        }
        if (contToResume != null && contToResume.isActive) {
            runCatching { contToResume.resume(Unit) }
        }
    }

    private fun cleanText(raw: String): String {
        return raw
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .trim()
            .take(MAX_TEXT_LENGTH)
            .trim()
    }

    private fun fetchGeminiTtsPcm(
        apiKey: String,
        cleanedText: String,
        voice: String,
        myGen: Int
    ): ByteArray? {
        if (generation.get() != myGen || isShutdown.get()) return null

        var conn: HttpURLConnection? = null
        return try {
            val url = URL(GEMINI_TTS_ENDPOINT)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS.toInt()
                readTimeout = TIMEOUT_MS.toInt()
                doInput = true
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            synchronized(connectionLock) {
                if (generation.get() != myGen || isShutdown.get()) {
                    runCatching { conn?.disconnect() }
                    return null
                }
                activeConnection = conn
            }

            val payload = buildRequestJson(cleanedText, voice).toByteArray(StandardCharsets.UTF_8)
            conn.outputStream.use { out ->
                out.write(payload)
                out.flush()
            }

            if (generation.get() != myGen || isShutdown.get()) return null

            val code = conn.responseCode
            if (code !in 200..299) {
                runCatching { conn.errorStream?.close() }
                return null
            }

            val responseBody = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            if (generation.get() != myGen || isShutdown.get()) return null

            parsePcmBase64(responseBody)
        } catch (_: Throwable) {
            null
        } finally {
            if (conn != null) {
                synchronized(connectionLock) {
                    if (activeConnection === conn) activeConnection = null
                }
                runCatching { conn.disconnect() }
            }
        }
    }

    private fun buildRequestJson(text: String, voice: String): String {
        val directed = "Speak naturally as a warm, friendly young Pakistani male assistant in Lahore. Natural conversational pace, subtle pauses, correct Roman Urdu pronunciation. Read ONLY this text aloud:\n$text"
        val part = JSONObject().put("text", directed)
        val content = JSONObject().put("parts", JSONArray().put(part))
        val prebuiltVoiceConfig = JSONObject().put("voiceName", voice)
        val voiceConfig = JSONObject().put("prebuiltVoiceConfig", prebuiltVoiceConfig)
        val speechConfig = JSONObject().put("voiceConfig", voiceConfig)
        val generationConfig = JSONObject()
            .put("responseModalities", JSONArray().put("AUDIO"))
            .put("speechConfig", speechConfig)
        return JSONObject()
            .put("contents", JSONArray().put(content))
            .put("generationConfig", generationConfig)
            .toString()
    }

    private fun parsePcmBase64(responseBody: String): ByteArray? {
        return try {
            val root = JSONObject(responseBody)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            if (parts.length() == 0) return null
            val inlineData = parts.optJSONObject(0)?.optJSONObject("inlineData") ?: return null
            val base64 = inlineData.optString("data", "")
            if (base64.isBlank()) return null
            val decoded = Base64.decode(base64, Base64.DEFAULT)
            if (decoded.isEmpty()) null else decoded
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun playPcmAudio(pcmBytes: ByteArray, myGen: Int): Boolean {
        return withContext(Dispatchers.IO) {
            val usableLength = pcmBytes.size and 1.inv()
            if (usableLength <= 0) return@withContext false

            val minBufferSize = AudioTrack.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBufferSize <= 0) return@withContext false

            val bufferSize = maxOf(minBufferSize * 2, (SAMPLE_RATE_HZ / 5) * 2)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE_HZ)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(bufferSize)
                    .build()
            } catch (_: Throwable) {
                return@withContext false
            }

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track.release() }
                return@withContext false
            }

            try {
                synchronized(trackLock) {
                    if (generation.get() != myGen || isShutdown.get()) {
                        runCatching { track.release() }
                        return@withContext false
                    }
                    currentTrack = track
                }

                track.play()

                var offset = 0
                while (offset < usableLength &&
                    generation.get() == myGen &&
                    !isShutdown.get() &&
                    currentCoroutineContext().isActive
                ) {
                    val toWrite = minOf(bufferSize, usableLength - offset)
                    val written = track.write(pcmBytes, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                    if (written <= 0) {
                        return@withContext false
                    }
                    offset += written
                }

                if (generation.get() != myGen || isShutdown.get() || !currentCoroutineContext().isActive) {
                    return@withContext true
                }

                synchronized(trackLock) {
                    if (currentTrack === track) {
                        runCatching { track.stop() }
                    }
                }

                val totalFrames = usableLength / 2L
                val expectedDurationMs = (totalFrames * 1000L) / SAMPLE_RATE_HZ
                val deadlineMs = System.currentTimeMillis() + expectedDurationMs + PLAYBACK_GRACE_MS

                while (generation.get() == myGen &&
                    !isShutdown.get() &&
                    currentCoroutineContext().isActive &&
                    System.currentTimeMillis() < deadlineMs
                ) {
                    val playedFrames = synchronized(trackLock) {
                        if (currentTrack === track) {
                            runCatching { track.playbackHeadPosition.toLong() and 0xFFFFFFFFL }
                                .getOrDefault(totalFrames)
                        } else {
                            totalFrames
                        }
                    }
                    if (playedFrames >= totalFrames) break
                    delay(POLL_INTERVAL_MS)
                }

                true
            } catch (_: Throwable) {
                false
            } finally {
                synchronized(trackLock) {
                    if (currentTrack === track) {
                        currentTrack = null
                    }
                }
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    private suspend fun speakWithFallbackTts(text: String, myGen: Int) {
        withTimeoutOrNull(TIMEOUT_MS) {
            val engine = getOrInitTts() ?: return@withTimeoutOrNull
            if (isShutdown.get() || generation.get() != myGen || !currentCoroutineContext().isActive) {
                return@withTimeoutOrNull
            }

            withContext(Dispatchers.Main) {
                if (isShutdown.get() || generation.get() != myGen || !currentCoroutineContext().isActive) {
                    return@withContext
                }
                configureTts(engine)
            }

            if (isShutdown.get() || generation.get() != myGen || !currentCoroutineContext().isActive) {
                return@withTimeoutOrNull
            }

            val utteranceId = UUID.randomUUID().toString()
            suspendCancellableCoroutine<Unit> { cont ->
                synchronized(ttsLock) {
                    if (isShutdown.get() || generation.get() != myGen) {
                        if (cont.isActive) cont.resume(Unit)
                        return@suspendCancellableCoroutine
                    }
                    activeUtteranceId = utteranceId
                    activeTtsContinuation = cont
                }

                cont.invokeOnCancellation {
                    val engineToStop = synchronized(ttsLock) {
                        if (activeUtteranceId == utteranceId) {
                            activeUtteranceId = null
                            activeTtsContinuation = null
                            tts
                        } else {
                            null
                        }
                    }
                    if (engineToStop != null) {
                        runCatching { engineToStop.stop() }
                    }
                }

                val listener = object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit

                    override fun onDone(id: String?) {
                        completeUtterance(id)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        completeUtterance(id)
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        completeUtterance(id)
                    }

                    override fun onStop(id: String?, interrupted: Boolean) {
                        completeUtterance(id)
                    }
                }

                val speakResult = try {
                    engine.setOnUtteranceProgressListener(listener)
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                } catch (_: Throwable) {
                    TextToSpeech.ERROR
                }

                if (speakResult == TextToSpeech.ERROR) {
                    completeUtterance(utteranceId)
                }
            }
        }
    }

    private fun completeUtterance(id: String?) {
        if (id == null) return
        val contToResume = synchronized(ttsLock) {
            if (activeUtteranceId == id) {
                val c = activeTtsContinuation
                activeUtteranceId = null
                activeTtsContinuation = null
                c
            } else {
                null
            }
        }
        if (contToResume != null && contToResume.isActive) {
            runCatching { contToResume.resume(Unit) }
        }
    }

    private suspend fun getOrInitTts(): TextToSpeech? {
        synchronized(ttsLock) {
            if (isShutdown.get()) return null
            val existing = tts
            if (existing != null && ttsInitialized) return existing
        }

        return withContext(Dispatchers.Main) {
            synchronized(ttsLock) {
                if (isShutdown.get()) return@withContext null
                val existing = tts
                if (existing != null && ttsInitialized) return@withContext existing
            }

            suspendCancellableCoroutine<TextToSpeech?> { cont ->
                val failed = AtomicBoolean(false)
                val succeeded = AtomicBoolean(false)

                val created = try {
                    TextToSpeech(appContext) { status ->
                        val target = synchronized(ttsLock) {
                            if (status == TextToSpeech.SUCCESS && !isShutdown.get()) {
                                succeeded.set(true)
                                ttsInitialized = true
                                tts
                            } else {
                                failed.set(true)
                                ttsInitialized = false
                                val old = tts
                                tts = null
                                old
                            }
                        }
                        if (failed.get()) {
                            runCatching { target?.shutdown() }
                            if (cont.isActive) cont.resume(null)
                        } else if (target != null && cont.isActive) {
                            cont.resume(target)
                        }
                    }
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(null)
                    return@suspendCancellableCoroutine
                }

                var toShutdown: TextToSpeech? = null
                synchronized(ttsLock) {
                    if (isShutdown.get() || failed.get()) {
                        toShutdown = created
                        if (tts === created) tts = null
                        ttsInitialized = false
                    } else {
                        val previous = tts
                        if (previous != null && previous !== created) {
                            runCatching { previous.shutdown() }
                        }
                        tts = created
                        if (succeeded.get()) {
                            ttsInitialized = true
                        }
                    }
                }

                if (toShutdown != null) {
                    runCatching { toShutdown?.shutdown() }
                    if (cont.isActive) cont.resume(null)
                } else if (succeeded.get() && cont.isActive) {
                    cont.resume(created)
                }
            }
        }
    }

    private fun configureTts(engine: TextToSpeech) {
        val urPk = Locale("ur", "PK")
        val targetLocale = try {
            val res = engine.setLanguage(urPk)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
                Locale.US
            } else {
                urPk
            }
        } catch (_: Throwable) {
            runCatching { engine.setLanguage(Locale.US) }
            Locale.US
        }

        val voices = try {
            engine.voices
        } catch (_: Throwable) {
            null
        }

        if (!voices.isNullOrEmpty()) {
            val maleVoices = voices.filter { voice ->
                val lower = voice.name.lowercase(Locale.ROOT)
                !lower.contains("female") && (
                    lower.contains("male") || lower.contains("man") ||
                        Regex("(^|[-_ ])m([-_ ]|$)").containsMatchIn(lower)
                    )
            }
            val selectedVoice = maleVoices.firstOrNull { voice ->
                voice.locale.language.equals(targetLocale.language, ignoreCase = true) &&
                    voice.locale.country.equals(targetLocale.country, ignoreCase = true)
            } ?: maleVoices.firstOrNull { voice ->
                voice.locale.language.equals(targetLocale.language, ignoreCase = true)
            }
            if (selectedVoice != null) {
                runCatching { engine.voice = selectedVoice }
            }
        }

        runCatching { engine.setPitch(TTS_PITCH) }
        runCatching { engine.setSpeechRate(TTS_RATE) }
    }


    private fun cacheFileFor(cacheKey: String): File? {
        return try {
            val dir = File(appContext.cacheDir, "deeli_tts_cache")
            if (!dir.exists()) dir.mkdirs()
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(cacheKey.toByteArray(StandardCharsets.UTF_8))
            val hex = digest.take(16).joinToString("") { "%02x".format(it) }
            File(dir, "$hex.pcm")
        } catch (_: Throwable) {
            null
        }
    }

    private fun readDiskCache(cacheKey: String): ByteArray? {
        return try {
            val f = cacheFileFor(cacheKey) ?: return null
            if (!f.exists() || f.length() <= 0L) return null
            f.setLastModified(System.currentTimeMillis())
            f.readBytes()
        } catch (_: Throwable) {
            null
        }
    }

    private fun writeDiskCache(cacheKey: String, bytes: ByteArray) {
        if (bytes.size > 300_000) return
        try {
            val f = cacheFileFor(cacheKey) ?: return
            f.writeBytes(bytes)
            val dir = f.parentFile ?: return
            val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
            if (files.size > 40) {
                files.take(files.size - 40).forEach { runCatching { it.delete() } }
            }
        } catch (_: Throwable) {
        }
    }

    private companion object {
        const val PREFS_NAME = "deeli_ai_prefs"
        const val KEY_VOICE_NAME = "voice_name"
        const val DEFAULT_VOICE = "Charon"
        val MALE_VOICES = setOf("Charon", "Puck", "Fenrir")
        const val GEMINI_TTS_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent"
        const val MAX_TEXT_LENGTH = 900
        const val SAMPLE_RATE_HZ = 24000
        const val TIMEOUT_MS = 15_000L
        const val PLAYBACK_GRACE_MS = 5_000L
        const val POLL_INTERVAL_MS = 25L
        const val TTS_PITCH = 0.65f
        const val TTS_RATE = 0.95f
        const val MAX_CHUNK_LENGTH = 600
    }
}
