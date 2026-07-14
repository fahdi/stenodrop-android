package com.stenodrop.android.scan

/**
 * Minimal view over a SAF DocumentFile tree so scanning logic is pure/testable
 * on the JVM without Robolectric. Production code adapts androidx.documentfile
 * DocumentFile to this interface; tests use an in-memory fake tree.
 */
interface ScanNode {
    val name: String
    val isDirectory: Boolean
    fun children(): List<ScanNode>
}

/** Audio extensions recognized by the ingest scan (21 total, matches desktop). */
val AUDIO_EXTENSIONS: Set<String> = setOf(
    "wav", "mp3", "m4a", "aac", "flac", "ogg", "opus", "wma", "aiff", "aif",
    "alac", "amr", "au", "caf", "mp2", "mpga", "oga", "webm", "3gp", "3g2", "mka",
)

/**
 * Recursively scans [root] for supported audio files.
 *
 * - Skips hidden files/directories (name starts with '.').
 * - Filters by [AUDIO_EXTENSIONS] (case-insensitive).
 * - Dedupes by full path (in case a tree exposes the same node twice).
 * - Returns results sorted by path for deterministic, reproducible batches.
 */
fun scanAudioFiles(root: ScanNode): List<ScanNode> {
    val found = LinkedHashMap<String, ScanNode>()

    fun walk(node: ScanNode, path: String) {
        if (node.isDirectory) {
            for (child in node.children()) {
                if (!child.name.startsWith(".")) {
                    walk(child, "$path/${child.name}")
                }
            }
        } else {
            val ext = node.name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
            if (ext in AUDIO_EXTENSIONS) {
                found.putIfAbsent(path, node)
            }
        }
    }

    for (child in root.children()) {
        if (!child.name.startsWith(".")) {
            walk(child, child.name)
        }
    }

    return found.entries
        .sortedBy { it.key }
        .map { it.value }
}
