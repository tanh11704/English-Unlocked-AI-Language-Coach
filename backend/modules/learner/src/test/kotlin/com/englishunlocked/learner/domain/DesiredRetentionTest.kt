package com.englishunlocked.learner.domain

import com.englishunlocked.platform.error.InvalidRequestException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class DesiredRetentionTest {
    @Test
    fun defaultsToNinetyPercent() {
        assertEquals(90, DesiredRetention.DEFAULT.percent)
        assertEquals(0.90, DesiredRetention.DEFAULT.ratio)
        assertEquals(BigDecimal("0.90"), DesiredRetention.DEFAULT.decimal)
    }

    @Test
    fun acceptsWholePercentRange() {
        for (percent in 80..97) {
            val decimal = BigDecimal.valueOf(percent.toLong(), 2)
            val fromRatio = DesiredRetention.ofRatio(percent / 100.0)
            val fromDecimal = DesiredRetention.ofDecimal(decimal)
            assertEquals(percent, fromRatio.percent)
            assertEquals(decimal, fromRatio.decimal)
            assertEquals(percent / 100.0, fromRatio.ratio)
            assertEquals(fromRatio, fromDecimal)
        }
    }

    @Test
    fun rejectsOutOfRangeAndInvalidRatios() {
        for (value in listOf(
            0.79,
            0.98,
            0.905,
            0.801,
            0.0,
            -0.90,
            1.0,
            1e20,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
        )) {
            assertThrows<InvalidRequestException> { DesiredRetention.ofRatio(value) }
        }
    }

    @Test
    fun rejectsOutOfRangeAndFractionalDecimals() {
        for (value in listOf("0.79", "0.98", "0.905", "0.801", "0.0", "-0.90", "1.0")) {
            assertThrows<InvalidRequestException> { DesiredRetention.ofDecimal(BigDecimal(value)) }
        }
    }
}
