package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.jayway.jsonpath.JsonPath
import org.awaitility.Awaitility.await
import org.hamcrest.Matchers.containsInAnyOrder
import org.junit.jupiter.api.Test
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
import java.time.Duration
import java.util.UUID

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class LearnerInterestsIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
) {
    private val path = "/api/v1/me/interests"
    private val authorization by lazy { registerLearner() }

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

    private fun save(body: String) =
        mvc.put(path) {
            header("Authorization", authorization)
            contentType = MediaType.APPLICATION_JSON
            content = body
        }

    private fun readInterests() = mvc.get(path) { header("Authorization", authorization) }

    @Test
    fun ac1PersistsThreeTags() {
        save("""{"tags":["tech","travel","food"]}""").andExpect { status { isOk() } }
        readInterests().andExpect {
            status { isOk() }
            jsonPath("$.tags") { value(containsInAnyOrder("tech", "travel", "food")) }
        }
    }

    @Test
    fun ac1PersistsCustomTopicWithoutTags() {
        save("""{"tags":[],"customText":"Nuôi mèo"}""").andExpect { status { isOk() } }
        readInterests().andExpect {
            status { isOk() }
            jsonPath("$.customText") { value("Nuôi mèo") }
            jsonPath("$.tags") { isEmpty() }
        }
    }

    @Test
    fun ac1RejectsTwoTagsWithoutCustomTopic() {
        save("""{"tags":["tech","travel"],"customText":"   "}""").andExpect {
            status { isBadRequest() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun replacementIsAtomicAndPrivate() {
        readInterests().andExpect { status { isNoContent() } }
        save("""{"tags":["music"],"customText":" Nuôi mèo "}""").andExpect {
            status { isOk() }
            jsonPath("$.customText") { value("Nuôi mèo") }
        }
        mvc.get(path) { header("Authorization", registerLearner()) }.andExpect { status { isNoContent() } }
        save("""{"tags":["food","food","tech"]}""").andExpect { status { isBadRequest() } }
        readInterests().andExpect { jsonPath("$.customText") { value("Nuôi mèo") } }
        save("""{"tags":["travel","food","tech"]}""").andExpect { status { isOk() } }
        readInterests().andExpect {
            jsonPath("$.tags") { value(containsInAnyOrder("travel", "food", "tech")) }
            jsonPath("$.customText") { doesNotExist() }
        }
    }

    @Test
    fun requiresAuthentication() {
        mvc.get(path).andExpect { status { isUnauthorized() } }
        mvc
            .put(path) {
                contentType = MediaType.APPLICATION_JSON
                content = """{"tags":[],"customText":"Nuôi mèo"}"""
            }.andExpect { status { isUnauthorized() } }
    }
}
