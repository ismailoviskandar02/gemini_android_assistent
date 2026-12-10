package com.example.aiassistant.data.remote.gmail

import com.example.aiassistant.data.remote.gmail.dto.GmailListMessagesResponse
import com.example.aiassistant.data.remote.gmail.dto.GmailMessageDto
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Прямой REST-клиент к Gmail API (gmail.googleapis.com) — та же логика, что и
 * GeminiApiService (Retrofit + OkHttp), не тяжёлый google-api-services-gmail SDK.
 * Access-токен передаётся в заголовке Authorization: Bearer.
 */
interface GmailApiService {

    @GET("gmail/v1/users/me/messages")
    suspend fun listMessages(
        @Header("Authorization") bearerToken: String,
        @Query("maxResults") maxResults: Int,
        @Query("q") query: String? = null,
        @Query("pageToken") pageToken: String? = null,
    ): GmailListMessagesResponse

    @GET("gmail/v1/users/me/messages/{id}")
    suspend fun getMessage(
        @Header("Authorization") bearerToken: String,
        @Path("id") messageId: String,
        @Query("format") format: String = "full",
    ): GmailMessageDto
}
