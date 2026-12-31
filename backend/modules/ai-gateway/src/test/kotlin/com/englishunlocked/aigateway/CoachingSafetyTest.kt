package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.CoachingSession
import com.englishunlocked.aigateway.domain.CoachingSafety
import com.englishunlocked.aigateway.infrastructure.OutputValidator
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CoachingSafetyTest {
    @Test
    fun consecutiveTurnsResetSupportAndResumeOnlyAfterFiveResponses() {
        var session = CoachingSession()
        val turns = listOf("Khó quá!", "", "", "", "I don’t understand", "", "", "", "", "")
        val levels =
            turns.map { text ->
                val vars = personalityRequest(mapOf("learnerText" to text)).vars
                session = session.nextTurn(vars)
                session.effectiveLevel(vars)
            }
        levels shouldBe List(9) { 0 } + 3
    }

    @Test
    fun oneActionIsStickyAcrossTurnsButNotAcrossSessions() {
        val initial = CoachingSession()
        var session = initial.nextTurn(mapOf("seriousMode" to "true", "modelFrustrated" to "true"))
        repeat(8) { session = session.nextTurn(emptyMap()) }
        session.variables().getValue("seriousMode") shouldBe "true"
        session.effectiveLevel(personalityRequest().vars) shouldBe 0
        initial.effectiveLevel(personalityRequest().vars) shouldBe 3
    }

    @Test
    fun preservesVietnameseAccentsAndAllowsNeutralCorrections() {
        CoachingSafety.safeFeedback("Em ngủ sớm. Try saying I go to bed early.") shouldBe true
        CoachingSafety.safeFeedback("Your accent is clear.") shouldBe true
        CoachingSafety.needsSupport(mapOf("learnerText" to "Bàn chân")) shouldBe false
        CoachingSafety.safeFeedback("Giọng của bạn thật buồn cười.") shouldBe false
        CoachingSafety.safeFeedback("Bạn quá NGU!") shouldBe false
    }

    @Test
    fun checksDecodedStringsInNestedArrays() {
        val validator = OutputValidator("""{"type":"object"}""")
        validator.requireSafeFeedback("""{"score":1,"reply":"Nice work!"}""")
        assertThrows<IllegalStateException> {
            validator.requireSafeFeedback("""{"items":[{"reply":"You are stu\u200bpid!"}]}""")
        }
    }
}
