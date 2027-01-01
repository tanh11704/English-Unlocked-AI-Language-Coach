package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.englishunlocked.learner.api.CoachingPreferences
import com.englishunlocked.learner.api.CoachingPreferencesQueries
import com.englishunlocked.platform.error.UnauthorizedException
import com.jayway.jsonpath.JsonPath
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.util.UUID

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class CoachingPreferencesIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val jdbc: JdbcTemplate,
    @Autowired private val preferences: CoachingPreferencesQueries,
) {
    @Test
    fun `should ignore a row that only holds review settings`() {
        val id = createUser()
        preferences.coachingPreferences(id) shouldBe null

        save(id, "review-settings", """{"desiredRetention":0.85}""")
        preferences.coachingPreferences(id) shouldBe null

        saveProfile(id)
        preferences.coachingPreferences(id) shouldBe CoachingPreferences("STRICT_TEACHER", 3)
    }

    @Test
    fun `should reject accounts that are no longer active`() {
        for (status in listOf("SUSPENDED", "DELETED")) {
            val id = createUser()
            saveProfile(id)
            jdbc.update("update identity.app_user set status = ? where id = ?", status, id)

            assertThrows<UnauthorizedException> { preferences.coachingPreferences(id) }
        }
    }

    private fun saveProfile(id: UUID) =
        save(
            id,
            "learner-profile",
            """
            {"goals":["CONVERSATION"],"dailyMinutes":30,"sourceLanguage":"vi","targetLanguage":"en",
             "locale":"en-US","personalityId":"STRICT_TEACHER","roastLevel":3}
            """.trimIndent(),
        )

    private fun save(
        id: UUID,
        resource: String,
        body: String,
    ) {
        mvc
            .put("/api/v1/me/$resource") {
                with(jwt().jwt { it.subject(id.toString()) })
                contentType = MediaType.APPLICATION_JSON
                content = body
            }.andExpect { status { isOk() } }
    }

    private fun createUser(): UUID {
        val response =
            mvc
                .post("/api/v1/users") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"email":"prefs-${UUID.randomUUID()}@example.com","displayName":"An"}"""
                }.andReturn()
                .response
        return UUID.fromString(JsonPath.read(response.contentAsString, "$.id"))
    }
}
