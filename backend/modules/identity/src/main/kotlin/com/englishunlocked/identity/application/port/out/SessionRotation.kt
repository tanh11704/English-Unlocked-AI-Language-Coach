package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserId
import java.time.Instant
import java.util.UUID

data class StoredRefreshToken(
    val id: UUID,
    val userId: UserId,
    val familyId: UUID,
    val expiresAt: Instant,
    val rotatedAt: Instant?,
)

interface SessionRotation {
    fun logout(
        tokenHash: String,
        now: Instant,
    )

    fun logoutAll(
        userId: UserId,
        now: Instant,
    )

    fun lockActiveSession(tokenHash: String): StoredRefreshToken?

    fun markRotated(
        id: UUID,
        successor: UUID,
        now: Instant,
    )

    fun revokeReusedFamily(
        familyId: UUID,
        now: Instant,
    )
}

interface SessionRenewal {
    fun digest(token: String): String

    fun renew(
        userId: UserId,
        familyId: UUID,
        id: UUID,
        now: Instant,
    ): TokenPair
}
