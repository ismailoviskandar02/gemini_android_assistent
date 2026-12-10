package com.example.aiassistant.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.aiassistant.data.local.entity.TokenUsageEntity
import kotlinx.coroutines.flow.Flow

data class FeatureUsageAggregate(
    val feature: String,
    val totalTokens: Int,
)

@Dao
interface TokenUsageDao {

    @Insert
    suspend fun insert(entity: TokenUsageEntity)

    @Query("SELECT COALESCE(SUM(totalTokenCount), 0) FROM token_usage WHERE timestamp >= :sinceMillis")
    fun observeTotalTokensSince(sinceMillis: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(totalTokenCount), 0) FROM token_usage")
    fun observeTotalTokensAllTime(): Flow<Int>

    @Query(
        """
        SELECT feature, COALESCE(SUM(totalTokenCount), 0) AS totalTokens
        FROM token_usage
        WHERE timestamp >= :sinceMillis
        GROUP BY feature
        ORDER BY totalTokens DESC
        """
    )
    fun observeBreakdownByFeatureSince(sinceMillis: Long): Flow<List<FeatureUsageAggregate>>

    @Query(
        """
        SELECT COALESCE(SUM(promptTokenCount), 0)
        FROM token_usage
        WHERE timestamp >= :sinceMillis
        """
    )
    fun observePromptTokensSince(sinceMillis: Long): Flow<Int>

    @Query(
        """
        SELECT COALESCE(SUM(candidatesTokenCount), 0)
        FROM token_usage
        WHERE timestamp >= :sinceMillis
        """
    )
    fun observeCandidateTokensSince(sinceMillis: Long): Flow<Int>

    /** One-shot (non-reactive) variants, used for cost-estimate snapshots/exports. */
    @Query("SELECT COALESCE(SUM(promptTokenCount), 0) FROM token_usage WHERE timestamp >= :sinceMillis")
    suspend fun getPromptTokensSince(sinceMillis: Long): Int

    @Query("SELECT COALESCE(SUM(candidatesTokenCount), 0) FROM token_usage WHERE timestamp >= :sinceMillis")
    suspend fun getCandidateTokensSince(sinceMillis: Long): Int
}
