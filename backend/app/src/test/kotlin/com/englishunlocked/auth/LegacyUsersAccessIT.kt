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
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.util.Date
import java.util.UUID

/**
 * Mục 2 (EUALC-24): /api/v1/users cũ (deprecated).
 * GET /users/{id} chỉ trả khi id trùng sub của JWT, id khác trả 404 giống hệt id không tồn tại.
 * POST /users vẫn dùng được ở profile local/test.
 */
@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class LegacyUsersAccessIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val clock: TestClock,
) {
    private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

    private fun createUser(): String {
        val email = "legacy-${UUID.randomUUID().toString().take(8)}@example.com"
        val result =
            mvc
                .post("/api/v1/users") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"email":"$email","displayName":"An"}"""
                }.andReturn()
        result.response.status shouldBe 201
        return uuid.find(result.response.contentAsString)?.value ?: error("POST /users không trả id")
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

    private fun getUser(
        id: String,
        token: String?,
    ) = mvc.get("/api/v1/users/$id") { token?.let { header("Authorization", "Bearer $it") } }.andReturn()

    private fun MvcResult.snapshot() =
        Triple(response.status, response.contentType, response.contentAsString.replace(uuid, "<id>"))

    @Test
    fun `should require a token to read a user`() {
        val me = createUser()

        val result = getUser(me, token = null)

        result.response.status shouldBe 401
        result.response.contentAsString.contains("\"errorCode\":\"UNAUTHENTICATED\"") shouldBe true
    }

    @Test
    fun `should return my own user when id matches token subject`() {
        val me = createUser()

        val result = getUser(me, tokenFor(me))

        result.response.status shouldBe 200
        result.response.contentAsString.contains(me) shouldBe true
    }

    @Test
    fun `should answer another user's id exactly like an unknown id`() {
        val me = createUser()
        val other = createUser()
        val token = tokenFor(me)

        val foreign = getUser(other, token)
        val unknown = getUser(UUID.randomUUID().toString(), token)

        foreign.response.status shouldBe 404
        foreign.snapshot() shouldBe unknown.snapshot()
        foreign.response.contentAsString.contains(other) shouldBe false
    }

    // Bổ sung (vòng review): so UUID theo giá trị
    @Test
    fun `should return my own user when the path uses upper case uuid`() {
        val me = createUser()

        getUser(me.uppercase(), tokenFor(me)).response.status shouldBe 200
    }
}
