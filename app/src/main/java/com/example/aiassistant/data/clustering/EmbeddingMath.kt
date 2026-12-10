package com.example.aiassistant.data.clustering

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Утилиты для хранения эмбеддингов как BLOB в Room и сравнения их между собой.
 * Никакой сторонней векторной библиотеки (см. ARCHITECTURE.md, раздел 3) —
 * для десятков-сотен чатов одного пользователя brute-force O(n²) cosine
 * similarity в памяти занимает миллисекунды.
 */
object EmbeddingMath {

    fun toByteArray(values: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { buffer.putFloat(it) }
        return buffer.array()
    }

    fun toFloatArray(bytes: ByteArray): FloatArray {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val result = FloatArray(bytes.size / 4)
        for (i in result.indices) {
            result[i] = buffer.getFloat(i * 4)
        }
        return result
    }

    /** Косинусное сходство. Возвращает 0f, если один из векторов нулевой (не должно происходить для реальных эмбеддингов). */
    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0f) 0f else dot / denom
    }
}
