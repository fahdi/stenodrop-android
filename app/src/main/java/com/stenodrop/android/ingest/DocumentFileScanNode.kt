package com.stenodrop.android.ingest

import androidx.documentfile.provider.DocumentFile
import com.stenodrop.android.scan.ScanNode

/** Adapts a real SAF [DocumentFile] tree to the pure [ScanNode] interface. */
class DocumentFileScanNode(val documentFile: DocumentFile) : ScanNode {
    override val name: String
        get() = documentFile.name ?: ""

    override val isDirectory: Boolean
        get() = documentFile.isDirectory

    override fun children(): List<ScanNode> =
        documentFile.listFiles().map { DocumentFileScanNode(it) }
}
