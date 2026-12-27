package com.deeli.ai

object AgentControl {
    private const val MAX_JOURNAL_ENTRIES = 80

    @Volatile
    var running: Boolean = false

    @Volatile
    var paused: Boolean = false

    @Volatile
    var stopRequested: Boolean = false

    @Volatile
    private var startTimeMs: Long = 0L

    private val journalLock = Any()
    private val journal = mutableListOf<String>()

    fun start() {
        synchronized(journalLock) {
            journal.clear()
        }
        startTimeMs = System.currentTimeMillis()
        stopRequested = false
        paused = false
        running = true
        record("Agent shuru hua")
    }

    fun requestStop() {
        if (!running && stopRequested) return
        stopRequested = true
        paused = false
        record("Stop ki darkhwast bheji gayi")
    }

    fun pause() {
        if (!running || paused) return
        paused = true
        record("Pause kar diya gaya")
    }

    fun resume() {
        if (!paused) return
        paused = false
        record("Dobara jaari kiya gaya")
    }

    fun reset() {
        running = false
        paused = false
        stopRequested = false
    }

    fun record(stepText: String) {
        val clean = stepText.replace('\n', ' ').trim()
        if (clean.isEmpty()) return
        val elapsedSec = if (startTimeMs > 0L) {
            ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(0L)
        } else {
            0L
        }
        val entry = "[${elapsedSec}s] $clean"
        synchronized(journalLock) {
            journal.add(entry)
            if (journal.size > MAX_JOURNAL_ENTRIES) {
                journal.removeAt(0)
            }
        }
    }

    fun snapshot(): List<String> {
        return synchronized(journalLock) {
            journal.toList()
        }
    }

    fun latestLine(): String {
        return synchronized(journalLock) {
            journal.lastOrNull().orEmpty()
        }
    }
}
