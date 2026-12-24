package com.deeli.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.Locale

private const val MAX_FILE_BYTES = 5 * 1024 * 1024
private const val MAX_SPEECH_RETRIES = 5
private const val SPEECH_RETRY_DELAY_MS = 800L
private const val RESTART_AFTER_SPEAK_DELAY_MS = 350L
private const val MAX_HISTORY_TURNS = 20
private const val EXTRA_START_LISTENING = "start_listening"
private const val DEFAULT_VOICE = "Charon"

private val STOP_WORDS = setOf("bas", "stop", "ruko", "band karo")

private fun greetingByHour(name: String = "Adeel"): String = Greeting.now(name)

private fun buildMergedHistory(messages: List<ChatMessage>): List<Pair<String, String>> {
    val merged = ArrayList<Pair<String, String>>()
    for (msg in messages) {
        val text = msg.text.trim()
        if (text.isEmpty()) continue
        val role = if (msg.fromUser) "user" else "model"
        if (merged.isEmpty() && role == "model") continue
        if (merged.isNotEmpty() && merged.last().first == role) {
            val prev = merged.removeAt(merged.lastIndex)
            merged.add(role to "${prev.second}\n$text")
        } else {
            merged.add(role to text)
        }
    }
    val tail = if (merged.size > MAX_HISTORY_TURNS) merged.takeLast(MAX_HISTORY_TURNS) else merged
    val firstUser = tail.indexOfFirst { it.first == "user" }
    return if (firstUser >= 0) tail.subList(firstUser, tail.size) else emptyList()
}

private fun readBytesCapped(context: Context, uri: Uri, maxBytes: Int): Pair<ByteArray?, Boolean> {
    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    return null to true
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray() to false
        } ?: (null to false)
    } catch (_: Throwable) {
        null to false
    }
}

private fun hasRecordAudioPermission(context: Context): Boolean {
    return try {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }
}

private fun speechErrorMessage(error: Int): String {
    return when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio problem."
        SpeechRecognizer.ERROR_CLIENT -> "Speech client problem."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error."
        SpeechRecognizer.ERROR_NO_MATCH -> "I did not catch that."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone is busy."
        SpeechRecognizer.ERROR_SERVER -> "Server error."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard."
        else -> "Listening problem."
    }
}

class MainActivity : ComponentActivity() {

    private var voiceEngine: VoiceEngine? = null
    private var activeRecognizer: SpeechRecognizer? = null
    private val startListeningTrigger = mutableStateOf(false)
    private val resumeRefreshTrigger = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            voiceEngine = VoiceEngine(applicationContext)
        } catch (_: Throwable) {
            voiceEngine = null
        }

        handleStartListeningIntent(intent)

        val colorScheme = darkColorScheme(
            primary = CyanGlow,
            secondary = VioletGlow,
            background = NavyBg,
            surface = CardBg,
            onPrimary = NavyBg,
            onSecondary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        )

        setContent {
            MaterialTheme(colorScheme = colorScheme) {
                DeeliMainScreen(
                    voiceEngine = voiceEngine,
                    startListeningTrigger = startListeningTrigger.value,
                    onConsumeStartListening = { startListeningTrigger.value = false },
                    resumeRefreshTrigger = resumeRefreshTrigger.intValue,
                    onRegisterRecognizer = { sr -> activeRecognizer = sr },
                    getActiveRecognizer = { activeRecognizer },
                    onDestroyRecognizer = { destroyActiveRecognizer() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleStartListeningIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        resumeRefreshTrigger.intValue++
    }

    private fun handleStartListeningIntent(intent: Intent?) {
        try {
            if (intent?.getBooleanExtra(EXTRA_START_LISTENING, false) == true) {
                startListeningTrigger.value = true
                intent.removeExtra(EXTRA_START_LISTENING)
            }
        } catch (_: Throwable) {
        }
    }

    private fun destroyActiveRecognizer() {
        val sr = activeRecognizer
        activeRecognizer = null
        if (sr != null) {
            try {
                sr.cancel()
            } catch (_: Throwable) {
            }
            try {
                sr.destroy()
            } catch (_: Throwable) {
            }
        }
    }

    override fun onDestroy() {
        destroyActiveRecognizer()
        try {
            voiceEngine?.shutdown()
        } catch (_: Throwable) {
        }
        voiceEngine = null
        super.onDestroy()
    }
}

@Composable
private fun DeeliMainScreen(
    voiceEngine: VoiceEngine?,
    startListeningTrigger: Boolean,
    onConsumeStartListening: () -> Unit,
    resumeRefreshTrigger: Int,
    onRegisterRecognizer: (SpeechRecognizer) -> Unit,
    getActiveRecognizer: () -> SpeechRecognizer?,
    onDestroyRecognizer: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val messages = remember { mutableStateListOf<ChatMessage>() }
    var inputText by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("Ready") }
    var listening by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var continuousMode by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(true) }

    var apiKey by remember {
        mutableStateOf(
            try {
                SecureKeyStore.getKey(context).orEmpty()
            } catch (_: Throwable) {
                ""
            }
        )
    }
    var voiceName by remember {
        mutableStateOf(
            try {
                voiceEngine?.voiceName ?: DEFAULT_VOICE
            } catch (_: Throwable) {
                DEFAULT_VOICE
            }
        )
    }
    var bubbleOn by remember { mutableStateOf(OverlayService.isRunning) }
    var account by remember { mutableStateOf(AccountStore.currentAccount(context)) }
    val accountEmail = account?.email ?: "guest"
    var provider by remember { mutableStateOf(AiProvider.GEMINI) }
    var model by remember { mutableStateOf(AiProvider.GEMINI.defaultModel) }
    var keyPools by remember { mutableStateOf(mapOf<AiProvider, List<ProviderKey>>()) }
    var testResult by remember { mutableStateOf("") }
    var serverMode by remember { mutableStateOf(true) }
    var serverToken by remember { mutableStateOf("") }
    var accountMessage by remember { mutableStateOf("") }
    var savedHistory by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var reminders by remember { mutableStateOf(listOf<String>()) }
    var greeting by remember { mutableStateOf(greetingByHour(account?.name ?: "Adeel")) }

    fun loadAccountData(email: String) {
        val pools = AiProvider.values().associateWith { prov ->
            KeyPool.load(context, email, prov)
        }.toMutableMap()
        if (email == "guest" && pools[AiProvider.GEMINI].isNullOrEmpty()) {
            val legacy = SecureKeyStore.getKey(context).orEmpty()
            if (legacy.isNotBlank()) pools[AiProvider.GEMINI] = listOf(ProviderKey("Key 1", legacy))
        }
        keyPools = pools
        apiKey = pools[AiProvider.GEMINI]?.firstOrNull()?.key.orEmpty()
        provider = try {
            AiProvider.valueOf(AccountStore.getAccountValue(context, email, "provider") ?: "GEMINI")
        } catch (_: Throwable) { AiProvider.GEMINI }
        model = AccountStore.getAccountValue(context, email, "model") ?: provider.defaultModel
        voiceName = AccountStore.getAccountValue(context, email, "voice") ?: voiceName
        try { voiceEngine?.setVoice(voiceName) } catch (_: Throwable) {}
        savedHistory = (AccountStore.getAccountValue(context, email, "history") ?: "")
            .lines().filter { it.contains("\t") }
            .map { val i = it.indexOf('\t'); it.substring(0, i) to it.substring(i + 1) }
        reminders = (AccountStore.getAccountValue(context, email, "reminders") ?: "")
            .lines().filter { it.isNotBlank() }
        serverMode = (AccountStore.getAccountValue(context, email, "mode") ?: "server") == "server"
        serverToken = AccountStore.getAccountValue(context, email, "server_token").orEmpty()
        greeting = greetingByHour(account?.name ?: "Adeel")
    }

    fun persistHistory() {
        val tail = messages.takeLast(40).joinToString("\n") {
            (if (it.fromUser) "user" else "model") + "\t" + it.text.replace("\n", " ")
        }
        AccountStore.saveAccountValue(context, accountEmail, "history", tail)
        savedHistory = messages.takeLast(40).map { (if (it.fromUser) "user" else "model") to it.text }
    }

    LaunchedEffect(account?.email) { loadAccountData(accountEmail) }

    var showSettings by remember { mutableStateOf(false) }
    var showAccount by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showReminders by remember { mutableStateOf(false) }
    var showAccessibilityGuide by remember { mutableStateOf(false) }
    var showStudyDialog by remember { mutableStateOf(false) }
    var studyTopic by remember { mutableStateOf("") }
    var flashcards by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var pendingConfirm by remember { mutableStateOf<Pair<String, CompletableDeferred<Boolean>>?>(null) }

    var retryCount by remember { mutableIntStateOf(0) }
    var retryJob by remember { mutableStateOf<Job?>(null) }
    var replyJob by remember { mutableStateOf<Job?>(null) }
    var lastPartial by remember { mutableStateOf("") }
    var pendingMicStart by remember { mutableStateOf(false) }

    val startListeningHolder = remember { arrayOf<() -> Unit>({}) }

    LaunchedEffect(resumeRefreshTrigger) {
        bubbleOn = OverlayService.isRunning
        greeting = greetingByHour(account?.name ?: "Adeel")
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            try {
                listState.animateScrollToItem(messages.lastIndex)
            } catch (_: Throwable) {
            }
        }
    }

    fun showToast(msg: String) {
        try {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
        }
    }

    fun cancelRetryJob() {
        retryJob?.cancel()
        retryJob = null
    }

    fun stopListeningInternal() {
        cancelRetryJob()
        listening = false
        lastPartial = ""
        onDestroyRecognizer()
    }

    fun scheduleRestartListening(delayMs: Long) {
        if (!continuousMode) return
        cancelRetryJob()
        retryJob = scope.launch {
            delay(delayMs)
            if (continuousMode && !listening && !loading && hasRecordAudioPermission(context)) {
                startListeningHolder[0].invoke()
            }
        }
    }

    suspend fun speakReplyIfEnabled(reply: String) {
        val engine = voiceEngine
        if (voiceEnabled && engine != null && reply.isNotBlank()) {
            try {
                val sentences = reply.split(Regex("(?<=[.!?۔])\\s+")).filter { it.isNotBlank() }
                if (sentences.size <= 1) engine.speak(apiKey, reply)
                else for (sentence in sentences) engine.speak(apiKey, sentence)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        if (continuousMode) {
            scheduleRestartListening(RESTART_AFTER_SPEAK_DELAY_MS)
        }
    }

    fun addAssistantMessage(text: String, speak: Boolean = true) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        messages.add(ChatMessage(fromUser = false, text = clean))
        if (speak) {
            replyJob?.cancel()
            replyJob = scope.launch {
                try {
                    speakReplyIfEnabled(clean)
                } catch (_: CancellationException) {
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        cancelRetryJob()
        messages.add(ChatMessage(fromUser = true, text = text))

        val normalized = CommandEngine.normalizeCommand(text)
        if (normalized in STOP_WORDS) {
            continuousMode = false
            retryCount = 0
            stopListeningInternal()
            replyJob?.cancel()
            replyJob = null
            loading = false
            try {
                voiceEngine?.stop()
            } catch (_: Throwable) {
            }
            messages.add(ChatMessage(fromUser = false, text = "Okay, I stopped."))
            statusText = "Stopped"
            return
        }

        val historySnapshot = buildMergedHistory(
            if (messages.isNotEmpty()) messages.dropLast(1) else emptyList()
        )

        replyJob?.cancel()
        replyJob = scope.launch {
            loading = true
            statusText = "Thinking..."
            var replyText = ""
            try {
                val localResult = try {
                    withContext(Dispatchers.IO) {
                        CommandEngine.tryLocalCommand(context, text)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    CommandEngine.Result(false, "")
                }

                replyText = when {
                    localResult.needsAgent -> {
                        statusText = "Agent is working..."
                        if (localResult.reply.isNotBlank()) {
                            messages.add(ChatMessage(fromUser = false, text = localResult.reply))
                        }
                        val goal = localResult.agentGoal.ifBlank { text }
                        withTimeoutOrNull(90_000L) {
                            AgentLoop.run(
                            context = context,
                            apiKey = apiKey,
                            goal = goal,
                            onStatus = { status ->
                                scope.launch(Dispatchers.Main) {
                                    statusText = status
                                }
                            },
                            confirm = { confirmMsg ->
                                val deferred = CompletableDeferred<Boolean>()
                                withContext(Dispatchers.Main) {
                                    pendingConfirm = confirmMsg to deferred
                                }
                                try {
                                    deferred.await()
                                } finally {
                                    withContext(NonCancellable + Dispatchers.Main) {
                                        if (pendingConfirm?.second === deferred) {
                                            pendingConfirm = null
                                        }
                                    }
                                }
                            }
                            )
                        } ?: "That took too long, so I stopped. Please try again."
                    }

                    localResult.handled -> localResult.reply

                    keyPools.values.all { it.isEmpty() } && !(serverMode && serverToken.isNotBlank()) ->
                        if (serverMode) "Please log in first (Account card) to use server mode, or add your own free key in Settings." else "No API key saved. Open Settings and add a free key (Gemini, Groq or OpenRouter), then I can reply."

                    else -> withTimeoutOrNull(60_000L) {
                        run {
                            val serverReply = if (serverMode && serverToken.isNotBlank())
                                ServerClient.chat(serverToken, historySnapshot, text, account?.name ?: "Adeel")
                            else ""
                            if (serverReply.isNotBlank() && !serverReply.startsWith("Server:"))
                                serverReply
                            else if (keyPools.values.any { it.isNotEmpty() })
                                KeyPool.chatWithFallback(context, accountEmail, provider, model, historySnapshot, text, account?.name ?: "Adeel")
                            else serverReply.ifBlank { "Please log in first (Account card) to use server mode." }
                        }
                    } ?: "The reply took too long. Check your internet and try again."
                }
            } catch (e: CancellationException) {
                loading = false
                throw e
            } catch (_: Throwable) {
                replyText = "Something went wrong. Please try again."
            } finally {
                loading = false
            }

            if (replyText.isNotBlank()) {
                statusText = if (continuousMode) "Listening..." else "Ready"
                messages.add(ChatMessage(fromUser = false, text = replyText))
                persistHistory()
                try {
                    speakReplyIfEnabled(replyText)
                } catch (_: CancellationException) {
                    return@launch
                } catch (_: Throwable) {
                }
            } else {
                val errText = "No reply received. Check your internet or API key and try again."
                messages.add(ChatMessage(fromUser = false, text = errText))
                statusText = if (continuousMode) "Listening..." else "Ready"
                try {
                    speakReplyIfEnabled(errText)
                } catch (_: CancellationException) {
                    return@launch
                } catch (_: Throwable) {
                    if (continuousMode) {
                        scheduleRestartListening(RESTART_AFTER_SPEAK_DELAY_MS)
                    }
                }
            }
        }
    }

    startListeningHolder[0] = startFn@{
        if (!hasRecordAudioPermission(context)) {
            listening = false
            statusText = "Microphone permission is needed."
            return@startFn
        }
        val available = try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Throwable) {
            false
        }
        if (!available) {
            listening = false
            statusText = "Speech recognition is not available on this phone."
            return@startFn
        }

        cancelRetryJob()
        try {
            voiceEngine?.stop()
        } catch (_: Throwable) {
        }
        onDestroyRecognizer()

        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            onRegisterRecognizer(sr)
            lastPartial = ""
            listening = true
            statusText = "Listening..."

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (getActiveRecognizer() !== sr) return
                    statusText = "Listening, please speak..."
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    if (getActiveRecognizer() !== sr) return
                    statusText = "Understanding..."
                }

                override fun onError(error: Int) {
                    if (getActiveRecognizer() !== sr) return
                    listening = false
                    lastPartial = ""
                    onDestroyRecognizer()

                    val errMsg = speechErrorMessage(error)
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        retryCount = 0
                        statusText = errMsg
                        return
                    }

                    if (continuousMode) {
                        if (retryCount < MAX_SPEECH_RETRIES) {
                            retryCount++
                            statusText = "$errMsg Dobara sun raha hoon ($retryCount/$MAX_SPEECH_RETRIES)..."
                            scheduleRestartListening(SPEECH_RETRY_DELAY_MS)
                        } else {
                            retryCount = 0
                            statusText = "$errMsg Dobara Mic dabayein."
                        }
                    } else {
                        statusText = errMsg
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (getActiveRecognizer() !== sr) return
                    val partial = try {
                        partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                    } catch (_: Throwable) {
                        ""
                    }
                    if (partial.isNotEmpty()) {
                        lastPartial = partial
                        statusText = partial
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (getActiveRecognizer() !== sr) return
                    val spoken = try {
                        results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                    } catch (_: Throwable) {
                        ""
                    }.ifEmpty { lastPartial.trim() }

                    listening = false
                    lastPartial = ""
                    retryCount = 0
                    onDestroyRecognizer()

                    if (spoken.isNotEmpty()) {
                        sendMessage(spoken)
                    } else if (continuousMode) {
                        scheduleRestartListening(SPEECH_RETRY_DELAY_MS)
                    } else {
                        statusText = "I did not catch that."
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            sr.startListening(speechIntent)
        } catch (_: Throwable) {
            listening = false
            lastPartial = ""
            onDestroyRecognizer()
            statusText = "Could not start the microphone."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingMicStart) {
                pendingMicStart = false
                retryCount = 0
                startListeningHolder[0].invoke()
            }
        } else {
            pendingMicStart = false
            statusText = "Microphone permission is needed."
            showToast("Microphone permission is needed.")
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        replyJob?.cancel()
        replyJob = scope.launch {
            loading = true
            statusText = "Reading document..."
            var replyToSpeak = ""
            try {
                val mimeType = try {
                    context.contentResolver.getType(uri) ?: "application/pdf"
                } catch (_: Throwable) {
                    "application/pdf"
                }

                val (bytes, tooLarge) = withContext(Dispatchers.IO) {
                    readBytesCapped(context, uri, MAX_FILE_BYTES)
                }

                when {
                    tooLarge -> {
                        val msg = "File is too large. Please choose a file under 5 MB."
                        statusText = "File too large"
                        messages.add(ChatMessage(fromUser = false, text = msg))
                        replyToSpeak = msg
                    }

                    bytes == null || bytes.isEmpty() -> {
                        val msg = "Could not read the file. Please try again."
                        statusText = "File error"
                        messages.add(ChatMessage(fromUser = false, text = msg))
                        replyToSpeak = msg
                    }

                    else -> {
                        val base64 = withContext(Dispatchers.IO) {
                            try {
                                Base64.encodeToString(bytes, Base64.NO_WRAP)
                            } catch (_: Throwable) {
                                ""
                            }
                        }
                        if (base64.isEmpty()) {
                            val msg = "Could not process the file. Please try again."
                            statusText = "File error"
                            messages.add(ChatMessage(fromUser = false, text = msg))
                            replyToSpeak = msg
                        } else {
                            messages.add(ChatMessage(fromUser = true, text = "Sent a document ($mimeType)"))
                            val question = "Summarize this document or image briefly, in the language I usually use."
                            val summary = GeminiClient.askAboutFile(apiKey, mimeType, base64, question)
                            statusText = "Summary ready"
                            messages.add(ChatMessage(fromUser = false, text = summary))
                            replyToSpeak = summary
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                val msg = "Problem reading the file. Please try again."
                statusText = "File problem"
                messages.add(ChatMessage(fromUser = false, text = msg))
                replyToSpeak = msg
            } finally {
                loading = false
            }

            if (replyToSpeak.isNotBlank()) {
                try {
                    speakReplyIfEnabled(replyToSpeak)
                } catch (_: CancellationException) {
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun requestOrStartListening() {
        if (hasRecordAudioPermission(context)) {
            retryCount = 0
            startListeningHolder[0].invoke()
        } else {
            pendingMicStart = true
            try {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } catch (_: Throwable) {
                pendingMicStart = false
                statusText = "Could not open the permission request."
            }
        }
    }

    var requestedCallContacts by remember { mutableStateOf(false) }

    val callContactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        requestOrStartListening()
    }

    fun openAppInfo() {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
        } catch (_: Throwable) {
            showToast("Could not open App Info.")
        }
    }

    fun openAccessibilitySettings() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            showToast("Could not open Accessibility settings.")
        }
    }

    fun handleBubbleToggle() {
        try {
            if (!OverlayService.canDraw(context)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                bubbleOn = false
                showSettings = false
                showToast("First allow the floating bubble permission.")
            } else if (OverlayService.isRunning) {
                OverlayService.stop(context)
                bubbleOn = false
                statusText = "Floating bubble off"
            } else {
                OverlayService.start(context)
                bubbleOn = true
                statusText = "Floating bubble on"
            }
        } catch (_: Throwable) {
            bubbleOn = OverlayService.isRunning
            showToast("Could not toggle the bubble.")
        }
    }

    LaunchedEffect(startListeningTrigger) {
        if (startListeningTrigger) {
            onConsumeStartListening()
            if (hasRecordAudioPermission(context)) {
                retryCount = 0
                startListeningHolder[0].invoke()
            } else {
                statusText = "Microphone permission is needed."
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelRetryJob()
            replyJob?.cancel()
            replyJob = null
            pendingConfirm?.second?.complete(false)
            pendingConfirm = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBg)
            .systemBarsPadding()
            .imePadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    color = CyanGlow.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Deeli AI",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = {
                    bubbleOn = OverlayService.isRunning
                    showSettings = true
                },
                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(text = "Settings", color = CyanGlow, fontSize = 13.sp)
            }
        }

        // Glowing Orb
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            GlowingOrb(
                active = listening || loading,
                modifier = Modifier.size(170.dp),
                listening = listening,
                thinking = loading
            )
        }

        // Feature Cards
        FeatureCards(
            onMobile = {
                if (listening) {
                    stopListeningInternal()
                    statusText = "Stopped"
                } else {
                    val missing = arrayOf(
                        Manifest.permission.CALL_PHONE,
                        Manifest.permission.READ_CONTACTS
                    ).filter { perm ->
                        try {
                            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
                        } catch (_: Throwable) {
                            true
                        }
                    }
                    if (!requestedCallContacts && missing.isNotEmpty()) {
                        requestedCallContacts = true
                        try {
                            callContactsPermissionLauncher.launch(missing.toTypedArray())
                        } catch (_: Throwable) {
                            requestOrStartListening()
                        }
                    } else {
                        requestOrStartListening()
                    }
                }
            },
            onAccessibility = {
                if (!isAccessibilityEnabled(context)) {
                    showAccessibilityGuide = true
                } else {
                    val msg = "Accessibility is already on."
                    statusText = msg
                    addAssistantMessage(msg, speak = false)
                }
            },
            onDocument = {
                try {
                    documentLauncher.launch(arrayOf("application/pdf", "image/*"))
                } catch (_: Throwable) {
                    showToast("Could not open the file picker.")
                }
            },
            onStudy = {
                studyTopic = ""
                showStudyDialog = true
            },
            onHistory = { showHistory = true },
            onReminders = { showReminders = true },
            onAccount = { accountMessage = ""; showAccount = true },
            onSettings = { testResult = ""; showSettings = true }
        )

        // Status text
        Text(
            text = statusText,
            color = if (listening || loading) CyanGlow else Color.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            items(messages) { msg ->
                MessageBubble(message = msg)
            }
        }

        // Toggles: Lagatar mode + Awaz
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Continuous mode", color = Color.White, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = continuousMode,
                    onCheckedChange = { enabled ->
                        continuousMode = enabled
                        if (!enabled) {
                            cancelRetryJob()
                            retryCount = 0
                        } else if (!listening && !loading) {
                            requestOrStartListening()
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = NavyBg,
                        checkedTrackColor = CyanGlow,
                        uncheckedThumbColor = Color.LightGray,
                        uncheckedTrackColor = CardBg
                    )
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Voice", color = Color.White, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = voiceEnabled,
                    onCheckedChange = { enabled ->
                        voiceEnabled = enabled
                        if (!enabled) {
                            try {
                                voiceEngine?.stop()
                            } catch (_: Throwable) {
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = NavyBg,
                        checkedTrackColor = CyanGlow,
                        uncheckedThumbColor = Color.LightGray,
                        uncheckedTrackColor = CardBg
                    )
                )
            }
        }

        // Bottom row: Mic 64dp cyan, OutlinedTextField, Bhejo button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (listening) 2.dp else 0.dp,
                        color = if (listening) Color.White else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable {
                        if (listening) {
                            stopListeningInternal()
                            statusText = "Stopped"
                        } else {
                            requestOrStartListening()
                        }
                    },
                color = if (listening) VioletGlow else CyanGlow,
                shape = CircleShape
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (listening) "Stop" else "Mic",
                        color = if (listening) Color.White else NavyBg,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = "Type a message...",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 14.sp
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val toSend = inputText.trim()
                        if (toSend.isNotEmpty()) {
                            inputText = ""
                            sendMessage(toSend)
                        }
                    }
                ),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = CyanGlow.copy(alpha = 0.35f),
                    focusedContainerColor = CardBg,
                    unfocusedContainerColor = CardBg,
                    cursorColor = CyanGlow
                )
            )

            Button(
                onClick = {
                    val toSend = inputText.trim()
                    if (toSend.isNotEmpty()) {
                        inputText = ""
                        sendMessage(toSend)
                    }
                },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanGlow,
                    contentColor = NavyBg
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(text = "Send", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }

    if (showAccessibilityGuide) {
        AccessibilityGuideDialog(
            onOpenAppInfo = { openAppInfo() },
            onOpenAccessibilitySettings = { openAccessibilitySettings() },
            onDismiss = { showAccessibilityGuide = false }
        )
    }

    if (showSettings) {
        ProviderSettingsDialog(
            provider = provider, model = model, keyPools = keyPools,
            voice = voiceName, bubbleOn = bubbleOn, testResult = testResult, serverMode = serverMode,
            onDismiss = { showSettings = false },
            onSave = { newProvider, newModel, newPools, newVoice, newServerMode ->
                serverMode = newServerMode
                AccountStore.saveAccountValue(context, accountEmail, "mode", if (newServerMode) "server" else "own")
                provider = newProvider; model = newModel; keyPools = newPools
                apiKey = newPools[AiProvider.GEMINI]?.firstOrNull()?.key.orEmpty()
                newPools.forEach { (prov, list) -> KeyPool.save(context, accountEmail, prov, list) }
                AccountStore.saveAccountValue(context, accountEmail, "provider", newProvider.name)
                AccountStore.saveAccountValue(context, accountEmail, "model", newModel)
                AccountStore.saveAccountValue(context, accountEmail, "voice", newVoice)
                try { voiceEngine?.setVoice(newVoice); voiceName = newVoice } catch (_: Throwable) {}
                showSettings = false
                statusText = "Settings saved."
                showToast("Settings saved.")
            },
            onTest = { prov, pk, mdl, onStatus ->
                testResult = "Testing " + pk.label + " (" + pk.masked + ")..."
                scope.launch {
                    val result = withTimeoutOrNull(20_000L) { AiProviders.testKey(prov, pk.key, mdl) }
                        ?: "Test timed out. Check internet and try again."
                    testResult = pk.label + " (" + pk.masked + "): " + result
                    onStatus(when {
                        result.startsWith("OK") -> "Working"
                        result.contains("429") || result.contains("limit", true) -> "Limit reached"
                        result.contains("401") || result.contains("403") || result.contains("key", true) -> "Invalid"
                        else -> pk.status
                    })
                }
            },
            onAccessibility = {
                showSettings = false
                if (!isAccessibilityEnabled(context)) showAccessibilityGuide = true
                else showToast("Accessibility is already on.")
            },
            onBubbleToggle = { handleBubbleToggle() }
        )
    }

    if (showAccount) {
        AccountDialog(
            account = account, message = accountMessage,
            onDismiss = { showAccount = false },
            onLogin = { email, password ->
                scope.launch(Dispatchers.IO) {
                    val server = ServerClient.login(email.trim(), password)
                    val result = server.map { auth ->
                        if (AccountStore.login(context, email, password).isFailure) {
                            AccountStore.register(context, auth.name, email, password)
                        }
                        AccountStore.saveAccountValue(context, email.trim().lowercase(), "server_token", auth.token)
                        Account(auth.email, auth.name)
                    }.recoverCatching {
                        AccountStore.login(context, email, password).getOrThrow()
                    }
                    withContext(Dispatchers.Main) {
                        result.onSuccess { account = it; accountMessage = ""; showToast("Welcome, " + it.name) }
                            .onFailure { accountMessage = it.message ?: "Login failed." }
                    }
                }
            },
            onRegister = { name, email, password ->
                scope.launch(Dispatchers.IO) {
                    val server = ServerClient.register(name.trim(), email.trim(), password)
                    val result = server.map { auth ->
                        if (AccountStore.login(context, email, password).isFailure) {
                            AccountStore.register(context, auth.name, email, password)
                        }
                        AccountStore.saveAccountValue(context, email.trim().lowercase(), "server_token", auth.token)
                        Account(auth.email, auth.name)
                    }.recoverCatching {
                        AccountStore.register(context, name.trim(), email, password).getOrThrow()
                    }
                    withContext(Dispatchers.Main) {
                        result.onSuccess {
                            // Carry guest keys/settings into the new account once.
                            AiProvider.values().forEach { prov ->
                                val guestKeys = KeyPool.load(context, "guest", prov)
                                if (guestKeys.isNotEmpty() && KeyPool.load(context, it.email, prov).isEmpty()) {
                                    KeyPool.save(context, it.email, prov, guestKeys)
                                }
                            }
                            account = it; accountMessage = ""; showToast("Account created. Welcome, " + it.name)
                        }.onFailure { accountMessage = it.message ?: "Could not create account." }
                    }
                }
            },
            onLogout = {
                AccountStore.logout(context)
                account = null
                showAccount = false
                statusText = "Logged out. Guest mode."
            }
        )
    }

    if (showHistory) {
        HistoryDialog(
            history = savedHistory,
            onDismiss = { showHistory = false },
            onClear = {
                AccountStore.saveAccountValue(context, accountEmail, "history", "")
                savedHistory = emptyList(); messages.clear()
            }
        )
    }

    if (showReminders) {
        RemindersDialog(
            reminders = reminders,
            onDismiss = { showReminders = false },
            onAdd = { item ->
                reminders = reminders + item
                AccountStore.saveAccountValue(context, accountEmail, "reminders", reminders.joinToString("\n"))
            },
            onClear = {
                reminders = emptyList()
                AccountStore.saveAccountValue(context, accountEmail, "reminders", "")
            }
        )
    }

    if (showStudyDialog) {
        AlertDialog(
            onDismissRequest = { showStudyDialog = false },
            containerColor = CardBg,
            title = { Text("Study Flashcards", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Topic ya notes likhein:",
                        color = CyanGlow,
                        fontSize = 14.sp
                    )
                    OutlinedTextField(
                        value = studyTopic,
                        onValueChange = { studyTopic = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "e.g. Photosynthesis, Pakistan history...",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 13.sp
                            )
                        },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = CyanGlow,
                            unfocusedBorderColor = CyanGlow.copy(alpha = 0.35f),
                            focusedContainerColor = NavyBg,
                            unfocusedContainerColor = NavyBg,
                            cursorColor = CyanGlow
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val topic = studyTopic.trim()
                        if (topic.isEmpty()) {
                            showToast("Type a topic first.")
                            return@Button
                        }
                        showStudyDialog = false
                        replyJob?.cancel()
                        replyJob = scope.launch {
                            loading = true
                            statusText = "Making flashcards..."
                            var errorToSpeak = ""
                            try {
                                val cards = GeminiClient.makeFlashcards(apiKey, topic)
                                if (cards.isNotEmpty()) {
                                    statusText = "${cards.size} flashcards ready"
                                    flashcards = cards
                                } else {
                                    val msg = "Could not make flashcards. Check your API key or topic."
                                    statusText = "Flashcard problem"
                                    messages.add(ChatMessage(fromUser = false, text = msg))
                                    errorToSpeak = msg
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Throwable) {
                                val msg = "Problem making flashcards."
                                statusText = "Flashcard problem"
                                messages.add(ChatMessage(fromUser = false, text = msg))
                                errorToSpeak = msg
                            } finally {
                                loading = false
                            }

                            if (errorToSpeak.isNotBlank()) {
                                try {
                                    speakReplyIfEnabled(errorToSpeak)
                                } catch (_: CancellationException) {
                                } catch (_: Throwable) {
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = NavyBg
                    )
                ) {
                    Text(text = "Create", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStudyDialog = false }) {
                    Text(text = "Close", color = CyanGlow)
                }
            }
        )
    }

    val activeCards = flashcards
    if (activeCards != null) {
        FlashcardsDialog(
            cards = activeCards,
            onDismiss = { flashcards = null }
        )
    }

    val confirmState = pendingConfirm
    if (confirmState != null) {
        ConfirmDialog(
            message = confirmState.first,
            onYes = {
                pendingConfirm = null
                confirmState.second.complete(true)
            },
            onNo = {
                pendingConfirm = null
                confirmState.second.complete(false)
            }
        )
    }
}
