package com.deeli.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile
import kotlin.concurrent.thread

object OfflineSpeech {
    const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip"
    const val MODEL_DIR_NAME = "vosk-model-small-hi-0.22"
    const val MODEL_SIZE_BYTES = 42L * 1024L * 1024L

    private const val SAMPLE_RATE = 16000
    private const val CHANNEL = "deeli_offline_speech"
    private const val NOTIF_ID = 1001

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Volatile
    private var cachedModel: Model? = null

    @Volatile
    private var downloadInProgress = false

    fun modelDir(context: Context): File {
        return File(context.filesDir, MODEL_DIR_NAME)
    }

    fun isModelReady(context: Context): Boolean {
        val dir = modelDir(context)
        if (!dir.exists() || !dir.isDirectory) return false
        val finalMdl = File(dir, "am/final.mdl")
        return finalMdl.exists() && finalMdl.isFile
    }

    fun ensureModel(context: Context, onProgress: (Int) -> Unit) {
        if (isModelReady(context)) {
            onProgress(100)
            return
        }
        if (downloadInProgress) return
        downloadInProgress = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    downloadModel(context, onProgress)
                } catch (t: Throwable) {
                    false
                }
            }
            downloadInProgress = false
            if (!ok) {
                onProgress(-1)
            }
        }
    }

    suspend fun downloadModel(context: Context, onProgress: (Int) -> Unit): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val filesDir = context.filesDir
                val zipFile = File(filesDir, MODEL_DIR_NAME + ".zip")
                val targetDir = modelDir(context)

                if (targetDir.exists()) {
                    targetDir.deleteRecursively()
                }

                val conn = openConnectionWithRedirects(MODEL_URL, 5)
                try {
                    val code = conn.responseCode
                    if (code < 200 || code > 299) {
                        return@withContext false
                    }
                    val contentLength = conn.contentLength.toLong()
                    val total = if (contentLength > 0) contentLength else MODEL_SIZE_BYTES
                    val input = conn.inputStream
                    val output = FileOutputStream(zipFile)
                    try {
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var lastReported = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 99)
                            if (pct != lastReported) {
                                lastReported = pct
                                onProgress(pct)
                            }
                        }
                    } finally {
                        output.close()
                        input.close()
                    }
                } finally {
                    conn.disconnect()
                }

                if (!zipFile.exists() || zipFile.length() == 0L) {
                    return@withContext false
                }

                unzipSafely(zipFile, filesDir)

                zipFile.delete()

                onProgress(100)

                val finalMdl = File(targetDir, "am/final.mdl")
                return@withContext finalMdl.exists() && finalMdl.isFile
            } catch (t: Throwable) {
                false
            }
        }
    }

    private fun openConnectionWithRedirects(urlString: String, maxRedirects: Int): HttpURLConnection {
        var currentUrl = URL(urlString)
        var conn: HttpURLConnection = currentUrl.openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        var redirects = 0
        while (true) {
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                if (location == null || redirects >= maxRedirects) {
                    throw java.io.IOException("Too many redirects or missing Location")
                }
                conn.disconnect()
                currentUrl = if (location.startsWith("http://") || location.startsWith("https://")) {
                    URL(location)
                } else {
                    URL(currentUrl, location)
                }
                conn = currentUrl.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 20000
                conn.readTimeout = 30000
                redirects++
            } else {
                return conn
            }
        }
    }

    private fun unzipSafely(zipFile: File, destDir: File) {
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val entryName = entry.name
                if (entryName.startsWith("/") || entryName.contains("..")) {
                    continue
                }
                val outFile = File(destDir, entryName)
                val canonicalDest = outFile.canonicalFile
                val canonicalBase = destDir.canonicalFile
                if (!canonicalDest.path.startsWith(canonicalBase.path)) {
                    continue
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
    }

    @Synchronized
    fun loadModel(context: Context): Model? {
        cachedModel?.let { return it }
        if (!isModelReady(context)) return null
        return try {
            val model = Model(modelDir(context).absolutePath)
            cachedModel = model
            model
        } catch (t: Throwable) {
            null
        }
    }

    class Session {
        @Volatile
        var stopped = false
            private set

        private val stopFlag = AtomicBoolean(false)
        @Volatile
        private var activeRecord: AudioRecord? = null
        private var thread: Thread? = null

        fun stop() {
            stopFlag.set(true)
            stopped = true
            try { activeRecord?.stop() } catch (_: Throwable) {}
            try { thread?.interrupt() } catch (_: Throwable) {}
        }

        internal fun attachRecord(record: AudioRecord?) {
            activeRecord = record
        }

        internal fun start(thread: Thread) {
            this.thread = thread
        }
    }

    fun listen(
        context: Context,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ): Session {
        val session = Session()
        val t = thread(name = "deeli-listen") {
            val model = loadModel(context)
            if (model == null) {
                onError("Model not ready")
                return@thread
            }
            var audioRecord: AudioRecord? = null
            var recognizer: Recognizer? = null
            try {
                val minBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) {
                    onError("Audio init failed")
                    return@thread
                }
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer
                )
                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    onError("Audio init failed")
                    return@thread
                }
                session.attachRecord(audioRecord)
                recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
                audioRecord.startRecording()

                val buffer = ShortArray(1600)
                val startTime = System.currentTimeMillis()
                var lastPartial = ""
                var lastPartialTime = System.currentTimeMillis()
                var finished = false

                while (!session.stopped && !finished) {
                    if (System.currentTimeMillis() - startTime > 9000L) {
                        onError("No speech heard.")
                        finished = true
                        break
                    }
                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read <= 0) continue
                    val accepted = recognizer.acceptWaveForm(buffer, read)
                    if (accepted) {
                        val json = recognizer.finalResult
                        val text = parseJsonString(json, "text")
                        if (text.isNotEmpty()) {
                            onFinal(text)
                            finished = true
                        }
                    } else {
                        val json = recognizer.partialResult
                        val partial = parseJsonString(json, "partial")
                        val now = System.currentTimeMillis()
                        if (partial.isNotEmpty()) {
                            if (partial != lastPartial) {
                                lastPartial = partial
                                lastPartialTime = now
                                onPartial(partial)
                            } else if (now - lastPartialTime >= 800L) {
                                val finalJson = recognizer.finalResult
                                val finalText = parseJsonString(finalJson, "text")
                                if (finalText.isNotEmpty()) {
                                    onFinal(finalText)
                                }
                                finished = true
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                if (!session.stopped) {
                    onError(t.message ?: "Audio error")
                }
            } finally {
                session.attachRecord(null)
                try {
                    audioRecord?.stop()
                } catch (_: Throwable) {
                }
                try {
                    audioRecord?.release()
                } catch (_: Throwable) {
                }
                try {
                    recognizer?.close()
                } catch (_: Throwable) {
                }
            }
        }
        session.start(t)
        return session
    }

    private fun parseJsonString(json: String, key: String): String {
        return try {
            val obj = JSONObject(json)
            obj.optString(key, "")
        } catch (t: Throwable) {
            ""
        }
    }

    fun containsWakePhrase(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase()
        val variants = listOf(
            "हे डेली",
            "हे दीली",
            "हे दिल्ली",
            "hey deeli",
            "deeli sun",
            "ok deeli"
        )
        for (v in variants) {
            if (lower.contains(v.lowercase())) {
                return true
            }
        }
        return false
    }
}

class WakeWordService : Service() {

    companion object {
        @Volatile
        var paused: Boolean = false

        @Volatile
        var isRunning: Boolean = false

        const val ACTION_TOGGLE_PAUSE = "com.deeli.ai.WAKE_TOGGLE_PAUSE"
        const val ACTION_STOP = "com.deeli.ai.WAKE_STOP"

        private const val CHANNEL_ID = "wake_word"
        private const val NOTIF_ID = 1002
        private const val SAMPLE_RATE = 16000
        private const val COOLDOWN_MS = 6000L

        @Volatile
        private var lastTriggerTime = 0L

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }
    }

    private var running = false
    private var workerThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var recognizer: Recognizer? = null
    private var model: Model? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                paused = false
                running = false
                isRunning = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                paused = !paused
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID, buildNotification())
                return START_STICKY
            }
        }
        createNotificationChannel()
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (t: Throwable) {
            try {
                startForeground(NOTIF_ID, notification)
            } catch (t2: Throwable) {
                stopSelf()
                return START_NOT_STICKY
            }
        }

        if (running) return START_STICKY
        running = true
        isRunning = true

        model = OfflineSpeech.loadModel(this)
        if (model == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val grammarJson = "[\"हे डेली\", \"हे दीली\", \"हे दिल्ली\", \"सुनो डेली\", \"[unk]\"]"
        val m = model!!

        workerThread = thread(name = "deeli-wakeword") {
            try {
                val minBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) {
                    stopSelf()
                    return@thread
                }
                val ar = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer
                )
                if (ar.state != AudioRecord.STATE_INITIALIZED) {
                    stopSelf()
                    return@thread
                }
                audioRecord = ar

                val rec = Recognizer(m, SAMPLE_RATE.toFloat(), grammarJson)
                recognizer = rec

                ar.startRecording()
                val buffer = ShortArray(1600)

                while (running) {
                    if (paused) {
                        try {
                            Thread.sleep(300)
                        } catch (_: InterruptedException) {
                        }
                        continue
                    }
                    val read = ar.read(buffer, 0, buffer.size)
                    if (read <= 0) continue
                    val accepted = rec.acceptWaveForm(buffer, read)
                    if (accepted) {
                        val json = rec.finalResult
                        val text = parseText(json, "text")
                        if (OfflineSpeech.containsWakePhrase(text)) {
                            triggerWake()
                        }
                        try {
                            rec.reset()
                        } catch (_: Throwable) {
                        }
                    } else {
                        val json = rec.partialResult
                        val partial = parseText(json, "partial")
                        if (OfflineSpeech.containsWakePhrase(partial)) {
                            triggerWake()
                            try {
                                rec.reset()
                            } catch (_: Throwable) {
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                stopSelf()
            } finally {
                releaseResources()
            }
        }

        return START_STICKY
    }

    private fun triggerWake() {
        val now = System.currentTimeMillis()
        if (now - lastTriggerTime < COOLDOWN_MS) return
        lastTriggerTime = now
        try {
            val intent = Intent(this, MainActivity::class.java)
            intent.putExtra("start_listening", true)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    private fun parseText(json: String, key: String): String {
        return try {
            JSONObject(json).optString(key, "")
        } catch (t: Throwable) {
            ""
        }
    }

    private fun releaseResources() {
        try {
            audioRecord?.stop()
        } catch (_: Throwable) {
        }
        try {
            audioRecord?.release()
        } catch (_: Throwable) {
        }
        audioRecord = null
        try {
            recognizer?.close()
        } catch (_: Throwable) {
        }
        recognizer = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wake Word",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WakeWordService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, WakeWordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseLabel = if (paused) "Resume" else "Pause"
        val bodyText = if (paused) "Hey Deeli paused" else "Hey Deeli listening"
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Deeli AI")
            .setContentText(bodyText)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, pauseLabel, pauseIntent).build())
            .addAction(Notification.Action.Builder(null, "Stop", stopIntent).build())
        return builder.build()
    }

    override fun onDestroy() {
        running = false
        isRunning = false
        val t = workerThread
        workerThread = null
        try { audioRecord?.stop() } catch (_: Throwable) {}
        try { t?.interrupt() } catch (_: Throwable) {}
        if (t == null) {
            releaseResources()
        }
        super.onDestroy()
    }
}
