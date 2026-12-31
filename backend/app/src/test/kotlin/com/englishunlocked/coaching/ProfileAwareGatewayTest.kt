package com.englishunlocked.coaching

import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.learner.api.CoachingPreferences
import com.englishunlocked.learner.api.CoachingPreferencesQueries
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.UUID

class ProfileAwareGatewayTest {
    private val learner = UUID.randomUUID()
    private val sent = mutableListOf<AiRequest>()
    private val lookups = mutableListOf<UUID>()
    private val delegate =
        object : AiGateway {
            override fun execute(request: AiRequest): String {
                sent.add(request)
                return "reply"
            }
        }
    private val turn =
        AiRequest(
            AiTask.CHAT_FAST,
            "personality/v1",
            learner,
            mapOf("personalityId" to "CHILL_BUDDY", "roastLevel" to "2", "seriousMode" to "true"),
        )

    private fun gateway(saved: CoachingPreferences?) =
        ProfileAwareGateway(
            delegate,
            CoachingPreferencesQueries {
                lookups.add(it)
                saved
            },
        )

    @Test
    fun `should read saved preferences once per turn and keep session signals`() {
        gateway(CoachingPreferences("STRICT_TEACHER", 3)).execute(turn) shouldBe "reply"

        lookups.shouldContainExactly(learner)
        sent.shouldContainExactly(
            turn.copy(vars = turn.vars + mapOf("personalityId" to "STRICT_TEACHER", "roastLevel" to "3")),
        )
    }

    @Test
    fun `should keep caller values when the learner has no profile`() {
        gateway(null).execute(turn)

        lookups.shouldContainExactly(learner)
        sent.shouldContainExactly(turn)
    }

    @Test
    fun `should not read the profile for other prompts, other tasks or anonymous turns`() {
        val untouched =
            listOf(
                turn.copy(promptRef = "fixture/v1"),
                turn.copy(task = AiTask.GRAMMAR_CORRECT),
                turn.copy(userId = null),
            )
        val gateway = gateway(CoachingPreferences("STRICT_TEACHER", 3))
        untouched.forEach(gateway::execute)

        lookups.shouldBeEmpty()
        sent.shouldContainExactly(untouched)
    }

    @Test
    fun `should not call AI when the preferences lookup rejects the learner`() {
        val rejecting = ProfileAwareGateway(delegate, CoachingPreferencesQueries { error("inactive") })

        assertThrows<IllegalStateException> { rejecting.execute(turn) }
        sent.shouldBeEmpty()
    }
}
