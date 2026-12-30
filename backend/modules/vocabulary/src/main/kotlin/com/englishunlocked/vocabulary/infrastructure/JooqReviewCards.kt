package com.englishunlocked.vocabulary.infrastructure

import com.englishunlocked.vocabulary.application.ReviewCards
import com.englishunlocked.vocabulary.domain.Card
import com.englishunlocked.vocabulary.domain.CardType
import com.englishunlocked.vocabulary.domain.OwnerId
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.CARD
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.DECK
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Repository
import java.util.UUID
import com.englishunlocked.vocabulary.infrastructure.jooq.Tables.VOCABULARY_ITEM as ITEM

@Repository
class JooqReviewCards(
    private val contexts: ObjectProvider<DSLContext>,
    private val mapper: CardRecordMapper,
) : ReviewCards {
    private fun active(owner: OwnerId) =
        contexts
            .getObject()
            .select()
            .from(CARD)
            .join(ITEM)
            .on(CARD.ITEM_ID.eq(ITEM.ID))
            .join(DECK)
            .on(ITEM.DECK_ID.eq(DECK.ID))
            .where(CARD.USER_ID.eq(owner.value))
            .and(CARD.DELETED_AT.isNull)
            .and(ITEM.DELETED_AT.isNull)
            .and(DECK.DELETED_AT.isNull)
            .and(CARD.CARD_TYPE.ne(CardType.LISTENING.name))

    override fun visible(
        owner: OwnerId,
        ids: List<UUID>,
    ): List<Card> = active(owner).and(CARD.ID.`in`(ids)).fetch(mapper::toCard)

    override fun lockVisible(
        owner: OwnerId,
        id: UUID,
    ): Boolean = active(owner).and(CARD.ID.eq(id)).forShare().fetchOne() != null
}
