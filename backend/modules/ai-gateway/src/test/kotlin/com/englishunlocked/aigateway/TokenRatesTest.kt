package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.domain.TokenRates
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TokenRatesTest {
    private val primary = TokenRates("3.00".toBigDecimal(), "6.00".toBigDecimal())

    @Test
    fun acceptsSavingsOnEitherSideWithoutAnIncrease() {
        TokenRates("3".toBigDecimal(), "5.99".toBigDecimal()).cheaperThan(primary) shouldBe true
        TokenRates("2.99".toBigDecimal(), "6".toBigDecimal()).cheaperThan(primary) shouldBe true
        TokenRates("3".toBigDecimal(), "6".toBigDecimal()).cheaperThan(primary) shouldBe false
    }

    @Test
    fun refusesNegativeRates() {
        assertThrows<IllegalArgumentException> { TokenRates((-1).toBigDecimal(), 0.toBigDecimal()) }
        assertThrows<IllegalArgumentException> { TokenRates(0.toBigDecimal(), (-1).toBigDecimal()) }
    }
}
