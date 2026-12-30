package com.englishunlocked.vocabulary.domain

import com.englishunlocked.platform.error.InvalidRequestException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant

class DeckTest {
    @Test
    fun rejectsBlankName() {
        shouldThrow<InvalidRequestException> { DeckDetails(" \t", null) }
    }

    @Test
    fun preservesDetailsAndUsesCreationTimeForId() {
        val now = Instant.parse("2026-12-29T02:00:00Z")
        val deck = Deck(DeckId.new(now), DeckDetails("At a café", "Đồ uống"))
        deck.id.value.version() shouldBe 7
        deck.id.value.variant() shouldBe 2
        (deck.id.value.mostSignificantBits ushr 16) shouldBe now.toEpochMilli()
        deck.details.name shouldBe "At a café"
        deck.details.description shouldBe "Đồ uống"
    }
}
