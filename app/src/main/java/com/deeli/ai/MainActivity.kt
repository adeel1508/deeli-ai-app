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

private fun greetingByHour(): String {
    val hour = try {
        Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    } catch (_: Throwable) {
        12
    }
    return when (hour) {
        in 5..11 -> "Subah bakhair, Adeel"
        in 12..16 -> "Dopahar bakhair, Adeel"
        in 17..19 -> "Shaam bakhair, Adeel"
        else -> "Shab bakhair, Adeel"
    }
}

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
        SpeechRecognizer.ERROR_AUDIO -> "Audio mein masla aya."
        SpeechRecognizer.ERROR_CLIENT -> "Speech client masla."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic ki ijazat zaroori hai."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error aya."
        SpeechRecognizer.ERROR_NO_MATCH -> "Kuch samajh nahi aya."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mic masroof hai."
        SpeechRecognizer.ERROR_SERVER -> "Server error aya."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Awaz nahi mili."
        else -> "Sunne mein masla aya."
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
    var statusText by remember { mutableStateOf("Tayyar hoon") }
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
    var greeting by remember { mutableStateOf(greetingByHour()) }

    var showSettings by remember { mutableStateOf(false) }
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
        greeting = greetingByHour()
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
                engine.speak(apiKey, reply)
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
            messages.add(ChatMessage(fromUser = false, text = "Theek hai, main ruk gaya."))
            statusText = "Ruk gaya"
            return
        }

        val historySnapshot = buildMergedHistory(
            if (messages.isNotEmpty()) messages.dropLast(1) else emptyList()
        )

        replyJob?.cancel()
        replyJob = scope.launch {
            loading = true
            statusText = "Soch raha hoon..."
            var replyText = ""
            try {
                val localResult = try {
                    CommandEngine.tryLocalCommand(context, text)
                } catch (_: Throwable) {
                    CommandEngine.Result(false, "")
                }

                replyText = when {
                    localResult.needsAgent -> {
                        statusText = "Agent kaam kar raha hai..."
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
                        } ?: "Kaam me bohat dair ho gayi, main ruk gaya hoon. Dobara koshish karo."
                    }

                    localResult.handled -> localResult.reply

                    apiKey.isBlank() ->
                        "API key nahi lagi hui. Upar Settings me ja kar apni Gemini API key paste karo, phir main jawab dunga."

                    else -> withTimeoutOrNull(25_000L) {
                        GeminiClient.ask(apiKey, historySnapshot, text)
                    } ?: "Jawab me dair ho gayi. Internet check karke dobara bolo."
                }
            } catch (e: CancellationException) {
                loading = false
                throw e
            } catch (_: Throwable) {
                replyText = "Kuch ghalat ho gaya. Dobara koshish karein."
            } finally {
                loading = false
            }

            if (replyText.isNotBlank()) {
                statusText = if (continuousMode) "Sun raha hoon..." else "Tayyar hoon"
                messages.add(ChatMessage(fromUser = false, text = replyText))
                try {
                    speakReplyIfEnabled(replyText)
                } catch (_: CancellationException) {
                    return@launch
                } catch (_: Throwable) {
                }
            } else {
                val errText = "Jawab nahi mila. Internet ya API key check karke dobara bolo."
                messages.add(ChatMessage(fromUser = false, text = errText))
                statusText = if (continuousMode) "Sun raha hoon..." else "Tayyar hoon"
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
            statusText = "Mic ki ijazat zaroori hai."
            return@startFn
        }
        val available = try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Throwable) {
            false
        }
        if (!available) {
            listening = false
            statusText = "Is phone par speech recognition available nahi."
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
            statusText = "Sun raha hoon..."

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (getActiveRecognizer() !== sr) return
                    statusText = "Boliye, sun raha hoon..."
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    if (getActiveRecognizer() !== sr) return
                    statusText = "Samajh raha hoon..."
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
                        statusText = "Kuch samajh nahi aya."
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
            statusText = "Mic start nahi ho saka."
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
            statusText = "Mic ki ijazat zaroori hai."
            showToast("Mic ki ijazat zaroori hai.")
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        replyJob?.cancel()
        replyJob = scope.launch {
            loading = true
            statusText = "Document parh raha hoon..."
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
                        val msg = "File bohot bari hai. Meharbani karke 5 MB se chhoti file chunein."
                        statusText = "File size zyada hai"
                        messages.add(ChatMessage(fromUser = false, text = msg))
                        replyToSpeak = msg
                    }

                    bytes == null || bytes.isEmpty() -> {
                        val msg = "File parhi nahi ja saki. Dobara koshish karein."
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
                            val msg = "File process nahi ho saki. Dobara koshish karein."
                            statusText = "File error"
                            messages.add(ChatMessage(fromUser = false, text = msg))
                            replyToSpeak = msg
                        } else {
                            messages.add(ChatMessage(fromUser = true, text = "Document bheja ($mimeType)"))
                            val question = "Is document ya tasveer ka aasan aur mukhtasir khulasa Roman Urdu mein batao."
                            val summary = GeminiClient.askAboutFile(apiKey, mimeType, base64, question)
                            statusText = "Khulasa tayyar"
                            messages.add(ChatMessage(fromUser = false, text = summary))
                            replyToSpeak = summary
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                val msg = "File parhne mein masla aya. Dobara koshish karein."
                statusText = "File masla"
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
                statusText = "Permission request nahi khul saki."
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
            showToast("App Info nahi khul saka.")
        }
    }

    fun openAccessibilitySettings() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            showToast("Accessibility settings nahi khul sakin.")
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
                showToast("Pehle floating bubble permission on karein.")
            } else if (OverlayService.isRunning) {
                OverlayService.stop(context)
                bubbleOn = false
                statusText = "Floating bubble band"
            } else {
                OverlayService.start(context)
                bubbleOn = true
                statusText = "Floating bubble chalu"
            }
        } catch (_: Throwable) {
            bubbleOn = OverlayService.isRunning
            showToast("Bubble toggle nahi ho saka.")
        }
    }

    LaunchedEffect(startListeningTrigger) {
        if (startListeningTrigger) {
            onConsumeStartListening()
            if (hasRecordAudioPermission(context)) {
                retryCount = 0
                startListeningHolder[0].invoke()
            } else {
                statusText = "Mic ki ijazat zaroori hai."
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
                modifier = Modifier.size(260.dp)
            )
        }

        // Feature Cards
        FeatureCards(
            onMobile = {
                if (listening) {
                    stopListeningInternal()
                    statusText = "Ruk gaya"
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
                    val msg = "Accessibility pehle se chalu hai."
                    statusText = msg
                    addAssistantMessage(msg, speak = false)
                }
            },
            onDocument = {
                try {
                    documentLauncher.launch(arrayOf("application/pdf", "image/*"))
                } catch (_: Throwable) {
                    showToast("File picker nahi khul saka.")
                }
            },
            onStudy = {
                studyTopic = ""
                showStudyDialog = true
            }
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
                Text(text = "Lagatar mode", color = Color.White, fontSize = 13.sp)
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
                Text(text = "Awaz", color = Color.White, fontSize = 13.sp)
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
                            statusText = "Ruk gaya"
                        } else {
                            requestOrStartListening()
                        }
                    },
                color = if (listening) VioletGlow else CyanGlow,
                shape = CircleShape
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (listening) "Ruko" else "Mic",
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
                        text = "Paigham likhein...",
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
                Text(text = "Bhejo", fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
        SettingsDialog(
            initialKey = apiKey,
            voice = voiceName,
            bubbleOn = bubbleOn,
            onDismiss = { showSettings = false },
            onSave = { newKey, newVoice ->
                val trimmedKey = newKey.trim()
                val trimmedVoice = newVoice.trim().ifEmpty { DEFAULT_VOICE }
                try {
                    SecureKeyStore.saveKey(context, trimmedKey)
                    apiKey = trimmedKey
                } catch (_: Throwable) {
                }
                try {
                    voiceEngine?.setVoice(trimmedVoice)
                    voiceName = trimmedVoice
                } catch (_: Throwable) {
                }
                showSettings = false
                statusText = "Settings mehfooz ho gayin."
                showToast("Settings mehfooz ho gayin.")
            },
            onAccessibility = {
                showSettings = false
                if (!isAccessibilityEnabled(context)) {
                    showAccessibilityGuide = true
                } else {
                    showToast("Accessibility pehle se chalu hai.")
                }
            },
            onBubbleToggle = {
                handleBubbleToggle()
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
                                text = "Maslan: Photosynthesis, Pakistan History...",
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
                            showToast("Topic likhein.")
                            return@Button
                        }
                        showStudyDialog = false
                        replyJob?.cancel()
                        replyJob = scope.launch {
                            loading = true
                            statusText = "Flashcards bana raha hoon..."
                            var errorToSpeak = ""
                            try {
                                val cards = GeminiClient.makeFlashcards(apiKey, topic)
                                if (cards.isNotEmpty()) {
                                    statusText = "${cards.size} flashcards tayyar hain"
                                    flashcards = cards
                                } else {
                                    val msg = "Flashcards nahi ban sake. API key ya topic check karein."
                                    statusText = "Flashcards masla"
                                    messages.add(ChatMessage(fromUser = false, text = msg))
                                    errorToSpeak = msg
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Throwable) {
                                val msg = "Flashcards banane mein masla aya."
                                statusText = "Flashcards masla"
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
                    Text(text = "Banao", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStudyDialog = false }) {
                    Text(text = "Band karo", color = CyanGlow)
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
