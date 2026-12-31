package com.englishunlocked.learner.domain

import com.englishunlocked.platform.error.InvalidRequestException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class InterestsTest {
    @Test
    fun acceptsThreeTagsOrTextOrBoth() {
        val tags = setOf("travel", "food", "tech")
        assertEquals(tags, Interests(tags, null).tags)
        assertEquals("Nuôi mèo", Interests(emptySet(), " Nuôi mèo ").customText)
        assertEquals(tags, Interests(tags, "Nuôi mèo").tags)
    }

    @Test
    fun rejectsInsufficientTagsAndReservedCode() {
        assertThrows<InvalidRequestException> { Interests(setOf("food", "tech"), " ") }
        assertThrows<InvalidRequestException> { Interests(emptySet(), null) }
        assertThrows<InvalidRequestException> { Interests(setOf("custom"), "Nuôi mèo") }
    }
}
