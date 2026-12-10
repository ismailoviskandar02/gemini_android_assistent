package com.example.aiassistant.data.repository

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.dao.FeatureUsageAggregate
import com.example.aiassistant.data.local.dao.TokenUsageDao
import com.example.aiassistant.data.local.entity.TokenUsageEntity
import com.example.aiassistant.data.remote.dto.GeminiUsageMetadata
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class TokenUsageRepository(private val dao: TokenUsageDao) {

    suspend fun record(
        feature: String,
        modelName: String,
        usage: GeminiUsageMetadata,
    ) {
        dao.insert(
            TokenUsageEntity(
                timestamp = System.currentTimeMillis(),
                feature = feature,
                modelName = modelName,
                promptTokenCount = usage.promptTokenCount,
                candidatesTokenCount = usage.candidatesTokenCount,
                totalTokenCount = usage.totalTokenCount,
            )
        )
    }

    fun observeTotalToday(): Flow<Int> = dao.observeTotalTokensSince(startOfTodayMillis())
    fun observeTotalThisWeek(): Flow<Int> = dao.observeTotalTokensSince(startOfWeekMillis())
    fun observeTotalThisMonth(): Flow<Int> = dao.observeTotalTokensSince(startOfMonthMillis())
    fun observeTotalAllTime(): Flow<Int> = dao.observeTotalTokensAllTime()

    fun observeBreakdownByFeatureThisMonth(): Flow<List<FeatureUsageAggregate>> =
        dao.observeBreakdownByFeatureSince(startOfMonthMillis())

    /**
     * Примерная оценка стоимости в USD на основе [AppConfig.defaultPricing].
     * Это ОЦЕНКА, а не точная цифра — использует агрегированные prompt/candidate
     * токены за период и статичный конфиг цены с датой последней сверки.
     */
    suspend fun estimateCostUsdSince(
        sinceMillis: Long,
        pricing: AppConfig.PricingConfig = AppConfig.defaultPricing,
    ): Double {
        val promptTokens = dao.getPromptTokensSince(sinceMillis)
        val candidateTokens = dao.getCandidateTokensSince(sinceMillis)
        val inputCost = (promptTokens / 1_000_000.0) * pricing.inputPricePerMillionTokensUsd
        val outputCost = (candidateTokens / 1_000_000.0) * pricing.outputPricePerMillionTokensUsd
        return inputCost + outputCost
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun startOfWeekMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun startOfMonthMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
