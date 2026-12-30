package com.englishunlocked.learner.domain

import com.englishunlocked.platform.error.InvalidRequestException
import java.math.BigDecimal

@JvmInline
value class DesiredRetention private constructor(
    val percent: Int,
) {
    val ratio: Double get() = percent / PERCENT_DIVISOR

    val decimal: BigDecimal get() = BigDecimal.valueOf(percent.toLong(), SCALE)

    companion object {
        const val DEFAULT_PERCENT = 90
        const val MIN_PERCENT = 80
        const val MAX_PERCENT = 97
        private const val SCALE = 2
        private const val PERCENT_DIVISOR = 100.0
        private val MIN_DECIMAL = BigDecimal.valueOf(MIN_PERCENT.toLong(), SCALE)
        private val MAX_DECIMAL = BigDecimal.valueOf(MAX_PERCENT.toLong(), SCALE)

        val DEFAULT = DesiredRetention(DEFAULT_PERCENT)

        fun ofRatio(value: Double): DesiredRetention {
            if (!value.isFinite()) throw InvalidRequestException()
            return from(BigDecimal.valueOf(value).stripTrailingZeros())
        }

        fun ofDecimal(value: BigDecimal): DesiredRetention = from(value.stripTrailingZeros())

        private fun from(normalized: BigDecimal): DesiredRetention {
            if (normalized < MIN_DECIMAL || normalized > MAX_DECIMAL || normalized.scale() > SCALE) {
                throw InvalidRequestException()
            }
            return DesiredRetention(normalized.movePointRight(SCALE).intValueExact())
        }
    }
}
