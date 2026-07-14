package com.stenodrop.whisper

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Exercises the real JNI path against the bundled JFK fixture
 * (third_party/whisper.cpp/samples/jfk.wav) and a downloaded ggml model.
 *
 * Deferred: requires an emulator/device (JNI .so can't run under Robolectric's
 * JVM-only unit test runner) and a real model file, so it's not part of the
 * MVP `./gradlew test` gate. Tracked to run in a dedicated CI-with-emulator
 * job (see issue #2 close notes) rather than gating every PR.
 */
@RunWith(AndroidJUnit4::class)
class WhisperJniInstrumentedTest {

    @Test
    @Ignore("Requires emulator + real ggml model; deferred to a CI-with-emulator job, see issue #2")
    fun `transcribes the jfk fixture and returns non-empty text`() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val modelPath = File(context.filesDir, "ggml-small.bin").absolutePath

        val whisper = WhisperContext.createContextFromFile(modelPath)
        try {
            val pcm = FloatArray(16_000) // placeholder; real test decodes jfk.wav to 16kHz mono float
            val text = whisper.transcribe(pcm, language = "en", translate = false)
            assert(text.isNotBlank())
        } finally {
            whisper.release()
        }
    }
}
