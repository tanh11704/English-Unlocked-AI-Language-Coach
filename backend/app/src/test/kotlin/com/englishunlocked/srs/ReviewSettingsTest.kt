package com.englishunlocked.srs

import com.englishunlocked.EnglishUnlockedApplication
import com.englishunlocked.auth.AUTH_PROP_CODE
import com.englishunlocked.auth.AUTH_PROP_JWT
import com.englishunlocked.auth.AuthTestConfig
import com.englishunlocked.auth.RecordingMailSender
import com.jayway.jsonpath.JsonPath
import io.kotest.matchers.shouldBe
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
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

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class ReviewSettingsTest(
    @Autowired private val json: JsonMapper,
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
) {
    private val settings = "/api/v1/me/review-settings"
    private val profile = "/api/v1/me/learner-profile"
    private val authorization by lazy { registerLearner() }

    private fun registerLearner(): String {
        val email = "vocabulary-${UUID.randomUUID()}@example.com"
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

    private fun update(body: String) =
        mvc.put(settings) {
            header("Authorization", authorization)
            contentType = MediaType.APPLICATION_JSON
            content = body
        }

    private fun save(target: Double) {
        update("""{"desiredRetention":$target}""").andExpect {
            status { isOk() }
            jsonPath("$.desiredRetention") { value(target) }
        }
    }

    private fun expectRetention(
        target: Double,
        token: String = authorization,
    ) {
        mvc.get(settings) { header("Authorization", token) }.andExpect {
            status { isOk() }
            jsonPath("$.desiredRetention") { value(target) }
        }
    }

    @Test
    fun defaultsBeforeOnboarding() {
        expectRetention(0.90)
        mvc.get(profile) { header("Authorization", authorization) }.andExpect { status { isNoContent() } }
    }

    @ParameterizedTest
    @ValueSource(doubles = [0.80, 0.91, 0.97])
    fun savesRetention(target: Double) {
        save(target)
        expectRetention(target)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            """{"desiredRetention":0.79}""",
            """{"desiredRetention":0.98}""",
            """{"desiredRetention":0.905}""",
            """{"desiredRetention":null}""",
            "{}",
        ],
    )
    fun rejectsInvalidRetention(body: String) {
        update(body).andExpect {
            status { isBadRequest() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
        expectRetention(0.90)
    }

    @Test
    fun keepsSettingsIndependent() {
        save(0.97)
        mvc.get(profile) { header("Authorization", authorization) }.andExpect { status { isNoContent() } }
        mvc
            .put(profile) {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content =
                    """
                    {"goals":["CONVERSATION"],"dailyMinutes":25,
                     "sourceLanguage":"vi","targetLanguage":"en","locale":"en-GB"}
                    """.trimIndent()
            }.andExpect { status { isOk() } }
        expectRetention(0.97)
        save(0.80)
        mvc.get(profile) { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            jsonPath("$.dailyMinutes") { value(25) }
            jsonPath("$.goals[0]") { value("CONVERSATION") }
        }
        expectRetention(0.90, registerLearner())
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

    private fun easyInterval(cardId: String): Long {
        val response =
            mvc
                .get("/api/v1/reviews/due") {
                    header("Authorization", authorization)
                }.andExpect { status { isOk() } }
                .andReturn()
                .response
        val due = json.readTree(response.contentAsByteArray).single()
        due.required("card").required("id").asString() shouldBe cardId
        return due.required("intervals").required("easy").asLong()
    }

    @Test
    fun appliesRetentionToPreviewAndReview() {
        val deck = post("/api/v1/decks", """{"name":"Drinks"}""", 201).required("id").asString()
        val card =
            post(
                "/api/v1/decks/$deck/cards",
                """{"lemma":"water","kind":"WORD","front":"water","back":"nước"}""",
                201,
            ).required("id").asString()
        val defaultInterval = easyInterval(card)
        save(0.80)
        val relaxed = easyInterval(card)
        save(0.97)
        val strict = easyInterval(card)
        (strict < defaultInterval && defaultInterval < relaxed) shouldBe true
        val id = UUID.randomUUID()
        val input = """{"cardId":"$card","rating":"EASY","clientReviewId":"$id"}"""
        val saved = post("/api/v1/reviews", input, 200)
        val at = Instant.parse(saved.required("reviewedAt").asString())
        Instant.parse(saved.required("due").asString()) shouldBe at.plusSeconds(strict)
        save(0.80)
        post("/api/v1/reviews", input, 200) shouldBe saved
    }
}
