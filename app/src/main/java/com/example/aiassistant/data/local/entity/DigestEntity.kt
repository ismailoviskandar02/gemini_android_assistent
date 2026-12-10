package com.example.aiassistant.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Один сгенерированный дайджест — либо по расписанию (WorkManager, Этап 3), либо
 * по кнопке "Сформировать сейчас". Окно [windowStartMillis, windowEndMillis) —
 * это диапазон сообщений, которые вошли в суммаризацию (см. DigestRepository).
 *
 * Пустые дайджесты (не было новых сообщений с прошлого раза) НЕ сохраняются сюда —
 * см. DigestRepository.generateDigest — чтобы не засорять историю бесполезными
 * записями и чтобы окно следующей попытки автоматически расширялось.
 */
@Entity(tableName = "digests")
data class DigestEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val generatedAtMillis: Long,
    val windowStartMillis: Long,
    val windowEndMillis: Long,
    val messageCount: Int,
    /** Разбивка по источникам вида "GMAIL:5,TELEGRAM:2" (пусто, если один источник/не важно). */
    val sourceBreakdown: String,
    val summaryText: String,
    val modelName: String,
)
