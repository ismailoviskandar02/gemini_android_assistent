package com.example.aiassistant.data.remote

import com.example.aiassistant.config.AppConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Единая точка построения Retrofit-клиента к Gemini REST API.
 * Логирующий интерцептор маскирует query-параметр `key`, чтобы сам API-ключ
 * никогда не попадал в logcat даже в debug-сборке.
 */
object GeminiClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val keyMaskingLoggingInterceptor = HttpLoggingInterceptor { message ->
        android.util.Log.d("GeminiHttp", redactApiKey(message))
    }.apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private fun redactApiKey(message: String): String =
        message.replace(Regex("key=[^&\\s\"']+"), "key=***REDACTED***")

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(keyMaskingLoggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AppConfig.GEMINI_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
            .create(GeminiApiService::class.java)
    }
}
