package com.englishunlocked.vocabulary.domain

import com.englishunlocked.platform.error.InvalidRequestException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import java.time.Instant

class CardTest {
    private val tea = CardContent("tea", "trà", "tea", ItemKind.WORD, StudyNotes())

    @Test
    fun rejectsBlankRequiredText() {
        shouldThrow<InvalidRequestException> { tea.copy(front = " ") }
        shouldThrow<InvalidRequestException> { tea.copy(back = "\t") }
        shouldThrow<InvalidRequestException> { tea.copy(lemma = "") }
    }

    @Test
    fun editingNotesKeepsBothIdentities() {
        val card = Card.meaning(tea, Instant.parse("2026-12-29T02:00:00Z"))
        val updated = card.copy(content = tea.copy(notes = StudyNotes(example = "Tea, please.")))
        card.id.value shouldNotBe card.itemId.value
        updated.id shouldBe card.id
        updated.itemId shouldBe card.itemId
        updated.content.notes.example shouldBe "Tea, please."
        card.content.notes.example shouldBe null
    }
}
