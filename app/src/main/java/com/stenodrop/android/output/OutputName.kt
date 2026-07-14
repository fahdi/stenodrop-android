package com.stenodrop.android.output

/**
 * Computes the `.txt` output filename for a source audio file, written beside
 * the source in the same SAF directory.
 *
 * Naming rule:
 *  1. Preferred: `<basename>.txt` (e.g. "a.wav" -> "a.txt").
 *  2. If that collides with an existing name in the same folder, fall back to
 *     `<originalName>.txt` (e.g. "a.wav" -> "a.wav.txt") to disambiguate
 *     multiple source extensions sharing a base name.
 *  3. If even that collides, append an incrementing counter:
 *     `<originalName> (1).txt`, `<originalName> (2).txt`, ...
 *
 * @param sourceName the source file's name, including extension.
 * @param existing names already present in the destination folder.
 */
fun outputNameFor(sourceName: String, existing: Set<String>): String {
    val dot = sourceName.lastIndexOf('.')
    val base = if (dot > 0) sourceName.substring(0, dot) else sourceName

    val preferred = "$base.txt"
    if (preferred !in existing) return preferred

    val fallback = "$sourceName.txt"
    if (fallback !in existing) return fallback

    var counter = 1
    while (true) {
        val candidate = "$sourceName ($counter).txt"
        if (candidate !in existing) return candidate
        counter++
    }
}
