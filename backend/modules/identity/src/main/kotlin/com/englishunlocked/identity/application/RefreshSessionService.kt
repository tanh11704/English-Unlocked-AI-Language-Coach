package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.RefreshDecision
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

@Service
class RefreshSessionService(
    private val store: SessionRotation,
    private val issuer: SessionRenewal,
    private val clock: Clock,
) : RefreshSessionUseCase {
    // Trả null để transaction thu hồi do reuse vẫn commit trước khi trả 401.
    @Transactional
    override fun refresh(token: String): TokenPair? {
        val current = store.lockActiveSession(issuer.digest(token)) ?: return null
        val now = clock.instant()
        return when (RefreshDecision.decide(current.expiresAt, current.rotatedAt, now)) {
            RefreshDecision.DENY -> null
            RefreshDecision.REVOKE_FAMILY -> {
                store.revokeReusedFamily(current.familyId, now)
                null
            }
            RefreshDecision.ROTATE -> {
                val next = UUID.randomUUID()
                val pair = issuer.renew(current.userId, current.familyId, next, now)
                store.markRotated(current.id, next, now)
                pair
            }
        }
    }
}
