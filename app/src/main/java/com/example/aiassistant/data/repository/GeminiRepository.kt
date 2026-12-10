package com.example.aiassistant.data.repository

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.remote.GeminiApiService
import com.example.aiassistant.data.remote.dto.GeminiContent
import com.example.aiassistant.data.remote.dto.GeminiEmbedRequest
import com.example.aiassistant.data.remote.dto.GeminiGenerateRequest
import com.example.aiassistant.data.remote.dto.GeminiGenerationConfig
import com.example.aiassistant.data.remote.dto.GeminiPart
import com.example.aiassistant.data.security.ApiKeyManager

sealed class GeminiCallResult {
    data class Success(val text: String) : GeminiCallResult()
    data class Error(val message: String) : GeminiCallResult()
}

sealed class GeminiEmbedResult {
    data class Success(val values: FloatArray) : GeminiEmbedResult()
    data class Error(val message: String) : GeminiEmbedResult()
}

sealed class ApiKeyValidationResult {
    object Valid : ApiKeyValidationResult()
    data class Invalid(val message: String) : ApiKeyValidationResult()
}

/**
 * Единая точка вызова Gemini "generateContent". Каждая фича (суммаризация,
 * дайджест, классификатор и т.д.) вызывает [generateText] с СВОИМ подготовленным
 * текстом (не всей БД целиком — см. ARCHITECTURE.md, раздел 6 про приватность)
 * и своим [feature]-тегом для журнала токенов.
 */
class GeminiRepository(
    private val apiService: GeminiApiService,
    private val apiKeyManager: ApiKeyManager,
    private val tokenUsageRepository: TokenUsageRepository,
) {

    suspend fun validateApiKey(candidateKey: String): ApiKeyValidationResult {
        return try {
            val response = apiService.listModels(apiKey = candidateKey)
            if (response.models.isNotEmpty()) {
                ApiKeyValidationResult.Valid
            } else {
                ApiKeyValidationResult.Invalid(
                    "Ключ принят сервером, но список моделей пуст — проверьте, что ключ активен."
                )
            }
        } catch (e: retrofit2.HttpException) {
            val message = when (e.code()) {
                400, 401, 403 -> "Ключ недействителен или не имеет доступа к Gemini API. Проверьте ключ в Google AI Studio."
                429 -> "Превышен лимит запросов для этого ключа. Попробуйте позже."
                else -> "Ошибка сервера Gemini (HTTP ${e.code()}). Попробуйте позже."
            }
            ApiKeyValidationResult.Invalid(message)
        } catch (e: java.io.IOException) {
            ApiKeyValidationResult.Invalid("Нет соединения с интернетом. Проверьте подключение и попробуйте снова.")
        }
    }

    suspend fun generateText(
        prompt: String,
        feature: String,
        model: String = AppConfig.GEMINI_MODEL_DEFAULT,
        jsonMode: Boolean = false,
    ): GeminiCallResult {
        val apiKey = apiKeyManager.getKey()
            ?: return GeminiCallResult.Error("API-ключ не задан. Откройте Настройки → API-ключ.")

        return try {
            val request = GeminiGenerateRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
                generationConfig = if (jsonMode) {
                    GeminiGenerationConfig(responseMimeType = "application/json")
                } else {
                    null
                },
            )
            val response = apiService.generateContent(model = model, apiKey = apiKey, request = request)

            response.usageMetadata?.let { usage ->
                tokenUsageRepository.record(feature = feature, modelName = model, usage = usage)
            }

            val text = response.candidates.firstOrNull()
                ?.content
                ?.parts
                ?.joinToString(separator = "") { it.text }
                ?: ""

            if (text.isBlank()) {
                GeminiCallResult.Error("Gemini вернул пустой ответ (finishReason=${response.candidates.firstOrNull()?.finishReason}).")
            } else {
                GeminiCallResult.Success(text)
            }
        } catch (e: retrofit2.HttpException) {
            GeminiCallResult.Error("Ошибка Gemini API: HTTP ${e.code()}")
        } catch (e: java.io.IOException) {
            GeminiCallResult.Error("Нет соединения с интернетом.")
        }
    }

    /**
     * Эмбеддинг текста для кластеризации (Этап 5) / семантического поиска (Этап 6).
     *
     * ВАЖНО про счётчик токенов: в отличие от generateContent, ответ embedContent
     * НЕ содержит usageMetadata (проверено по официальной документации на момент
     * реализации Этапа 5) — поэтому здесь намеренно ничего не пишется в
     * TokenUsageRepository. Это честнее, чем оценивать токены на глаз и показывать
     * пользователю цифру, которая выглядит официальной, но ей не является. Если
     * Google в будущем добавит usageMetadata в этот эндпоинт — досюда достаточно
     * добавить запись по аналогии с generateText.
     */
    suspend fun generateEmbedding(
        text: String,
        model: String = AppConfig.GEMINI_EMBEDDING_MODEL_DEFAULT,
        taskType: String = "CLUSTERING",
    ): GeminiEmbedResult {
        val apiKey = apiKeyManager.getKey()
            ?: return GeminiEmbedResult.Error("API-ключ не задан. Откройте Настройки → API-ключ.")

        return try {
            val request = GeminiEmbedRequest(
                model = "models/$model",
                content = GeminiContent(parts = listOf(GeminiPart(text = text))),
                taskType = taskType,
            )
            val response = apiService.embedContent(model = model, apiKey = apiKey, request = request)
            val values = response.embedding?.values

            if (values.isNullOrEmpty()) {
                GeminiEmbedResult.Error("Gemini вернул пустой эмбеддинг.")
            } else {
                GeminiEmbedResult.Success(values.toFloatArray())
            }
        } catch (e: retrofit2.HttpException) {
            GeminiEmbedResult.Error("Ошибка Gemini API: HTTP ${e.code()}")
        } catch (e: java.io.IOException) {
            GeminiEmbedResult.Error("Нет соединения с интернетом.")
        }
    }
}
