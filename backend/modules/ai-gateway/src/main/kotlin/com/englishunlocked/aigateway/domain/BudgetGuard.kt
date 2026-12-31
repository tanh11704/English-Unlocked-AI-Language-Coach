package com.englishunlocked.aigateway.domain

import java.math.BigDecimal
import java.time.OffsetDateTime
import java.time.ZoneOffset

object BudgetGuard {
    fun exceeded(
        spent: BigDecimal,
        limit: BigDecimal,
    ): Boolean = spent > limit

    fun periodStart(
        now: OffsetDateTime,
        period: String,
    ): OffsetDateTime {
        val today = now.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate()
        val start =
            when (period) {
                "DAILY" -> today
                "MONTHLY" -> today.withDayOfMonth(1)
                else -> error("Unknown budget period")
            }
        return start.atStartOfDay().atOffset(ZoneOffset.UTC)
    }
}
