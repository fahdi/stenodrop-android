package com.stenodrop.android.output

import org.junit.Assert.assertEquals
import org.junit.Test

class OutputNameTest {

    @Test
    fun `txt is written beside source with same base name`() {
        assertEquals("a.txt", outputNameFor("a.wav", existing = emptySet()))
    }

    @Test
    fun `keeps full original name before the extension`() {
        assertEquals("interview.part1.txt", outputNameFor("interview.part1.mp3", existing = emptySet()))
    }

    @Test
    fun `source with no extension still gets txt suffix`() {
        assertEquals("noext.txt", outputNameFor("noext", existing = emptySet()))
    }

    @Test
    fun `collision falls back to a wav txt style name`() {
        // "a.wav" and "a.mp3" would both naively want "a.txt" -- second one
        // must fall back to including the original extension to disambiguate.
        val existing = setOf("a.txt")

        val result = outputNameFor("a.wav", existing = existing)

        assertEquals("a.wav.txt", result)
    }

    @Test
    fun `collision fallback increments when even the fallback is taken`() {
        val existing = setOf("a.txt", "a.wav.txt")

        val result = outputNameFor("a.wav", existing = existing)

        assertEquals("a.wav (1).txt", result)
    }

    @Test
    fun `further collisions keep incrementing`() {
        val existing = setOf("a.txt", "a.wav.txt", "a.wav (1).txt")

        val result = outputNameFor("a.wav", existing = existing)

        assertEquals("a.wav (2).txt", result)
    }

    @Test
    fun `unicode urdu filename is preserved`() {
        val result = outputNameFor("مکالمہ.wav", existing = emptySet())

        assertEquals("مکالمہ.txt", result)
    }

    @Test
    fun `unicode filename collision still falls back correctly`() {
        val existing = setOf("مکالمہ.txt")

        val result = outputNameFor("مکالمہ.wav", existing = existing)

        assertEquals("مکالمہ.wav.txt", result)
    }
}
