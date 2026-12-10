package com.example.aiassistant.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Запрос к `models/{model}:embedContent`. В отличие от generateContent, здесь
 * нет `contents` (множественное число) — один вызов = один текст на входе
 * (batchEmbedContents существует, но на MVP не используется, см. ClusteringRepository:
 * чаты обычно единицы-десятки, а не тысячи, так что последовательные вызовы проще
 * и не требуют отдельной DTO-ветки).
 *
 * taskType помогает модели строить более качественные эмбеддинги под конкретную
 * задачу — CLUSTERING для группировки чатов (см. официальную документацию
 * ai.google.dev/gemini-api/docs/embeddings).
 */
@Serializable
data class GeminiEmbedRequest(
    val model: String,
    val content: GeminiContent,
    val taskType: String = "CLUSTERING",
)

@Serializable
data class GeminiEmbedResponse(
    val embedding: GeminiEmbeddingValues? = null,
)

@Serializable
data class GeminiEmbeddingValues(
    val values: List<Float> = emptyList(),
)
