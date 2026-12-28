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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import org.json.JSONObject
import org.vosk.Recognizer
import kotlin.concurrent.thread

// Continuous mode ka ASAL mic malik.
//
// Android ki pabandi: online SpeechRecognizer app background me jate hi
// band ho jata hai aur background se dobara nahi khulta — watchdog bhi
// use zinda nahi kar sakta. Is liye continuous sunna yahan hota hai:
// offline Vosk + AudioRecord, microphone-type foreground service ke
// andar. Ye doosri app (WhatsApp) ke upar bhi chalta rehta hai, is liye
// app kholne ke baad agla hukum bhi suna jata hai.
//
// Aik hi mic malik: continuous on ho to WakeWordService band rehti hai.
// Band sirf "bas/ruko/chup", toggle off ya notification Stop par.
// Error par AudioRecord khud dobara banta hai, koshishon ki hadd nahi.
class ContinuousVoiceService : Service() {
    companion object {
        @Volatile var isRunning = false
        @Volatile var stopRequested = false

        // Jawab bante/bolte waqt activity pause karti hai taake Deeli
        // apni hi awaz na sun le. Final jumla milte hi service khud
        // pause ho jati hai; activity jawab ke baad resume karti hai.
        @Volatile var paused = false

        // Activity zinda ho to final jumla yahan milta hai.
        @Volatile var onUtterance: ((String) -> Unit)? = null
        @Volatile var onPartialText: ((String) -> Unit)? = null
        @Volatile var onStopped: (() -> Unit)? = null
        @Volatile var onModelMissing: (() -> Unit)? = null
        // Barge-in: Deeli bol raha ho aur user beech me bole to ye
        // callback activity ko awaz rokne ko kehta hai.
        @Volatile var onBargeIn: (() -> Unit)? = null

        const val ACTION_STOP = "com.deeli.ai.CONTINUOUS_STOP"
        private const val CHANNEL_ID = "continuous_voice"
        private const val NOTIF_ID = 1003
        private const val SAMPLE_RATE = 16000

        private val STOP_PHRASES = setOf(
            "bas", "bas karo", "stop", "ruko", "band karo", "chup",
            "quiet", "khamosh", "बस", "रुको", "चुप", "बंद करो"
        )

        fun start(context: Context) {
            stopRequested = false
            // Aik hi mic malik: wake service band, warna takrao hoga.
            try { WakeWordService.stop(context) } catch (_: Throwable) {}
            try {
                val intent = Intent(context, ContinuousVoiceService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Throwable) {
            }
        }

        fun stop(context: Context) {
            stopRequested = true
            paused = false
            try {
                context.stopService(Intent(context, ContinuousVoiceService::class.java))
            } catch (_: Throwable) {
            }
            // Continuous band -> wake phrase on tha to wapas chalao.
            try {
                if (AppPrefs.bool(context, "wake_phrase", false) &&
                    OfflineSpeech.isModelReady(context)
                ) {
                    WakeWordService.start(context)
                }
            } catch (_: Throwable) {
            }
        }

        fun isStopPhrase(text: String): Boolean {
            val norm = CommandEngine.normalizeCommand(text)
            return norm in STOP_PHRASES || text.trim() in STOP_PHRASES
        }
    }

    @Volatile private var running = false
    private var workerThread: Thread? = null
    @Volatile private var audioRecord: AudioRecord? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRequested = true
            AppPrefs.putBool(this, "continuous_mode", false)
            running = false
            isRunning = false
            paused = false
            mainHandler.post { try { onStopped?.invoke() } catch (_: Throwable) {} }
            stopSelf()
            // Wake phrase wapas, agar on tha.
            try {
                if (AppPrefs.bool(this, "wake_phrase", false) &&
                    OfflineSpeech.isModelReady(this)
                ) {
                    WakeWordService.start(this)
                }
            } catch (_: Throwable) {}
            return START_NOT_STICKY
        }
        createChannel()
        val notification = buildNotification("Deeli sun raha hai — agla hukum bolo")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (_: Throwable) {
            try {
                startForeground(NOTIF_ID, notification)
            } catch (_: Throwable) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        if (running) return START_STICKY
        running = true
        isRunning = true
        paused = false
        workerThread = thread(name = "deeli-continuous") { listenLoop() }
        return START_STICKY
    }

    // Vosk loop: kabhi khud band nahi hota. AudioRecord fail ho to
    // thoda ruk kar dobara banta hai, hamesha ke liye.
    private fun listenLoop() {
        while (running && !stopRequested) {
            val model = OfflineSpeech.loadModel(this)
            if (model == null) {
                // Model nahi: activity ko batao (download ki hidayat),
                // notification me saaf likho, aur intezar karo — band nahi.
                updateNotification("Offline model download karo — app kholo")
                mainHandler.post { try { onModelMissing?.invoke() } catch (_: Throwable) {} }
                sleepQuiet(5000)
                continue
            }
            var recognizer: Recognizer? = null
            var record: AudioRecord? = null
            try {
                val minBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) {
                    sleepQuiet(1000)
                    continue
                }
                // VOICE_COMMUNICATION se phone ka echo cancellation milta
                // hai, taake Deeli apni awaz sun kar khud barge-in na kare.
                record = try {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        maxOf(minBuffer, SAMPLE_RATE)
                    ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                        ?: AudioRecord(
                            MediaRecorder.AudioSource.MIC,
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            maxOf(minBuffer, SAMPLE_RATE)
                        )
                } catch (_: Throwable) {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        maxOf(minBuffer, SAMPLE_RATE)
                    )
                }
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    sleepQuiet(1000)
                    continue
                }
                audioRecord = record
                recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
                record.startRecording()
                updateNotification("Deeli sun raha hai — agla hukum bolo")

                val buffer = ShortArray(1600) // 100ms
                var lastPartial = ""
                var lastPartialAt = System.currentTimeMillis()
                var lastSpeechAt = System.currentTimeMillis()
                // Barge-in state: paused (Deeli bol raha hai) ke doran
                // user ki awaz ki energy naapo. Echo guard: pehle 700ms
                // ignore, phir apni awaz ka baseline banao, us se wazeh
                // zyada zor ki awaz lagataar 3 frames aaye to barge-in.
                var pausedSince = 0L
                var echoBaseline = 0.0
                var loudFrames = 0

                while (running && !stopRequested) {
                    if (paused) {
                        val readPaused = try {
                            record.read(buffer, 0, buffer.size)
                        } catch (_: Throwable) {
                            0
                        }
                        lastPartial = ""
                        try { recognizer.reset() } catch (_: Throwable) {}
                        val nowPaused = System.currentTimeMillis()
                        if (pausedSince == 0L) {
                            pausedSince = nowPaused
                            echoBaseline = 0.0
                            loudFrames = 0
                        }
                        if (readPaused > 0 && nowPaused - pausedSince > 700L) {
                            var sum = 0.0
                            for (i in 0 until readPaused) {
                                val v = buffer[i].toDouble()
                                sum += v * v
                            }
                            val rms = kotlin.math.sqrt(sum / readPaused)
                            if (echoBaseline == 0.0) {
                                echoBaseline = rms
                            } else if (rms > maxOf(4500.0, echoBaseline * 2.2)) {
                                loudFrames++
                                if (loudFrames >= 3) {
                                    // User beech me bola: awaz roko, sunna shuru.
                                    loudFrames = 0
                                    pausedSince = 0L
                                    paused = false
                                    mainHandler.post {
                                        try { onBargeIn?.invoke() } catch (_: Throwable) {}
                                    }
                                }
                            } else {
                                loudFrames = 0
                                // Baseline aahista update, taake lambi awaz
                                // me echo barhne par khud trigger na ho.
                                echoBaseline = echoBaseline * 0.9 + rms * 0.1
                            }
                        }
                        sleepQuiet(30)
                        continue
                    }
                    pausedSince = 0L
                    loudFrames = 0
                    val read = try {
                        record.read(buffer, 0, buffer.size)
                    } catch (_: Throwable) {
                        -1
                    }
                    if (read <= 0) {
                        // Mic atak gaya: bahir niklo, loop dobara banayega.
                        break
                    }
                    val accepted = recognizer.acceptWaveForm(buffer, read)
                    val now = System.currentTimeMillis()
                    if (accepted) {
                        val text = parseText(recognizer.finalResult, "text").trim()
                        lastPartial = ""
                        if (text.isNotEmpty()) {
                            lastSpeechAt = now
                            deliver(text)
                        }
                        try { recognizer.reset() } catch (_: Throwable) {}
                    } else {
                        val partial = parseText(recognizer.partialResult, "partial").trim()
                        if (partial.isNotEmpty()) {
                            lastSpeechAt = now
                            if (partial != lastPartial) {
                                lastPartial = partial
                                lastPartialAt = now
                                val p = partial
                                mainHandler.post {
                                    try { onPartialText?.invoke(p) } catch (_: Throwable) {}
                                }
                            } else if (now - lastPartialAt >= 900L) {
                                // Partial ruk gaya = jumla mukammal, force final.
                                val finalText = parseText(recognizer.finalResult, "text").trim()
                                    .ifEmpty { partial }
                                lastPartial = ""
                                try { recognizer.reset() } catch (_: Throwable) {}
                                deliver(finalText)
                            }
                        } else if (lastPartial.isNotEmpty() && now - lastSpeechAt >= 1200L) {
                            val finalText = parseText(recognizer.finalResult, "text").trim()
                                .ifEmpty { lastPartial }
                            lastPartial = ""
                            try { recognizer.reset() } catch (_: Throwable) {}
                            if (finalText.isNotEmpty()) deliver(finalText)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Girna nahi hai: neeche safai, phir loop dobara.
            } finally {
                try { record?.stop() } catch (_: Throwable) {}
                try { record?.release() } catch (_: Throwable) {}
                if (audioRecord === record) audioRecord = null
                try { recognizer?.close() } catch (_: Throwable) {}
            }
            if (running && !stopRequested) sleepQuiet(700)
        }
        isRunning = false
    }

    private fun deliver(text: String) {
        if (text.isBlank()) return
        if (isStopPhrase(text)) {
            // "bas/ruko/chup" — yahi aik band hone ka tareeqa hai.
            stopRequested = true
            AppPrefs.putBool(this, "continuous_mode", false)
            running = false
            isRunning = false
            paused = false
            mainHandler.post {
                try { onUtterance?.invoke(text) } catch (_: Throwable) {}
                try { onStopped?.invoke() } catch (_: Throwable) {}
            }
            stopSelf()
            try {
                if (AppPrefs.bool(this, "wake_phrase", false) &&
                    OfflineSpeech.isModelReady(this)
                ) {
                    WakeWordService.start(this)
                }
            } catch (_: Throwable) {}
            return
        }
        // Jawab ke doran apni awaz na sune: activity resume karegi.
        // Activity mar chuki ho to 25s baad khud resume (watchdog),
        // taake mic kabhi hamesha ke liye band na rahe.
        paused = true
        val deliveredAt = System.currentTimeMillis()
        mainHandler.post { try { onUtterance?.invoke(text) } catch (_: Throwable) {} }
        thread(name = "deeli-continuous-resume") {
            sleepQuiet(25_000)
            if (running && !stopRequested && paused &&
                System.currentTimeMillis() - deliveredAt >= 25_000L
            ) {
                paused = false
            }
        }
    }

    private fun sleepQuiet(ms: Long) {
        try { Thread.sleep(ms) } catch (_: InterruptedException) {}
    }

    private fun parseText(json: String, key: String): String {
        return try {
            JSONObject(json).optString(key, "")
        } catch (_: Throwable) {
            ""
        }
    }

    override fun onDestroy() {
        running = false
        isRunning = false
        paused = false
        try { audioRecord?.stop() } catch (_: Throwable) {}
        try { workerThread?.interrupt() } catch (_: Throwable) {}
        workerThread = null
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Continuous Voice", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun updateNotification(text: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) {
        }
    }

    private fun buildNotification(text: String): Notification {
        val contentIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, ContinuousVoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Deeli sun raha hai")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stopIntent).build())
            .build()
    }
}
