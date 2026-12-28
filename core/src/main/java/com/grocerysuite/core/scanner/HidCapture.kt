package com.grocerysuite.core.scanner

import android.os.SystemClock
import android.view.KeyEvent

/**
 * Activity-level HID keyboard-wedge capture. Screens toggle [enabled] only
 * while no dialog/text field/camera is active; MainActivity.dispatchKeyEvent
 * forwards events here and consumes handled keys.
 */
object HidCapture {
    @Volatile
    var enabled: Boolean = false

    @Volatile
    var onCode: ((String) -> Unit)? = null

    private val lock = Any()
    private var filter = HidBurstFilter()

    fun reset() {
        synchronized(lock) { filter = HidBurstFilter() }
    }

    fun handle(event: KeyEvent): Boolean {
        if (!enabled) return false
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.repeatCount > 0) return true
        val now = SystemClock.uptimeMillis()
        val code = event.keyCode
        val digit: Char? = when (code) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ->
                ('0' + (code - KeyEvent.KEYCODE_0))
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 ->
                ('0' + (code - KeyEvent.KEYCODE_NUMPAD_0))
            else -> null
        }
        if (digit != null) {
            synchronized(lock) { filter.onDigit(digit, now) }
            return true
        }
        if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            val result = synchronized(lock) { filter.onEnter(now) }
            if (result != null) {
                onCode?.invoke(result)
                return true
            }
            return false
        }
        val unicode = event.unicodeChar
        if (unicode > 0) {
            val ch = unicode.toChar()
            if (ch.isLetter()) {
                synchronized(lock) { filter.onLetter() }
            }
        }
        return false
    }
}
