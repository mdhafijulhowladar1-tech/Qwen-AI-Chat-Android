package com.example.qwenaichat

/** Offline chunking and context selection for retrieval-augmented generation. */
object RagKnowledgeBase {
    private const val CHUNK_SIZE = 900
    private const val OVERLAP = 120

    fun chunks(text: String): List<String> {
        val clean = text.replace("\r\n", "\n").trim()
        if (clean.isBlank()) return emptyList()
        val result = mutableListOf<String>()
        var start = 0
        while (start < clean.length) {
            var end = minOf(start + CHUNK_SIZE, clean.length)
            if (end < clean.length) {
                val boundary = clean.lastIndexOfAny(charArrayOf('\n', '.', '!', '?', '।', ' '), end)
                if (boundary > start + CHUNK_SIZE / 2) end = boundary + 1
            }
            val part = clean.substring(start, end).trim()
            if (part.isNotBlank()) result += part
            if (end >= clean.length) break
            start = (end - OVERLAP).coerceAtLeast(start + 1)
        }
        return result
    }

    fun context(results: List<Pair<StoredEmbedding, Float>>, maxChunks: Int = 4): String =
        results.asSequence().filter { it.second > 0.04f }
            .distinctBy { it.first.documentId to it.first.chunkIndex }
            .sortedByDescending { it.second }.take(maxChunks)
            .mapIndexed { index, result -> "[${index + 1}] ${result.first.text.take(900)}" }
            .joinToString("\n\n")
}
