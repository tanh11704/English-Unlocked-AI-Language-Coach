package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.domain.TeachingStyle
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TeachingStyleTest {
    @Test
    fun neutralStylesNeverJoke() {
        for (style in listOf(TeachingStyle.HR_RECRUITER, TeachingStyle.IELTS_EXAMINER)) {
            style.maxJokes(3, 5, 2) shouldBe 0
        }
    }

    @Test
    fun rejectsInvalidTurnData() {
        val style = TeachingStyle.CHILL_BUDDY
        assertThrows<IllegalArgumentException> { style.maxJokes(4, 3, 1) }
        assertThrows<IllegalArgumentException> { style.maxJokes(1, -1, 1) }
        assertThrows<IllegalArgumentException> { style.maxJokes(1, 3, -1) }
    }
}
