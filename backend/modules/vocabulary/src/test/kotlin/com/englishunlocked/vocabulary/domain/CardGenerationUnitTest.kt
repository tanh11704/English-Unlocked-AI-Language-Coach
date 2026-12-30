package com.englishunlocked.vocabulary.domain

import com.englishunlocked.platform.error.InvalidRequestException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant

class CardGenerationUnitTest {
    private val now = Instant.parse("2026-12-29T02:00:00Z")
    private val content = CardContent("water", "nước", "water", ItemKind.WORD, StudyNotes(example = "Water, please."))

    @Test
    fun createsOneIdentityPerSelectedTypeAndOneSharedItem() {
        val types = listOf(CardType.SPEAKING, CardType.CLOZE, CardType.LISTENING, CardType.MEANING)
        val cards = Card.generate(content, types, now)
        cards.map { it.type } shouldBe types
        cards.map { it.id }.distinct().size shouldBe types.size
        cards.map { it.itemId }.distinct().size shouldBe 1
    }

    @Test
    fun rejectsIncompleteOrDuplicateSelection() {
        shouldThrow<InvalidRequestException> { Card.generate(content, emptyList(), now) }
        shouldThrow<InvalidRequestException> {
            Card.generate(
                content,
                listOf(CardType.SPEAKING, CardType.SPEAKING),
                now,
            )
        }
        val blank = content.copy(notes = StudyNotes(example = "  "))
        shouldThrow<InvalidRequestException> { Card.generate(blank, listOf(CardType.CLOZE), now) }
    }
}
