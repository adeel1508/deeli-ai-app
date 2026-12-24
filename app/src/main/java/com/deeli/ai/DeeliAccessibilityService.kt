package com.deeli.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class DeeliAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: DeeliAccessibilityService? = null

        fun isRunning(): Boolean = instance != null

        private const val MAX_DUMP_NODES = 120
        private const val MAX_SEARCH_NODES = 500
        private const val MAX_PARENT_HOPS = 10
        private const val SWIPE_DURATION_MS = 300L
    }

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

            val sb = StringBuilder()
            sb.append(pkg)

            val newNodes = ArrayList<AccessibilityNodeInfo>()
            var visited = 0

            fun walk(node: AccessibilityNodeInfo?) {
                if (node == null || visited >= MAX_SEARCH_NODES || newNodes.size >= MAX_DUMP_NODES) return
                visited++

                try {
                    val isPassword = node.isPassword
                    val text = if (isPassword) null else node.text?.toString()?.takeIf { it.isNotBlank() }
                    val desc = if (isPassword) null else node.contentDescription?.toString()?.takeIf { it.isNotBlank() }
                    val isClickable = node.isClickable
                    val isEditable = node.isEditable
                    val viewId = node.viewIdResourceName?.takeIf { it.isNotBlank() }

                    val meaningful = isPassword ||
                        text != null ||
                        desc != null ||
                        isClickable ||
                        isEditable

                    if (meaningful) {
                        val copy = cloneNode(node)
                        if (copy != null) {
                            val index = newNodes.size
                            newNodes.add(copy)

                            sb.append('\n')
                            sb.append('[').append(index).append(']')

                            if (isPassword) {
                                sb.append(" [password field]")
                            } else {
                                if (text != null) {
                                    sb.append(" \"").append(text.replace('\n', ' ')).append('"')
                                }
                                if (desc != null && desc != text) {
                                    sb.append(" desc=\"").append(desc.replace('\n', ' ')).append('"')
                                }
                            }

                            val flags = StringBuilder()
                            if (isClickable) flags.append("[clickable]")
                            if (isEditable) flags.append("[editable]")
                            if (isPassword) flags.append("[password]")
                            if (flags.isNotEmpty()) {
                                sb.append(' ').append(flags)
                            }

                            if (viewId != null) {
                                sb.append(" id=").append(viewId)
                            }
                        }
                    }

                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        if (visited >= MAX_SEARCH_NODES || newNodes.size >= MAX_DUMP_NODES) break
                        walk(node.getChild(i))
                    }
                } catch (_: Throwable) {
                }
            }

            walk(root)
            replaceLastNodes(newNodes)
            sb.toString()
        } catch (_: Throwable) {
            clearLastNodes()
            lastPackage
        }
    }

    fun clickByText(target: String): Boolean {
        return try {
            val query = target.trim()
            if (query.isEmpty()) return false
            val root = safeRoot() ?: return false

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

            for (node in exactMatches) {
                if (clickNodeOrParent(node)) return true
            }
            for (node in containsMatches) {
                if (clickNodeOrParent(node)) return true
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
