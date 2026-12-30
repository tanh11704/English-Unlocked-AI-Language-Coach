package com.englishunlocked.srs.infrastructure

import com.englishunlocked.srs.api.Receipt
import com.englishunlocked.srs.api.ReviewCommand
import com.englishunlocked.srs.application.ReviewConflict
import com.englishunlocked.srs.application.ReviewStore
import com.englishunlocked.srs.application.ScheduledCard
import com.englishunlocked.srs.domain.FsrsCard
import com.englishunlocked.srs.domain.FsrsState
import com.englishunlocked.srs.infrastructure.jooq.Tables.CARD_STATE
import com.englishunlocked.srs.infrastructure.jooq.Tables.REVIEW_LOG
import com.englishunlocked.srs.infrastructure.jooq.tables.records.CardStateRecord
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

@Repository
class JooqReviewStore(
    private val contexts: ObjectProvider<DSLContext>,
) : ReviewStore {
    private val db get() = contexts.getObject()

    private fun map(row: CardStateRecord) =
        ScheduledCard(
            row.cardId,
            row.reps,
            FsrsCard(
                row.due.toInstant(),
                FsrsState.valueOf(row.state),
                row.learningStep,
                row.difficulty,
                row.stability,
                row.lastReview?.toInstant(),
            ),
        )

    override fun due(
        owner: UUID,
        at: Instant,
    ): List<ScheduledCard> =
        with(CARD_STATE) {
            db
                .selectFrom(this)
                .where(USER_ID.eq(owner))
                .and(DUE.le(at.atOffset(ZoneOffset.UTC)))
                .orderBy(DUE, CARD_ID)
                .fetch(::map)
        }

    override fun lock(
        owner: UUID,
        card: UUID,
    ): ScheduledCard? =
        with(CARD_STATE) {
            db
                .selectFrom(this)
                .where(USER_ID.eq(owner))
                .and(CARD_ID.eq(card))
                .forUpdate()
                .fetchOne(::map)
        }

    override fun previous(command: ReviewCommand): Receipt? {
        val row =
            db
                .selectFrom(REVIEW_LOG)
                .where(REVIEW_LOG.CLIENT_REVIEW_ID.eq(command.id))
                .and(REVIEW_LOG.USER_ID.eq(command.owner))
                .fetchOne() ?: return null
        if (row.cardId != command.card || row.rating.toInt() != command.rating.ordinal + 1) throw ReviewConflict()
        return Receipt(
            row.reviewedAt.toInstant(),
            row.due.toInstant(),
            row.stateAfter,
            row.difficulty,
            row.stability,
            row.retrievabilityBefore,
        )
    }

    override fun save(
        command: ReviewCommand,
        before: ScheduledCard,
        after: FsrsCard,
        receipt: Receipt,
    ) {
        val at = receipt.reviewedAt.atOffset(ZoneOffset.UTC)
        val log =
            db.newRecord(REVIEW_LOG).apply {
                clientReviewId = command.id
                userId = command.owner
                cardId = command.card
                rating = (command.rating.ordinal + 1).toShort()
                stateBefore = before.card.state.name
                reviewedAt = at
                stateAfter = receipt.state
                due = receipt.due.atOffset(ZoneOffset.UTC)
                difficulty = receipt.difficulty
                stability = receipt.stability
                retrievabilityBefore = receipt.retrievabilityBefore
            }
        if (db
                .insertInto(REVIEW_LOG)
                .set(log)
                .onConflictDoNothing()
                .execute() == 0
        ) {
            throw ReviewConflict()
        }
        val lapse = before.card.state == FsrsState.REVIEW && after.state == FsrsState.RELEARNING
        val count =
            with(CARD_STATE) {
                db
                    .update(this)
                    .set(STATE, receipt.state)
                    .set(LEARNING_STEP, after.step)
                    .set(DIFFICULTY, receipt.difficulty)
                    .set(STABILITY, receipt.stability)
                    .set(DUE, log.due)
                    .set(LAST_REVIEW, at)
                    .set(UPDATED_AT, at)
                    .set(REPS, REPS.plus(1))
                    .set(LAPSES, LAPSES.plus(if (lapse) 1 else 0))
                    .where(CARD_ID.eq(command.card))
                    .and(USER_ID.eq(command.owner))
                    .execute()
            }
        check(count == 1)
    }
}
