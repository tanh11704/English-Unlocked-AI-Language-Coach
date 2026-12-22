package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import io.kotest.matchers.shouldBe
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
import java.util.Date
import java.util.UUID

/** /me trả 401 khi tài khoản không còn ACTIVE, kể cả khi access token còn hạn. */
@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class MeAccountStatusIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val clock: TestClock,
    @Autowired private val jdbc: JdbcTemplate,
) {
    private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

    private fun createUser(): String {
        val email = "status-${UUID.randomUUID().toString().take(8)}@example.com"
        val body =
            mvc
                .post("/api/v1/users") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"email":"$email","displayName":"An"}"""
                }.andReturn()
                .response.contentAsString
        return uuid.find(body)?.value ?: error("POST /users không trả id")
    }

    private fun tokenFor(subject: String): String {
        val now = clock.instant()
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer("english-unlocked")
                .subject(subject)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(600)))
                .claim("sid", UUID.randomUUID().toString())
                .build()
        return SignedJWT(JWSHeader(JWSAlgorithm.HS256), claims)
            .apply { sign(MACSigner(TEST_JWT_SECRET.toByteArray())) }
            .serialize()
    }

    @Test
    fun `should return 401 on me when the account is suspended or deleted`() {
        for (status in listOf("SUSPENDED", "DELETED")) {
            val id = createUser()
            val token = tokenFor(id)
            mvc
                .get("/api/v1/me") { header("Authorization", "Bearer $token") }
                .andReturn()
                .response.status shouldBe 200

            jdbc.update("update identity.app_user set status = ? where id = ?", status, UUID.fromString(id))

            mvc.get("/api/v1/me") { header("Authorization", "Bearer $token") }.andExpect {
                status { isUnauthorized() }
                jsonPath("$.errorCode") { value("UNAUTHENTICATED") }
            }
        }
    }
}
