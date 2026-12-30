package com.englishunlocked.vocabulary.application

import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.InvalidRequestException
import com.englishunlocked.platform.error.NotFoundException
import com.englishunlocked.srs.api.CardStateInitializer
import com.englishunlocked.vocabulary.domain.Card
import com.englishunlocked.vocabulary.domain.CardContent
import com.englishunlocked.vocabulary.domain.CardId
import com.englishunlocked.vocabulary.domain.CardType
import com.englishunlocked.vocabulary.domain.ItemId
import com.englishunlocked.vocabulary.domain.OwnedDeck
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

class CardNotFound : NotFoundException("VOCABULARY_NOT_FOUND", "Không tìm thấy thẻ.")

class DuplicateItem : ConflictException("VOCABULARY_DUPLICATE_ITEM", "Mục từ này đã tồn tại.")

interface CardRepository {
    fun list(deck: OwnedDeck): List<Card>

    fun find(
        deck: OwnedDeck,
        id: CardId,
    ): Card?

    fun hasCloze(
        deck: OwnedDeck,
        item: ItemId,
    ): Boolean

    fun insert(
        deck: OwnedDeck,
        cards: List<Card>,
    )

    fun update(
        deck: OwnedDeck,
        card: Card,
    )

    fun delete(
        deck: OwnedDeck,
        card: Card,
    )
}

@Service
@Transactional
class CardService(
    private val decks: DeckService,
    private val cards: CardRepository,
    private val clock: Clock,
    private val states: CardStateInitializer,
) {
    @Transactional(readOnly = true)
    fun list(deck: OwnedDeck): List<Card> {
        decks.get(deck.owner, deck.id)
        return cards.list(deck)
    }

    @Transactional(readOnly = true)
    fun get(
        deck: OwnedDeck,
        id: CardId,
    ): Card {
        decks.get(deck.owner, deck.id)
        return existing(deck, id)
    }

    fun create(
        deck: OwnedDeck,
        content: CardContent,
        types: List<CardType>?,
    ): Card {
        decks.lock(deck.owner, deck.id)
        val now = clock.instant()
        val created = if (types == null) listOf(Card.meaning(content, now)) else Card.generate(content, types, now)
        cards.insert(deck, created)
        states.initialize(deck.owner.value, created.map { it.id.value }, now)
        return created.first()
    }

    fun update(
        deck: OwnedDeck,
        id: CardId,
        content: CardContent,
    ): Card {
        decks.lock(deck.owner, deck.id)
        val current = existing(deck, id)
        if (content.notes.example.isNullOrBlank() && cards.hasCloze(deck, current.itemId)) {
            throw InvalidRequestException()
        }
        val card = current.copy(content = content)
        cards.update(deck, card)
        return card
    }

    fun delete(
        deck: OwnedDeck,
        id: CardId,
    ) {
        decks.lock(deck.owner, deck.id)
        cards.delete(deck, existing(deck, id))
    }

    private fun existing(
        deck: OwnedDeck,
        id: CardId,
    ) = cards.find(deck, id) ?: throw CardNotFound()
}
