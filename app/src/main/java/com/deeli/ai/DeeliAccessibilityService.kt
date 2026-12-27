package com.deeli.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.security.MessageDigest

class DeeliAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: DeeliAccessibilityService? = null

        fun isRunning(): Boolean = instance != null

        private const val MAX_DUMP_NODES = 120
        private const val MAX_DUMP_CHARS = 3800
        private const val MAX_SEARCH_NODES = 500
        private const val MAX_PARENT_HOPS = 10
        private const val SWIPE_DURATION_MS = 300L
        private const val LONG_PRESS_DURATION_MS = 650L
    }

    private data class DumpCandidate(
        val priority: Int,
        val nodeCopy: AccessibilityNodeInfo,
        val lineBody: String,
        val dedupeKey: String
    )

    private val nodesLock = Any()
    private val lastNodes = ArrayList<AccessibilityNodeInfo>()

    @Volatile
    private var lastPackage: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val pkg = event?.packageName?.toString()
            if (!pkg.isNullOrBlank()) {
                lastPackage = pkg
            }
        } catch (_: Throwable) {
        }
    }

    override fun onInterrupt() {
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        clearLastNodes()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        clearLastNodes()
        super.onDestroy()
    }

    fun currentPackage(): String {
        return try {
            val pkg = safeRoot()?.packageName?.toString()
            if (!pkg.isNullOrBlank()) {
                lastPackage = pkg
                pkg
            } else {
                lastPackage
            }
        } catch (_: Throwable) {
            lastPackage
        }
    }

    fun dumpScreen(): String {
        return try {
            val root = safeRoot()
            if (root == null) {
                clearLastNodes()
                return currentPackage()
            }

            val pkg = root.packageName?.toString()?.takeIf { it.isNotBlank() } ?: lastPackage
            if (pkg.isNotBlank()) {
                lastPackage = pkg
            }

            val candidates = ArrayList<DumpCandidate>()
            var visited = 0

            fun walk(node: AccessibilityNodeInfo?) {
                if (node == null || visited >= MAX_SEARCH_NODES) return
                visited++

                try {
                    val isPassword = node.isPassword
                    val text = if (isPassword) null else node.text?.toString()?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }
                    val desc = if (isPassword) null else node.contentDescription?.toString()?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }
                    val hint = if (isPassword) null else node.hintText?.toString()?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }
                    val isClickable = node.isClickable
                    val isEditable = node.isEditable
                    val isChecked = node.isChecked
                    val isSelected = node.isSelected
                    val isEnabled = node.isEnabled
                    val isFocused = node.isFocused
                    val isScrollable = node.isScrollable
                    val shortClass = node.className?.toString()?.substringAfterLast('.')?.takeIf { it.isNotBlank() }
                    val viewId = node.viewIdResourceName?.substringAfterLast('/')?.takeIf { it.isNotBlank() }

                    val meaningful = isPassword ||
                        text != null ||
                        desc != null ||
                        hint != null ||
                        isClickable ||
                        isEditable ||
                        isScrollable

                    if (meaningful) {
                        val copy = cloneNode(node)
                        if (copy != null) {
                            val labelSb = StringBuilder()
                            if (isPassword) {
                                labelSb.append("[password field]")
                            } else {
                                if (text != null) {
                                    labelSb.append('"').append(text.take(80)).append('"')
                                }
                                if (desc != null && desc != text) {
                                    if (labelSb.isNotEmpty()) labelSb.append(' ')
                                    labelSb.append("desc=\"").append(desc.take(60)).append('"')
                                }
                                if (hint != null && hint != text && hint != desc) {
                                    if (labelSb.isNotEmpty()) labelSb.append(' ')
                                    labelSb.append("hint=\"").append(hint.take(50)).append('"')
                                }
                            }

                            val flags = StringBuilder()
                            if (isClickable) flags.append("[clickable]")
                            if (isEditable) flags.append("[editable]")
                            if (isChecked) flags.append("[checked]")
                            if (isSelected) flags.append("[selected]")
                            flags.append(if (isEnabled) "[enabled]" else "[disabled]")
                            if (isFocused) flags.append("[focused]")
                            if (isScrollable) flags.append("[scrollable]")
                            if (isPassword) flags.append("[password]")

                            val rect = Rect()
                            val hasBounds = try {
                                node.getBoundsInScreen(rect)
                                rect.width() > 0 && rect.height() > 0
                            } catch (_: Throwable) {
                                false
                            }

                            val lineSb = StringBuilder()
                            if (labelSb.isNotEmpty()) {
                                lineSb.append(' ').append(labelSb)
                            }
                            if (flags.isNotEmpty()) {
                                lineSb.append(' ').append(flags)
                            }
                            if (shortClass != null) {
                                lineSb.append(' ').append(shortClass)
                            }
                            if (hasBounds) {
                                val rx = (rect.left / 10) * 10
                                val ry = (rect.top / 10) * 10
                                val rw = (rect.width() / 10) * 10
                                val rh = (rect.height() / 10) * 10
                                lineSb.append(" [").append(rx).append(',').append(ry)
                                    .append(',').append(rw).append(',').append(rh).append(']')
                            }
                            if (viewId != null) {
                                lineSb.append(" id=").append(viewId)
                            }

                            val priority = when {
                                isEditable || isClickable -> 0
                                isScrollable -> 1
                                text != null || desc != null -> 2
                                else -> 3
                            }
                            val dedupeKey = "${labelSb}|${flags}"
                            candidates.add(DumpCandidate(priority, copy, lineSb.toString(), dedupeKey))
                        }
                    }

                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        if (visited >= MAX_SEARCH_NODES) break
                        walk(node.getChild(i))
                    }
                } catch (_: Throwable) {
                }
            }

            walk(root)

            // Prioritize clickable/editable first, dedupe identical label+flags lines,
            // and keep index mapping strictly synchronized with newNodes.
            val ordered = candidates.sortedBy { it.priority }
            val seenKeys = HashSet<String>()
            val newNodes = ArrayList<AccessibilityNodeInfo>()
            val sb = StringBuilder()
            sb.append(pkg)

            for (cand in ordered) {
                if (newNodes.size >= MAX_DUMP_NODES) {
                    recycleSafely(cand.nodeCopy)
                    continue
                }
                if (!seenKeys.add(cand.dedupeKey)) {
                    recycleSafely(cand.nodeCopy)
                    continue
                }
                val index = newNodes.size
                val entry = "\n[$index]${cand.lineBody}"
                if (sb.length + entry.length > MAX_DUMP_CHARS && newNodes.isNotEmpty()) {
                    recycleSafely(cand.nodeCopy)
                    continue
                }
                newNodes.add(cand.nodeCopy)
                sb.append(entry)
            }

            replaceLastNodes(newNodes)
            sb.toString()
        } catch (_: Throwable) {
            clearLastNodes()
            lastPackage
        }
    }

    fun screenSignature(): String {
        return try {
            val root = safeRoot() ?: return ""
            val pkg = root.packageName?.toString().orEmpty()
            val labels = ArrayList<String>()
            var visited = 0
            fun walk(node: AccessibilityNodeInfo?) {
                if (node == null || visited >= MAX_SEARCH_NODES || labels.size >= 150) return
                visited++
                try {
                    if (!node.isPassword) {
                        val t = node.text?.toString()?.trim()
                        val d = node.contentDescription?.toString()?.trim()
                        if (!t.isNullOrEmpty()) labels.add(t.take(40))
                        if (!d.isNullOrEmpty() && d != t) labels.add(d.take(40))
                    }
                    val count = node.childCount
                    for (i in 0 until count) {
                        if (visited >= MAX_SEARCH_NODES || labels.size >= 150) break
                        walk(node.getChild(i))
                    }
                } catch (_: Throwable) {
                }
            }
            walk(root)
            val raw = pkg + "|" + labels.joinToString("\n")
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            digest.take(8).joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun findMatches(root: AccessibilityNodeInfo, query: String): Pair<List<AccessibilityNodeInfo>, List<AccessibilityNodeInfo>> {
        val exactMatches = ArrayList<AccessibilityNodeInfo>()
        val containsMatches = ArrayList<AccessibilityNodeInfo>()
        val seen = HashSet<AccessibilityNodeInfo>()

        fun evaluateCandidate(node: AccessibilityNodeInfo) {
            try {
                if (node.isPassword) return
                if (!seen.add(node)) return

                val text = node.text?.toString()?.trim()
                val desc = node.contentDescription?.toString()?.trim()

                val exact = (text != null && text.equals(query, ignoreCase = true)) ||
                    (desc != null && desc.equals(query, ignoreCase = true))

                if (exact) {
                    exactMatches.add(node)
                    return
                }

                val contains = (text != null && text.contains(query, ignoreCase = true)) ||
                    (desc != null && desc.contains(query, ignoreCase = true))

                if (contains) {
                    containsMatches.add(node)
                }
            } catch (_: Throwable) {
            }
        }

        val foundByFramework = try {
            root.findAccessibilityNodeInfosByText(query)
        } catch (_: Throwable) {
            null
        }
        if (!foundByFramework.isNullOrEmpty()) {
            for (node in foundByFramework) {
                if (node != null) evaluateCandidate(node)
            }
        }

        var visited = 0
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || visited >= MAX_SEARCH_NODES) return
            visited++
            try {
                evaluateCandidate(node)
                val count = node.childCount
                for (i in 0 until count) {
                    if (visited >= MAX_SEARCH_NODES) break
                    walk(node.getChild(i))
                }
            } catch (_: Throwable) {
            }
        }
        walk(root)
        return exactMatches to containsMatches
    }

    fun countMatches(target: String): Int {
        return try {
            val query = target.trim()
            if (query.isEmpty()) return 0
            val root = safeRoot() ?: return 0
            val (exact, contains) = findMatches(root, query)
            if (exact.isNotEmpty()) exact.size else contains.size
        } catch (_: Throwable) {
            0
        }
    }

    fun clickByText(target: String): Boolean {
        return try {
            val query = target.trim()
            if (query.isEmpty()) return false
            val root = safeRoot() ?: return false
            val (exactMatches, containsMatches) = findMatches(root, query)

            // Unique target rule: refuse ambiguous multiple exact matches.
            if (exactMatches.size > 1) return false
            if (exactMatches.size == 1) {
                return clickNodeOrParent(exactMatches[0])
            }
            if (containsMatches.size == 1) {
                return clickNodeOrParent(containsMatches[0])
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun longPressByIndex(index: Int): Boolean {
        return try {
            val node = synchronized(nodesLock) {
                if (index !in lastNodes.indices) return false
                cloneNode(lastNodes[index])
            } ?: return false

            try {
                try {
                    node.refresh()
                } catch (_: Throwable) {
                }
                if (longClickNodeOrParent(node)) return true
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (!rect.isEmpty) {
                    return dispatchLongPress(rect.exactCenterX(), rect.exactCenterY())
                }
                false
            } finally {
                recycleSafely(node)
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun longPressByText(target: String): Boolean {
        return try {
            val query = target.trim()
            if (query.isEmpty()) return false
            val root = safeRoot() ?: return false
            val (exactMatches, containsMatches) = findMatches(root, query)
            val chosen = when {
                exactMatches.size > 1 -> return false
                exactMatches.size == 1 -> exactMatches[0]
                containsMatches.size == 1 -> containsMatches[0]
                else -> return false
            }
            if (longClickNodeOrParent(chosen)) return true
            val rect = Rect()
            chosen.getBoundsInScreen(rect)
            if (!rect.isEmpty) {
                dispatchLongPress(rect.exactCenterX(), rect.exactCenterY())
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun boundsForIndex(index: Int): Rect? {
        return try {
            val node = synchronized(nodesLock) {
                if (index !in lastNodes.indices) return null
                cloneNode(lastNodes[index])
            } ?: return null
            try {
                try { node.refresh() } catch (_: Throwable) {}
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.width() > 0 && rect.height() > 0) rect else null
            } finally {
                recycleSafely(node)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun boundsForText(target: String): Rect? {
        return try {
            val query = target.trim()
            if (query.isEmpty()) return null
            val root = safeRoot() ?: return null
            val (exactMatches, containsMatches) = findMatches(root, query)
            val node = exactMatches.firstOrNull() ?: containsMatches.firstOrNull() ?: return null
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.height() > 0) rect else null
        } catch (_: Throwable) {
            null
        }
    }

    fun pressEnter(): Boolean {
        return try {
            val root = safeRoot() ?: return false
            val focused = try {
                root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            } catch (_: Throwable) {
                null
            }
            if (focused != null && !focused.isPassword) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val imeActionId = AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
                    if (hasAction(focused, imeActionId)) {
                        if (focused.performAction(imeActionId)) return true
                    }
                }
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun clickByIndex(index: Int): Boolean {
        return try {
            val node = synchronized(nodesLock) {
                if (index !in lastNodes.indices) return false
                cloneNode(lastNodes[index])
            } ?: return false

            try {
                try {
                    node.refresh()
                } catch (_: Throwable) {
                }
                clickNodeOrParent(node)
            } finally {
                recycleSafely(node)
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun typeText(text: String): Boolean {
        return try {
            val root = safeRoot() ?: return false

            val focused = try {
                root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            } catch (_: Throwable) {
                null
            }
            if (focused != null) {
                // Focus password/PIN par hai to kahin aur type karna khatarnak hai: ruk jao.
                if (!isSafeEditable(focused)) return false
                if (setNodeText(focused, text)) return true
            }

            val target = findFirstNode(root) { isSafeEditable(it) } ?: return false
            setNodeText(target, text)
        } catch (_: Throwable) {
            false
        }
    }

    fun typeTextAtIndex(index: Int, text: String): Boolean {
        if (index < 0) return typeText(text)
        return try {
            val node = synchronized(nodesLock) {
                val stored = lastNodes[index] ?: return@synchronized null
                cloneNode(stored)
            } ?: return typeText(text)
            try {
                try { node.refresh() } catch (_: Throwable) {}
                if (!isSafeEditable(node)) return false
                setNodeText(node, text)
            } finally {
                recycleSafely(node)
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun scrollForward(): Boolean {
        return try {
            val performed = performScrollAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            if (performed) true else swipeUp()
        } catch (_: Throwable) {
            swipeUp()
        }
    }

    fun scrollBackward(): Boolean {
        return try {
            val performed = performScrollAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            if (performed) true else swipeDown()
        } catch (_: Throwable) {
            swipeDown()
        }
    }

    fun swipeUp(): Boolean {
        return try {
            val dm = resources.displayMetrics
            val w = dm.widthPixels.toFloat()
            val h = dm.heightPixels.toFloat()
            if (w <= 0f || h <= 0f) return false
            dispatchSwipe(w * 0.5f, h * 0.75f, w * 0.5f, h * 0.25f)
        } catch (_: Throwable) {
            false
        }
    }

    fun swipeDown(): Boolean {
        return try {
            val dm = resources.displayMetrics
            val w = dm.widthPixels.toFloat()
            val h = dm.heightPixels.toFloat()
            if (w <= 0f || h <= 0f) return false
            dispatchSwipe(w * 0.5f, h * 0.25f, w * 0.5f, h * 0.75f)
        } catch (_: Throwable) {
            false
        }
    }

    fun swipeLeft(): Boolean {
        return try {
            val dm = resources.displayMetrics
            val w = dm.widthPixels.toFloat()
            val h = dm.heightPixels.toFloat()
            if (w <= 0f || h <= 0f) return false
            dispatchSwipe(w * 0.80f, h * 0.5f, w * 0.20f, h * 0.5f)
        } catch (_: Throwable) {
            false
        }
    }

    fun swipeRight(): Boolean {
        return try {
            val dm = resources.displayMetrics
            val w = dm.widthPixels.toFloat()
            val h = dm.heightPixels.toFloat()
            if (w <= 0f || h <= 0f) return false
            dispatchSwipe(w * 0.20f, h * 0.5f, w * 0.80f, h * 0.5f)
        } catch (_: Throwable) {
            false
        }
    }

    fun goBack(): Boolean {
        return try {
            performGlobalAction(GLOBAL_ACTION_BACK)
        } catch (_: Throwable) {
            false
        }
    }

    fun goHome(): Boolean {
        return try {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Throwable) {
            false
        }
    }

    fun openRecents(): Boolean {
        return try {
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeRoot(): AccessibilityNodeInfo? {
        return try {
            rootInActiveWindow
        } catch (_: Throwable) {
            null
        }
    }

    private fun isSafeEditable(node: AccessibilityNodeInfo): Boolean {
        return try {
            node.isEditable && !node.isPassword
        } catch (_: Throwable) {
            false
        }
    }

    private fun setNodeText(node: AccessibilityNodeInfo, text: String): Boolean {
        return try {
            if (node.isPassword) return false
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (_: Throwable) {
            false
        }
    }

    private fun hasAction(node: AccessibilityNodeInfo, actionId: Int): Boolean {
        return try {
            node.actionList?.any { it.id == actionId } == true
        } catch (_: Throwable) {
            false
        }
    }

    private fun clickNodeOrParent(start: AccessibilityNodeInfo): Boolean {
        return try {
            var current: AccessibilityNodeInfo? = start
            var hops = 0
            while (current != null && hops <= MAX_PARENT_HOPS) {
                val clickable = try {
                    current.isClickable || hasAction(current, AccessibilityNodeInfo.ACTION_CLICK)
                } catch (_: Throwable) {
                    false
                }
                if (clickable) {
                    val ok = try {
                        current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    } catch (_: Throwable) {
                        false
                    }
                    if (ok) return true
                }
                current = try {
                    current.parent
                } catch (_: Throwable) {
                    null
                }
                hops++
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    private fun performScrollAction(action: Int): Boolean {
        val root = safeRoot() ?: return false
        val exact = findFirstNode(root) { node ->
            hasAction(node, action)
        }
        if (exact != null) {
            val ok = try {
                exact.performAction(action)
            } catch (_: Throwable) {
                false
            }
            if (ok) return true
        }

        val scrollable = findFirstNode(root) { node ->
            try {
                node.isScrollable
            } catch (_: Throwable) {
                false
            }
        }
        if (scrollable != null) {
            return try {
                scrollable.performAction(action)
            } catch (_: Throwable) {
                false
            }
        }
        return false
    }

    private fun findFirstNode(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        var visited = 0
        fun dfs(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null || visited >= MAX_SEARCH_NODES) return null
            visited++
            return try {
                if (predicate(node)) {
                    node
                } else {
                    val count = node.childCount
                    for (i in 0 until count) {
                        if (visited >= MAX_SEARCH_NODES) break
                        val found = dfs(node.getChild(i))
                        if (found != null) return found
                    }
                    null
                }
            } catch (_: Throwable) {
                null
            }
        }
        return dfs(root)
    }

    private fun longClickNodeOrParent(start: AccessibilityNodeInfo): Boolean {
        return try {
            var current: AccessibilityNodeInfo? = start
            var hops = 0
            while (current != null && hops <= MAX_PARENT_HOPS) {
                val longClickable = try {
                    current.isLongClickable || hasAction(current, AccessibilityNodeInfo.ACTION_LONG_CLICK)
                } catch (_: Throwable) {
                    false
                }
                if (longClickable) {
                    val ok = try {
                        current.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
                    } catch (_: Throwable) {
                        false
                    }
                    if (ok) return true
                }
                current = try {
                    current.parent
                } catch (_: Throwable) {
                    null
                }
                hops++
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    private fun dispatchLongPress(x: Float, y: Float): Boolean {
        return try {
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x + 1f, y + 1f)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, LONG_PRESS_DURATION_MS)
            val gesture = GestureDescription.Builder()
                .addStroke(stroke)
                .build()
            dispatchGesture(gesture, null, null)
        } catch (_: Throwable) {
            false
        }
    }

    private fun dispatchSwipe(x1: Float, y1: Float, x2: Float, y2: Float): Boolean {
        return try {
            val path = Path().apply {
                moveTo(x1, y1)
                lineTo(x2, y2)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, SWIPE_DURATION_MS)
            val gesture = GestureDescription.Builder()
                .addStroke(stroke)
                .build()
            dispatchGesture(gesture, null, null)
        } catch (_: Throwable) {
            false
        }
    }

    private fun replaceLastNodes(newNodes: List<AccessibilityNodeInfo>) {
        synchronized(nodesLock) {
            for (old in lastNodes) {
                recycleSafely(old)
            }
            lastNodes.clear()
            lastNodes.addAll(newNodes)
        }
    }

    private fun clearLastNodes() {
        synchronized(nodesLock) {
            for (old in lastNodes) {
                recycleSafely(old)
            }
            lastNodes.clear()
        }
    }

    @Suppress("DEPRECATION")
    private fun cloneNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        return try {
            AccessibilityNodeInfo.obtain(node)
        } catch (_: Throwable) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun recycleSafely(node: AccessibilityNodeInfo) {
        try {
            node.recycle()
        } catch (_: Throwable) {
        }
    }
}

fun isAccessibilityEnabled(context: Context): Boolean {
    return try {
        val resolver = context.contentResolver ?: return false
        val enabled = Settings.Secure.getInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        if (enabled != 1) return false

        val enabledServices = Settings.Secure.getString(
            resolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val expected = ComponentName(context, DeeliAccessibilityService::class.java)
        enabledServices.split(':').any { entry ->
            val component = ComponentName.unflattenFromString(entry)
            component != null && component == expected
        }
    } catch (_: Throwable) {
        false
    }
}
