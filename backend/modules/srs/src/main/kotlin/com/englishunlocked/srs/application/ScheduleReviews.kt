package com.englishunlocked.srs.application

import com.englishunlocked.learner.api.ReviewSettingsQueries
import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.NotFoundException
import com.englishunlocked.srs.api.Preview
import com.englishunlocked.srs.api.Receipt
import com.englishunlocked.srs.api.ReviewCommand
import com.englishunlocked.srs.api.ReviewRating
import com.englishunlocked.srs.api.ReviewScheduler
import com.englishunlocked.srs.domain.FsrsCard
import com.englishunlocked.srs.domain.Rating
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.random.Random

class MissingReviewCard : NotFoundException("SRS_CARD_NOT_FOUND", "Không tìm thấy thẻ.")

class ReviewConflict : ConflictException("SRS_REVIEW_CONFLICT", "Lượt ôn đã thay đổi. Hãy tải lại thẻ.")

data class ScheduledCard(
    val id: UUID,
    val reps: Int,
    val card: FsrsCard,
) {
    // Keep the same sample across preview, refresh and submit until this review is saved.
    fun evaluate(
        rating: ReviewRating,
        at: Instant,
        retention: Double,
    ) = card.review(
        Rating.valueOf(rating.name),
        at,
        retention,
        Random(id.hashCode() xor reps).nextDouble(),
    )
}

interface ReviewStore {
    fun due(
        owner: UUID,
        at: Instant,
    ): List<ScheduledCard>

    fun lock(
        owner: UUID,
        card: UUID,
    ): ScheduledCard?

    fun previous(command: ReviewCommand): Receipt?

    fun save(
        command: ReviewCommand,
        before: ScheduledCard,
        after: FsrsCard,
        receipt: Receipt,
    )
}

@Service
class ScheduleReviews(
    private val store: ReviewStore,
    private val settings: ReviewSettingsQueries,
    private val clock: Clock,
) : ReviewScheduler {
    @Transactional(readOnly = true)
    override fun due(owner: UUID): List<Preview> {
        val now = clock.instant()
        val cards = store.due(owner, now)
        if (cards.isEmpty()) return emptyList()
        val retention = settings.desiredRetention(owner)
        return cards.map { row ->
            val intervals =
                ReviewRating.entries.associateWith { rating ->
                    Duration.between(now, row.evaluate(rating, now, retention).card.due).seconds
                }
            Preview(row.id, intervals)
        }
    }

    @Transactional
    override fun submit(command: ReviewCommand): Receipt {
        val row =
            store.lock(command.owner, command.card)
                ?: throw MissingReviewCard()
        store.previous(command)?.let { return it }
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val retention = settings.desiredRetention(command.owner)
        val result = row.evaluate(command.rating, now, retention)
        val next = result.card
        val receipt =
            Receipt(
                now,
                next.due,
                next.state.name,
                requireNotNull(next.difficulty),
                requireNotNull(next.stability),
                result.retrievabilityBefore,
            )
        store.save(command, row, next, receipt)
        return receipt
    }
}
