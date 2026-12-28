package com.deeli.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

// Jarvis-style safety layer (original code, reel se sirf khayal liya):
//  - Allowlist: agent/local open sirf ijazat wali apps khole (jab on ho)
//  - Khatarnak actions (delete/rename/move/uninstall) hamesha band
//  - Screen sirf "screen dekho" par, on-device text snapshot, tasveer
//    upload nahi hoti; private/excluded apps par snapshot band
//  - Self Check checklist asal teston se PASS/FAIL
object JarvisGuard {

    // ---------- Allowlist ----------
    fun allowlistEnabled(context: Context): Boolean =
        AppPrefs.bool(context, "allowlist_enabled", false)

    fun allowedApps(context: Context): List<String> =
        AppPrefs.str(context, "allowed_apps", "")
            .split(",").map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }

    // pkg ya label/query allowlist me hai? Allowlist band ho to sab allowed
    // (purana behavior barqarar), on ho aur list khali ho to bhi sab band
    // nahi karte — pehle list likhna lazmi hai, warna user phas jayega.
    fun isAppAllowed(context: Context, pkgOrLabel: String): Boolean {
        if (!allowlistEnabled(context)) return true
        val list = allowedApps(context)
        if (list.isEmpty()) return true
        val target = pkgOrLabel.trim().lowercase(Locale.ROOT)
        if (target.isEmpty()) return false
        // Apni app hamesha allowed (agent ko wapas aana padta hai).
        if (target == context.packageName.lowercase(Locale.ROOT) || target == "deeli" || target == "deeli ai") return true
        return list.any { entry ->
            target == entry || target.contains(entry) || entry.contains(target)
        }
    }

    fun allowlistBlockMessage(appName: String): String =
        "\"$appName\" allowlist me nahi hai, is liye nahi khola. Settings > Agent / Screen Control me Allowed apps me naam jor do to khul jayegi."

    // ---------- Khatarnak actions hamesha band ----------
    private val DANGEROUS_WORDS = listOf(
        "delete", "hata do", "mita do", "rename", "naam badlo", "move karo",
        "uninstall", "factory reset", "format", "erase", "wipe",
        "حذف", "مٹا دو"
    )

    fun isDangerousGoal(goal: String): Boolean {
        val g = goal.lowercase(Locale.ROOT)
        // Apni phrase/skill/memory hatana local feature hai, wo yahan nahi rukta
        // (wo CommandEngine pehle handle karta hai, agent tak aata hi nahi).
        return DANGEROUS_WORDS.any { g.contains(it) }
    }

    fun isDangerousLabel(label: String): Boolean {
        val l = label.lowercase(Locale.ROOT).trim()
        return l == "delete" || l.startsWith("delete ") || l.contains("uninstall") ||
            l.contains("factory reset") || l.contains("erase all") || l.contains("format")
    }

    // ---------- Screen sirf kehne par ----------
    fun screenLookEnabled(context: Context): Boolean =
        AppPrefs.bool(context, "screen_look_enabled", false) ||
            AppPrefs.bool(context, "screenshot_sharing", false)

    private val PRIVATE_HINTS = listOf(
        "bank", "jazzcash", "easypaisa", "wallet", "pay", "password",
        "authenticator", "vault", "gallery", "photos"
    )

    sealed class ScreenLook {
        data class Ok(val packageName: String, val text: String) : ScreenLook()
        data class Blocked(val message: String) : ScreenLook()
    }

    // On-device accessibility text snapshot. Tasveer kahin upload nahi
    // hoti; sirf saaf kiya hua text (password lines hata kar) wapas aata
    // hai, aur wo bhi sirf jab user khud "screen dekho" kahe aur
    // Settings me ijazat on ho.
    fun screenSnapshot(context: Context): ScreenLook {
        if (!screenLookEnabled(context)) {
            return ScreenLook.Blocked(
                "Screen dekhna band hai. Settings > Agent / Screen Control me \"Screen sirf kehne par dekho\" on karo, phir \"screen dekho\" bolo — tasveer upload nahi hoti, sirf screen ka text parha jata hai."
            )
        }
        val service = DeeliAccessibilityService.instance
        if (!DeeliAccessibilityService.isRunning() || service == null) {
            return ScreenLook.Blocked("Screen parhne ke liye Settings mein Accessibility Service on karein.")
        }
        val pkg = try { service.currentPackage() } catch (_: Throwable) { "" }
        val excluded = AppPrefs.str(context, "excluded_apps", "")
            .split(",").map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
        val pkgLower = pkg.lowercase(Locale.ROOT)
        if (excluded.any { pkgLower.contains(it) } || PRIVATE_HINTS.any { pkgLower.contains(it) }) {
            return ScreenLook.Blocked("Ye private app hai, is ki screen nahi parhi gayi. Hifazat ke liye snapshot band rakha hai.")
        }
        val raw = try { service.dumpScreen() } catch (_: Throwable) { "" }
        val cleaned = raw.lines()
            .filterNot { line ->
                val l = line.lowercase(Locale.ROOT)
                l.contains("[password") || l.contains("password field")
            }
            .joinToString("\n")
            .trim()
            .take(3500)
        if (cleaned.isEmpty()) {
            return ScreenLook.Blocked("Screen par koi text nahi mila.")
        }
        return ScreenLook.Ok(pkg, cleaned)
    }

    fun isScreenLookCommand(normalized: String): Boolean {
        val t = normalized.lowercase(Locale.ROOT)
        return t.contains("screen dekho") || t.contains("screen dekh") ||
            t.contains("screen parho") || t.contains("screen parh") ||
            t.contains("screen batao") || t.contains("screen par kya") ||
            t.contains("look at screen") || t.contains("see my screen") ||
            t.contains("read screen") || t.contains("screen read") ||
            t.contains("سکرین دیکھو") || t.contains("سکرین پڑھو")
    }

    // ---------- Wake / Sleep ----------
    fun isSleepPhrase(normalized: String): Boolean {
        val t = normalized.lowercase(Locale.ROOT).trim()
        return t.contains("bye deeli") || t.contains("so jao deeli") ||
            t.contains("deeli so jao") || t.contains("sleep deeli") ||
            t.contains("बाय डेली") || t.contains("बाय दीली") ||
            t.contains("सो जाओ डेली") || t.contains("الوداع ڈیلی")
    }

    fun isWakePhrase(normalized: String): Boolean {
        val t = normalized.lowercase(Locale.ROOT).trim()
        return t == "hey deeli" || t == "ok deeli" || t == "deeli sun" ||
            t.contains("हे डेली") || t.contains("हे दीली")
    }

    // ---------- Self Check ----------
    data class CheckResult(val name: String, val pass: Boolean, val detail: String)

    suspend fun selfCheck(context: Context): List<CheckResult> {
        val results = mutableListOf<CheckResult>()

        // Mic: permission + (continuous chal raha ho to wahi saboot)
        val micPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        results.add(
            CheckResult(
                "Mic",
                micPerm,
                when {
                    !micPerm -> "Mic permission nahi mili"
                    ContinuousVoiceService.isRunning -> "Permission hai, continuous mic chal raha hai"
                    WakeWordService.isRunning -> "Permission hai, Hey Deeli sun raha hai"
                    else -> "Permission hai"
                }
            )
        )

        // Speaker/awaz: music stream volume
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val vol = try { am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0 } catch (_: Throwable) { 0 }
        val maxVol = try { am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0 } catch (_: Throwable) { 0 }
        results.add(
            CheckResult(
                "Speaker / awaz",
                vol > 0,
                if (vol > 0) "Volume $vol/$maxVol" else "Volume band hai — awaz nahi aayegi"
            )
        )

        // Server + API: health asal call se
        var serverPass = false
        var apiPass = false
        var serverDetail = "Server tak rasai nahi"
        var apiDetail = "API maloom nahi"
        try {
            val (code, body) = withContext(Dispatchers.IO) {
                val conn = URL("https://deeli-ai-server.adeel-arif0786.workers.dev/health")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 6000
                conn.readTimeout = 6000
                conn.requestMethod = "GET"
                try {
                    val c = conn.responseCode
                    val b = try {
                        conn.inputStream.bufferedReader().use { it.readText() }
                    } catch (_: Throwable) {
                        ""
                    }
                    c to b
                } finally {
                    conn.disconnect()
                }
            }
            if (code == 200 && body.isNotBlank()) {
                val json = JSONObject(body)
                serverPass = json.optBoolean("ok", false)
                val version = json.optString("version", "?")
                serverDetail = "Server online, version $version"
                val providers = json.optJSONObject("providers")
                val gemini = providers?.optBoolean("gemini", false) == true
                val groq = providers?.optBoolean("groq", false) == true
                apiPass = gemini || groq
                apiDetail = when {
                    gemini && groq -> "Gemini + Groq dono tayyar"
                    gemini -> "Gemini tayyar"
                    groq -> "Groq tayyar"
                    else -> "Koi provider tayyar nahi"
                }
            } else {
                serverDetail = "Server jawab $code"
            }
        } catch (_: Throwable) {
            serverDetail = "Server tak rasai nahi — internet check karo"
            apiDetail = "Internet baghair API check nahi hua"
        }
        results.add(CheckResult("Server", serverPass, serverDetail))
        results.add(CheckResult("API", apiPass, apiDetail))

        // Accessibility
        val acc = DeeliAccessibilityService.isRunning()
        results.add(
            CheckResult(
                "Accessibility",
                acc,
                if (acc) "Service chal rahi hai" else "Band hai — agent/screen ke liye on karo"
            )
        )

        // Overlay / bubble
        val overlay = try { Settings.canDrawOverlays(context) } catch (_: Throwable) { false }
        results.add(
            CheckResult(
                "Overlay (bubble)",
                overlay,
                if (overlay) "Display over other apps ijazat hai" else "Ijazat nahi — bubble nahi aayega"
            )
        )

        // Battery unrestricted
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val unrestricted = try {
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } catch (_: Throwable) {
            false
        }
        results.add(
            CheckResult(
                "Battery unrestricted",
                unrestricted,
                if (unrestricted) "Background service band nahi hogi"
                else "Battery optimization on hai — mic background me band ho sakta hai"
            )
        )

        // Offline model
        val model = OfflineSpeech.isModelReady(context)
        results.add(
            CheckResult(
                "Offline model",
                model,
                if (model) "Vosk model tayyar — baghair internet sunega"
                else "Model download nahi — Continuous/Hey Deeli ke liye lazmi"
            )
        )

        return results
    }
}
