package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.jayway.jsonpath.JsonPath
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.Duration
import java.util.UUID

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class DeckCrudContractTest(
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

    @Test
    fun newLearnerHasEmptyDeckList() {
        mvc.get(path) { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            content { json("[]") }
        }
    }

    @Test
    fun rejectsBlankDeckName() {
        mvc
            .post(path) {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content = """{"name":"  "}"""
            }.andExpect {
                status { isBadRequest() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.errorCode") { value("INVALID_REQUEST") }
            }
    }

    @Test
    fun ownerCanRenameAndDeleteDeck() {
        val deck = "$path/${createDeck()}"
        mvc
            .put(deck) {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content = """{"name":"Drinks"}"""
            }.andExpect { status { isOk() } }
        mvc.get(deck) { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            jsonPath("$.name") { value("Drinks") }
        }
        mvc.delete(deck) { header("Authorization", authorization) }.andExpect { status { isNoContent() } }
        mvc.get(deck) { header("Authorization", authorization) }.andExpect {
            status { isNotFound() }
            jsonPath("$.errorCode") { value("VOCABULARY_NOT_FOUND") }
        }
    }

    @Test
    fun savesAndReadsCardWithOptionalMemoryHook() {
        val cards = "$path/${createDeck()}/cards"
        val response =
            mvc
                .post(cards) {
                    header("Authorization", authorization)
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        """
                        {
                          "front":"water","back":"nước","lemma":"water","kind":"WORD",
                          "ipa":"/ˈwɔː.tə/","meaningVi":"nước","definitionEn":"a clear liquid we drink",
                          "example":"Can I have some water?","collocations":["drink water"],
                          "commonMistake":"Use some water, not a water, for an unspecified amount.",
                          "memoryHook":"Think of a glass of water."
                        }
                        """.trimIndent()
                }.andExpect { status { isCreated() } }
                .andReturn()
                .response
        val id = JsonPath.read<String>(response.contentAsString, "$.id")
        mvc.get("$cards/$id") { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.cardType") { value("MEANING") }
            jsonPath("$.front") { value("water") }
            jsonPath("$.back") { value("nước") }
            jsonPath("$.lemma") { value("water") }
            jsonPath("$.kind") { value("WORD") }
            jsonPath("$.ipa") { value("/ˈwɔː.tə/") }
            jsonPath("$.meaningVi") { value("nước") }
            jsonPath("$.definitionEn") { value("a clear liquid we drink") }
            jsonPath("$.example") { value("Can I have some water?") }
            jsonPath("$.collocations[0]") { value("drink water") }
            jsonPath("$.commonMistake") { value("Use some water, not a water, for an unspecified amount.") }
            jsonPath("$.memoryHook") { value("Think of a glass of water.") }
        }
    }

    @Test
    fun anotherLearnerCannotReadOrChangeDeck() {
        val deck = "$path/${createDeck()}"
        val other = registerLearner()
        mvc.get(path) { header("Authorization", other) }.andExpect {
            status { isOk() }
            content { json("[]") }
        }
        mvc.get(deck) { header("Authorization", other) }.andExpect {
            status { isNotFound() }
            jsonPath("$.errorCode") { value("VOCABULARY_NOT_FOUND") }
        }
        mvc
            .put(deck) {
                header("Authorization", other)
                contentType = MediaType.APPLICATION_JSON
                content = """{"name":"Drinks"}"""
            }.andExpect { status { isNotFound() } }
        mvc.delete(deck) { header("Authorization", other) }.andExpect { status { isNotFound() } }
        mvc.get(deck) { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            jsonPath("$.name") { value("At a café") }
        }
    }

    @Test
    fun newDeckHasEmptyCardList() {
        val cards = "$path/${createDeck()}/cards"
        mvc.get(cards) { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            content { json("[]") }
        }
    }

    @Test
    fun createsCardWithoutMemoryHookThenUpdatesAndDeletesIt() {
        val cards = "$path/${createDeck()}/cards"
        val response =
            mvc
                .post(cards) {
                    header("Authorization", authorization)
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"front":"tea","back":"trà","lemma":"tea","kind":"WORD"}"""
                }.andExpect {
                    status { isCreated() }
                    jsonPath("$.memoryHook") { doesNotExist() }
                    jsonPath("$.cardType") { value("MEANING") }
                }.andReturn()
                .response
        val id = JsonPath.read<String>(response.contentAsString, "$.id")
        val itemId = JsonPath.read<String>(response.contentAsString, "$.itemId")
        mvc
            .put("$cards/$id") {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content = """{"front":"tea","back":"nước trà","lemma":"tea","kind":"WORD"}"""
            }.andExpect { status { isOk() } }
        mvc.get("$cards/$id") { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            jsonPath("$.itemId") { value(itemId) }
            jsonPath("$.back") { value("nước trà") }
        }
        mvc.delete("$cards/$id") { header("Authorization", authorization) }.andExpect { status { isNoContent() } }
        mvc.get("$cards/$id") { header("Authorization", authorization) }.andExpect {
            status { isNotFound() }
            jsonPath("$.errorCode") { value("VOCABULARY_NOT_FOUND") }
        }
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = ["front", "back", "lemma", "kind"])
    fun rejectsMissingCardField(field: String) {
        val cards = "$path/${createDeck()}/cards"
        val fields = mapOf("front" to "tea", "back" to "trà", "lemma" to "tea", "kind" to "WORD") - field
        mvc
            .post(cards) {
                header("Authorization", authorization)
                contentType = MediaType.APPLICATION_JSON
                content = fields.entries.joinToString(",", "{", "}") { (key, value) -> """"$key":"$value"""" }
            }.andExpect {
                status { isBadRequest() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.errorCode") { value("INVALID_REQUEST") }
            }
    }

    @Test
    fun anotherLearnerCannotAddCardToDeck() {
        val cards = "$path/${createDeck()}/cards"
        val other = registerLearner()
        mvc
            .post(cards) {
                header("Authorization", other)
                contentType = MediaType.APPLICATION_JSON
                content = """{"front":"tea","back":"trà","lemma":"tea","kind":"WORD"}"""
            }.andExpect {
                status { isNotFound() }
                jsonPath("$.errorCode") { value("VOCABULARY_NOT_FOUND") }
            }
    }

    private val tea = """{"front":"tea","back":"trà","lemma":"tea","kind":"WORD"}"""

    private fun addTea(cards: String) =
        mvc.post(cards) {
            header("Authorization", authorization)
            contentType = MediaType.APPLICATION_JSON
            content = tea
        }

    @Test
    fun cardIsScopedToOwnerAndDeck() {
        val cards = "$path/${createDeck()}/cards"
        val response = addTea(cards).andExpect { status { isCreated() } }.andReturn().response
        val id = JsonPath.read<String>(response.contentAsString, "$.id")
        val other = registerLearner()
        mvc.get(cards) { header("Authorization", other) }.andExpect { status { isNotFound() } }
        mvc.get("$cards/$id") { header("Authorization", other) }.andExpect { status { isNotFound() } }
        mvc
            .put("$cards/$id") {
                header("Authorization", other)
                contentType = MediaType.APPLICATION_JSON
                content = tea
            }.andExpect { status { isNotFound() } }
        mvc.delete("$cards/$id") { header("Authorization", other) }.andExpect { status { isNotFound() } }
        val anotherDeck = createDeck()
        mvc.get("$path/$anotherDeck/cards/$id") { header("Authorization", authorization) }.andExpect {
            status { isNotFound() }
            jsonPath("$.errorCode") { value("VOCABULARY_NOT_FOUND") }
        }
        mvc.get(cards) { header("Authorization", authorization) }.andExpect {
            status { isOk() }
            jsonPath("$[0].id") { value(id) }
            jsonPath("$[0].back") { value("trà") }
        }
    }

    @Test
    fun duplicateItemConflictsUntilOriginalDeckIsDeleted() {
        val deck = "$path/${createDeck()}"
        val cards = "$path/${createDeck()}/cards"
        addTea("$deck/cards").andExpect { status { isCreated() } }
        addTea(cards).andExpect {
            status { isConflict() }
            jsonPath("$.errorCode") { value("VOCABULARY_DUPLICATE_ITEM") }
        }
        mvc.delete(deck) { header("Authorization", authorization) }.andExpect { status { isNoContent() } }
        mvc.get("$deck/cards") { header("Authorization", authorization) }.andExpect { status { isNotFound() } }
        addTea(cards).andExpect { status { isCreated() } }
    }
}
