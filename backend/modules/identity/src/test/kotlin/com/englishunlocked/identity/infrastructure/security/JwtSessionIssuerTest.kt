package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.application.NewRefreshToken
import com.englishunlocked.identity.domain.UserId
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.crypto.MACVerifier
import com.nimbusds.jwt.SignedJWT
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.util.HexFormat

/** AC1-d/e: access JWT HS256 15 phút, sid = family; refresh ngẫu nhiên chỉ lưu SHA-256. */
class JwtSessionIssuerTest {
    private val secret = "s".repeat(AuthSecrets.MIN_BYTES)
    private val stored = mutableListOf<NewRefreshToken>()
    private val issuer = JwtSessionIssuer(secret) { stored += it }
    private val now = Instant.parse("2026-12-22T02:00:00Z")
    private val user = UserId.new()

    @Test
    fun `should sign HS256 access token for the user that expires in 15 minutes`() {
        val pair = issuer.issue(user, now)

        val jwt = SignedJWT.parse(pair.accessToken)
        jwt.header.algorithm shouldBe JWSAlgorithm.HS256
        jwt.verify(MACVerifier(secret.toByteArray())) shouldBe true
        jwt.jwtClaimsSet.subject shouldBe user.value.toString()
        jwt.jwtClaimsSet.issuer shouldBe JwtSessionIssuer.ISSUER
        jwt.jwtClaimsSet.issueTime.toInstant() shouldBe now
        jwt.jwtClaimsSet.expirationTime.toInstant() shouldBe now.plus(Duration.ofMinutes(15))
        pair.expiresInSeconds shouldBe 900
    }

    @Test
    fun `should store only the hash of a 256-bit refresh token in a new family carried as sid`() {
        val pair = issuer.issue(user, now)

        pair.refreshToken shouldMatch Regex("^[A-Za-z0-9_-]{43}$")
        val row = stored.single()
        row.userId shouldBe user
        row.tokenHash shouldBe
            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pair.refreshToken.toByteArray()))
        row.issuedAt shouldBe now
        row.expiresAt shouldBe now.plus(Duration.ofDays(30))
        SignedJWT
            .parse(pair.accessToken)
            .jwtClaimsSet
            .getStringClaim("sid")
            .shouldNotBeNull() shouldBe
            row.familyId.toString()
    }

    @Test
    fun `should create a different family and token for each login`() {
        val a = issuer.issue(user, now)
        val b = issuer.issue(user, now)

        a.refreshToken shouldNotBe b.refreshToken
        stored[0].familyId shouldNotBe stored[1].familyId
    }
}
