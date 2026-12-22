package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jwt.JWTClaimsSet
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
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.util.Date
import java.util.UUID

/** AC1-e: /me cần JWT HS256 hợp lệ; các đường auth công khai. */
@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class MeSecurityIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val clock: TestClock,
    @Autowired private val mail: RecordingMailSender,
) {
    private fun token(
        secret: String = TEST_JWT_SECRET,
        subject: String = UUID.randomUUID().toString(),
        expiresInSeconds: Long = 600,
    ): String {
        val now = clock.instant()
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer("english-unlocked")
                .subject(subject)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(expiresInSeconds)))
                .claim("sid", UUID.randomUUID().toString())
                .build()
        return SignedJWT(
            JWSHeader(JWSAlgorithm.HS256),
            claims,
        ).apply { sign(MACSigner(secret.toByteArray())) }.serialize()
    }

    private fun expectUnauthenticated(authorization: String?) {
        mvc
            .get("/api/v1/me") { authorization?.let { header("Authorization", it) } }
            .andExpect {
                status { isUnauthorized() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.errorCode") { value("UNAUTHENTICATED") }
            }
    }

    @Test
    fun `should reject me without token`() = expectUnauthenticated(null)

    @Test
    fun `should reject token signed with another secret`() =
        expectUnauthenticated("Bearer ${token(secret = "another-secret-0123456789abcdef0123456789abcdef")}")

    @Test
    fun `should reject expired token`() = expectUnauthenticated("Bearer ${token(expiresInSeconds = -1)}")

    @Test
    fun `should reject malformed token`() = expectUnauthenticated("Bearer not.a.jwt")

    @Test
    fun `should return my profile with the access token from verification`() {
        val email = "me-${UUID.randomUUID().toString().take(8)}@example.com"
        val start =
            mvc
                .post("/api/v1/auth/registrations") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"email":"$email","password":"mat khau 123","displayName":"An"}"""
                }.andReturn()
        start.response.status shouldBe 202
        val id =
            requireNotNull(
                Regex("[0-9a-f-]{36}").find(start.response.contentAsString),
            ) { "thiếu registrationId" }.value
        await().atMost(Duration.ofSeconds(5)).until { mail.textsTo(email).isNotEmpty() }
        val tokens =
            mvc
                .post("/api/v1/auth/registrations/$id/verification") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"code":"${mail.lastCodeFor(email)}"}"""
                }.andReturn()
                .response.contentAsString
        val access =
            requireNotNull(
                Regex("\"accessToken\":\"([^\"]+)\"").find(tokens),
            ) { "thiếu accessToken" }.groupValues[1]

        mvc.get("/api/v1/me") { header("Authorization", "Bearer $access") }.andExpect {
            status { isOk() }
            jsonPath("$.email") { value(email) }
        }
    }

    @Test
    fun `should keep auth endpoints public`() {
        mvc
            .post("/api/v1/auth/login") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"nobody@example.com","password":"mat khau 123"}"""
            }.andExpect {
                status { isUnauthorized() }
                jsonPath("$.errorCode") { value("IDENTITY_INVALID_CREDENTIALS") }
            }
    }
}
