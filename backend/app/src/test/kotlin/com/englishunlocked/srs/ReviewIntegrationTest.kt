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
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.Instant
import java.util.UUID

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class ReviewIntegrationTest(
    @Autowired private val jdbc: JdbcTemplate,
    @Autowired private val json: JsonMapper,
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
) {
    private val path = "/api/v1/decks"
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

    private fun createDeck(): String {
        val response =
            mvc
                .post(path) {
                    header("Authorization", authorization)
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"name":"At a café"}"""
                }.andExpect {
                    status { isCreated() }
                    jsonPath("$.name") { value("At a café") }
                }.andReturn()
                .response
        return JsonPath.read(response.contentAsString, "$.id")
    }

    private val cards by lazy { "$path/${createDeck()}/cards" }
    private val reviews = "/api/v1/reviews"

    private fun newCard(): UUID {
        val response =
            mvc
                .post(cards) {
                    header("Authorization", authorization)
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"lemma":"water","kind":"WORD","front":"water","back":"nước"}"""
                }.andExpect { status { isCreated() } }
                .andReturn()
                .response
        return UUID.fromString(json.readTree(response.contentAsByteArray).required("id").asString())
    }

    private fun due(token: String = authorization): JsonNode {
        val response =
            mvc
                .get("$reviews/due") {
                    header("Authorization", token)
                }.andExpect { status { isOk() } }
                .andReturn()
                .response
        return json.readTree(response.contentAsByteArray)
    }

    private fun submit(
        card: UUID,
        rating: String,
        id: UUID = UUID.randomUUID(),
        token: String = authorization,
    ) = mvc.post(reviews) {
        header("Authorization", token)
        contentType = MediaType.APPLICATION_JSON
        content = """{"clientReviewId":"$id","cardId":"$card","rating":"$rating"}"""
    }

    private fun recorded(
        card: UUID,
        rating: String,
        id: UUID = UUID.randomUUID(),
    ): JsonNode {
        val response =
            submit(card, rating, id)
                .andExpect {
                    status { isOk() }
                    jsonPath("$.cardId") { value(card.toString()) }
                    jsonPath("$.clientReviewId") { value(id.toString()) }
                }.andReturn()
                .response
        return json.readTree(response.contentAsByteArray)
    }

    private fun state(card: UUID) = jdbc.queryForMap("SELECT * FROM srs.card_state WHERE card_id = ?", card)

    @Test
    fun previewIsReadOnly() {
        val card = newCard()
        val before = state(card)
        val preview = due().single()
        preview.required("card").required("id").asString() shouldBe card.toString()
        preview.required("card").required("front").asString() shouldBe "water"
        preview.required("card").required("back").asString() shouldBe "nước"
        val intervals = preview.required("intervals")
        intervals.required("again").asLong() shouldBe 60L
        intervals.required("hard").asLong() shouldBe 330L
        intervals.required("good").asLong() shouldBe 600L
        (intervals.required("easy").asLong() >= 86400L) shouldBe true
        due().single() shouldBe preview
        state(card) shouldBe before
    }

    @ParameterizedTest
    @ValueSource(strings = ["AGAIN", "HARD", "GOOD", "EASY"])
    fun ratingsMatchPreview(rating: String) {
        val card = newCard()
        val seconds =
            due()
                .single()
                .required("intervals")
                .required(rating.lowercase())
                .asLong()
        val result = recorded(card, rating)
        val reviewedAt = Instant.parse(result.required("reviewedAt").asString())
        val next = Instant.parse(result.required("due").asString())
        next shouldBe reviewedAt.plusSeconds(seconds)
        result.required("state").asString() shouldBe if (rating == "EASY") "REVIEW" else "LEARNING"
        result.required("retrievabilityBefore").asDouble() shouldBe 0.0
        val row = state(card)
        row["reps"] shouldBe 1
        row["state"] shouldBe result.required("state").asString()
        row["difficulty"] shouldBe result.required("difficulty").asDouble()
        row["stability"] shouldBe result.required("stability").asDouble()
        (row["due"] as java.sql.Timestamp).toInstant() shouldBe next
        (row["last_review"] as java.sql.Timestamp).toInstant() shouldBe reviewedAt
        due().size() shouldBe 0
    }

    @Test
    fun againRelearns() {
        val card = newCard()
        recorded(card, "EASY")
        jdbc.update(
            "UPDATE srs.card_state SET due = now(), last_review = now() - interval '30 days' WHERE card_id = ?",
            card,
        )
        val result = recorded(card, "AGAIN")
        result.required("state").asString() shouldBe "RELEARNING"
        val recall = result.required("retrievabilityBefore").asDouble()
        (recall > 0 && recall < 1) shouldBe true
        val at = Instant.parse(result.required("reviewedAt").asString())
        Instant.parse(result.required("due").asString()) shouldBe at.plusSeconds(600)
        state(card)["lapses"] shouldBe 1
    }

    @Test
    fun replayDoesNotDuplicate() {
        val card = newCard()
        val id = UUID.randomUUID()
        val first = recorded(card, "GOOD", id)
        val after = state(card)
        recorded(card, "GOOD", id) shouldBe first
        submit(card, "AGAIN", id).andExpect {
            status { isConflict() }
            jsonPath("$.errorCode") { value("SRS_REVIEW_CONFLICT") }
        }
        state(card) shouldBe after
        jdbc.queryForObject(
            "SELECT count(*) FROM srs.review_log WHERE card_id = ? AND client_review_id = ?",
            Long::class.java,
            card,
            id,
        ) shouldBe 1L
    }

    @Test
    fun protectsAnotherLearner() {
        val card = newCard()
        val before = state(card)
        val other = registerLearner()
        due(other).size() shouldBe 0
        submit(card, "GOOD", token = other).andExpect {
            status { isNotFound() }
            jsonPath("$.errorCode") { value("SRS_CARD_NOT_FOUND") }
        }
        state(card) shouldBe before
    }

    @Test
    fun rejectsUnknownRating() {
        val card = newCard()
        val before = state(card)
        submit(card, "UNKNOWN").andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
        state(card) shouldBe before
    }
}
