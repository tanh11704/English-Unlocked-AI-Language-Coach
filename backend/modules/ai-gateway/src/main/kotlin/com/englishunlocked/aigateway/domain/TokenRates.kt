package com.englishunlocked.aigateway.domain

import java.math.BigDecimal

internal class TokenRates(
    val input: BigDecimal,
    val output: BigDecimal,
) {
    init {
        require(input.signum() >= 0 && output.signum() >= 0)
    }

    fun cheaperThan(other: TokenRates): Boolean =
        input <= other.input && output <= other.output && (input < other.input || output < other.output)
}
