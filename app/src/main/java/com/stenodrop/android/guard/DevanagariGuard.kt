package com.stenodrop.android.guard

/** Unicode Devanagari block, U+0900-U+097F. */
private val DEVANAGARI_RANGE = 'ऀ'..'ॿ'

/**
 * Detects whether [text] is majority-Devanagari-script among its "scripted"
 * characters (letters that belong to *some* script). Whitespace, digits, and
 * punctuation are neutral and excluded from both the numerator and
 * denominator so short strings padded with spaces/punctuation aren't
 * miscounted.
 *
 * Threshold: strictly more than half of scripted characters must be
 * Devanagari to trigger the guard (ties, e.g. exactly half, do not trigger).
 *
 * Used to catch whisper.cpp misdetecting Urdu speech as Hindi and emitting
 * Devanagari script instead of the expected Arabic/Urdu script — the #1
 * user-facing failure for this audience (see language guard spec).
 */
fun isMajorityDevanagari(text: String): Boolean {
    var devanagariCount = 0
    var scriptedCount = 0

    for (ch in text) {
        if (ch.isWhitespace() || ch.isDigit() || !ch.isLetter()) continue
        scriptedCount++
        if (ch in DEVANAGARI_RANGE) devanagariCount++
    }

    if (scriptedCount == 0) return false
    return devanagariCount.toDouble() / scriptedCount.toDouble() > 0.5
}
