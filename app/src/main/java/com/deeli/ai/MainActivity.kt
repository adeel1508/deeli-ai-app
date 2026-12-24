package com.deeli.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

data class ChatMessage(
    val fromUser: Boolean,
    val text: String
)

private val DeeliDarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF0F172A),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF0F172A),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Color(0xFFF87171),
    onError = Color(0xFF0F172A)
)

class MainActivity : ComponentActivity() {

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                setupTtsVoice()
                ttsReady = true
            }
        }

        setContent {
            MaterialTheme(colorScheme = DeeliDarkColors) {
                DeeliChatScreen(
                    onSpeak = { text -> speakText(text) },
                    onStopSpeaking = { stopSpeaking() }
                )
            }
        }
    }

    private fun setupTtsVoice() {
        val engine = tts ?: return
        val urduLocale = Locale("ur", "PK")
        val englishLocale = Locale("en", "US")
        val urduResult = engine.setLanguage(urduLocale)
        val activeLocale = if (
            urduResult == TextToSpeech.LANG_MISSING_DATA ||
            urduResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.setLanguage(englishLocale)
            englishLocale
        } else {
            urduLocale
        }

        val voices = try {
            engine.voices
        } catch (e: Exception) {
            null
        }
        if (voices != null) {
            val maleVoice = voices.firstOrNull { voice ->
                val lowerName = voice.name.lowercase(Locale.ROOT)
                voice.locale?.language == activeLocale.language &&
                    lowerName.contains("male") &&
                    !lowerName.contains("female")
            }
            if (maleVoice != null) {
                try {
                    engine.voice = maleVoice
                } catch (e: Exception) {
                    // Default voice remains active if selecting voice fails
                }
            }
        }

        engine.setPitch(0.85f)
        engine.setSpeechRate(1.0f)
    }

    private fun speakText(text: String) {
        if (!ttsReady) return
        val cleaned = text
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .trim()
        if (cleaned.isEmpty()) return
        tts?.speak(
            cleaned,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "deeli_${System.currentTimeMillis()}"
        )
    }

    private fun stopSpeaking() {
        tts?.stop()
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeeliChatScreen(
    onSpeak: (String) -> Unit,
    onStopSpeaking: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                fromUser = false,
                text = "Assalam-o-Alaikum! Main Deeli AI hoon. Mujh se kuch bhi poochein ya Mic daba kar bol kar sawal karein."
            )
        )
    }

    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(!SecureKeyStore.hasKey(context)) }
    var apiKeyInput by remember { mutableStateOf(SecureKeyStore.getKey(context).orEmpty()) }
    var keyErrorText by remember { mutableStateOf<String?>(null) }

    val recognizerRef = remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || isLoading) return

        inputText = ""
        messages.add(ChatMessage(fromUser = true, text = text))

        val apiKey = SecureKeyStore.getKey(context)?.trim()
        if (apiKey.isNullOrEmpty()) {
            val reply = "API key mojood nahi hai. Meharbani karke Settings mein apni Gemini API key darj karein."
            messages.add(ChatMessage(fromUser = false, text = reply))
            if (!isMuted) {
                onSpeak(reply)
            }
            apiKeyInput = ""
            keyErrorText = null
            showSettingsDialog = true
            return
        }

        // Gemini ko history user se shuru aur bari bari (user/model) chahiye;
        // lagatar aik hi role wale messages merge kar do (maslan error wale jawab)
        val history = mutableListOf<Pair<String, String>>()
        for (msg in messages.dropLast(1).dropWhile { !it.fromUser }) {
            val role = if (msg.fromUser) "user" else "model"
            val last = history.lastOrNull()
            if (last != null && last.first == role) {
                history[history.lastIndex] = role to (last.second + "\n" + msg.text)
            } else {
                history.add(role to msg.text)
            }
        }

        isLoading = true
        scope.launch {
            val reply = GeminiClient.ask(apiKey, history, text)
            messages.add(ChatMessage(fromUser = false, text = reply))
            isLoading = false
            if (!isMuted) {
                onSpeak(reply)
            }
        }
    }

    val latestOnSend by rememberUpdatedState<(String) -> Unit> { text ->
        sendMessage(text)
    }
    val latestOnSpeechError by rememberUpdatedState<(String) -> Unit> { msg ->
        messages.add(ChatMessage(fromUser = false, text = msg))
    }

    val recognitionListener = remember {
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Awaz samajh nahi aayi. Dobara bolein."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Kuch sunai nahi diya. Dobara koshish karein."
                    SpeechRecognizer.ERROR_AUDIO -> "Mic mein masla aaya. Dobara koshish karein."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic ki ijazat nahi hai."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Internet masla hai. Connection check karein."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mic masroof hai. Ek lamha ruk kar try karein."
                    else -> "Awaz sunne mein masla aaya. Dobara koshish karein."
                }
                latestOnSpeechError(msg)
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val recognized = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (recognized.isNotEmpty()) {
                    inputText = recognized
                    latestOnSend(recognized)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    inputText = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    fun beginRecognition() {
        onStopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            messages.add(
                ChatMessage(
                    fromUser = false,
                    text = "Is phone mein voice recognition dastiyab nahi hai."
                )
            )
            return
        }
        val recognizer = recognizerRef.value ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            it.setRecognitionListener(recognitionListener)
            recognizerRef.value = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            isListening = true
            recognizer.startListening(intent)
        } catch (e: Exception) {
            isListening = false
            messages.add(
                ChatMessage(
                    fromUser = false,
                    text = "Mic shuru karne mein masla aaya. Dobara koshish karein."
                )
            )
        }
    }

    fun stopRecognition() {
        isListening = false
        try {
            recognizerRef.value?.stopListening()
        } catch (e: Exception) {
            // Ignore if recognizer is already stopped
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginRecognition()
        } else {
            messages.add(
                ChatMessage(
                    fromUser = false,
                    text = "Mic ki ijazat nahi mili. Bol kar sawal karne ke liye audio permission dein."
                )
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                recognizerRef.value?.cancel()
                recognizerRef.value?.destroy()
            } catch (e: Exception) {
                // Ignore cleanup exceptions
            }
            recognizerRef.value = null
        }
    }

    LaunchedEffect(messages.size, isLoading) {
        val total = messages.size + if (isLoading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Deeli AI",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    TextButton(
                        onClick = {
                            isMuted = !isMuted
                            if (isMuted) {
                                onStopSpeaking()
                            }
                        }
                    ) {
                        Text(
                            text = if (isMuted) "Awaz: Off" else "Awaz: On",
                            color = if (isMuted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    TextButton(
                        onClick = {
                            apiKeyInput = SecureKeyStore.getKey(context).orEmpty()
                            keyErrorText = null
                            showSettingsDialog = true
                        }
                    ) {
                        Text(
                            text = "Settings",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { message ->
                    MessageBubble(message = message)
                }
                if (isLoading) {
                    item {
                        LoadingBubble()
                    }
                }
            }

            if (isListening) {
                Text(
                    text = "Sun raha hoon... ab bolein",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (isListening) {
                                stopRecognition()
                            } else {
                                val hasPermission = context.checkSelfPermission(
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPermission) {
                                    beginRecognition()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (isListening) {
                                MaterialTheme.colorScheme.onError
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    ) {
                        Text(
                            text = if (isListening) "Roko" else "Mic",
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                text = "Yahan likho ya mic dabao...",
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = { sendMessage(inputText) }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            cursorColor = MaterialTheme.colorScheme.primary
                        )
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Button(
                        onClick = { sendMessage(inputText) },
                        enabled = !isLoading && inputText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Bhejo",
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Settings - API Key",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Deeli AI istemal karne ke liye apni muft Gemini API key Google AI Studio se haasil karke yahan paste karein. Aapki key aapke phone mein encrypted aur mehfooz rehti hai.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            keyErrorText = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Gemini API key paste karein...") },
                        visualTransformation = PasswordVisualTransformation(),
                        isError = keyErrorText != null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            cursorColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    if (keyErrorText != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = keyErrorText.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = apiKeyInput.trim()
                        if (trimmed.isEmpty()) {
                            keyErrorText = "Meharbani karke API key darj karein."
                        } else {
                            SecureKeyStore.saveKey(context, trimmed)
                            showSettingsDialog = false
                            keyErrorText = null
                            messages.add(
                                ChatMessage(
                                    fromUser = false,
                                    text = "API key mehfooz ho gayi hai. Ab aap baat shuru kar sakte hain."
                                )
                            )
                        }
                    }
                ) {
                    Text("Mehfooz karo")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSettingsDialog = false }
                ) {
                    Text(
                        text = "Band karo",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.fromUser
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            color = if (isUser) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            contentColor = if (isUser) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                text = message.text,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun LoadingBubble() {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = 4.dp,
                bottomEnd = 16.dp
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Soch raha hoon...",
                    fontSize = 14.sp
                )
            }
        }
    }
}
