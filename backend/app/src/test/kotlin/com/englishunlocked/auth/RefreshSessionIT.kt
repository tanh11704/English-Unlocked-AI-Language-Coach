package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import com.jayway.jsonpath.JsonPath
import com.nimbusds.jwt.SignedJWT
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.security.MessageDigest
import java.time.Duration
import java.time.ZoneOffset
import java.util.Base64
import java.util.HexFormat
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class RefreshSessionIT(
    @Autowired private val mvc: MockMvc,
    @Autowired private val clock: TestClock,
    @Autowired private val jdbc: JdbcTemplate,
) {
    private val user = UUID.randomUUID()
    private val family = UUID.randomUUID()
    private val now get() = clock.instant().atOffset(ZoneOffset.UTC)

    private fun seed(
        session: UUID = family,
        daysAgo: Long = 1,
    ): String {
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(kotlin.random.Random.nextBytes(32))
        jdbc.update(
            """insert into identity.app_user(id,email,email_verified,display_name)
               values (?,?,true,'An') on conflict (id) do nothing""",
            user,
            "$user@example.com",
        )
        jdbc.update(
            """insert into identity.refresh_token(id,user_id,family_id,token_hash,issued_at,expires_at)
               values (?,?,?,?,?,?)""",
            UUID.randomUUID(),
            user,
            session,
            hash(token),
            now.minusDays(daysAgo),
            now.minusDays(daysAgo).plusDays(30),
        )
        return token
    }

    private fun hash(token: String) =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.toByteArray()))

    private fun refresh(token: String) =
        mvc
            .post("/api/v1/auth/refresh") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"refreshToken":"$token"}"""
            }.andReturn()
            .response

    private fun expectRejected(response: MockHttpServletResponse) {
        response.status shouldBe 401
        MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(
            MediaType.parseMediaType(requireNotNull(response.contentType)),
        ) shouldBe
            true
        JsonPath.read<String>(response.contentAsString, "$.errorCode") shouldBe "UNAUTHENTICATED"
    }

    private fun activeCount(session: UUID = family) =
        jdbc.queryForObject(
            """select count(*) from identity.refresh_token where family_id = ?
               and rotated_at is null and revoked_at is null and expires_at > ?""",
            Int::class.java,
            session,
            now,
        )

    private fun rotatedToken(secondsAgo: Long): String {
        val old = seed()
        val successor = seed(daysAgo = 0)
        jdbc.update(
            """update identity.refresh_token set rotated_at = ?,
               replaced_by = (select id from identity.refresh_token where token_hash = ?) where token_hash = ?""",
            now.minusSeconds(secondsAgo),
            hash(successor),
            hash(old),
        )
        return old
    }

    @Test
    fun rotatesWithSlidingExpiry() {
        val old = seed(daysAgo = 29)
        val response = refresh(old)
        response.status shouldBe 200
        val body = response.contentAsString
        val access = JsonPath.read<String>(body, "$.accessToken")
        val next = JsonPath.read<String>(body, "$.refreshToken")
        (next != old) shouldBe true
        JsonPath.read<String>(body, "$.tokenType") shouldBe "Bearer"
        JsonPath.read<Int>(body, "$.expiresIn") shouldBe Duration.ofMinutes(15).seconds.toInt()
        SignedJWT.parse(access).jwtClaimsSet.getStringClaim("sid") shouldBe family.toString()
        mvc.get("/api/v1/me") { header("Authorization", "Bearer $access") }.andExpect {
            status { isOk() }
            jsonPath("$.email") { value("$user@example.com") }
        }
        activeCount() shouldBe 1
        jdbc.queryForObject(
            """select count(*) from identity.refresh_token a join identity.refresh_token b on a.replaced_by = b.id
               where a.token_hash = ? and a.rotated_at = ? and b.token_hash = ? and b.expires_at = ?
               and b.family_id = a.family_id and b.user_id = a.user_id""",
            Int::class.java,
            hash(old),
            now,
            hash(next),
            now.plusDays(30),
        ) shouldBe 1
        refresh(next).status shouldBe 200
    }

    @Test
    fun rejectsAtExpiry() {
        expectRejected(refresh(seed(daysAgo = 30)))
        activeCount() shouldBe 0
    }

    @Test
    fun rejectsRevokedToken() {
        val token = seed()
        jdbc.update(
            "update identity.refresh_token set revoked_at = ?, revoke_reason = 'LOGOUT' where family_id = ?",
            now,
            family,
        )
        expectRejected(refresh(token))
        activeCount() shouldBe 0
    }

    @Test
    fun preservesSuccessorDuringGrace() {
        expectRejected(refresh(rotatedToken(59)))
        activeCount() shouldBe 1
    }

    @Test
    fun revokesOnlyReplayedFamilyAtGraceBoundary() {
        val other = UUID.randomUUID()
        seed(other)
        expectRejected(refresh(rotatedToken(60)))
        activeCount() shouldBe 0
        activeCount(other) shouldBe 1
    }

    @Test
    fun issuesOnlyOnePairForConcurrentRequests() {
        val token = seed()
        val barrier = CyclicBarrier(2)
        Executors.newFixedThreadPool(2).use { pool ->
            val requests =
                List(2) {
                    pool.submit<Int> {
                        barrier.await(5, TimeUnit.SECONDS)
                        refresh(token).status
                    }
                }
            requests.map { it.get(10, TimeUnit.SECONDS) }.sorted() shouldBe listOf(200, 401)
        }
        activeCount() shouldBe 1
    }
}
