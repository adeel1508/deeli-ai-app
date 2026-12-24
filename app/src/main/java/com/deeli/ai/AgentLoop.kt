package com.deeli.ai

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

object AgentLoop {

    private const val MAX_STEPS = 14
    private const val MAX_SCREEN_CHARS = 3500
    private const val STEP_DELAY_MS = 900L
    private const val MAX_PARSE_FAILS = 2
    private const val MAX_REPEAT_COUNT = 3
    private const val MAX_HISTORY_ITEMS = 12

    private val ALLOWED_ACTIONS = setOf(
        "click",
        "type",
        "scroll_down",
        "scroll_up",
        "back",
        "home",
        "open_app",
        "wait",
        "done",
        "ask"
    )

    private val SENSITIVE_KEYWORDS = listOf(
        "pay",
        "payment",
        "order",
        "checkout",
        "buy",
        "purchase",
        "place order",
        "transfer",
        "send money",
        "send",
        "subscribe",
        "book now",
        "confirm",
        "continue",
        "proceed",
        "withdraw",
        "paisa", "jazzcash", "easypaisa", "kharid", "submit",
        "bhejein", "adayeegi",
        "ادائیگی",
        "آرڈر"
    )

    private val PASSWORD_KEYWORDS = listOf(
        "password",
        "passwd",
        "passcode",
        "pin",
        "otp",
        "cvv",
        "cvc",
        "mpin",
        "پاس ورڈ"
    )

    private val SYSTEM_PROMPT = """
        You are Deeli, an Android screen automation agent.
        Reply ONLY with valid JSON and NO extra text, NO markdown fences.
        Schema:
        {"action":"click|type|scroll_down|scroll_up|back|home|open_app|wait|done|ask","target":"","index":-1,"text":"","message":"Roman Urdu"}
        Rules:
        - message must always be short Roman Urdu status text.
        - For click: set target text and/or element index from the screen dump (use -1 if no index).
        - For type: set text to type into the focused input field.
        - For open_app: set target to the app name (example: "WhatsApp").
        - WhatsApp workflow: open_app WhatsApp, click contact, type message, click send, then done.
        - Password me kabhi type na karo.
        - Paisa ya order ke final button par click karne ke bajaye action "ask" use karo aur Roman Urdu me confirmation maango.
        - If goal is complete, return action "done" with a Roman Urdu summary in message.
        - Never repeat the exact same failing action more than twice; try scrolling, going back, or ask user.
    """.trimIndent()

    private data class AgentAction(
        val action: String,
        val target: String,
        val index: Int,
        val text: String,
        val message: String
    )

    suspend fun run(
        context: Context,
        apiKey: String,
        goal: String,
        onStatus: (String) -> Unit,
        confirm: suspend (String) -> Boolean
    ): String {
        return try {
            val cleanGoal = goal.trim()
            if (cleanGoal.isEmpty()) {
                return "Koi goal nahi diya gaya. Barah-e-karam dobara batayein."
            }
            if (apiKey.isBlank()) {
                return "Gemini API key set nahi hai. Pehle settings me API key dalein."
            }
            if (!DeeliAccessibilityService.isRunning() || DeeliAccessibilityService.instance == null) {
                val msg = "Accessibility Service band hai. Barah-e-karam Settings me ja kar Deeli Accessibility Service on karein."
                safeStatus(onStatus, msg)
                return msg
            }

            val history = mutableListOf<String>()
            var parseFailCount = 0
            var lastRepeatKey = ""
            var repeatCount = 0

            for (step in 1..MAX_STEPS) {
                val service = DeeliAccessibilityService.instance
                if (!DeeliAccessibilityService.isRunning() || service == null) {
                    val msg = "Accessibility Service band ho gayi hai. Agent ruk gaya."
                    safeStatus(onStatus, msg)
                    return msg
                }

                val screenRaw = try {
                    service.dumpScreen()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ""
                }
                val screenText = screenRaw.take(MAX_SCREEN_CHARS)
                val currentPkg = try {
                    service.currentPackage()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ""
                }

                val userPrompt = buildUserPrompt(
                    goal = cleanGoal,
                    step = step,
                    currentPackage = currentPkg,
                    history = history,
                    screenText = screenText
                )

                val aiRaw = try {
                    GeminiClient.askRaw(apiKey, SYSTEM_PROMPT, userPrompt)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    parseFailCount++
                    val err = "AI se rabta nahi ho saka (koshish $parseFailCount/$MAX_PARSE_FAILS)."
                    safeStatus(onStatus, err)
                    history.add("Step $step: AI error (${e.message ?: "unknown"})")
                    if (parseFailCount >= MAX_PARSE_FAILS) {
                        return "AI se jawab hasil karne me bar bar masla aya. Agent ruk gaya."
                    }
                    delay(STEP_DELAY_MS)
                    continue
                }

                val parsed = parseAction(aiRaw)
                if (parsed == null) {
                    parseFailCount++
                    safeStatus(onStatus, "AI ka jawab samajh nahi aya ($parseFailCount/$MAX_PARSE_FAILS).")
                    history.add("Step $step: invalid JSON response from AI")
                    if (parseFailCount >= MAX_PARSE_FAILS) {
                        return "AI se sahi JSON do dafa nahi mila. Agent rok diya gaya hai."
                    }
                    delay(STEP_DELAY_MS)
                    continue
                }
                parseFailCount = 0

                val statusText = parsed.message.ifBlank { defaultStatus(parsed) }
                safeStatus(onStatus, statusText)

                if (parsed.action == "done") {
                    return parsed.message.ifBlank { "Kaam mukammal ho gaya." }
                }

                val repeatKey = buildRepeatKey(parsed)
                if (repeatKey == lastRepeatKey) {
                    repeatCount++
                } else {
                    lastRepeatKey = repeatKey
                    repeatCount = 1
                }
                if (repeatCount >= MAX_REPEAT_COUNT) {
                    val stopMsg = "Ek hi action '$repeatKey' teen dafa repeat hua. Agent rok diya gaya hai."
                    safeStatus(onStatus, stopMsg)
                    return stopMsg
                }

                when (parsed.action) {
                    "ask" -> {
                        val promptMsg = parsed.message.ifBlank {
                            "Kya main agay barhoon? (${parsed.target.ifBlank { cleanGoal }})"
                        }
                        val approved = safeConfirm(confirm, promptMsg)
                        if (!approved) {
                            val cancelMsg = "Aap ne ijazat nahi di. Agent rok diya gaya hai."
                            safeStatus(onStatus, cancelMsg)
                            return cancelMsg
                        }
                        history.add("Step $step: ask confirmed by user ($promptMsg)")
                    }

                    "click" -> {
                        val indexedLine = if (parsed.index >= 0) {
                            findLineForIndex(screenText, parsed.index)
                        } else {
                            ""
                        }
                        if (isSensitiveTarget(parsed.target) || isSensitiveTarget(indexedLine)) {
                            val label = parsed.target.ifBlank { indexedLine.ifBlank { "index ${parsed.index}" } }
                            val confirmMsg = "Ye payment ya order se mutaliq button lag raha hai: \"$label\". Kya main is par click karoon?"
                            safeStatus(onStatus, "Aap ki tasdeeq ka intezar hai...")
                            val approved = safeConfirm(confirm, confirmMsg)
                            if (!approved) {
                                val cancelMsg = "Payment/order safety ki wajah se aap ne click rok diya. Agent band ho gaya."
                                safeStatus(onStatus, cancelMsg)
                                return cancelMsg
                            }
                            history.add("Step $step: safety confirmation approved for '$label'")
                        }

                        val ok = try {
                            if (parsed.index >= 0) {
                                service.clickByIndex(parsed.index)
                            } else if (parsed.target.isNotBlank()) {
                                service.clickByText(parsed.target)
                            } else {
                                false
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        if (parsed.index < 0 && parsed.target.isBlank()) {
                            history.add("Step $step: click skipped (no target or index)")
                        } else {
                            history.add("Step $step: click target='${parsed.target}' index=${parsed.index} -> ${if (ok) "ok" else "failed"}")
                        }
                    }

                    "type" -> {
                        val indexedLine = if (parsed.index >= 0) {
                            findLineForIndex(screenText, parsed.index)
                        } else {
                            ""
                        }
                        if (isPasswordField(parsed.target) || isPasswordField(indexedLine)) {
                            val warnMsg = "Password field me type karna mana hai. Agla rasta dekh raha hoon."
                            safeStatus(onStatus, warnMsg)
                            history.add("Step $step: blocked typing into password field")
                        } else if (parsed.text.isEmpty()) {
                            history.add("Step $step: type skipped (empty text)")
                        } else {
                            val ok = try {
                                service.typeText(parsed.text)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                false
                            }
                            history.add("Step $step: type len=${parsed.text.length} target='${parsed.target}' -> ${if (ok) "ok" else "failed"}")
                        }
                    }

                    "scroll_down" -> {
                        val ok = try {
                            service.scrollForward()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        history.add("Step $step: scroll_down -> ${if (ok) "ok" else "failed"}")
                    }

                    "scroll_up" -> {
                        val ok = try {
                            service.scrollBackward()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        history.add("Step $step: scroll_up -> ${if (ok) "ok" else "failed"}")
                    }

                    "back" -> {
                        val ok = try {
                            service.goBack()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        history.add("Step $step: back -> ${if (ok) "ok" else "failed"}")
                    }

                    "home" -> {
                        val ok = try {
                            service.goHome()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        history.add("Step $step: home -> ${if (ok) "ok" else "failed"}")
                    }

                    "open_app" -> {
                        val appName = parsed.target.trim()
                        if (appName.isEmpty()) {
                            history.add("Step $step: open_app skipped (empty target)")
                        } else {
                            val result = try {
                                CommandEngine.tryLocalCommand(context, "$appName kholo")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                            if (result != null) {
                                if (result.reply.isNotBlank()) {
                                    safeStatus(onStatus, result.reply)
                                }
                                history.add("Step $step: open_app '$appName' handled=${result.handled} reply='${result.reply}'")
                            } else {
                                history.add("Step $step: open_app '$appName' failed")
                            }
                        }
                    }

                    "wait" -> {
                        history.add("Step $step: wait")
                    }
                }

                delay(STEP_DELAY_MS)
            }

            val limitMsg = "Max $MAX_STEPS steps mukammal ho gaye, kaam poora nahi ho saka."
            safeStatus(onStatus, limitMsg)
            limitMsg
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            val errMsg = "Agent chalate waqt aik masla aa gaya. Barah-e-karam dobara koshish karein."
            safeStatus(onStatus, errMsg)
            errMsg
        }
    }

    private fun buildUserPrompt(
        goal: String,
        step: Int,
        currentPackage: String,
        history: List<String>,
        screenText: String
    ): String {
        val recentHistory = if (history.isEmpty()) {
            "(none yet)"
        } else {
            history.takeLast(MAX_HISTORY_ITEMS).joinToString("\n")
        }
        return buildString {
            appendLine("GOAL: $goal")
            appendLine("STEP: $step / $MAX_STEPS")
            if (currentPackage.isNotBlank()) {
                appendLine("CURRENT_PACKAGE: $currentPackage")
            }
            appendLine("ACTION_HISTORY:")
            appendLine(recentHistory)
            appendLine("SCREEN_DUMP:")
            append(screenText.ifBlank { "(empty screen)" })
        }
    }

    private fun parseAction(raw: String): AgentAction? {
        if (raw.isBlank()) return null
        val cleaned = raw
            .replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()

        val candidate = extractJsonObject(cleaned) ?: return null
        return try {
            val obj = JSONObject(candidate)
            val action = optCleanString(obj, "action").lowercase(Locale.ROOT)
            if (action !in ALLOWED_ACTIONS) return null
            val target = optCleanString(obj, "target")
            val index = obj.optInt("index", -1)
            val text = optCleanString(obj, "text")
            val message = optCleanString(obj, "message")
            AgentAction(
                action = action,
                target = target,
                index = index,
                text = text,
                message = message
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start == -1 || end == -1 || end <= start) return null
        return text.substring(start, end + 1)
    }

    private fun optCleanString(obj: JSONObject, key: String): String {
        if (!obj.has(key) || obj.isNull(key)) return ""
        return obj.optString(key, "").trim()
    }

    private fun buildRepeatKey(action: AgentAction): String {
        val normTarget = action.target.lowercase(Locale.ROOT).trim()
        return if (action.action == "click" && normTarget.isEmpty() && action.index >= 0) {
            "${action.action}|idx:${action.index}"
        } else {
            "${action.action}|$normTarget"
        }
    }

    private fun isSensitiveTarget(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase(Locale.ROOT)
        return SENSITIVE_KEYWORDS.any { keyword ->
            lower.contains(keyword.lowercase(Locale.ROOT))
        }
    }

    private fun isPasswordField(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase(Locale.ROOT)
        return PASSWORD_KEYWORDS.any { keyword ->
            lower.contains(keyword.lowercase(Locale.ROOT))
        }
    }

    private fun findLineForIndex(screenDump: String, index: Int): String {
        if (screenDump.isBlank() || index < 0) return ""
        val patterns = listOf(
            "[$index]",
            "$index:",
            "#$index ",
            "index=$index"
        )
        return screenDump.lineSequence().firstOrNull { line ->
            val trimmed = line.trim()
            patterns.any { pattern -> trimmed.startsWith(pattern) || trimmed.contains(" $pattern") }
        }.orEmpty()
    }

    private fun defaultStatus(action: AgentAction): String {
        return when (action.action) {
            "click" -> "Click kar raha hoon: ${action.target.ifBlank { "item ${action.index}" }}"
            "type" -> "Text type kar raha hoon..."
            "scroll_down" -> "Neeche scroll kar raha hoon..."
            "scroll_up" -> "Oopar scroll kar raha hoon..."
            "back" -> "Peeche ja raha hoon..."
            "home" -> "Home screen par ja raha hoon..."
            "open_app" -> "${action.target} khol raha hoon..."
            "wait" -> "Thora intezar kar raha hoon..."
            "ask" -> "Aap ki tasdeeq chahiye..."
            "done" -> "Kaam mukammal ho gaya."
            else -> "Kaam jaari hai..."
        }
    }

    private fun safeStatus(onStatus: (String) -> Unit, message: String) {
        try {
            onStatus(message)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private suspend fun safeConfirm(confirm: suspend (String) -> Boolean, message: String): Boolean {
        return try {
            confirm(message)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }
}
