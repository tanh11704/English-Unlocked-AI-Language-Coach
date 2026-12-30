package com.englishunlocked.srs.api

import java.time.Instant
import java.util.UUID

enum class ReviewRating { AGAIN, HARD, GOOD, EASY }

data class ReviewCommand(
    val owner: UUID,
    val card: UUID,
    val id: UUID,
    val rating: ReviewRating,
)

data class Preview(
    val card: UUID,
    val intervals: Map<ReviewRating, Long>,
)

data class Receipt(
    val reviewedAt: Instant,
    val due: Instant,
    val state: String,
    val difficulty: Double,
    val stability: Double,
    val retrievabilityBefore: Double,
)

interface ReviewScheduler {
    fun due(owner: UUID): List<Preview>

    fun submit(command: ReviewCommand): Receipt
}
