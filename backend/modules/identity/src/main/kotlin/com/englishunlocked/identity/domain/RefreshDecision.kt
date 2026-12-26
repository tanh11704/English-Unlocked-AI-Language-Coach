package com.englishunlocked.identity.domain

import java.time.Instant

enum class RefreshDecision {
    ROTATE,
    DENY,
    REVOKE_FAMILY,
    ;

    companion object {
        private const val GRACE_SECONDS = 60L

        fun decide(
            expiresAt: Instant,
            rotatedAt: Instant?,
            now: Instant,
        ): RefreshDecision =
            when {
                rotatedAt != null && now >= rotatedAt.plusSeconds(GRACE_SECONDS) -> REVOKE_FAMILY
                rotatedAt != null || now >= expiresAt -> DENY
                else -> ROTATE
            }
    }
}
