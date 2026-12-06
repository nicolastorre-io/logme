package com.nicolastorreio.logme.ui.notebooks

/**
 * Counts quick taps in a row. [tap] answers true on the [required]th tap, when each one came at most
 * [windowMs] after the one before; the count then starts again.
 */
class TapCounter(private val required: Int, private val windowMs: Long) {
    private var count = 0
    private var lastTap = 0L

    /** [now] in milliseconds, on any clock that only goes forward. */
    fun tap(now: Long): Boolean {
        count = if (count > 0 && now - lastTap <= windowMs) count + 1 else 1
        lastTap = now
        if (count < required) return false
        count = 0
        return true
    }
}
