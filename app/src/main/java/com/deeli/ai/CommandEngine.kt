package com.deeli.ai

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
        "واٹس اپ" to "whatsapp", "بند کرو" to "band karo", "کل" to "kal", "یاد دلاؤ" to "yaad dilao", "چلائیں" to "chalao", "کھولیں" to "kholo", "ایپ" to "app", "بائے ڈیلی" to "bye deeli", "السلام علیکم" to "assalam alaikum", "سلام" to "salam", "یاد رکھو" to "yaad rakho", "وقت" to "time", "بیٹری" to "battery", "دیکھو" to "dekho", "اسکرین" to "screen", "چپ" to "chup", "والیوم" to "volume", "تاریخ" to "tareekh", "نوٹیفکیشن" to "notifications", "کتنا" to "kitna", "بتاؤ" to "batao", "مدد" to "help", "رپورٹ" to "report", "فون کی حالت" to "phone ki halat", "کتنے" to "kitne",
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
        "बाय डेली" to "bye deeli", "बाय दीली" to "bye deeli", "अट्ठारह" to "18", "गुना" to "x", "वॉट्सऐप खुला" to "whatsapp kholo", "वॉट्सऐप" to "whatsapp", "बैठी कितनी है" to "battery kitni hai", "अस्सलामुअलैकुम" to "assalam alaikum", "अस्सलाम अलैकुम" to "assalam alaikum", "अस्सलामु अलैकुम" to "assalam alaikum","सलाम वालेकुम" to "salam alaikum",
        "स्क्रीन" to "screen", "देखो" to "dekho", "खोल दो" to "khol do", "गुणा" to "x", "अठारह" to "18", "चालीस" to "40", "पचास" to "50", "वॉल्यूम" to "volume", "हालत" to "halat", "रिपोर्ट" to "report", "वापस" to "wapas", "जाओ" to "jao", "ब्लूटूथ" to "bluetooth", "वाई फाई" to "wifi", "अस्सलाम वालेकुम" to "assalam alaikum",
        "चुप" to "chup", "सलाम" to "salam", "अस्सलाम" to "assalam", "अलैकुम" to "alaikum", "वाट्स एप" to "whatsapp", "व्हाट्स एप" to "whatsapp",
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
        if(raw.all{it.code<128})return raw.lowercase(Locale.ROOT).trim()
        var result = raw
        for ((urdu, roman) in URDU_TO_ROMAN.entries.sortedByDescending { it.key.length }) {
            if(!result.contains(urdu))continue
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
            if(!result.contains(key))continue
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
        return tryLocalCommandInternal(context, rawText, depth = 0)
    }

    private fun tryLocalCommandInternal(context: Context, rawText: String, depth: Int): Result {
        return try {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return Result(false, "")
            val text = normalizeCommand(trimmed)

            if(JarvisGuard.isDangerousGoal(text) || depth>0 && JarvisGuard.isScreenLookCommand(text))return Result(true,"Blocked by safety settings")
            // 0. My phrases (teach / list / delete / execute)
            handlePhrases(context, trimmed, text, depth)?.let { return it }

            // 0b. Skills teaching / listing
            handleSkills(context, trimmed, text)?.let { return it }

            // 0c. Local email draft (never sends)
            handleEmailDraft(context, trimmed, text)?.let { return it }

            // 12. Screen sirf kehne par (JarvisGuard ijazat + private check)
            if (JarvisGuard.isScreenLookCommand(text)
            ) {
                return handleReadScreen(context)
            }

            // 4. Agent commands (WhatsApp message, form fill, order, click on screen)
            if (isAgentCommand(text)) {
                return handleAgentCommand(context, trimmed)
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
                    "Settings me offline voice check karein."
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

            // 10. Settings destinations (wifi / bluetooth / sound / display / battery / storage / apps)
            handleSettingsDestinations(context, text)?.let { return it }

            // 10b. Maps search & Calendar open
            handleMapSearch(context, trimmed, text)?.let { return it }
            if (containsAny(text, "calendar kholo", "open calendar", "calendar dikhao", "calendar date", "کیلنڈر")) {
                return handleOpenCalendar(context)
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

            // 13. Battery / charging / device info / world clock / time / date — baghair network foran jawab
            if (containsAny(text, "charging", "charge ho raha", "charger", "چارجنگ")) {
                return handleChargingState(context)
            }
            if (containsAny(text, "storage", "memory kitni", "space kitni", "jagah kitni", "اسٹوریج")) {
                return handleStorageFree()
            }
            if (containsAny(text, "uptime", "kab se on", "kitni der se chal", "phone uptime")) {
                return handleUptime()
            }
            if (containsAny(text, "android version", "os version", "konsa android", "kaunsa android", "اینڈرائیڈ ورژن")) {
                return Result(true, "Is phone par Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) chal raha hai.")
            }
            handleWorldClock(text)?.let { return it }

            if (containsAny(text, "battery")) {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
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
                val fmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH)
                return Result(true, "Aaj ${fmt.format(Date())} hai.")
            }

            // 13b. Unit conversion (km<->miles, kg<->pounds, C<->F, L<->gallons)
            handleUnitConversion(text)?.let { return it }

            // 13c. Safe calculator (no eval)
            handleCalculator(text)?.let { return it }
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

    private fun handleAgentCommand(context: Context, rawText: String): Result {
        if (JarvisGuard.isDangerousGoal(rawText)) {
            return Result(
                true,
                "Delete, rename, move ya uninstall wala kaam main nahi karta — ye hifazat ke liye band hai. Ye kaam khud kar lo, baqi me madad kar dunga."
            )
        }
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

    private fun handleReadScreen(context: Context): Result {
        return when (val snap = JarvisGuard.screenSnapshot(context)) {
            is JarvisGuard.ScreenLook.Blocked -> Result(true, snap.message)
            is JarvisGuard.ScreenLook.Ok -> Result(true, snap.text.take(900))
        }
    }

    private fun handleNavigation(text: String): Result? {
        val action: Int
        val reply: String
        when {
            text in listOf("recent apps", "recents", "recent", "ریسنٹ") -> {
                action = AccessibilityService.GLOBAL_ACTION_RECENTS
                reply = "Recent apps khol di hain."
            }
            text in listOf("back", "piche jao", "peeche jao", "wapis jao", "wapas jao", "wapis", "wapas", "واپس") -> {
                action = AccessibilityService.GLOBAL_ACTION_BACK
                reply = "Wapis chala gaya."
            }
            text in listOf("home screen", "go home", "home jao", "home") &&
                text !in listOf("open", "kholo", "setting", "whatsapp") -> {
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
                val labelForGuard = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(matchedPackage, 0)).toString()
                } catch (_: Throwable) {
                    query
                }
                if (!JarvisGuard.isAppAllowed(context, matchedPackage)
                ) {
                    return Result(true, JarvisGuard.allowlistBlockMessage(labelForGuard))
                }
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
                val action = Intent.ACTION_DIAL
                val intent = Intent(action, Uri.parse("tel:$resolvedNumber")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                Result(true, "Dialer khol diya hai: $resolvedNumber")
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
            if (!text.contains(":") && containsAny(text, "minute", "min", "mins", "sec", "second", "منٹ", "سیکنڈ") &&
                !containsAny(text, "baje", "am", "pm", "بجے")) {
                return handleTimer(context, text)
            }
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

    private fun handlePhrases(context: Context, raw: String, lower: String, depth: Int): Result? {
        if (lower.startsWith("phrase sikhao:") || lower.startsWith("phrase sikhao ") ||
            lower.startsWith("teach phrase:") || lower.startsWith("teach phrase ")
        ) {
            val body = raw.substringAfter(":", raw.substringAfter("sikhao ", raw.substringAfter("phrase ", ""))).trim()
            val sep = when {
                body.contains("=") -> "="
                body.contains("->") -> "->"
                else -> return Result(true, "Aise sikhayein: phrase sikhao: chai = youtube kholo")
            }
            val phrase = body.substringBefore(sep).trim()
            val command = body.substringAfter(sep).trim()
            if (phrase.isEmpty() || command.isEmpty()) {
                return Result(true, "Phrase aur command dono likhein: phrase sikhao: chai = youtube kholo")
            }
            AppPrefs.savePhrase(context, phrase, command)
            return Result(true, "Theek hai, seekh liya: \"$phrase\" -> \"$command\".")
        }

        if (containsAny(lower, "mere phrases", "my phrases", "saved phrases", "phrases dikhao")) {
            val map = AppPrefs.phrases(context)
            return if (map.isEmpty()) {
                Result(true, "Abhi koi custom phrase nahi. Sikhane ke liye kahen: phrase sikhao: chai = youtube kholo")
            } else {
                val lines = map.entries.joinToString("\n") { "• ${it.key} = ${it.value}" }
                Result(true, "Aap ke phrases:\n$lines")
            }
        }

        // Execute saved phrase if exact match (prevent loops via depth < 2).
        if (depth < 2) {
            val mapped = AppPrefs.phrases(context)[lower]
            if (!mapped.isNullOrBlank()) {
                val sub = tryLocalCommandInternal(context, mapped, depth + 1)
                return if (sub.handled) sub else Result(true, "Is phrase ka command samajh nahi aaya.")
            }
        }
        return null
    }

    private fun handleSkills(context: Context, raw: String, lower: String): Result? {
        if (lower.startsWith("skill sikhao:") || lower.startsWith("skill sikhao ") ||
            lower.startsWith("teach skill:") || lower.startsWith("teach skill ")
        ) {
            val body = raw.substringAfter(":", raw.substringAfter("sikhao ", raw.substringAfter("skill ", ""))).trim()
            val sep = when {
                body.contains("—") -> "—"
                body.contains("–") -> "–"
                body.contains(" - ") -> " - "
                body.contains(":") -> ":"
                else -> return Result(true, "Aise sikhayein: skill sikhao: Title — hidayat")
            }
            val title = body.substringBefore(sep).trim()
            val inst = body.substringAfter(sep).trim()
            if (title.isEmpty() || inst.isEmpty()) {
                return Result(true, "Skill title aur hidayat dono likhein: skill sikhao: Title — hidayat")
            }
            AppPrefs.addSkill(context, title, inst)
            return Result(true, "Skill save kar li: \"$title\".")
        }
        if (containsAny(lower, "meri skills", "my skills", "saved skills", "skills dikhao")) {
            val list = AppPrefs.skills(context)
            return if (list.isEmpty()) {
                Result(true, "Abhi koi skill saved nahi. Sikhane ke liye kahen: skill sikhao: Title — hidayat")
            } else {
                val text = list.joinToString("\n") { "• ${it.first}: ${it.second}" }
                Result(true, "Saved skills:\n$text")
            }
        }
        return null
    }

    private fun handleEmailDraft(context: Context, raw: String, lower: String): Result? {
        if (!containsAny(lower, "email draft", "draft email", "mail draft", "ای میل ڈرافٹ")) return null
        val topic = raw
            .replace(Regex("""(?i)(?:email draft banao|draft email banao|email draft|draft email|mail draft|banao|for|about|ke liye|par)"""), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
            .ifBlank { "General Update" }
        val cleanSubject = topic.replaceFirstChar { it.uppercase(Locale.ROOT) }
        val signer = AppPrefs.str(context, "user_name", "").trim().ifBlank { "User" }
        val draft = "Subject: $cleanSubject\n\n" +
            "Assalam o alaikum,\n\n" +
            "Main yeh email \"$topic\" ke hawale se likh raha hoon. Barah-e-karam apna jawab ya feedback share kar dein.\n\n" +
            "Shukriya,\n$signer\n\n(Note: yeh sirf local draft hai, send nahi ki gayi.)"
        return Result(true, draft)
    }

    private fun handleSettingsDestinations(context: Context, text: String): Result? {
        return when {
            containsAny(text, "wifi", "wi-fi", "wai fi", "وائی فائی") ->
                openSettingsIntent(context, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi settings khol di hain.")
            containsAny(text, "bluetooth", "blue tooth", "بلوٹوتھ") ->
                openSettingsIntent(context, Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth settings khol di hain.")
            containsAny(text, "sound setting", "sound settings", "audio settings", "ringtone settings") ->
                openSettingsIntent(context, Settings.ACTION_SOUND_SETTINGS, "Sound settings khol di hain.")
            containsAny(text, "display setting", "display settings", "screen settings") ->
                openSettingsIntent(context, Settings.ACTION_DISPLAY_SETTINGS, "Display settings khol di hain.")
            containsAny(text, "battery setting", "battery settings", "power settings") ->
                openSettingsIntent(context, Intent.ACTION_POWER_USAGE_SUMMARY, "Battery settings khol di hain.")
            containsAny(text, "storage setting", "storage settings") ->
                openSettingsIntent(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "Storage settings khol di hain.")
            containsAny(text, "apps setting", "apps settings", "app settings", "manage apps") ->
                openSettingsIntent(context, Settings.ACTION_APPLICATION_SETTINGS, "Apps settings khol di hain.")
            else -> null
        }
    }

    private fun handleMapSearch(context: Context, raw: String, lower: String): Result? {
        val m = Regex("""(?:maps?\s+par|search\s+on\s+maps?|maps?\s+search)\s+(.+?)(?:\s+search\s+karo|\s+dhoondo|\s+karo)?$""", RegexOption.IGNORE_CASE).find(raw)
            ?: return null
        if (!lower.contains("map")) return null
        val query = m.groupValues[1].trim()
        if (query.isEmpty()) return null
        return try {
            val encoded = Uri.encode(query)
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(geoIntent)
            Result(true, "Maps par \"$query\" search kar raha hoon.")
        } catch (_: Throwable) {
            try {
                val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=${Uri.encode(query)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(web)
                Result(true, "Browser Maps par \"$query\" khol diya hai.")
            } catch (_: Throwable) {
                Result(true, "Maps nahi khul saka.")
            }
        }
    }

    private fun handleOpenCalendar(context: Context): Result {
        return try {
            val nowMs = System.currentTimeMillis()
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = CalendarContract.CONTENT_URI.buildUpon()
                    .appendPath("time")
                    .appendPath(nowMs.toString())
                    .build()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result(true, "Calendar aaj ki date ke sath khol diya hai.")
        } catch (_: Throwable) {
            Result(true, "Calendar app nahi khul saki.")
        }
    }

    private fun handleChargingState(context: Context): Result {
        return try {
            val statusIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = statusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val plugged = statusIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val level = statusIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = statusIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val src = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "charger"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "wireless charger"
                else -> ""
            }
            val pctText = if (pct in 0..100) " ($pct%)" else ""
            if (isCharging) {
                val via = if (src.isNotEmpty()) " $src se" else ""
                Result(true, "Phone charge ho raha hai$via$pctText.")
            } else {
                Result(true, "Phone abhi charging par nahi hai$pctText.")
            }
        } catch (_: Throwable) {
            Result(true, "Charging state maloom nahi ho saki.")
        }
    }

    private fun handleStorageFree(): Result {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeBytes = stat.availableBytes
            val totalBytes = stat.totalBytes
            val gb = 1024.0 * 1024.0 * 1024.0
            val freeGb = String.format(Locale.US, "%.1f", freeBytes / gb)
            val totalGb = String.format(Locale.US, "%.1f", totalBytes / gb)
            Result(true, "Storage $freeGb GB free hai (kul $totalGb GB).")
        } catch (_: Throwable) {
            Result(true, "Storage info nahi mil saki.")
        }
    }

    private fun handleUptime(): Result {
        return try {
            val ms = SystemClock.elapsedRealtime()
            val totalMin = ms / 60_000L
            val days = totalMin / (60L * 24L)
            val hours = (totalMin % (60L * 24L)) / 60L
            val mins = totalMin % 60L
            val parts = mutableListOf<String>()
            if (days > 0) parts.add("$days din")
            if (hours > 0) parts.add("$hours ghante")
            parts.add("$mins minute")
            Result(true, "Phone pichhle ${parts.joinToString(" ")} se on hai.")
        } catch (_: Throwable) {
            Result(true, "Uptime maloom nahi ho saka.")
        }
    }

    private fun handleWorldClock(text: String): Result? {
        if (!containsAny(text, "time", "waqt", "baje", "clock", "وقت")) return null
        val zones = listOf(
            "tokyo" to ("Tokyo" to "Asia/Tokyo"),
            "london" to ("London" to "Europe/London"),
            "new york" to ("New York" to "America/New_York"),
            "dubai" to ("Dubai" to "Asia/Dubai"),
            "riyadh" to ("Riyadh" to "Asia/Riyadh"),
            "delhi" to ("Delhi" to "Asia/Kolkata"),
            "mumbai" to ("Mumbai" to "Asia/Kolkata"),
            "karachi" to ("Karachi" to "Asia/Karachi"),
            "lahore" to ("Lahore" to "Asia/Karachi"),
            "islamabad" to ("Islamabad" to "Asia/Karachi"),
            "sydney" to ("Sydney" to "Australia/Sydney"),
            "paris" to ("Paris" to "Europe/Paris"),
            "toronto" to ("Toronto" to "America/Toronto"),
            "singapore" to ("Singapore" to "Asia/Singapore"),
            "istanbul" to ("Istanbul" to "Europe/Istanbul"),
            "utc" to ("UTC" to "UTC"),
            "gmt" to ("GMT" to "UTC")
        )
        val hit = zones.firstOrNull { text.contains(it.first) } ?: return null
        val (city, tzId) = hit.second
        val fmt = SimpleDateFormat("hh:mm a, EEE", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone(tzId)
        }
        return Result(true, "$city me abhi ${fmt.format(Date())} hai.")
    }

    internal fun handleUnitConversion(text: String): Result? {
        val regex = Regex(
            """(-?\d+(?:\.\d+)?)\s*(km|kilometers?|miles?|mi|kg|kilograms?|pounds?|lbs?|celsius|°c|fahrenheit|°f|liters?|litres?|gallons?|gal|c|f|l)\s+(?:to|in|me|into|ko)\s+(km|kilometers?|miles?|mi|kg|kilograms?|pounds?|lbs?|celsius|°c|fahrenheit|°f|liters?|litres?|gallons?|gal|c|f|l)\b""",
            RegexOption.IGNORE_CASE
        )
        val m = regex.find(text) ?: return null
        val value = m.groupValues[1].toDoubleOrNull() ?: return null
        val from = m.groupValues[2].lowercase(Locale.ROOT)
        val to = m.groupValues[3].lowercase(Locale.ROOT)

        fun norm(u: String): String = when {
            u in setOf("km", "kilometer", "kilometers") -> "km"
            u in setOf("mi", "mile", "miles") -> "miles"
            u in setOf("kg", "kilogram", "kilograms") -> "kg"
            u in setOf("lb", "lbs", "pound", "pounds") -> "pounds"
            u in setOf("c", "°c", "celsius") -> "celsius"
            u in setOf("f", "°f", "fahrenheit") -> "fahrenheit"
            u in setOf("l", "liter", "liters", "litre", "litres") -> "liters"
            u in setOf("gal", "gallon", "gallons") -> "gallons"
            else -> u
        }

        val nf = norm(from)
        val nt = norm(to)
        val converted: Double = when (nf to nt) {
            "km" to "miles" -> value * 0.621371
            "miles" to "km" -> value / 0.621371
            "kg" to "pounds" -> value * 2.20462
            "pounds" to "kg" -> value / 2.20462
            "celsius" to "fahrenheit" -> value * 9.0 / 5.0 + 32.0
            "fahrenheit" to "celsius" -> (value - 32.0) * 5.0 / 9.0
            "liters" to "gallons" -> value * 0.264172
            "gallons" to "liters" -> value / 0.264172
            else -> return null
        }
        val outVal = String.format(Locale.US, "%.2f", converted).trimEnd('0').trimEnd('.')
        val inVal = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        return Result(true, "$inVal $nf = $outVal $nt.")
    }

    internal fun handleCalculator(text: String): Result? {
        val cleaned = text
            .replace(Regex("""^(?:calculate|calc|hisab|kitna hota hai|what is|solve)\s*"""), "")
            .replace("×", "*")
            .replace("÷", "/")
            .replace(Regex("""(\d)\s*[xX]\s*(\d)"""), "$1*$2")
            .replace("?", "")
            .replace("=", "")
            .trim()
        if (cleaned.isEmpty()) return null
        // Must look like an arithmetic expression with at least one operator and only safe chars.
        if (!cleaned.matches(Regex("""^[0-9+\-*/().\s]+$"""))) return null
        if (!cleaned.any { it in "+-*/" }) return null
        if (cleaned.none { it.isDigit() }) return null
        // Avoid treating lone phone numbers with dashes (e.g. 0300-1234567) as subtraction unless short/explicit.
        if (Regex("""^\d{3,}-\d{6,}$""").matches(cleaned.replace(" ", ""))) return null

        val value = evalArithmetic(cleaned) ?: return null
        if (value.isNaN() || value.isInfinite()) return Result(true, "Zero se divide nahi ho sakta.")
        val formatted = if (value == value.toLong().toDouble() && kotlin.math.abs(value) < 1e12) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
        return Result(true, "Jawab: $formatted")
    }

    /** Safe recursive-descent arithmetic parser (no eval). */
    private fun evalArithmetic(expr: String): Double? {
        val parser = object {
            val s = expr.replace(" ", "")
            var pos = 0
            fun parseExpr(): Double? {
                var left = parseTerm() ?: return null
                while (pos < s.length) {
                    val op = s[pos]
                    if (op != '+' && op != '-') break
                    pos++
                    val right = parseTerm() ?: return null
                    left = if (op == '+') left + right else left - right
                }
                return left
            }
            fun parseTerm(): Double? {
                var left = parseFactor() ?: return null
                while (pos < s.length) {
                    val op = s[pos]
                    if (op != '*' && op != '/') break
                    pos++
                    val right = parseFactor() ?: return null
                    if (op == '/') {
                        if (right == 0.0) return Double.NaN
                        left /= right
                    } else left *= right
                }
                return left
            }
            fun parseFactor(): Double? {
                if (pos >= s.length) return null
                if (s[pos] == '+') { pos++; return parseFactor() }
                if (s[pos] == '-') { pos++; val v = parseFactor() ?: return null; return -v }
                if (s[pos] == '(') {
                    pos++
                    val v = parseExpr() ?: return null
                    if (pos >= s.length || s[pos] != ')') return null
                    pos++
                    return v
                }
                val start = pos
                var hasDot = false
                while (pos < s.length && (s[pos].isDigit() || (s[pos] == '.' && !hasDot))) {
                    if (s[pos] == '.') hasDot = true
                    pos++
                }
                if (pos == start) return null
                return s.substring(start, pos).toDoubleOrNull()
            }
        }
        val result = parser.parseExpr() ?: return null
        return if (parser.pos == parser.s.length) result else null
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        for (keyword in keywords) {
            if (text.contains(keyword)) return true
        }
        return false
    }
}
