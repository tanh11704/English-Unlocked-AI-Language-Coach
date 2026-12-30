package com.englishunlocked.srs.domain

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.round

// FSRS-5, py-fsrs 5.1.3. See tests/fsrs/LICENSE-py-fsrs.
// Preserve reference weight indices and fuzz breakpoints for comparison with Swift.
@Suppress("MagicNumber")
internal object Fsrs5 {
    private val w =
        doubleArrayOf(
            0.40255,
            1.18385,
            3.173,
            15.69105,
            7.1949,
            0.5345,
            1.4604,
            0.0046,
            1.54575,
            0.1192,
            1.01925,
            1.9395,
            0.11,
            0.29605,
            2.2698,
            0.2315,
            2.9898,
            0.51655,
            0.6621,
        )
    private const val MAX_DAYS = 36500.0
    private val factor = 0.9.pow(-2.0) - 1

    fun retrievability(
        days: Long,
        stability: Double,
    ): Double = (1 + factor * days / stability).pow(-0.5)

    fun initialStability(rating: Rating): Double = w[rating.ordinal]

    private fun initialDifficulty(rating: Rating): Double = (w[4] - exp(w[5] * rating.ordinal) + 1).coerceIn(1.0, 10.0)

    fun difficulty(
        previous: Double?,
        rating: Rating,
    ): Double {
        if (previous == null) return initialDifficulty(rating)
        val delta = -w[6] * (rating.ordinal - Rating.GOOD.ordinal)
        val damped = previous + (10 - previous) * delta / 9
        return (w[7] * initialDifficulty(Rating.EASY) + (1 - w[7]) * damped).coerceIn(1.0, 10.0)
    }

    fun stability(
        s: Double,
        d: Double,
        r: Double,
        days: Long,
        rating: Rating,
    ): Double {
        if (days == 0L) return s * exp(w[17] * (rating.ordinal - Rating.GOOD.ordinal + w[18]))
        return if (rating == Rating.AGAIN) {
            val forgotten = w[11] * d.pow(-w[12]) * ((s + 1).pow(w[13]) - 1) * exp((1 - r) * w[14])
            minOf(forgotten, s / exp(w[17] * w[18]))
        } else {
            recallStability(s, d, r, rating)
        }
    }

    private fun recallStability(
        s: Double,
        d: Double,
        r: Double,
        rating: Rating,
    ): Double {
        val modifier =
            when (rating) {
                Rating.HARD -> w[15]
                Rating.EASY -> w[16]
                else -> 1.0
            }
        val growth = exp(w[8]) * (11 - d) * s.pow(-w[9]) * (exp((1 - r) * w[10]) - 1)
        return s * (1 + growth * modifier)
    }

    fun interval(
        stability: Double,
        retention: Double,
        draw: Double,
    ): Long {
        val days = round(stability / factor * (retention.pow(-2.0) - 1)).coerceIn(1.0, MAX_DAYS)
        if (days < 2.5) return days.toLong()
        var delta = 1 + 0.15 * (minOf(days, 7.0) - 2.5)
        delta += 0.1 * maxOf(0.0, minOf(days, 20.0) - 7)
        delta += 0.05 * maxOf(0.0, days - 20)
        val lower = maxOf(2.0, round(days - delta))
        val upper = minOf(MAX_DAYS, round(days + delta))
        return minOf(MAX_DAYS, round(draw * (upper - lower + 1) + lower)).toLong()
    }
}
