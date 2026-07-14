package com.stenodrop.android.guard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevanagariGuardTest {

    @Test
    fun `pure devanagari text is majority devanagari`() {
        // "नमस्ते आप कैसे हैं" - Hindi greeting
        assertTrue(isMajorityDevanagari("नमस्ते आप कैसे हैं"))
    }

    @Test
    fun `pure urdu arabic-script text is not devanagari`() {
        assertFalse(isMajorityDevanagari("مکالمہ آپ کیسے ہیں"))
    }

    @Test
    fun `pure english text is not devanagari`() {
        assertFalse(isMajorityDevanagari("hello, how are you today"))
    }

    @Test
    fun `empty string is not majority devanagari`() {
        assertFalse(isMajorityDevanagari(""))
    }

    @Test
    fun `whitespace and punctuation only is not majority devanagari`() {
        assertFalse(isMajorityDevanagari("   ... !! ,, "))
    }

    @Test
    fun `mixed text under threshold is not flagged`() {
        // Mostly English with a couple of stray Devanagari characters should
        // not trip the guard.
        val text = "hello how are you today my friend this is a long sentence न"
        assertFalse(isMajorityDevanagari(text))
    }

    @Test
    fun `mixed text at or above threshold is flagged`() {
        // Majority-Devanagari with a few Latin characters mixed in.
        val text = "नमस्ते कैसे हैं आप सब लोग ok"
        assertTrue(isMajorityDevanagari(text))
    }

    @Test
    fun `threshold boundary just above half trips the guard`() {
        val devanagari = "न".repeat(6)
        val other = "a".repeat(5)
        assertTrue(isMajorityDevanagari(devanagari + other))
    }

    @Test
    fun `threshold boundary at exactly half does not trip the guard`() {
        val devanagari = "न".repeat(5)
        val other = "a".repeat(5)
        assertFalse(isMajorityDevanagari(devanagari + other))
    }

    @Test
    fun `numbers and digits are ignored as neutral characters`() {
        assertFalse(isMajorityDevanagari("1234567890"))
    }
}
