package com.englishunlocked.vocabulary.infrastructure

import com.englishunlocked.vocabulary.application.DeckRepository
import com.englishunlocked.vocabulary.domain.Deck
import com.englishunlocked.vocabulary.domain.DeckDetails
import com.englishunlocked.vocabulary.domain.DeckId
import com.englishunlocked.vocabulary.domain.OwnerId
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.DECK
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.VOCABULARY_ITEM
import com.englishunlocked.vocabulary.infrastructure.jooq.tables.records.DeckRecord
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Repository
import java.time.Clock
import java.time.ZoneOffset

@Repository
class JooqDeckRepository(
    private val contexts: ObjectProvider<DSLContext>,
    private val clock: Clock,
) : DeckRepository {
    private val db get() = contexts.getObject()

    private fun visible(owner: OwnerId) = DECK.USER_ID.eq(owner.value).and(DECK.DELETED_AT.isNull)

    private fun target(
        owner: OwnerId,
        id: DeckId,
    ) = visible(owner).and(DECK.ID.eq(id.value))

    private fun toDeck(row: DeckRecord) = Deck(DeckId(row.id), DeckDetails(row.name, row.description))

    override fun list(owner: OwnerId): List<Deck> =
        db
            .selectFrom(DECK)
            .where(visible(owner))
            .orderBy(DECK.CREATED_AT, DECK.ID)
            .fetch(::toDeck)

    override fun find(
        owner: OwnerId,
        id: DeckId,
    ): Deck? = db.selectFrom(DECK).where(target(owner, id)).fetchOne(::toDeck)

    override fun lock(
        owner: OwnerId,
        id: DeckId,
    ): Boolean =
        db
            .select(DECK.ID)
            .from(DECK)
            .where(target(owner, id))
            .forUpdate()
            .fetchOne() != null

    override fun insert(
        owner: OwnerId,
        deck: Deck,
    ) {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        db
            .insertInto(DECK)
            .set(DECK.ID, deck.id.value)
            .set(DECK.USER_ID, owner.value)
            .set(DECK.NAME, deck.details.name)
            .set(DECK.DESCRIPTION, deck.details.description)
            .set(DECK.CREATED_AT, now)
            .set(DECK.UPDATED_AT, now)
            .execute()
    }

    override fun update(
        owner: OwnerId,
        deck: Deck,
    ): Boolean =
        db
            .update(DECK)
            .set(DECK.NAME, deck.details.name)
            .set(DECK.DESCRIPTION, deck.details.description)
            .set(DECK.UPDATED_AT, clock.instant().atOffset(ZoneOffset.UTC))
            .where(target(owner, deck.id))
            .execute() == 1

    override fun delete(
        owner: OwnerId,
        id: DeckId,
    ): Boolean {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        val deleted =
            db
                .update(DECK)
                .set(DECK.DELETED_AT, now)
                .set(DECK.UPDATED_AT, now)
                .where(target(owner, id))
                .execute() == 1
        if (deleted) {
            db
                .update(VOCABULARY_ITEM)
                .set(VOCABULARY_ITEM.DELETED_AT, now)
                .set(VOCABULARY_ITEM.UPDATED_AT, now)
                .where(VOCABULARY_ITEM.DECK_ID.eq(id.value))
                .and(VOCABULARY_ITEM.USER_ID.eq(owner.value))
                .and(VOCABULARY_ITEM.DELETED_AT.isNull)
                .execute()
        }
        return deleted
    }
}
