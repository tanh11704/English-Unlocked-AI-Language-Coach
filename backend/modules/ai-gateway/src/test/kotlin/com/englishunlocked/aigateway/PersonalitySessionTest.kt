package com.englishunlocked.aigateway

import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.infrastructure.PromptRegistry
import com.englishunlocked.aigateway.infrastructure.PromptRenderer
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import tools.jackson.databind.json.JsonMapper

internal fun personalityRequest(signals: Map<String, String> = emptyMap()) =
    AiRequest(
        AiTask.CHAT_FAST,
        "personality/v1",
        vars =
            mapOf(
                "profile" to "A1",
                "memory" to "",
                "topic" to "order a drink",
                "personalityId" to "SARCASTIC_FRIEND",
                "roastLevel" to "3",
                "turnsSinceLastJoke" to "3",
                "clearErrorCount" to "1",
            ) + signals,
    )

class PersonalitySessionTest {
    private val fixture = PromptRegistry().resolve("render/v1")
    private val json = JsonMapper.builder().build()

    private fun policy(vararg signals: Pair<String, String>): Pair<Int, Int> {
        val rendered = PromptRenderer().render(fixture, personalityRequest(signals.toMap()))
        val layer = rendered.system.split("\n\n")[2]
        val config = json.readTree(layer.lines().last())
        val level = config.required("roastLevel").asString().toInt()
        val limit = config.required("maxJokes").asString().toInt()
        val user = json.readTree(rendered.user.removePrefix("<user_content>").removeSuffix("</user_content>"))
        user.required("maxJokes").asString().toInt() shouldBe limit
        return level to limit
    }

    private val normal = 3 to 1
    private val serious = 0 to 0

    @Test
    fun manualOffLastsUntilSessionEnds() {
        val turns =
            listOf(
                policy(),
                policy("seriousMode" to "true"),
                policy("seriousMode" to "true", "turnsSinceFrustration" to "8"),
                policy(),
            )
        turns shouldBe listOf(normal, serious, serious, normal)
    }

    @Test
    fun manualOffOverridesExpiryDuringCooldown() {
        val turns = (2..6).map { policy("seriousMode" to "true", "turnsSinceFrustration" to it.toString()) }
        turns shouldBe List(5) { serious }
    }

    @ParameterizedTest
    @ValueSource(strings = ["Khó quá!", "Chán quá", "I don't understand.", "Giải thích bằng tiếng Việt giúp mình."])
    fun dropsHumorImmediately(text: String) {
        policy("learnerText" to text) shouldBe serious
    }

    @Test
    fun thirdConsecutiveErrorOfSameType() {
        listOf(2, 3).map { policy("consecutiveSameErrors" to it.toString()) } shouldBe listOf(normal, serious)
    }

    @Test
    fun repeatedHintsTriggerSupport() {
        policy("repeatedHints" to "true") shouldBe serious
    }

    @Test
    fun modelSignalAloneTriggersSupport() {
        policy("modelFrustrated" to "true") shouldBe serious
    }

    @Test
    fun fiveTurnsIncludingTriggerThenResume() {
        val turns = (0..5).map { policy("turnsSinceFrustration" to it.toString()) }
        turns shouldBe List(5) { serious } + normal
    }

    @Test
    fun renewedSignalRestartsWindow() {
        val turns =
            listOf(
                policy("turnsSinceFrustration" to "4", "learnerText" to "Khó quá"),
                policy("turnsSinceFrustration" to "1"),
                policy("turnsSinceFrustration" to "4"),
                policy("turnsSinceFrustration" to "5"),
            )
        turns shouldBe listOf(serious, serious, serious, normal)
    }

    @Test
    fun interviewLocksRoastEvenForSarcasticFriend() {
        policy("interview" to "true") shouldBe serious
    }
}
