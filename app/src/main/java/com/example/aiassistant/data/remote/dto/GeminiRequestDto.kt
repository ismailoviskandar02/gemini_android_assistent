package com.example.aiassistant.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null,
)

@Serializable
data class GeminiContent(
    val role: String = "user",
    val parts: List<GeminiPart>,
)

@Serializable
data class GeminiPart(
    val text: String,
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Double? = null,
    val maxOutputTokens: Int? = null,
    /**
     * "application/json" заставляет Gemini вернуть строго валидный JSON без
     * markdown-обёртки (```json ... ```) — используется извлечением напоминаний
     * (Этап 7), где ответ парсится программно, а не показывается как есть.
     * См. https://ai.google.dev/gemini-api/docs/structured-output
     */
    val responseMimeType: String? = null,
)
