package com.stenodrop.android.scan

import org.junit.Assert.assertEquals
import org.junit.Test

/** Simple in-memory fake so scan logic is testable without Robolectric/DocumentFile. */
private class FakeNode(
    override val name: String,
    private val kids: List<FakeNode> = emptyList(),
) : ScanNode {
    override val isDirectory: Boolean get() = kids.isNotEmpty() || name.endsWith("/")
    override fun children(): List<ScanNode> = kids
}

private fun dir(name: String, vararg kids: FakeNode) = FakeNode("$name/", kids.toList())
private fun file(name: String) = FakeNode(name)

class ScanKtTest {

    @Test
    fun `filters to supported audio extensions only`() {
        val root = dir(
            "root",
            file("a.wav"),
            file("b.mp3"),
            file("c.m4a"),
            file("notes.txt"),
            file("cover.jpg"),
        )

        val result = scanAudioFiles(root).map { it.name }

        assertEquals(listOf("a.wav", "b.mp3", "c.m4a"), result)
    }

    @Test
    fun `extension match is case-insensitive`() {
        val root = dir("root", file("A.WAV"), file("B.Mp3"))

        val result = scanAudioFiles(root).map { it.name }

        assertEquals(listOf("A.WAV", "B.Mp3"), result)
    }

    @Test
    fun `recurses into nested folders`() {
        val root = dir(
            "root",
            file("top.wav"),
            dir(
                "sub",
                file("nested.mp3"),
                dir("deeper", file("deepest.flac")),
            ),
        )

        val result = scanAudioFiles(root).map { it.name }

        assertEquals(listOf("deepest.flac", "nested.mp3", "top.wav"), result)
    }

    @Test
    fun `skips hidden files and hidden directories`() {
        val root = dir(
            "root",
            file(".hidden.wav"),
            dir(".hiddenDir", file("inside.wav")),
            file("visible.wav"),
        )

        val result = scanAudioFiles(root).map { it.name }

        assertEquals(listOf("visible.wav"), result)
    }

    @Test
    fun `dedupes identical paths`() {
        val shared = file("dup.wav")
        val root = dir("root", shared, shared)

        val result = scanAudioFiles(root)

        assertEquals(1, result.size)
    }

    @Test
    fun `sorts results by path`() {
        val root = dir(
            "root",
            file("zeta.wav"),
            file("alpha.wav"),
            dir("mid", file("beta.wav")),
        )

        val result = scanAudioFiles(root).map { it.name }

        // Paths are "alpha.wav", "mid/beta.wav", "zeta.wav" -- alphabetical
        // path order puts top-level "alpha.wav" before "mid/beta.wav".
        assertEquals(listOf("alpha.wav", "beta.wav", "zeta.wav"), result)
    }

    @Test
    fun `recognizes all 21 supported extensions`() {
        assertEquals(21, AUDIO_EXTENSIONS.size)
    }

    @Test
    fun `empty tree yields empty result`() {
        val root = dir("root")

        assertEquals(emptyList<ScanNode>(), scanAudioFiles(root))
    }
}
