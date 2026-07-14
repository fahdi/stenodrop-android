package com.stenodrop.android.guard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageGuardTest {

    @Test
    fun `auto plus no-translate plus devanagari output triggers rerun`() {
        val result = shouldForceUrduRerun(
            requestedLanguage = "auto",
            translate = false,
            transcribedText = "नमस्ते आप कैसे हैं",
        )
        assertTrue(result)
    }

    @Test
    fun `auto plus no-translate plus urdu-script output does not trigger rerun`() {
        val result = shouldForceUrduRerun(
            requestedLanguage = "auto",
            translate = false,
            transcribedText = "مکالمہ آپ کیسے ہیں",
        )
        assertFalse(result)
    }

    @Test
    fun `explicit language selection never triggers rerun even with devanagari output`() {
        val result = shouldForceUrduRerun(
            requestedLanguage = "ur",
            translate = false,
            transcribedText = "नमस्ते आप कैसे हैं",
        )
        assertFalse(result)
    }

    @Test
    fun `translate on never triggers rerun regardless of language or output`() {
        val result = shouldForceUrduRerun(
            requestedLanguage = "auto",
            translate = true,
            transcribedText = "नमस्ते आप कैसे हैं",
        )
        assertFalse(result)
    }

    @Test
    fun `english output under auto does not trigger rerun`() {
        val result = shouldForceUrduRerun(
            requestedLanguage = "auto",
            translate = false,
            transcribedText = "hello how are you today",
        )
        assertFalse(result)
    }
}
