package com.deeli.ai

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import java.util.Locale

object CommandEngine {

    data class Result(
        val handled: Boolean,
        val reply: String,
        val needsAgent: Boolean = false,
        val agentGoal: String = ""
    )

    private val APP_ALIASES: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("whatsapp", "whats app", "whatsap", "watsapp", "wp", "wa", "واٹس ایپ", "وٹس ایپ", "واٹسپ", "واٹس اپ", "com.whatsapp", "com.whatsapp.w4b"),
        "youtube" to listOf("youtube", "you tube", "yt", "یوٹیوب", "یو ٹیوب", "com.google.android.youtube"),
        "chrome" to listOf("chrome", "browser", "کروم", "com.android.chrome"),
        "camera" to listOf("camera", "کیمرہ", "com.android.camera", "com.google.android.GoogleCamera"),
        "gallery" to listOf("gallery", "photos", "pictures", "گیلری", "فوٹو", "com.google.android.apps.photos", "com.sec.android.gallery3d", "com.miui.gallery"),
        "settings" to listOf("settings", "setting", "سیٹنگ", "سیٹنگز", "com.android.settings"),
        "phone" to listOf("phone", "dialer", "فون", "ڈائلر", "com.google.android.dialer", "com.samsung.android.dialer", "com.android.dialer"),
        "messages" to listOf("messages", "message", "sms", "messaging", "میسج", "پیغام", "com.google.android.apps.messaging", "com.samsung.android.messaging"),
        "facebook" to listOf("facebook", "face book", "fb", "فیس بک", "فیس بوک", "com.facebook.katana", "com.facebook.lite"),
        "instagram" to listOf("instagram", "insta", "ig", "انسٹاگرام", "انسٹا گرام", "انسٹا", "com.instagram.android"),
        "tiktok" to listOf("tiktok", "tik tok", "tiktak", "ٹک ٹاک", "ٹکٹاک", "ٹک ٹک", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "maps" to listOf("maps", "google maps", "map", "نقشہ", "میپس", "com.google.android.apps.maps"),
        "gmail" to listOf("gmail", "email", "mail", "جی میل", "ای میل", "com.google.android.gm"),
        "clock" to listOf("clock", "alarm", "گھڑی", "الارم", "com.google.android.deskclock", "com.sec.android.app.clockpackage"),
        "calculator" to listOf("calculator", "calc", "کیلکولیٹر", "com.google.android.calculator", "com.sec.android.app.popupcalculator"),
        "play store" to listOf("play store", "playstore", "play", "store", "پلے سٹور", "پلے اسٹور", "com.android.vending")
    )


    private val URDU_TO_ROMAN: Map<String, String> = mapOf(
        "واٹس ایپ" to "whatsapp", "یوٹیوب" to "youtube", "فیس بک" to "facebook",
        "انسٹاگرام" to "instagram", "ٹک ٹاک" to "tiktok", "وائی فائی" to "wifi",
        "اوپن" to "open", "کھولو" to "kholo", "کھول" to "khol", "چلاؤ" to "chalao",
        "کرو" to "karo", "کر" to "kar", "سکتے" to "sakte", "ہو" to "ho",
        "کال" to "call", "ٹارچ" to "torch", "بند" to "band", "آن" to "on",
        "آف" to "off", "آواز" to "awaz", "بڑھاؤ" to "barhao", "کم" to "kam",
        "روشنی" to "roshni", "الارم" to "alarm", "ٹائمر" to "timer",
        "تصویر" to "tasveer", "کیمرہ" to "camera", "پیغام" to "message",
        "بھیجو" to "bhejo", "واپس" to "wapas", "سکرین" to "screen",
        "پڑھو" to "parho", "بس" to "bas", "رکو" to "ruko", "سیٹنگ" to "settings",
        "کروم" to "chrome", "گیلری" to "gallery", "بلوٹوتھ" to "bluetooth",
        "منٹ" to "minute", "گھنٹے" to "ghante", "بجے" to "baje", "صبح" to "subah",
        "شام" to "shaam", "رات" to "raat", "فل" to "full", "کو" to "ko",
        "کے" to "ke", "ہے" to "hai", "نہیں" to "nahi", "کیا" to "kya",
        "مجھے" to "mujhe", "ذرا" to "zara", "میسج" to "message", "فون" to "phone", "دو" to "do", "دے" to "de", "دیں" to "dein",
        "کھول دو" to "khol do", "اوپن کر دو" to "open kar do", "چلا دو" to "chala do",
        "گوگل" to "google", "پلے" to "play", "اسٹور" to "store", "سٹور" to "store",
        "تم" to "tum", "کیا کیا" to "kya kya", "علاوہ" to "ilawa", "اس" to "is",
        // Devanagari — Vosk Hindi offline model yehi script deta hai
        "व्हाट्सएप" to "whatsapp", "वाट्सएप" to "whatsapp", "वॉट्सएप" to "whatsapp",
        "यूट्यूब" to "youtube", "टिकटॉक" to "tiktok", "फेसबुक" to "facebook",
        "इंस्टाग्राम" to "instagram", "क्रोम" to "chrome", "कैमरा" to "camera",
        "गैलरी" to "gallery", "सेटिंग" to "settings", "फोन" to "phone",
        "खोलो" to "kholo", "खोल" to "khol", "चलाओ" to "chalao", "चला" to "chala",
        "करो" to "karo", "कर" to "kar", "दो" to "do", "बंद" to "band",
        "चालू" to "on", "ऑन" to "on", "ऑफ" to "off", "टॉर्च" to "torch",
        "आवाज़" to "awaz", "आवाज" to "awaz", "बढ़ाओ" to "barhao", "कम" to "kam",
        "रोशनी" to "roshni", "अलार्म" to "alarm", "टाइमर" to "timer",
        "कॉल" to "call", "मैसेज" to "message", "संदेश" to "message", "भेजो" to "bhejo",
        "फोटो" to "photo", "तस्वीर" to "tasveer", "बैटरी" to "battery",
        "समय" to "time", "टाइम" to "time", "तारीख" to "date", "दिन" to "din",
        "गाना" to "gana", "म्यूजिक" to "music", "क्या" to "kya", "है" to "hai",
        "कितना" to "kitna", "कितनी" to "kitni", "बजे" to "baje", "मिनट" to "minute",
        "घंटे" to "ghante", "सुबह" to "subah", "शाम" to "shaam", "रात" to "raat",
        "हे" to "hey", "डेली" to "deeli", "दीली" to "deeli", "बस" to "bas",
        "रुको" to "ruko", "याद" to "yaad", "रखो" to "rakho", "नाम" to "naam",
        "तुम्हारा" to "tumhara", "मेरा" to "mera", "कौन" to "kaun", "हो" to "ho",
        "पूरी" to "full", "फुल" to "full", "धीरे" to "slow", "तेज़" to "tez",
        "एक" to "1", "तीन" to "3", "चार" to "4", "पांच" to "5",
        "छह" to "6", "सात" to "7", "आठ" to "8", "नौ" to "9", "दस" to "10",
        // Aam jumle display ke liye (bubble me Roman Urdu)
        "हर" to "har", "वाले" to "wale", "वाला" to "wala", "वाली" to "wali",
        "तुम" to "tum", "तुमको" to "tumko", "आपको" to "aapko", "मुझे" to "mujhe",
        "मेरे" to "mere", "मेरी" to "meri", "के" to "ke", "की" to "ki", "का" to "ka",
        "में" to "me", "से" to "se", "पर" to "par", "और" to "aur", "नहीं" to "nahi",
        "कैसे" to "kaise", "कब" to "kab", "कहाँ" to "kahan", "कहां" to "kahan",
        "क्यों" to "kyun", "अच्छा" to "achha", "ठीक" to "theek", "हेलो" to "hello",
        "सलाम" to "salam", "शुक्रिया" to "shukriya", "बताओ" to "batao",
        "सकता" to "sakta", "सकते" to "sakte", "चाहिए" to "chahiye",
        "अभी" to "abhi", "आज" to "aaj", "कल" to "kal", "वक्त" to "waqt",
        "आप" to "aap", "मैं" to "main", "यह" to "yeh", "वह" to "woh",
        "कुछ" to "kuch", "सब" to "sab", "बहुत" to "bohat", "ज़रा" to "zara",
        "जरा" to "zara", "फिर" to "phir", "भी" to "bhi", "तो" to "to",
        "हूँ" to "hoon", "हूं" to "hoon", "था" to "tha", "थी" to "thi",
        "रहा" to "raha", "रही" to "rahi", "गया" to "gaya", "आया" to "aaya"
    )

    // Urdu script (STT aksar Nastaliq me likhta hai) ko Roman me badlo
    // taake neeche wala Roman parser har command samajh sake.
    fun normalizeCommand(raw: String): String {
        var result = raw
        for ((urdu, roman) in URDU_TO_ROMAN.entries.sortedByDescending { it.key.length }) {
            // Sirf poora lafz badlo, kisi bare lafz ke andar ka hissa nahi
            // (maslan "کالج" me "کال" ko call nahi banana).
            result = result.replace(
                Regex("(?<![\u0600-\u06FF\u0900-\u097F])" + Regex.escape(urdu) + "(?![\u0600-\u06FF\u0900-\u097F])"),
                roman
            )
        }
        val digits = mapOf(
            '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
            '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9'
        )
        val devDigits = mapOf(
            '०' to '0', '१' to '1', '२' to '2', '३' to '3', '४' to '4',
            '५' to '5', '६' to '6', '७' to '7', '८' to '8', '९' to '9'
        )
        result = result.map { digits[it] ?: devDigits[it] ?: it }.joinToString("")
        return result.lowercase(Locale.ROOT).trim()
    }

    // Bubble display: offline (Vosk Hindi) transcript Devanagari me aata hai,
    // Adeel ko Hindi nahi aati — screen par hamesha Roman Urdu dikhao.
    // Command processing asal text par hi rehti hai, ye sirf display hai.
    fun displayRoman(raw: String): String {
        if (raw.none { it.code in 0x0900..0x097F }) return raw
        var result = raw
        val devKeys = URDU_TO_ROMAN.keys
            .filter { key -> key.any { it.code in 0x0900..0x097F } }
            .sortedByDescending { it.length }
        for (key in devKeys) {
            val replacement = URDU_TO_ROMAN[key] ?: continue
            result = result.replace(
                Regex("(?<![\u0600-\u06FF\u0900-\u097F])" + Regex.escape(key) + "(?![\u0600-\u06FF\u0900-\u097F])"),
                replacement
            )
        }
        // Baqi Devanagari alfaaz generic transliteration se Roman me
        val sb = StringBuilder()
        var i = 0
        while (i < result.length) {
            if (result[i].code in 0x0900..0x097F) {
                val start = i
                while (i < result.length && result[i].code in 0x0900..0x097F) i++
                sb.append(transliterateDevanagariWord(result.substring(start, i)))
            } else {
                sb.append(result[i]); i++
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun transliterateDevanagariWord(word: String): String {
        val consonants = mapOf(
            'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
            'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
            'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
            'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
            'प' to "p", 'फ' to "f", 'ब' to "b", 'भ' to "bh", 'म' to "m",
            'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "w", 'श' to "sh",
            'ष' to "sh", 'स' to "s", 'ह' to "h"
        )
        val nukta = mapOf(
            'क' to "q", 'ख' to "kh", 'ग' to "gh", 'ज' to "z",
            'ड' to "r", 'ढ' to "rh", 'फ' to "f"
        )
        val matras = mapOf(
            'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
            'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ृ' to "ri"
        )
        val vowels = mapOf(
            'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u",
            'ऊ' to "oo", 'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au"
        )
        val syllables = word.count { it in consonants || it in vowels }
        val sb = StringBuilder()
        var i = 0
        while (i < word.length) {
            val c = word[i]
            when {
                c.code in 0x0966..0x096F -> { sb.append(c.code - 0x0966); i++ }
                c == '्' || c == '़' -> i++ // halant/nukta: pehle handle ho chuka
                c == 'ं' || c == 'ँ' -> { sb.append("n"); i++ }
                c == 'ः' -> { sb.append("h"); i++ }
                c in matras -> { sb.append(matras[c]); i++ }
                c in vowels -> { sb.append(vowels[c]); i++ }
                c in consonants -> {
                    val hasNukta = i + 1 < word.length && word[i + 1] == '़'
                    sb.append(if (hasNukta) nukta[c] ?: consonants[c] else consonants[c])
                    val nextIdx = if (hasNukta) i + 2 else i + 1
                    val next = word.getOrNull(nextIdx)
                    // Inherent 'a': matra/halant se pehle nahi; lafz ke aakhir
                    // me bhi nahi agar lafz aik se zyada syllable ka hai
                    // (नाम -> naam, हर -> har).
                    if (next != null && next != '्' && next !in matras) sb.append("a")
                    else if (next == null && syllables <= 1) sb.append("a")
                    i = nextIdx
                }
                else -> i++ // ajnabi nishan, chor do
            }
        }
        return sb.toString()
    }

    fun tryLocalCommand(context: Context, rawText: String): Result {
        return try {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return Result(false, "")
            val text = normalizeCommand(trimmed)

            // 12. Screen read
            if (containsAny(
                    text,
                    "screen parho", "screen parh", "screen read", "read screen",
                    "screen par kya hai", "screen batao", "kya likha hai", "سکرین پڑھو"
                )
            ) {
                return handleReadScreen()
            }

            // 4. Agent commands (WhatsApp message, form fill, order, click on screen)
            if (isAgentCommand(text)) {
                return handleAgentCommand(trimmed)
            }

            // 11. Global navigation (home / back / recents)
            handleNavigation(text)?.let { return it }

            // 6. Torch / Flashlight
            if (containsAny(text, "torch", "flashlight", "flash light", "light on", "light off", "ٹارچ")) {
                return handleTorch(context, text)
            }

            // 8. Brightness
            if (containsAny(text, "brightness", "roshni", "روشنی")) {
                return handleBrightness(context, text)
            }

            // 7a. Awaz ki shikayat volume sawal nahi hai — wajah batao,
            // ye jawab bolna hi awaz ki dobara koshish hai.
            if (containsAny(text, "awaz", "awaaz", "voice", "آواز") &&
                containsAny(
                    text, "nahi aa", "ni aa", "nahi aati", "ni aati", "nahi aaya",
                    "band hai", "sunai nahi", "sunai ni", "no voice", "voice nahi",
                    "awaz kahan", "bol nahi", "bol ni"
                )
            ) {
                return Result(
                    true,
                    "Maazrat, awaz banane wala server limit par tha is liye awaz nahi aayi. " +
                        "Main dobara koshish kar raha hoon, ab awaz aani chahiye."
                )
            }

            // 7. Volume
            if (containsAny(text, "volume", "awaz", "awaaz", "sound", "آواز", "mute", "unmute")) {
                return handleVolume(context, text)
            }

            // 5. Alarm / Timer
            if (containsAny(text, "timer", "ٹائمر")) {
                return handleTimer(context, text)
            }
            if (containsAny(text, "alarm", "الارم")) {
                return handleAlarm(context, text)
            }

            // 10. Wi-Fi / Bluetooth settings
            if (containsAny(text, "wifi", "wi-fi", "wai fi", "وائی فائی")) {
                return openSettingsIntent(context, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi settings khol di hain.")
            }
            if (containsAny(text, "bluetooth", "blue tooth", "بلوٹوتھ")) {
                return openSettingsIntent(context, Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth settings khol di hain.")
            }

            // 9. Photo / Camera capture (unless explicitly opening camera app)
            val wantsOpenWord = containsAny(text, "kholo", "khol do", "khol", "open", "chalao", "chala do") ||
                (containsAny(text, "sakte ho", "kar sakte") && APP_ALIASES.keys.any { text.contains(it) } &&
                    !containsAny(text, "batao", "bare me", "kya hai", "maloomat"))
            if (containsAny(text, "photo", "tasveer", "tasvir", "selfie", "picture", "تصویر") ||
                (containsAny(text, "camera", "کیمرہ") && !wantsOpenWord)
            ) {
                return handleTakePhoto(context)
            }

            // 3. SMS
            if (containsAny(text, "sms", "text bhejo", "message bhejo", "msg bhejo", "send message", "send sms", "پیغام")) {
                return handleSms(context, trimmed, text)
            }

            // 2. Call
            if (containsAny(text, "call", "phone karo", "dial", "کال")) {
                return handleCall(context, trimmed, text)
            }

            // 13. Battery / time / date — baghair network foran jawab
            if (containsAny(text, "battery")) {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
                val pct = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                return Result(true, if (pct in 0..100) "Battery $pct percent hai." else "Battery maloom nahi ho saki.")
            }
            if (containsAny(text, "time kya", "kitna time", "kitne baje", "what time", "waqt kya", "time batao")) {
                val now = java.util.Calendar.getInstance()
                var h = now.get(java.util.Calendar.HOUR)
                if (h == 0) h = 12
                val min = now.get(java.util.Calendar.MINUTE)
                val ampm = if (now.get(java.util.Calendar.AM_PM) == java.util.Calendar.AM) "subah" else "shaam"
                return Result(true, "Abhi $h baj kar $min minute hain, $ampm ka waqt hai.")
            }
            if (containsAny(text, "date kya", "aaj ki date", "tareekh", "what date", "date batao", "aaj konsa din", "konsa din hai")) {
                val fmt = java.text.SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH)
                return Result(true, "Aaj ${fmt.format(java.util.Date())} hai.")
            }
            // 14. Music play/pause/next
            if (containsAny(text, "gana chalao", "music chalao", "play music", "gana bajao", "music play")) {
                return handleMusicKey(context, android.view.KeyEvent.KEYCODE_MEDIA_PLAY, "Music chala diya hai.")
            }
            if (containsAny(text, "gana band", "music band", "pause music", "gana roko", "music pause")) {
                return handleMusicKey(context, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE, "Music rok diya hai.")
            }
            if (containsAny(text, "agla gana", "next song", "next gana")) {
                return handleMusicKey(context, android.view.KeyEvent.KEYCODE_MEDIA_NEXT, "Agla gana laga diya hai.")
            }

            // 1. Open App
            if (wantsOpenWord || containsAny(text, "launch", "start app")) {
                return handleOpenApp(context, trimmed, text)
            }

            Result(false, "")
        } catch (_: Throwable) {
            Result(false, "")
        }
    }

    private fun isAgentCommand(text: String): Boolean {
        val hasWhatsapp = containsAny(text, "whatsapp", "whats app", "واٹس ایپ")
        val hasMessageAction = containsAny(
            text, "message", "msg", "bhejo", "send", "likho", "reply", "chat", "type", "پیغام", "بھیجو"
        )
        if (hasWhatsapp && hasMessageAction) return true
        return containsAny(
            text,
            "form bhar", "form fill", "fill form", "order kar", "order karo",
            "order place", "place order", "screen par click", "click kar", "click karo",
            "button dabao", "tap kar", "tap karo"
        )
    }

    private fun handleAgentCommand(rawText: String): Result {
        return try {
            if (DeeliAccessibilityService.isRunning()) {
                Result(
                    handled = true,
                    reply = "Theek hai, main yeh kaam kar raha hoon.",
                    needsAgent = true,
                    agentGoal = rawText
                )
            } else {
                Result(
                    handled = true,
                    reply = "Pehle Settings mein Deeli Accessibility Service enable karein."
                )
            }
        } catch (_: Throwable) {
            Result(handled = true, reply = "Pehle Settings mein Deeli Accessibility Service enable karein.")
        }
    }

    private fun handleReadScreen(): Result {
        return try {
            val service = DeeliAccessibilityService.instance
            if (!DeeliAccessibilityService.isRunning() || service == null) {
                return Result(true, "Screen parhne ke liye Settings mein Accessibility Service on karein.")
            }
            val dumped: String? = service.dumpScreen()
            val cleaned = dumped.orEmpty().trim().take(600)
            if (cleaned.isEmpty()) {
                Result(true, "Screen par koi text nahi mila.")
            } else {
                Result(true, cleaned)
            }
        } catch (_: Throwable) {
            Result(true, "Screen parhne mein masla aya.")
        }
    }

    private fun handleNavigation(text: String): Result? {
        val action: Int
        val reply: String
        when {
            containsAny(text, "recent apps", "recents", "recent", "ریسنٹ") -> {
                action = AccessibilityService.GLOBAL_ACTION_RECENTS
                reply = "Recent apps khol di hain."
            }
            containsAny(text, "back", "piche jao", "peeche jao", "wapis jao", "wapas jao", "wapis", "wapas", "واپس") -> {
                action = AccessibilityService.GLOBAL_ACTION_BACK
                reply = "Wapis chala gaya."
            }
            containsAny(text, "home screen", "go home", "home jao", "home") &&
                !containsAny(text, "open", "kholo", "setting", "whatsapp") -> {
                action = AccessibilityService.GLOBAL_ACTION_HOME
                reply = "Home screen par aa gaya."
            }
            else -> return null
        }

        return try {
            val service = DeeliAccessibilityService.instance
            if (!DeeliAccessibilityService.isRunning() || service == null) {
                Result(true, "Is command ke liye Settings mein Accessibility Service on karein.")
            } else {
                val ok = service.performGlobalAction(action)
                if (ok) Result(true, reply) else Result(true, "Yeh action abhi nahi ho saka.")
            }
        } catch (_: Throwable) {
            Result(true, "Is command ke liye Settings mein Accessibility Service on karein.")
        }
    }

    private fun handleOpenApp(context: Context, rawText: String, lowerText: String): Result {
        // Garbar STT me bhi pehle poore jumle me mashhoor app ka naam dhoondo.
        val known = findKnownApp(lowerText)
        val query = known ?: extractAppQuery(lowerText)
        if (query.isEmpty()) return Result(false, "")

        return try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            // Expand aliases for query
            val searchTerms = mutableSetOf(query)
            val targetPackages = mutableSetOf<String>()
            for ((canonical, aliases) in APP_ALIASES) {
                val matchesCanonical = query.contains(canonical) || canonical.contains(query) ||
                    aliases.any { !it.contains('.') && (query == it || query.contains(it)) }
                if (matchesCanonical) {
                    searchTerms.add(canonical)
                    for (alias in aliases) {
                        if (alias.contains('.')) {
                            targetPackages.add(alias.lowercase(Locale.ROOT))
                        } else {
                            searchTerms.add(alias.lowercase(Locale.ROOT))
                        }
                    }
                }
            }

            // First try direct package name match
            var matchedPackage: String? = null
            for (pkg in targetPackages) {
                if (apps.any { it.activityInfo.packageName.equals(pkg, ignoreCase = true) }) {
                    matchedPackage = apps.first {
                        it.activityInfo.packageName.equals(pkg, ignoreCase = true)
                    }.activityInfo.packageName
                    break
                }
            }

            // Exact label match
            if (matchedPackage == null) {
                for (info in apps) {
                    val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT).trim()
                    if (searchTerms.any { it == label }) {
                        matchedPackage = info.activityInfo.packageName
                        break
                    }
                }
            }

            // Partial label match
            if (matchedPackage == null) {
                for (info in apps) {
                    val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT).trim()
                    if (label.isNotEmpty() && searchTerms.any { term ->
                            term.length >= 2 && (label.contains(term) || term.contains(label))
                        }
                    ) {
                        matchedPackage = info.activityInfo.packageName
                        break
                    }
                }
            }

            // Special fallback for Settings
            if (matchedPackage == null && searchTerms.contains("settings")) {
                return openSettingsIntent(context, Settings.ACTION_SETTINGS, "Settings khol di hain.")
            }

            if (matchedPackage != null) {
                val launchIntent = pm.getLaunchIntentForPackage(matchedPackage)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    val appLabel = try {
                        pm.getApplicationLabel(pm.getApplicationInfo(matchedPackage, 0)).toString()
                    } catch (_: Throwable) {
                        query
                    }
                    // Facebook Lite ka label sirf "Lite" aata hai — asal naam
                    // bolo jo user ne manga tha, label tab jab wo poora ho.
                    val displayName = if (appLabel.length <= 4 ||
                        !appLabel.lowercase(Locale.ROOT).contains(query.lowercase(Locale.ROOT))
                    ) {
                        query.replaceFirstChar { it.uppercase(Locale.ROOT) }
                    } else {
                        appLabel
                    }
                    return Result(true, "$displayName khol raha hoon.")
                }
            }

            val suggestion = suggestApp(apps.map { it.loadLabel(pm).toString() }, query)
            if (suggestion != null) {
                Result(true, "Ye app nahi mili. Kya aap ka matlab $suggestion tha? Naam saaf bol kar dobara kahen, maslan WhatsApp kholo.")
            } else {
                Result(true, "App ka naam samajh nahi aaya. Saaf bol kar kahen, maslan WhatsApp kholo ya YouTube kholo.")
            }
        } catch (_: Throwable) {
            Result(true, "App kholne mein masla aya.")
        }
    }


    private fun findKnownApp(text: String): String? {
        var best: String? = null
        var bestLen = 0
        for ((canonical, aliases) in APP_ALIASES) {
            for (alias in aliases) {
                if (alias.contains('.') || alias.length < 3) continue
                if (text.contains(alias.lowercase(Locale.ROOT)) && alias.length > bestLen) {
                    best = canonical
                    bestLen = alias.length
                }
            }
            if (text.contains(canonical) && canonical.length > bestLen) {
                best = canonical
                bestLen = canonical.length
            }
        }
        return best
    }

    private fun suggestApp(labels: List<String>, query: String): String? {
        val q = query.lowercase(Locale.ROOT).replace(Regex("[^a-z]"), "")
        if (q.length < 3) return null
        var best: String? = null
        var bestScore = 0
        for (label in labels) {
            val l = label.lowercase(Locale.ROOT).replace(Regex("[^a-z]"), "")
            if (l.isEmpty()) continue
            var score = 0
            if (l.startsWith(q.take(3)) || q.startsWith(l.take(3))) score += 3
            val common = q.toSet().intersect(l.toSet()).size
            score += common
            if (score > bestScore) { bestScore = score; best = label }
        }
        return if (bestScore >= 5) best else null
    }

    private fun extractAppQuery(lowerText: String): String {
        var q = lowerText
        val stripPhrases = listOf(
            "khol do", "khol dein", "kholo", "khol", "chala do", "chalao",
            "open please", "open", "launch", "start app", "start", "کھولو",
            "please", "plz", "app", "ko", "zara", "bhai", "ji", "meray liye",
            "kar sakte ho", "sakte ho", "kar sakte", "kya tum", "kya", "tum", "mujhe", "hai", "kar", "karo", "do"
        )
        for (phrase in stripPhrases) {
            q = q.replace(Regex("""(^|\s)${Regex.escape(phrase)}(\s|$)"""), " ")
        }
        return q.trim().replace(Regex("\\s+"), " ")
    }

    private fun handleCall(context: Context, rawText: String, lowerText: String): Result {
        return try {
            var target = lowerText
            val stripWords = listOf(
                "ko call karo", "ko call kar do", "ko call lagao", "call karo", "call kar do",
                "call lagao", "ko phone karo", "phone karo", "make a call to", "call",
                "dial", "phone", "کال کرو", "کال ملاؤ", "کال", "ko", "please", "plz", "number"
            )
            for (word in stripWords) {
                target = target.replace(word, " ")
            }
            target = target.trim().replace(Regex("\\s+"), " ")

            val digitsOnly = rawText.replace(Regex("[^0-9+]"), "")
            val hasPhoneNumber = digitsOnly.count { it.isDigit() } >= 3

            val resolvedNumber: String? = if (hasPhoneNumber) {
                digitsOnly
            } else if (target.isNotEmpty()) {
                lookupContactNumber(context, target)
            } else {
                null
            }

            if (!resolvedNumber.isNullOrEmpty()) {
                val hasCallPerm = context.checkSelfPermission(Manifest.permission.CALL_PHONE) ==
                    PackageManager.PERMISSION_GRANTED
                val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
                val intent = Intent(action, Uri.parse("tel:$resolvedNumber")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                if (hasCallPerm) {
                    Result(true, "$resolvedNumber ko call mila raha hoon.")
                } else {
                    Result(true, "Dialer khol diya hai: $resolvedNumber")
                }
            } else {
                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                if (target.isNotEmpty()) {
                    Result(true, "$target ka number nahi mila, dialer khol diya hai.")
                } else {
                    Result(true, "Dialer khol diya hai.")
                }
            }
        } catch (_: Throwable) {
            Result(true, "Call karne mein masla aya.")
        }
    }

    private fun lookupContactNumber(context: Context, nameQuery: String): String? {
        return try {
            if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return null
            }
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (nameIdx < 0 || numIdx < 0) return null
                var partialMatch: String? = null
                while (cursor.moveToNext()) {
                    val displayName = cursor.getString(nameIdx)?.lowercase(Locale.ROOT)?.trim() ?: continue
                    val number = cursor.getString(numIdx)?.trim() ?: continue
                    if (displayName == nameQuery) {
                        return number
                    }
                    if (partialMatch == null && (displayName.contains(nameQuery) || nameQuery.contains(displayName))) {
                        partialMatch = number
                    }
                }
                partialMatch
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun handleSms(context: Context, rawText: String, lowerText: String): Result {
        return try {
            val numberMatch = Regex("""\+?\d[\d\s\-]{4,}\d""").find(rawText)
            val phone = numberMatch?.value?.replace(Regex("[^0-9+]"), "").orEmpty()

            val bodyRegex = Regex(
                """(?:sms bhejo ke|sms karo ke|message bhejo ke|msg bhejo ke|send sms|send message|sms bhejo|message bhejo|sms|پیغام بھیجو|پیغام)\s*(?:ke|that|:|-)?\s*(.+)""",
                RegexOption.IGNORE_CASE
            )
            var body = bodyRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (phone.isNotEmpty() && numberMatch != null) {
                body = body.replace(numberMatch.value, "").trim()
            }
            if (body.isEmpty() && lowerText.contains("ke ")) {
                body = rawText.substringAfter("ke ", "").trim()
            }

            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                if (body.isNotEmpty()) putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            if (body.isNotEmpty()) {
                Result(true, "SMS app khol di hai, message tayyar hai.")
            } else {
                Result(true, "SMS app khol di hai.")
            }
        } catch (_: Throwable) {
            Result(true, "SMS app kholne mein masla aya.")
        }
    }

    private fun handleAlarm(context: Context, text: String): Result {
        return try {
            val colonMatch = Regex("""\b(\d{1,2}):(\d{2})\b""").find(text)
            var hour: Int
            var minute: Int
            if (colonMatch != null) {
                hour = colonMatch.groupValues[1].toInt()
                minute = colonMatch.groupValues[2].toInt()
            } else {
                val bajeMatch = Regex("""\b(\d{1,2})\s*(?:baje|am|pm|subah|shaam|sham|raat|dopahar|بجے)?\b""").find(text)
                if (bajeMatch == null) {
                    val showIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(showIntent)
                    return Result(true, "Alarm app khol di hai.")
                }
                hour = bajeMatch.groupValues[1].toInt()
                minute = if (containsAny(text, "saade", "sarhe", "sadhe", "half")) 30 else 0
            }

            val isPm = containsAny(text, "pm", "shaam", "sham", "dopahar", "raat", "شام", "رات")
            val isAm = containsAny(text, "am", "subah", "fajr", "صبح")

            if (isPm && hour in 1..11) {
                hour += 12
            } else if (isAm && hour == 12) {
                hour = 0
            } else if (containsAny(text, "raat", "رات") && hour == 12) {
                hour = 0
            }

            hour = hour.coerceIn(0, 23)
            minute = minute.coerceIn(0, 59)

            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                putExtra(AlarmClock.EXTRA_MESSAGE, "Deeli Alarm")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val minFormatted = minute.toString().padStart(2, '0')
            Result(true, "$hour:$minFormatted ka alarm laga diya hai.")
        } catch (_: Throwable) {
            Result(true, "Alarm set karne mein masla aya.")
        }
    }

    private fun handleTimer(context: Context, text: String): Result {
        return try {
            var totalSeconds = 0
            val hourMatch = Regex("""(\d+)\s*(?:hour|hours|hr|hrs|ghanta|ghante|گھنٹے|گھنٹہ)""").find(text)
            val minMatch = Regex("""(\d+)\s*(?:minute|minutes|min|mins|منٹ)""").find(text)
            val secMatch = Regex("""(\d+)\s*(?:second|seconds|sec|secs|سیکنڈ)""").find(text)

            if (hourMatch != null) totalSeconds += hourMatch.groupValues[1].toInt() * 3600
            if (minMatch != null) totalSeconds += minMatch.groupValues[1].toInt() * 60
            if (secMatch != null) totalSeconds += secMatch.groupValues[1].toInt()

            if (totalSeconds <= 0) {
                val anyNum = Regex("""(\d+)""").find(text)
                if (anyNum != null) {
                    totalSeconds = anyNum.groupValues[1].toInt() * 60
                }
            }

            if (totalSeconds <= 0) {
                return Result(true, "Timer ka waqt batayein, maslan 5 minute timer.")
            }

            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, totalSeconds)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                putExtra(AlarmClock.EXTRA_MESSAGE, "Deeli Timer")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result(true, "Timer start kar diya hai.")
        } catch (_: Throwable) {
            Result(true, "Timer set karne mein masla aya.")
        }
    }

    private fun handleTorch(context: Context, text: String): Result {
        return try {
            val enable = !containsAny(text, "off", "band", "bund", "بند")

            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            var chosenId: String? = null
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash) {
                    chosenId = id
                    if (lensFacing == CameraCharacteristics.LENS_FACING_BACK) break
                }
            }
            if (chosenId == null) {
                return Result(true, "Is device par torch available nahi hai.")
            }
            cm.setTorchMode(chosenId, enable)
            Result(true, if (enable) "Torch on kar di hai." else "Torch off kar di hai.")
        } catch (_: Throwable) {
            Result(true, "Torch control nahi ho saki.")
        }
    }

    private fun handleVolume(context: Context, text: String): Result {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val stream = AudioManager.STREAM_MUSIC
            val max = am.getStreamMaxVolume(stream)
            val current = am.getStreamVolume(stream)
            val step = (max / 5).coerceAtLeast(1)

            when {
                containsAny(text, "mute", "band", "khamosh", "zero", "بند", "خاموش") &&
                    !containsAny(text, "unmute") -> {
                    am.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                    Result(true, "Awaz mute kar di hai.")
                }
                containsAny(text, "unmute") -> {
                    val restored = if (current == 0) (max / 2).coerceAtLeast(1) else current
                    am.setStreamVolume(stream, restored, AudioManager.FLAG_SHOW_UI)
                    Result(true, "Awaz unmute kar di hai.")
                }
                containsAny(text, "full", "max", "sab se zyada", "100", "فل") -> {
                    am.setStreamVolume(stream, max, AudioManager.FLAG_SHOW_UI)
                    Result(true, "Volume full kar diya hai.")
                }
                containsAny(text, "kam", "low", "down", "slow", "decrease", "neeche", "کم") -> {
                    val target = (current - step).coerceAtLeast(0)
                    am.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
                    Result(true, "Volume kam kar diya hai.")
                }
                containsAny(text, "barhao", "barha", "zyada", "high", "up", "increase", "tez", "بڑھاؤ", "تیز", "زیادہ") -> {
                    val target = (current + step).coerceAtMost(max)
                    am.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
                    Result(true, "Volume barha diya hai.")
                }
                else -> {
                    val percent = if (max > 0) (current * 100) / max else 0
                    Result(true, "Abhi volume $percent percent hai.")
                }
            }
        } catch (_: Throwable) {
            Result(true, "Volume tabdeel nahi ho saka.")
        }
    }

    private fun handleBrightness(context: Context, text: String): Result {
        return try {
            if (!Settings.System.canWrite(context)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return Result(true, "Brightness badalne ke liye Modify System Settings permission on karein.")
            }

            val resolver = context.contentResolver
            val current = try {
                Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS)
            } catch (_: Throwable) {
                128
            }

            val newValue = when {
                containsAny(text, "full", "max", "100", "فل") -> 255
                containsAny(text, "kam", "low", "down", "dim", "decrease", "کم") -> (current - 55).coerceAtLeast(10)
                containsAny(text, "barhao", "barha", "zyada", "high", "up", "increase", "tez", "بڑھاؤ", "زیادہ") ->
                    (current + 55).coerceAtMost(255)
                else -> current
            }

            Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, newValue)

            when {
                newValue >= 250 -> Result(true, "Brightness full kar di hai.")
                newValue > current -> Result(true, "Brightness barha di hai.")
                newValue < current -> Result(true, "Brightness kam kar di hai.")
                else -> Result(true, "Brightness set hai.")
            }
        } catch (_: Throwable) {
            Result(true, "Brightness tabdeel nahi ho saki.")
        }
    }

    private fun handleTakePhoto(context: Context): Result {
        return try {
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result(true, "Camera khol diya hai, photo lein.")
        } catch (_: Throwable) {
            Result(true, "Camera nahi khul saka.")
        }
    }

    private fun openSettingsIntent(context: Context, action: String, reply: String): Result {
        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result(true, reply)
        } catch (_: Throwable) {
            Result(true, "Settings nahi khul sakin.")
        }
    }

    private fun handleMusicKey(context: Context, keyCode: Int, reply: String): Result {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, keyCode))
            Result(true, reply)
        } catch (_: Throwable) {
            Result(true, "Music control nahi ho saka.")
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        for (keyword in keywords) {
            if (text.contains(keyword)) return true
        }
        return false
    }
}
