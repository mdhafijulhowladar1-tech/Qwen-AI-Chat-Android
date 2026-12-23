package com.example.qwenaichat

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class DocumentImportManager(private val context: Context) {
    companion object {
        private const val MAX_INPUT_BYTES = 20L * 1024L * 1024L
        private const val MAX_EXTRACTED_CHARS = 1_000_000
        private const val MAX_PDF_PAGES = 200
    }

    suspend fun importDocument(uri: Uri): ImportedDocument = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase().orEmpty()
        val displayName = queryDisplayName(uri) ?: "Imported document"
        val extension = displayName.substringAfterLast('.', "").lowercase()
        val isPdf = mime == "application/pdf" || extension == "pdf"
        val isText = mime.startsWith("text/") || extension in setOf("txt", "md", "markdown", "csv", "log")
        require(isPdf || isText) { "Choose a PDF, TXT, Markdown, CSV or LOG file." }

        val size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        require(size <= MAX_INPUT_BYTES || size < 0L) { "File is too large. Maximum supported size is 20 MB." }

        val extracted = resolver.openInputStream(uri)?.use { input ->
            if (isPdf) {
                PDFBoxResourceLoader.init(context.applicationContext)
                PDDocument.load(input).use { document ->
                    require(document.numberOfPages <= MAX_PDF_PAGES) {
                        "PDF has too many pages. Maximum supported pages: $MAX_PDF_PAGES."
                    }
                    PDFTextStripper().getText(document).take(MAX_EXTRACTED_CHARS)
                }
            } else {
                val bytes = readLimited(input, MAX_INPUT_BYTES.toInt() + 1)
                require(bytes.size <= MAX_INPUT_BYTES) { "Text file is too large. Maximum supported size is 20 MB." }
                bytes.toString(Charsets.UTF_8).take(MAX_EXTRACTED_CHARS)
            }
        } ?: error("Could not open the selected document.")

        val cleaned = extracted.replace("\u0000", "").trim()
        require(cleaned.isNotBlank()) {
            if (isPdf) "No selectable text was found in this PDF. Scanned-image OCR is not included yet."
            else "The selected text file is empty."
        }

        ImportedDocument(
            id = UUID.randomUUID().toString(),
            title = displayName,
            mimeType = if (isPdf) "application/pdf" else mime.ifBlank { "text/plain" },
            sourceUri = uri.toString(),
            extractedText = cleaned,
            characterCount = cleaned.length
        )
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val remaining = maxBytes - output.size()
            if (remaining <= 0) break
            val count = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (count < 0) break
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun queryDisplayName(uri: Uri): String? {
        val projection = arrayOf(android.provider.OpenableColumns.DISPLAY_NAME)
        return context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        }
    }
}
