package com.example.aiassistant.data.remote.gmail

import com.example.aiassistant.config.AppConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object GmailClient {

    private val json = Json { ignoreUnknownKeys = true }

    // Access-токен идёт в заголовке Authorization, а не в URL — но всё равно не
    // должен попадать в лог целиком, поэтому маскируем его так же, как ключ Gemini.
    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        android.util.Log.d("GmailHttp", redactBearer(message))
    }.apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private fun redactBearer(message: String): String =
        message.replace(Regex("Bearer [^\\s\"']+"), "Bearer ***REDACTED***")

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    val service: GmailApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AppConfig.GMAIL_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GmailApiService::class.java)
    }
}
