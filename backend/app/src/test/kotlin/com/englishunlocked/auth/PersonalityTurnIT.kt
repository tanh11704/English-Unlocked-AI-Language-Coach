package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.api.CoachingSession
import com.jayway.jsonpath.JsonPath
import com.nimbusds.jwt.SignedJWT
import io.kotest.matchers.shouldBe
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.convention.TestBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.Duration
import java.util.UUID

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class PersonalityTurnIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
    @Autowired private val gateway: AiGateway,
) {
    @TestBean(name = "aiGateway", methodName = "recordingGateway", enforceOverride = true)
    lateinit var downstream: AiGateway

    @Test
    fun nextTurnUsesSavedPreferences() {
        val authorization = registerLearner()
        val userId = UUID.fromString(SignedJWT.parse(authorization.removePrefix("Bearer ")).jwtClaimsSet.subject)
        save(authorization, "FRIENDLY_MENTOR", 1)
        val session = CoachingSession(seriousMode = true)
        val previous = mapOf("personalityId" to "FRIENDLY_MENTOR", "roastLevel" to "1")
        val signals = mapOf("turnsSinceLastJoke" to "3", "clearErrorCount" to "1")
        val first = AiRequest(AiTask.CHAT_FAST, "personality/v1", userId, signals + session.variables() + previous)

        // Save while the first turn is in flight, before its provider reuses the snapshot.
        val recorder = downstream as RecordingGateway
        recorder.onFirstAttempt = { save(authorization, "STRICT_TEACHER", 3) }
        gateway.execute(first)
        val next = session.nextTurn(signals)
        gateway.execute(first.copy(vars = signals + next.variables() + previous))

        recorder.turns.size shouldBe 2
        recorder.turns.first() shouldBe first.vars
        recorder.turns.last() shouldBe
            (signals + next.variables() + mapOf("personalityId" to "STRICT_TEACHER", "roastLevel" to "3"))
    }

    private fun save(
        authorization: String,
        style: String,
        level: Int,
    ) {
        mvc
            .put("/api/v1/me/learner-profile") {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content =
                    """
                    {"goals":["CONVERSATION"],"dailyMinutes":30,"sourceLanguage":"vi","targetLanguage":"en",
                     "locale":"en-US","personalityId":"$style","roastLevel":$level}
                    """.trimIndent()
            }.andExpect { status { isOk() } }
    }

    private fun registerLearner(): String {
        val email = "learner-${UUID.randomUUID()}@example.com"
        val registration =
            mvc
                .post("/api/v1/auth/registrations") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"email":"$email","password":"mat khau 123","displayName":"An"}"""
                }.andExpect { status { isAccepted() } }
                .andReturn()
        val id = JsonPath.read<String>(registration.response.contentAsString, "$.registrationId")
        await().atMost(Duration.ofSeconds(5)).until { mail.textsTo(email).isNotEmpty() }
        val verified =
            mvc
                .post("/api/v1/auth/registrations/$id/verification") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"code":"${mail.lastCodeFor(email)}"}"""
                }.andExpect { status { isOk() } }
                .andReturn()
        val access = JsonPath.read<String>(verified.response.contentAsString, "$.accessToken")
        return "Bearer $access"
    }

    private class RecordingGateway : AiGateway {
        val turns = mutableListOf<Map<String, String>>()
        lateinit var onFirstAttempt: () -> Unit

        override fun execute(request: AiRequest): String? {
            val snapshot = request.vars.toMap()
            if (turns.isEmpty()) onFirstAttempt()
            request.vars shouldBe snapshot
            turns.add(snapshot)
            return null
        }
    }

    companion object {
        @JvmStatic
        fun recordingGateway(): AiGateway = RecordingGateway()
    }
}
