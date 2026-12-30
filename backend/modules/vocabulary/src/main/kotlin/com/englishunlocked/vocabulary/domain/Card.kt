package com.englishunlocked.vocabulary.domain

import com.englishunlocked.platform.error.InvalidRequestException
import java.time.Instant
import java.util.UUID

@JvmInline
value class CardId(
    val value: UUID,
)

@JvmInline
value class ItemId(
    val value: UUID,
)

data class OwnedDeck(
    val owner: OwnerId,
    val id: DeckId,
)

data class StudyNotes(
    val ipa: String? = null,
    val meaningVi: String? = null,
    val definitionEn: String? = null,
    val example: String? = null,
    val collocations: List<String> = emptyList(),
    val commonMistake: String? = null,
    val memoryHook: String? = null,
)

enum class ItemKind { WORD, PHRASE, COLLOCATION, PHRASAL_VERB, IDIOM, PATTERN, PHONEME, CONNECTED_SPEECH }

data class CardContent(
    val front: String,
    val back: String,
    val lemma: String,
    val kind: ItemKind,
    val notes: StudyNotes,
) {
    init {
        if (front.isBlank() || back.isBlank() || lemma.isBlank()) throw InvalidRequestException()
    }
}

enum class CardType { MEANING, CLOZE, LISTENING, SPEAKING }

data class Card(
    val id: CardId,
    val itemId: ItemId,
    val content: CardContent,
    val type: CardType = CardType.MEANING,
) {
    init {
        if (type == CardType.CLOZE && content.notes.example.isNullOrBlank()) throw InvalidRequestException()
    }

    companion object {
        fun generate(
            content: CardContent,
            types: List<CardType>,
            now: Instant,
        ): List<Card> {
            if (types.isEmpty() || types.distinct().size != types.size) throw InvalidRequestException()
            val itemId = ItemId(VocabularyIds.new(now))
            return types.map { Card(CardId(VocabularyIds.new(now)), itemId, content, it) }
        }

        fun meaning(
            content: CardContent,
            now: Instant,
        ) = generate(content, listOf(CardType.MEANING), now).single()
    }
}
