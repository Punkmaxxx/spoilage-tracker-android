package com.grocerysuite.core.scanner

/**
 * Pure HID keyboard-wedge burst detector matching web/public/{inventory,spoilage}/app.js:
 * digits max 24, reset after 1000 ms gap, Enter submits when length >= 8 and
 * every key interval <= 80 ms.
 */
class HidBurstFilter(
    private val minLen: Int = 8,
    private val maxLen: Int = 24,
    private val maxIntervalMs: Long = 80,
    private val resetGapMs: Long = 1000
) {
    private val digits = StringBuilder()
    private val times = ArrayDeque<Long>()

    fun onDigit(d: Char, timeMs: Long) {
        if (!d.isDigit()) return
        if (digits.isNotEmpty() && timeMs - times.last() > resetGapMs) reset()
        if (digits.length >= maxLen) {
            digits.deleteCharAt(0)
            times.removeFirst()
        }
        digits.append(d)
        times.addLast(timeMs)
    }

    fun onEnter(timeMs: Long): String? {
        val result = if (digits.length in minLen..maxLen && times.isNotEmpty()) {
            var rapid = true
            var prev = times.first()
            for (i in 1 until times.size) {
                val t = times[i]
                if (t - prev > maxIntervalMs) {
                    rapid = false
                    break
                }
                prev = t
            }
            if (rapid && timeMs - times.last() <= resetGapMs) digits.toString() else null
        } else {
            null
        }
        reset()
        return result
    }

    fun onLetter() {
        reset()
    }

    fun reset() {
        digits.clear()
        times.clear()
    }

    fun pendingDigits(): Int = digits.length
}
