package com.englishunlocked.vocabulary.infrastructure

import com.englishunlocked.vocabulary.application.CardRepository
import com.englishunlocked.vocabulary.application.DuplicateItem
import com.englishunlocked.vocabulary.domain.Card
import com.englishunlocked.vocabulary.domain.CardId
import com.englishunlocked.vocabulary.domain.ItemId
import com.englishunlocked.vocabulary.domain.OwnedDeck
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.CARD
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Repository
import java.time.Clock
import java.time.ZoneOffset
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.VOCABULARY_ITEM as ITEM

@Repository
class JooqCardRepository(
    private val contexts: ObjectProvider<DSLContext>,
    private val clock: Clock,
    private val mapper: CardRecordMapper,
) : CardRepository {
    private val db get() = contexts.getObject()

    private fun items(deck: OwnedDeck) =
        ITEM.DECK_ID
            .eq(deck.id.value)
            .and(ITEM.USER_ID.eq(deck.owner.value))
            .and(ITEM.DELETED_AT.isNull)

    private fun visible(deck: OwnedDeck) =
        db
            .select()
            .from(CARD)
            .join(ITEM)
            .on(CARD.ITEM_ID.eq(ITEM.ID))
            .where(items(deck))
            .and(CARD.USER_ID.eq(deck.owner.value))
            .and(CARD.DELETED_AT.isNull)

    override fun list(deck: OwnedDeck): List<Card> =
        visible(deck).orderBy(CARD.CREATED_AT, CARD.ID).fetch(mapper::toCard)

    override fun find(
        deck: OwnedDeck,
        id: CardId,
    ): Card? = visible(deck).and(CARD.ID.eq(id.value)).fetchOne(mapper::toCard)

    override fun hasCloze(
        deck: OwnedDeck,
        item: ItemId,
    ): Boolean = db.fetchExists(visible(deck).and(CARD.ITEM_ID.eq(item.value)).and(CARD.CARD_TYPE.eq("CLOZE")))

    override fun insert(
        deck: OwnedDeck,
        cards: List<Card>,
    ) {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        val first = cards.first()
        uniqueItem {
            db
                .insertInto(ITEM)
                .set(mapper.itemFields(db, first.content))
                .set(ITEM.ID, first.itemId.value)
                .set(ITEM.DECK_ID, deck.id.value)
                .set(ITEM.USER_ID, deck.owner.value)
                .set(ITEM.CREATED_AT, now)
                .set(ITEM.UPDATED_AT, now)
                .execute()
        }
        val rows =
            cards.map { card ->
                db.newRecord(CARD).apply {
                    id = card.id.value
                    itemId = card.itemId.value
                    userId = deck.owner.value
                    cardType = card.type.name
                    front = mapper.encode(card.content.front)
                    back = mapper.encode(card.content.back)
                    createdAt = now
                    updatedAt = now
                }
            }
        db.batchInsert(rows).execute()
    }

    private fun uniqueItem(write: () -> Int) {
        try {
            check(write() == 1)
        } catch (_: DuplicateKeyException) {
            throw DuplicateItem()
        }
    }

    private fun target(
        deck: OwnedDeck,
        card: Card,
    ) = CARD.ID
        .eq(card.id.value)
        .and(CARD.ITEM_ID.eq(card.itemId.value))
        .and(CARD.USER_ID.eq(deck.owner.value))
        .and(CARD.DELETED_AT.isNull)

    override fun update(
        deck: OwnedDeck,
        card: Card,
    ) {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        uniqueItem {
            db
                .update(ITEM)
                .set(mapper.itemFields(db, card.content))
                .set(ITEM.UPDATED_AT, now)
                .where(items(deck))
                .and(ITEM.ID.eq(card.itemId.value))
                .execute()
        }
        val count =
            db
                .update(CARD)
                .set(CARD.FRONT, mapper.encode(card.content.front))
                .set(CARD.BACK, mapper.encode(card.content.back))
                .set(CARD.UPDATED_AT, now)
                .where(target(deck, card))
                .execute()
        check(count == 1)
    }

    override fun delete(
        deck: OwnedDeck,
        card: Card,
    ) {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        val count =
            db
                .update(CARD)
                .set(CARD.DELETED_AT, now)
                .set(CARD.UPDATED_AT, now)
                .where(target(deck, card))
                .execute()
        check(count == 1)
        db
            .update(ITEM)
            .set(ITEM.DELETED_AT, now)
            .set(ITEM.UPDATED_AT, now)
            .where(items(deck))
            .and(ITEM.ID.eq(card.itemId.value))
            .andNotExists(
                db
                    .selectOne()
                    .from(CARD)
                    .where(CARD.ITEM_ID.eq(ITEM.ID))
                    .and(CARD.DELETED_AT.isNull),
            ).execute()
    }
}
