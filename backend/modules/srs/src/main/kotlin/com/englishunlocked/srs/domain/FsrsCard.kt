package com.englishunlocked.srs.domain

import java.time.Duration
import java.time.Instant

enum class FsrsState { NEW, LEARNING, REVIEW, RELEARNING }

enum class Rating { AGAIN, HARD, GOOD, EASY }

data class FsrsCard(
    val due: Instant,
    val state: FsrsState = FsrsState.NEW,
    val step: Int? = null,
    val difficulty: Double? = null,
    val stability: Double? = null,
    val lastReview: Instant? = null,
) {
    fun review(
        rating: Rating,
        at: Instant,
        retention: Double,
        draw: Double,
    ): ReviewResult {
        val days = lastReview?.let { Duration.between(it, at).toDays().coerceAtLeast(0) } ?: 0
        val recall = stability?.let { Fsrs5.retrievability(days, it) } ?: 0.0
        val nextDifficulty = Fsrs5.difficulty(difficulty, rating)
        val nextStability =
            if (stability == null || difficulty == null) {
                Fsrs5.initialStability(rating)
            } else {
                Fsrs5.stability(stability, difficulty, recall, days, rating)
            }
        val schedule =
            learningStep(rating) ?: Schedule(
                FsrsState.REVIEW,
                null,
                Duration.ofDays(Fsrs5.interval(nextStability, retention, draw)),
            )
        val next = FsrsCard(at.plus(schedule.delay), schedule.state, schedule.step, nextDifficulty, nextStability, at)
        return ReviewResult(next, recall)
    }

    private fun learningStep(rating: Rating): Schedule? =
        when (state) {
            FsrsState.NEW, FsrsState.LEARNING ->
                when (rating) {
                    Rating.AGAIN -> first
                    Rating.HARD -> if (step == 1) second else firstHard
                    Rating.GOOD -> if (step == 1) null else second
                    Rating.EASY -> null
                }
            FsrsState.REVIEW -> if (rating == Rating.AGAIN) relearn else null
            FsrsState.RELEARNING ->
                when (rating) {
                    Rating.AGAIN -> relearn
                    Rating.HARD -> relearnHard
                    else -> null
                }
        }

    private data class Schedule(
        val state: FsrsState,
        val step: Int?,
        val delay: Duration,
    )

    private companion object {
        val first = Schedule(FsrsState.LEARNING, 0, Duration.ofMinutes(1))
        val second = Schedule(FsrsState.LEARNING, 1, Duration.ofMinutes(10))
        val firstHard = first.copy(delay = first.delay.plus(second.delay).dividedBy(2))
        val relearn = Schedule(FsrsState.RELEARNING, 0, second.delay)
        val relearnHard = relearn.copy(delay = relearn.delay.multipliedBy(3).dividedBy(2))
    }
}

data class ReviewResult(
    val card: FsrsCard,
    val retrievabilityBefore: Double,
)
