package com.englishunlocked.vocabulary.presentation

import com.englishunlocked.contract.api.DeckApi
import com.englishunlocked.contract.model.Deck
import com.englishunlocked.contract.model.DeckInput
import com.englishunlocked.vocabulary.application.DeckService
import com.englishunlocked.vocabulary.domain.DeckDetails
import com.englishunlocked.vocabulary.domain.DeckId
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
import com.englishunlocked.vocabulary.domain.Deck as DomainDeck

@RestController
class DeckController(
    private val service: DeckService,
) : DeckApi {
    override fun listDecks(): ResponseEntity<List<Deck>> =
        ResponseEntity.ok(service.list(owner()).map { it.response() })

    override fun createDeck(deckInput: DeckInput): ResponseEntity<Deck> =
        ResponseEntity.status(HttpStatus.CREATED).body(service.create(owner(), deckInput.details()).response())

    override fun getDeck(deckId: UUID): ResponseEntity<Deck> =
        ResponseEntity.ok(service.get(owner(), DeckId(deckId)).response())

    override fun updateDeck(
        deckId: UUID,
        deckInput: DeckInput,
    ): ResponseEntity<Deck> = ResponseEntity.ok(service.update(owner(), DeckId(deckId), deckInput.details()).response())

    override fun deleteDeck(deckId: UUID): ResponseEntity<Unit> {
        service.delete(owner(), DeckId(deckId))
        return ResponseEntity.noContent().build()
    }

    private fun DeckInput.details() = DeckDetails(name, description)

    private fun DomainDeck.response() = Deck(id.value, details.name, details.description)
}
