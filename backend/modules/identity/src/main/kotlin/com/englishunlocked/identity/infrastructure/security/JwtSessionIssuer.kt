package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.application.NewRefreshToken
import com.englishunlocked.identity.application.RefreshTokenStore
import com.englishunlocked.identity.application.SessionIssuer
import com.englishunlocked.identity.application.SessionRenewal
import com.englishunlocked.identity.application.TokenPair
import com.englishunlocked.identity.domain.UserId
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.HexFormat
import java.util.UUID

/** Access JWT HS256 15 phút; refresh token ngẫu nhiên 256 bit chỉ lưu SHA-256. */
@Component
class JwtSessionIssuer(
    @Value("\${app.auth.jwt-secret:}") private val secret: String,
    private val refreshTokens: RefreshTokenStore,
) : SessionIssuer,
    SessionRenewal {
    private val random = SecureRandom()
    private val signer by lazy { MACSigner(secret.toByteArray(Charsets.UTF_8)) }

    override fun issue(
        userId: UserId,
        now: Instant,
    ): TokenPair = renew(userId, UUID.randomUUID(), UUID.randomUUID(), now)

    override fun digest(token: String) = sha256Hex(token)

    override fun renew(
        userId: UserId,
        familyId: UUID,
        id: UUID,
        now: Instant,
    ): TokenPair {
        val refresh = newRefreshToken()
        refreshTokens.insert(
            NewRefreshToken(
                id = id,
                userId = userId,
                familyId = familyId,
                tokenHash = sha256Hex(refresh),
                issuedAt = now,
                expiresAt = now.plus(Duration.ofDays(REFRESH_TTL_DAYS)),
            ),
        )
        return TokenPair(accessToken(userId, familyId, now), refresh, ACCESS_TTL_SECONDS)
    }

    private fun accessToken(
        userId: UserId,
        familyId: UUID,
        now: Instant,
    ): String {
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer(ISSUER)
                .subject(userId.value.toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(ACCESS_TTL_SECONDS)))
                .jwtID(UUID.randomUUID().toString())
                .claim("sid", familyId.toString())
                .build()
        return SignedJWT(JWSHeader(JWSAlgorithm.HS256), claims).apply { sign(signer) }.serialize()
    }

    private fun newRefreshToken(): String {
        val bytes = ByteArray(REFRESH_BYTES).also(random::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    companion object {
        const val ACCESS_TTL_SECONDS = 900L
        const val REFRESH_TTL_DAYS = 30L
        const val ISSUER = "english-unlocked"
        private const val REFRESH_BYTES = 32

        fun sha256Hex(token: String): String =
            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)))
    }
}
