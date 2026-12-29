package com.englishunlocked.learner.domain

import com.englishunlocked.platform.error.InvalidRequestException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.UUID

class ProfileTest {
    private val profile = Profile(setOf("CONVERSATION"), 30, "vi", "en", "en-US", null, null)

    @Test
    fun keepsIndependentSettings() {
        val id = UUID.randomUUID()
        assertEquals(id, LearnerId(id).value)
        val edited = profile.copy(locale = "en-GB", techStack = listOf("Swift"))
        assertEquals("vi", edited.sourceLanguage)
        assertEquals("en", edited.targetLanguage)
        assertEquals("en-GB", edited.locale)
        assertEquals(profile.goals, edited.goals)
        assertEquals(null, edited.profession)
        assertEquals(listOf("Swift"), edited.techStack)
    }

    @Test
    fun validatesDailyMinutes() {
        for (minutes in listOf(5, 20, 25, 30, 60, 90, 240)) {
            assertEquals(minutes, profile.copy(dailyMinutes = minutes).dailyMinutes)
        }
        for (minutes in listOf(4, 241)) {
            assertThrows<InvalidRequestException> { profile.copy(dailyMinutes = minutes) }
        }
    }

    @Test
    fun rejectsMissingGoalsAndBlankValues() {
        assertThrows<InvalidRequestException> { profile.copy(goals = emptySet()) }
        assertThrows<InvalidRequestException> { profile.copy(goals = setOf(" ")) }
        assertThrows<InvalidRequestException> { profile.copy(sourceLanguage = " ") }
        assertThrows<InvalidRequestException> { profile.copy(targetLanguage = "") }
        assertThrows<InvalidRequestException> { profile.copy(locale = "") }
        assertThrows<InvalidRequestException> { profile.copy(techStack = listOf(" ")) }
    }
}
