package com.stenodrop.android.ingest

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.stenodrop.android.output.outputNameFor
import com.stenodrop.android.queue.TranscriptionJob
import com.stenodrop.android.scan.scanAudioFiles

/** One scanned source file plus where its sibling folder DocumentFile is, so we can write the .txt beside it. */
data class IngestedFile(
    val job: TranscriptionJob,
    val source: DocumentFile,
    val parentFolder: DocumentFile,
    val outputName: String,
)

/**
 * Persists read/write permission for [treeUri] and recursively scans it for
 * audio files, computing a collision-safe .txt output name for each relative
 * to its own parent folder (so two files with the same base name in
 * different subfolders don't spuriously collide).
 */
object FolderIngest {

    fun takePersistablePermission(context: Context, treeUri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }

    fun scan(context: Context, treeUri: Uri): List<IngestedFile> {
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return emptyList()

        val scanned = scanAudioFiles(DocumentFileScanNode(root))

        val existingNamesByParent = HashMap<String, MutableSet<String>>()
        val result = mutableListOf<IngestedFile>()

        for (node in scanned) {
            val docNode = node as DocumentFileScanNode
            val source = docNode.documentFile
            val parent = findParent(root, source) ?: root
            val parentKey = parent.uri.toString()
            val existing = existingNamesByParent.getOrPut(parentKey) {
                parent.listFiles().mapNotNull { it.name }.toMutableSet()
            }

            val outputName = outputNameFor(source.name ?: "unknown", existing)
            existing.add(outputName)

            result.add(
                IngestedFile(
                    job = TranscriptionJob(id = source.uri.toString(), displayName = source.name ?: "unknown"),
                    source = source,
                    parentFolder = parent,
                    outputName = outputName,
                )
            )
        }

        return result
    }

    /** Walks the tree from [root] to find [target]'s direct parent DocumentFile. */
    private fun findParent(root: DocumentFile, target: DocumentFile): DocumentFile? {
        for (child in root.listFiles()) {
            if (child.uri == target.uri) return root
            if (child.isDirectory) {
                findParent(child, target)?.let { return it }
            }
        }
        return null
    }
}
