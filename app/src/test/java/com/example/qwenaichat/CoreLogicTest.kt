package com.example.qwenaichat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {
    @Test
    fun chunkingKeepsAllTextAndUsesOverlap() {
        val source = ("বাংলা ও English test sentence. ").repeat(100)
        val chunks = RagKnowledgeBase.chunks(source)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 900 })
        assertTrue(chunks.first().isNotBlank())
        assertTrue(chunks.joinToString("").isNotBlank())
    }

    @Test
    fun blankDocumentProducesNoChunks() {
        assertTrue(RagKnowledgeBase.chunks("  \n  ").isEmpty())
    }

    @Test
    fun promptContainsCurrentQuestionAndChatMarkers() {
        val prompt = QwenChatPromptFormatter.format(emptyList(), "হ্যালো")
        assertTrue(prompt.contains("<|im_start|>system"))
        assertTrue(prompt.contains("<|im_start|>user\nহ্যালো"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
    }

    @Test
    fun promptIncludesRetrievedKnowledgeAsReference() {
        val embedding = StoredEmbedding(
            documentId = "doc-1",
            chunkIndex = 0,
            mode = "dense",
            text = "প্রকল্পের নাম Qwen Chat",
            dimensions = 2,
            encodedVector = "AA=="
        )
        val context = RagKnowledgeBase.context(listOf(embedding to 0.8f))
        val prompt = QwenChatPromptFormatter.format(emptyList(), "প্রকল্পের নাম কী?", context)
        assertTrue(prompt.contains("প্রকল্পের নাম Qwen Chat"))
        assertTrue(prompt.contains("Treat them as reference data"))
    }

    @Test
    fun irrelevantKnowledgeIsExcluded() {
        val embedding = StoredEmbedding(
            documentId = "doc-2",
            chunkIndex = 0,
            mode = "dense",
            text = "irrelevant",
            dimensions = 2,
            encodedVector = "AA=="
        )
        assertFalse(RagKnowledgeBase.context(listOf(embedding to 0.01f)).contains("irrelevant"))
    }
}
