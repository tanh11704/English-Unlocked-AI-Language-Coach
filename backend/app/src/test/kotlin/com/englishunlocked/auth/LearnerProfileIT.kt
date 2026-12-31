package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.jayway.jsonpath.JsonPath
import org.awaitility.Awaitility.await
import org.hamcrest.Matchers.containsInAnyOrder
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
import java.time.Duration
import java.util.UUID

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class LearnerProfileIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val mail: RecordingMailSender,
) {
    private val path = "/api/v1/me/learner-profile"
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

    private fun save(
        minutes: Int = 30,
        goals: String = """["CONVERSATION"]""",
        work: String = "",
    ) = mvc.put(path) {
        header("Authorization", authorization)
        contentType = MediaType.APPLICATION_JSON
        content =
            """
            {
              "goals": $goals, "dailyMinutes": $minutes,
              "sourceLanguage": "vi", "targetLanguage": "en", "locale": "en-GB"
              $work
            }
            """.trimIndent()
    }

    private fun readProfile() = mvc.get(path) { header("Authorization", authorization) }

    @Test
    fun personalityDefaultsForNewProfile() {
        save().andExpect { status { isOk() } }
        readProfile().andExpect {
            status { isOk() }
            jsonPath("$.personalityId") { value("FRIENDLY_MENTOR") }
            jsonPath("$.roastLevel") { value(1) }
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "FRIENDLY_MENTOR", "SARCASTIC_FRIEND", "SENIOR_DEVELOPER", "STRICT_TEACHER",
            "HR_RECRUITER", "TECHNICAL_LEAD", "CHILL_BUDDY", "IELTS_EXAMINER",
        ],
    )
    fun personalityRoundTrip(id: String) {
        save(work = """, "personalityId":"$id"""").andExpect { status { isOk() } }
        readProfile().andExpect {
            status { isOk() }
            jsonPath("$.personalityId") { value(id) }
        }
    }

    @Test
    fun personalityRejectsUnknownId() {
        save(work = """, "personalityId":"UNKNOWN"""").andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2, 3])
    fun roastLevelRoundTrip(level: Int) {
        save(work = """, "roastLevel":$level""").andExpect { status { isOk() } }
        readProfile().andExpect {
            status { isOk() }
            jsonPath("$.roastLevel") { value(level) }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [-1, 4])
    fun roastLevelRejectsOutOfRange(level: Int) {
        save(work = """, "roastLevel":$level""").andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun ac1PersistsMultipleGoals() {
        save(goals = """["CONVERSATION","INTERVIEW"]""").andExpect { status { isOk() } }
        readProfile().andExpect {
            status { isOk() }
            jsonPath("$.goals") { value(containsInAnyOrder("CONVERSATION", "INTERVIEW")) }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [20, 30, 60, 90, 25, 5, 240])
    fun ac2PersistsDailyMinutes(minutes: Int) {
        save(minutes).andExpect { status { isOk() } }
        readProfile().andExpect {
            status { isOk() }
            jsonPath("$.dailyMinutes") { value(minutes) }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [4, 241])
    fun ac2RejectsOutOfRangeMinutes(minutes: Int) {
        save(minutes).andExpect {
            status { isBadRequest() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun ac3PersistsWorkAndLanguageSettings() {
        save(work = """, "profession":"Developer", "techStack":["Kotlin","Swift"]""").andExpect { status { isOk() } }
        readProfile().andExpect {
            status { isOk() }
            jsonPath("$.profession") { value("Developer") }
            jsonPath("$.techStack") { value(containsInAnyOrder("Kotlin", "Swift")) }
            jsonPath("$.sourceLanguage") { value("vi") }
            jsonPath("$.targetLanguage") { value("en") }
            jsonPath("$.locale") { value("en-GB") }
        }
    }

    @Test
    fun replacingProfileClearsOldChoicesAndKeepsAccountsSeparate() {
        readProfile().andExpect { status { isNoContent() } }
        save(goals = """["CONVERSATION","INTERVIEW"]""", work = """, "profession":"Developer", "techStack":["Swift"]""")
            .andExpect { status { isOk() } }
        val other = registerLearner()
        mvc.get(path) { header("Authorization", other) }.andExpect { status { isNoContent() } }

        save(minutes = 25).andExpect { status { isOk() } }
        save(minutes = 4).andExpect { status { isBadRequest() } }
        readProfile().andExpect {
            status { isOk() }
            jsonPath("$.goals") { value(containsInAnyOrder("CONVERSATION")) }
            jsonPath("$.dailyMinutes") { value(25) }
            jsonPath("$.profession") { doesNotExist() }
            jsonPath("$.techStack") { doesNotExist() }
        }
    }

    @Test
    fun requiresAuthenticationForBothOperations() {
        mvc.get(path).andExpect { status { isUnauthorized() } }
        mvc
            .put(path) {
                contentType = MediaType.APPLICATION_JSON
                content = "{}"
            }.andExpect { status { isUnauthorized() } }
    }

    @Test
    fun personalitySurvivesUpdatesFromOlderClients() {
        save(work = """, "personalityId":"CHILL_BUDDY", "roastLevel":0""").andExpect { status { isOk() } }
        save(minutes = 45).andExpect {
            status { isOk() }
            jsonPath("$.personalityId") { value("CHILL_BUDDY") }
            jsonPath("$.roastLevel") { value(0) }
        }
        readProfile().andExpect {
            jsonPath("$.dailyMinutes") { value(45) }
            jsonPath("$.roastLevel") { value(0) }
        }
    }
}
