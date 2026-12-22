package com.englishunlocked.identity.domain

import java.time.Duration
import java.time.Instant

/** Giới hạn thư theo email, tính chung mọi registrationId: 1/60s, 5/giờ, 10/ngày. */
object EmailSendPolicy {
    private const val COOLDOWN_SECONDS = 60L
    val COOLDOWN: Duration = Duration.ofSeconds(COOLDOWN_SECONDS)
    const val MAX_PER_HOUR = 5
    const val MAX_PER_DAY = 10
    val LOOKBACK: Duration = Duration.ofDays(1)
    private val HOUR: Duration = Duration.ofHours(1)

    fun check(
        sentAt: List<Instant>,
        now: Instant,
    ): SendDecision {
        val waits =
            listOfNotNull(
                sentAt.maxOrNull()?.let { last -> waitUntil(last.plus(COOLDOWN), now) },
                windowWait(sentAt, now, HOUR, MAX_PER_HOUR),
                windowWait(sentAt, now, LOOKBACK, MAX_PER_DAY),
            )
        val longest = waits.maxOrNull() ?: return SendDecision.Allowed
        return SendDecision.Denied(longest)
    }

    /** Thời gian còn chờ, hoặc null nếu cửa sổ chưa đầy. */
    private fun windowWait(
        sentAt: List<Instant>,
        now: Instant,
        window: Duration,
        max: Int,
    ): Duration? {
        val inWindow = sentAt.filter { it.isAfter(now.minus(window)) }.sorted()
        if (inWindow.size < max) return null
        return waitUntil(inWindow[inWindow.size - max].plus(window), now)
    }

    private fun waitUntil(
        allowedAt: Instant,
        now: Instant,
    ): Duration? = if (allowedAt.isAfter(now)) Duration.between(now, allowedAt) else null
}

sealed interface SendDecision {
    val retryAfter: Duration

    data object Allowed : SendDecision {
        override val retryAfter: Duration = Duration.ZERO
    }

    data class Denied(
        override val retryAfter: Duration,
    ) : SendDecision
}
