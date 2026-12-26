package com.englishunlocked.identity.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant

class RefreshDecisionTest {
    private val now = Instant.parse("2026-12-26T00:00:00Z")
    private val expires = now.plusSeconds(1)

    @Test
    fun expiresExactlyAtDeadline() {
        RefreshDecision.decide(expires, null, now) shouldBe RefreshDecision.ROTATE
        RefreshDecision.decide(expires, null, expires) shouldBe RefreshDecision.DENY
    }

    @Test
    fun graceNeverIssuesAnotherPair() {
        val boundary = now.minusSeconds(60)
        RefreshDecision.decide(expires, now, now) shouldBe RefreshDecision.DENY
        RefreshDecision.decide(expires, boundary.plusNanos(1), now) shouldBe RefreshDecision.DENY
        RefreshDecision.decide(expires, boundary, now) shouldBe RefreshDecision.REVOKE_FAMILY
        RefreshDecision.decide(expires, boundary.minusNanos(1), now) shouldBe RefreshDecision.REVOKE_FAMILY
    }
}
