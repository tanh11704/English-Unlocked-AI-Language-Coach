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
import java.util.UUID

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class CardGenerationTest(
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
    private val allTypes = listOf("MEANING", "CLOZE", "LISTENING", "SPEAKING")

    private fun input(
        types: List<String>?,
        example: String? = "Can I have some water?",
    ): String {
        val body = mutableMapOf<String, Any>("lemma" to "water", "kind" to "WORD", "front" to "water", "back" to "nước")
        if (types != null) body["cardTypes"] = types
        if (example != null) body["example"] = example
        return json.writeValueAsString(body)
    }

    private fun postCard(body: String) =
        mvc.post(cards) {
            header("Authorization", authorization)
            contentType = MediaType.APPLICATION_JSON
            content = body
        }

    private class Card(
        node: JsonNode,
    ) {
        val id: UUID = UUID.fromString(node.get("id").asString())
        val itemId: UUID = UUID.fromString(node.get("itemId").asString())
        val cardType: String = node.get("cardType").asString()
        val example: String? = node.get("example")?.asString()
    }

    private fun create(types: List<String>?): Card {
        val response = postCard(input(types)).andExpect { status { isCreated() } }.andReturn().response
        return Card(json.readTree(response.contentAsByteArray))
    }

    private fun listCards(): List<Card> {
        val response =
            mvc
                .get(cards) { header("Authorization", authorization) }
                .andExpect { status { isOk() } }
                .andReturn()
                .response
        return json.readTree(response.contentAsByteArray).values().map(::Card)
    }

    @Test
    fun createsFourDistinctCardsForOneItem() {
        val first = create(allTypes)
        val siblings = listCards()
        siblings.map { it.cardType }.sorted() shouldBe allTypes.sorted()
        siblings.map { it.itemId }.toSet() shouldBe setOf(first.itemId)
        siblings.map { it.id }.toSet().size shouldBe 4
        siblings.single { it.cardType == "MEANING" }.id shouldBe first.id
    }

    @Test
    fun createsOnlySelectedTypesWithoutImplicitMeaning() {
        val types = listOf("LISTENING", "SPEAKING")
        val first = create(types)
        val siblings = listCards()
        siblings.map { it.cardType }.sorted() shouldBe types
        siblings.single { it.id == first.id }.cardType shouldBe "LISTENING"
        siblings.map { it.itemId }.toSet() shouldBe setOf(first.itemId)
    }

    @Test
    fun clozeWithoutContextRejectsEntireRequest() {
        postCard(input(listOf("MEANING", "CLOZE"), example = null)).andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
        listCards() shouldBe emptyList<Card>()
    }

    @Test
    fun defaultMeaningGetsNewState() {
        val card = create(null)
        card.cardType shouldBe "MEANING"
        state(card.id) shouldBe Progress("NEW", 0, 0)
    }

    @Test
    fun siblingStatesAreIndependent() {
        create(allTypes)
        val siblings = listCards()
        siblings.size shouldBe 4
        siblings.forEach { state(it.id) shouldBe Progress("NEW", 0, 0) }
        val chosen = siblings.single { it.cardType == "CLOZE" }
        seedProgress(chosen.id)
        siblings.forEach {
            val expected = if (it.id == chosen.id) Progress("LEARNING", 1, 0) else Progress("NEW", 0, 0)
            state(it.id) shouldBe expected
        }
    }

    @Test
    fun editingContentPreservesProgressAndIdentity() {
        val original = create(null)
        state(original.id) shouldBe Progress("NEW", 0, 0)
        seedProgress(original.id)
        mvc
            .put("$cards/${original.id}") {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content = input(null, example = "Water, please.")
            }.andExpect { status { isOk() } }
        val saved = listCards().single()
        saved.id shouldBe original.id
        saved.itemId shouldBe original.itemId
        saved.example shouldBe "Water, please."
        state(saved.id) shouldBe Progress("LEARNING", 1, 0)
    }

    @Test
    fun editingMeaningCannotRemoveSharedClozeContext() {
        val meaning = create(listOf("MEANING", "CLOZE"))
        mvc
            .put("$cards/${meaning.id}") {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content = input(null, example = null)
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.errorCode") { value("INVALID_REQUEST") }
            }
        listCards().single { it.cardType == "CLOZE" }.example shouldBe "Can I have some water?"
    }

    @Test
    fun rejectsRepeatedTypesAndPreservesRequestedOrder() {
        postCard(input(listOf("CLOZE", "CLOZE"))).andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
        listCards() shouldBe emptyList<Card>()
        create(listOf("SPEAKING", "MEANING")).cardType shouldBe "SPEAKING"
    }

    private data class Progress(
        val state: String,
        val reps: Int,
        val lapses: Int,
    )

    // Fixture SRS trên PostgreSQL Testcontainers. Chỉ gọi vocabulary qua HTTP.
    private fun state(id: UUID): Progress {
        val table = jdbc.queryForObject("select to_regclass('srs.card_state')::text", String::class.java)
        checkNotNull(table) { "Expected srs.card_state after successful card creation, but the table is absent" }
        return jdbc
            .query(
                "select state, reps, lapses from srs.card_state where card_id = ?",
                { row, _ -> Progress(row.getString("state"), row.getInt("reps"), row.getInt("lapses")) },
                id,
            ).single()
    }

    private fun seedProgress(id: UUID) {
        jdbc.update("update srs.card_state set state = 'LEARNING', reps = 1 where card_id = ?", id) shouldBe 1
    }
}
