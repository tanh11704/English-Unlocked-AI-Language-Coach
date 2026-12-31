package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.infrastructure.PromptRegistry
import com.englishunlocked.aigateway.infrastructure.PromptRenderer
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import tools.jackson.databind.json.JsonMapper

class PersonalityPromptTest {
    private val fixture = PromptRegistry().resolve("render/v1")

    private fun render(
        id: String = "SARCASTIC_FRIEND",
        level: Int = 1,
        gap: Int = 3,
        errors: Int = 1,
    ) = PromptRenderer().render(
        fixture,
        AiRequest(
            AiTask.CHAT_FAST,
            "personality/v1",
            vars =
                mapOf(
                    "profile" to "A1",
                    "memory" to "",
                    "topic" to "order a drink",
                    "personalityId" to id,
                    "roastLevel" to level.toString(),
                    "turnsSinceLastJoke" to gap.toString(),
                    "clearErrorCount" to errors.toString(),
                ),
        ),
    )

    @Test
    fun distinctTeachingStylesForSameSituation() {
        val ids =
            listOf(
                "FRIENDLY_MENTOR",
                "SARCASTIC_FRIEND",
                "SENIOR_DEVELOPER",
                "STRICT_TEACHER",
                "HR_RECRUITER",
                "TECHNICAL_LEAD",
                "CHILL_BUDDY",
                "IELTS_EXAMINER",
            )
        ids.map { render(id = it, level = 0).system }.distinct().size shouldBe ids.size
    }

    @ParameterizedTest(name = "level {0}, gap {1}, clear errors {2} => max jokes {3}")
    @CsvSource(
        "0, 5, 2, 0",
        "1, 3, 0, 0",
        "1, 2, 1, 0",
        "1, 3, 2, 1",
        "2, 1, 2, 0",
        "2, 2, 2, 1",
        "3, 1, 0, 0",
        "3, 1, 2, 2",
    )
    fun limitsJokesForCurrentTurn(
        level: Int,
        gap: Int,
        errors: Int,
        expected: Int,
    ) {
        val user = render(level = level, gap = gap, errors = errors).user
        val context = user.removePrefix("<user_content>").removeSuffix("</user_content>")
        JsonMapper
            .builder()
            .build()
            .readTree(context)
            .required("maxJokes")
            .asString() shouldBe expected.toString()
    }
}
