package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserId
import java.time.Instant
import java.util.UUID

data class NewRefreshToken(
    val id: UUID,
    val userId: UserId,
    val familyId: UUID,
    val tokenHash: String,
    val issuedAt: Instant,
    val expiresAt: Instant,
)

/** AC1 chỉ lưu phiên mới; xoay vòng và thu hồi thuộc AC3. */
fun interface RefreshTokenStore {
    fun insert(token: NewRefreshToken)
}
