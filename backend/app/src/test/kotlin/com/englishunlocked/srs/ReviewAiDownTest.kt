package com.englishunlocked.srs

import com.englishunlocked.EnglishUnlockedApplication
import com.englishunlocked.aigateway.api.AiGateway
import com.englishunlocked.aigateway.api.AiRequest
import com.englishunlocked.aigateway.api.AiTask
import com.englishunlocked.aigateway.infrastructure.OpenAiAdapter
import com.englishunlocked.auth.AUTH_PROP_CODE
import com.englishunlocked.auth.AUTH_PROP_JWT
import com.englishunlocked.auth.AuthTestConfig
import com.englishunlocked.auth.RecordingMailSender
import com.jayway.jsonpath.JsonPath
import io.kotest.matchers.shouldBe
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.Instant
import java.util.UUID

@SpringBootTest(
    classes = [EnglishUnlockedApplication::class],
    properties = [AUTH_PROP_JWT, AUTH_PROP_CODE, "ai.provider.enabled=false"],
)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class ReviewAiDownTest(
    @Autowired private val adapters: ObjectProvider<OpenAiAdapter>,
    @Autowired private val gateway: AiGateway,
    @Autowired private val jdbc: JdbcTemplate,
    @Autowired private val json: JsonMapper,
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
) {
    private val authorization by lazy { registerLearner() }

    private fun registerLearner(): String {
        val email = "review-ai-down-${UUID.randomUUID()}@example.com"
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

    private fun post(
        path: String,
        body: String,
        statusCode: Int,
    ): JsonNode {
        val response =
            mvc
                .post(path) {
                    header("Authorization", authorization)
                    contentType = MediaType.APPLICATION_JSON
                    content = body
                }.andExpect { status { isEqualTo(statusCode) } }
                .andReturn()
                .response
        return json.readTree(response.contentAsByteArray)
    }

    private fun usageCount(): Long = jdbc.queryForObject("SELECT count(*) FROM ai.ai_usage_log", Long::class.java) ?: 0L

    private fun withEnabledAiRoute(block: () -> Unit) {
        jdbc.update(
            """
            INSERT INTO ai.ai_model_config(task, provider, model, params, enabled)
            VALUES ('GRAMMAR_CORRECT', 'openai', 'gpt-4o-mini',
                    '{"input_usd_per_million":3,"output_usd_per_million":6}'::jsonb, true)
            ON CONFLICT (task) DO UPDATE SET enabled = true
            """.trimIndent(),
        )
        try {
            block()
        } finally {
            jdbc.update("DELETE FROM ai.ai_model_config WHERE task = 'GRAMMAR_CORRECT'")
        }
    }

    @Test
    fun toggleDisablesAiProviderEvenWithActiveRoute() {
        val beforeUsage = usageCount()
        withEnabledAiRoute {
            gateway.execute(AiRequest(AiTask.GRAMMAR_CORRECT, "fixture/v1")) shouldBe null
        }
        adapters.ifAvailable shouldBe null
        usageCount() shouldBe beforeUsage
    }

    @Test
    fun reviewRunsWhenAiProviderIsToggledOff() {
        adapters.ifAvailable shouldBe null
        val beforeUsage = usageCount()
        mvc.get("/actuator/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
        }
        mvc
            .put("/api/v1/me/review-settings") {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content = """{"desiredRetention":0.85}"""
            }.andExpect {
                status { isOk() }
                jsonPath("$.desiredRetention") { value(0.85) }
            }
        val deck = post("/api/v1/decks", """{"name":"Cafe"}""", 201).required("id").asString()
        val card =
            post(
                "/api/v1/decks/$deck/cards",
                """{"lemma":"coffee","kind":"WORD","front":"coffee","back":"cà phê"}""",
                201,
            ).required("id").asString()
        val dueResponse =
            mvc
                .get("/api/v1/reviews/due") { header("Authorization", authorization) }
                .andExpect { status { isOk() } }
                .andReturn()
                .response
        val due = json.readTree(dueResponse.contentAsByteArray).single()
        due.required("card").required("id").asString() shouldBe card
        val easySeconds = due.required("intervals").required("easy").asLong()
        (easySeconds >= 86_400L) shouldBe true
        val input = """{"cardId":"$card","rating":"EASY","clientReviewId":"${UUID.randomUUID()}"}"""
        val saved = post("/api/v1/reviews", input, 200)
        saved.required("state").asString() shouldBe "REVIEW"
        val at = Instant.parse(saved.required("reviewedAt").asString())
        Instant.parse(saved.required("due").asString()) shouldBe at.plusSeconds(easySeconds)
        post("/api/v1/reviews", input, 200) shouldBe saved
        usageCount() shouldBe beforeUsage
    }
}
