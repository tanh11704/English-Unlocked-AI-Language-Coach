package com.englishunlocked.vocabulary.presentation

import com.englishunlocked.contract.api.CardApi
import com.englishunlocked.contract.model.Card
import com.englishunlocked.contract.model.CardInput
import com.englishunlocked.platform.error.InvalidRequestException
import com.englishunlocked.vocabulary.application.CardService
import com.englishunlocked.vocabulary.domain.CardContent
import com.englishunlocked.vocabulary.domain.CardId
import com.englishunlocked.vocabulary.domain.CardType
import com.englishunlocked.vocabulary.domain.DeckId
import com.englishunlocked.vocabulary.domain.ItemKind
import com.englishunlocked.vocabulary.domain.OwnedDeck
import com.englishunlocked.vocabulary.domain.StudyNotes
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
import com.englishunlocked.vocabulary.domain.Card as DomainCard

@RestController
class CardController(
    private val service: CardService,
) : CardApi {
    override fun listCards(deckId: UUID): ResponseEntity<List<Card>> =
        ResponseEntity.ok(service.list(deck(deckId)).map { it.response() })

    override fun getCard(
        deckId: UUID,
        cardId: UUID,
    ): ResponseEntity<Card> = ResponseEntity.ok(service.get(deck(deckId), CardId(cardId)).response())

    override fun createCard(
        deckId: UUID,
        cardInput: CardInput,
    ): ResponseEntity<Card> {
        val types = cardInput.cardTypes?.map { CardType.valueOf(it.value) }
        val created = service.create(deck(deckId), cardInput.content(), types)
        return ResponseEntity.status(HttpStatus.CREATED).body(created.response())
    }

    override fun updateCard(
        deckId: UUID,
        cardId: UUID,
        cardInput: CardInput,
    ): ResponseEntity<Card> {
        if (cardInput.cardTypes != null) throw InvalidRequestException()
        return ResponseEntity.ok(service.update(deck(deckId), CardId(cardId), cardInput.content()).response())
    }

    override fun deleteCard(
        deckId: UUID,
        cardId: UUID,
    ): ResponseEntity<Unit> {
        service.delete(deck(deckId), CardId(cardId))
        return ResponseEntity.noContent().build()
    }

    private fun deck(id: UUID) = OwnedDeck(owner(), DeckId(id))

    private fun CardInput.content() =
        CardContent(
            front,
            back,
            lemma,
            ItemKind.valueOf(kind.value),
            StudyNotes(
                ipa,
                meaningVi,
                definitionEn,
                example,
                collocations.orEmpty().toList(),
                commonMistake,
                memoryHook,
            ),
        )

    private fun DomainCard.response(): Card =
        with(content.notes) {
            Card(
                id.value,
                itemId.value,
                Card.CardType.forValue(type.name),
                content.front,
                content.back,
                content.lemma,
                Card.Kind.forValue(content.kind.name),
                ipa,
                meaningVi,
                definitionEn,
                example,
                collocations,
                commonMistake,
                memoryHook,
            )
        }
}
