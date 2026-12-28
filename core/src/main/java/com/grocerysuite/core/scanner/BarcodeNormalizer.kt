package com.grocerysuite.core.scanner

/**
 * Barcode normalization parity with web/public/camera-scan.js:
 * whitespace removed, digits only, length 6..24, and EAN-13 with a leading 0
 * (GS1 zero-prefixed UPC-A) becomes 12-digit UPC-A.
 */
object BarcodeNormalizer {
    fun normalize(
        raw: String?,
        isEan13: Boolean = false,
        minLen: Int = 6,
        maxLen: Int = 24
    ): String? {
        var compact = raw?.replace("\u0000", "")?.trim()?.replace(Regex("\\s+"), "") ?: return null
        compact = compact
            .replace("]C1", "")
            .replace("]E0", "")
            .replace("\u001d", "")
        if (compact.isEmpty()) return null
        if (!compact.all { it.isDigit() }) return null
        if (compact.length < minLen || compact.length > maxLen) return null
        if (isEan13 && compact.length == 13 && compact[0] == '0') return compact.substring(1)
        return compact
    }

    fun normalizeHid(raw: String?, minLen: Int = 8, maxLen: Int = 24): String? {
        val compact = raw?.trim()?.replace(Regex("\\s+"), "") ?: return null
        if (compact.isEmpty() || !compact.all { it.isDigit() }) return null
        if (compact.length < minLen || compact.length > maxLen) return null
        return compact
    }
}
