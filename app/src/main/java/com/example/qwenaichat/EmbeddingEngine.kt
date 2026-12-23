package com.example.qwenaichat

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.math.sqrt

enum class EmbeddingMode(val settingValue: String) {
    DENSE("Dense local vectors"),
    SPARSE("Sparse token vectors");

    companion object {
        fun fromSetting(value: String): EmbeddingMode =
            if (value == SPARSE.settingValue) SPARSE else DENSE
    }
}

data class LocalEmbedding(
    val mode: EmbeddingMode,
    val dimensions: Int,
    val encodedVector: String
) {
    fun decode(): FloatArray {
        val bytes = Base64.getDecoder().decode(encodedVector)
        require(bytes.size == dimensions * Float.SIZE_BYTES) { "Invalid embedding vector size." }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(dimensions) { buffer.float }
    }
}

/** Lightweight offline lexical vectors; these are not transformer semantic embeddings. */
object LocalEmbeddingEngine {
    private const val DENSE_DIMENSIONS = 384
    private const val SPARSE_DIMENSIONS = 2_048

    fun embed(text: String, mode: EmbeddingMode): LocalEmbedding {
        require(text.isNotBlank()) { "Text to embed cannot be blank." }
        val vector = when (mode) {
            EmbeddingMode.DENSE -> denseVector(text)
            EmbeddingMode.SPARSE -> sparseVector(text)
        }
        return LocalEmbedding(mode, vector.size, encode(normalize(vector)))
    }

    fun cosineSimilarity(first: LocalEmbedding, second: LocalEmbedding): Float {
        require(first.mode == second.mode && first.dimensions == second.dimensions) {
            "Only embeddings created with the same local method can be compared."
        }
        val a = first.decode()
        val b = second.decode()
        return a.indices.sumOf { (a[it] * b[it]).toDouble() }.toFloat().coerceIn(-1f, 1f)
    }

    private fun denseVector(text: String): FloatArray {
        val vector = FloatArray(DENSE_DIMENSIONS)
        val words = tokens(text)
        for (word in words) addFeature(vector, "w:$word", 1f)
        for (word in words) {
            val padded = "^" + word + "$"
            if (padded.length >= 3) {
                for (index in 0..padded.length - 3) {
                    addFeature(vector, "c:" + padded.substring(index, index + 3), 0.35f)
                }
            }
        }
        return vector
    }

    private fun sparseVector(text: String): FloatArray {
        val vector = FloatArray(SPARSE_DIMENSIONS)
        for (token in tokens(text)) addFeature(vector, "t:" + token, 1f)
        return vector
    }

    private fun tokens(text: String): List<String> =
        Regex("[\\p{L}\\p{N}]+").findAll(text.lowercase())
            .map { it.value }
            .filter { it.length <= 64 }
            .toList()

    private fun addFeature(vector: FloatArray, feature: String, weight: Float) {
        val hash = feature.hashCode()
        val index = (hash and Int.MAX_VALUE) % vector.size
        val sign = if ((hash ushr 1) and 1 == 0) 1f else -1f
        vector[index] += sign * weight
    }

    private fun normalize(vector: FloatArray): FloatArray {
        val norm = sqrt(vector.sumOf { (it * it).toDouble() }).toFloat()
        if (norm > 0f) for (index in vector.indices) vector[index] /= norm
        return vector
    }

    private fun encode(vector: FloatArray): String {
        val buffer = ByteBuffer.allocate(vector.size * Float.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        for (value in vector) buffer.putFloat(value)
        return Base64.getEncoder().encodeToString(buffer.array())
    }
}
