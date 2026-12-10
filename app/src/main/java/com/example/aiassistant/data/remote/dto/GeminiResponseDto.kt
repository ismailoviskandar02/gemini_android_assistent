package com.example.aiassistant.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val usageMetadata: GeminiUsageMetadata? = null,
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null,
)

/**
 * Соответствует полю usageMetadata в ответе Gemini API.
 * Обязательно парсится и сохраняется в TokenUsageEntity при каждом вызове —
 * это единственный источник правды для экрана "Использование токенов".
 */
@Serializable
data class GeminiUsageMetadata(
    val promptTokenCount: Int = 0,
    val candidatesTokenCount: Int = 0,
    val totalTokenCount: Int = 0,
)

/** Ответ на GET /v1beta/models — используется для валидации ключа на онбординге. */
@Serializable
data class GeminiListModelsResponse(
    val models: List<GeminiModelInfo> = emptyList(),
)

@Serializable
data class GeminiModelInfo(
    val name: String,
)
