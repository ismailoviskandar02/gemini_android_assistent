package com.example.aiassistant.data.remote.gmail.dto

import kotlinx.serialization.Serializable

@Serializable
data class GmailListMessagesResponse(
    val messages: List<GmailMessageRef> = emptyList(),
    val nextPageToken: String? = null,
    val resultSizeEstimate: Int? = null,
)

@Serializable
data class GmailMessageRef(
    val id: String,
    val threadId: String,
)

@Serializable
data class GmailMessageDto(
    val id: String,
    val threadId: String,
    val labelIds: List<String> = emptyList(),
    val snippet: String? = null,
    val internalDate: String? = null, // millis since epoch, как строка
    val payload: GmailPayloadDto? = null,
)

@Serializable
data class GmailPayloadDto(
    val mimeType: String? = null,
    val headers: List<GmailHeaderDto> = emptyList(),
    val body: GmailBodyDto? = null,
    val parts: List<GmailPayloadDto>? = null,
)

@Serializable
data class GmailHeaderDto(
    val name: String,
    val value: String,
)

@Serializable
data class GmailBodyDto(
    val size: Int? = null,
    /** Base64url-encoded, без паддинга (формат Gmail API). */
    val data: String? = null,
)
