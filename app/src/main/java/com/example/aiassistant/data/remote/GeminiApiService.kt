package com.example.aiassistant.data.remote

import com.example.aiassistant.data.remote.dto.GeminiEmbedRequest
import com.example.aiassistant.data.remote.dto.GeminiEmbedResponse
import com.example.aiassistant.data.remote.dto.GeminiGenerateRequest
import com.example.aiassistant.data.remote.dto.GeminiGenerateResponse
import com.example.aiassistant.data.remote.dto.GeminiListModelsResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Прямой REST-интерфейс к generativelanguage.googleapis.com.
 * API-ключ передаётся как query-параметр `key`, как того требует Gemini REST API
 * (альтернатива — заголовок `x-goog-api-key`, но query-параметр проще совместить
 * с логированием ошибок без утечки ключа в лог, т.к. интерцептор ниже его маскирует).
 */
interface GeminiApiService {

    @GET("v1beta/models")
    suspend fun listModels(
        @Query("key") apiKey: String,
    ): GeminiListModelsResponse

    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiGenerateRequest,
    ): GeminiGenerateResponse

    /** Этап 5: эмбеддинги для кластеризации чатов / семантического поиска. */
    @POST("v1beta/models/{model}:embedContent")
    suspend fun embedContent(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiEmbedRequest,
    ): GeminiEmbedResponse
}

