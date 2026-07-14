package com.stenodrop.android.guard

/**
 * Applies the hard language-guard requirement: when the caller requested
 * auto-detect with translation off, and whisper's output came back
 * majority-Devanagari, that's whisper misdetecting Urdu speech as Hindi (the
 * #1 user-facing failure for this audience). The caller should re-run the
 * same audio forcing `-l ur` instead of accepting the Devanagari output.
 *
 * @param requestedLanguage the language the user selected ("auto", "ur", ...).
 * @param translate whether translate-to-English was requested.
 * @param transcribedText whisper's output for the first pass.
 * @return true if the caller must re-transcribe with language forced to "ur".
 */
fun shouldForceUrduRerun(
    requestedLanguage: String,
    translate: Boolean,
    transcribedText: String,
): Boolean {
    if (requestedLanguage != "auto" || translate) return false
    return isMajorityDevanagari(transcribedText)
}
