package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.domain.BudgetGuard
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.OffsetDateTime

class BudgetGuardTest {
    @Test
    fun comparesUnroundedUsageAgainstLimit() {
        val limit = "1.00".toBigDecimal()
        BudgetGuard.exceeded("0.999999".toBigDecimal(), limit) shouldBe false
        BudgetGuard.exceeded("1.000000".toBigDecimal(), limit) shouldBe false
        BudgetGuard.exceeded("1.000001".toBigDecimal(), limit) shouldBe true
    }

    @Test
    fun usesUtcCalendarAcrossLeapDay() {
        val now = OffsetDateTime.parse("2024-03-01T00:15:00+07:00")
        BudgetGuard.periodStart(now, "DAILY") shouldBe OffsetDateTime.parse("2024-02-29T00:00:00Z")
        BudgetGuard.periodStart(now, "MONTHLY") shouldBe OffsetDateTime.parse("2024-02-01T00:00:00Z")
        assertThrows<IllegalStateException> { BudgetGuard.periodStart(now, "WEEKLY") }
    }
}
