package com.englishunlocked.identity.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class EmailSendPolicyTest {
    private val now = Instant.parse("2026-12-22T12:00:00Z")

    private fun ago(seconds: Long) = now.minusSeconds(seconds)

    @Test
    fun `should allow first mail`() {
        EmailSendPolicy.check(emptyList(), now) shouldBe SendDecision.Allowed
    }

    @Test
    fun `should deny within 60 seconds of last mail with remaining wait`() {
        EmailSendPolicy.check(listOf(ago(18)), now) shouldBe SendDecision.Denied(Duration.ofSeconds(42))
    }

    @Test
    fun `should allow exactly 60 seconds after last mail`() {
        EmailSendPolicy.check(listOf(ago(60)), now) shouldBe SendDecision.Allowed
    }

    @Test
    fun `should deny sixth mail within an hour until the oldest leaves the window`() {
        val sent = listOf(ago(3000), ago(2400), ago(1800), ago(1200), ago(600))
        EmailSendPolicy.check(sent, now) shouldBe SendDecision.Denied(Duration.ofSeconds(600))
    }

    @Test
    fun `should deny eleventh mail within a day until the oldest leaves the window`() {
        val sent = (1..10).map { ago(it * 7200L) } // mỗi 2 giờ, cũ nhất 20 giờ trước
        EmailSendPolicy.check(sent, now) shouldBe SendDecision.Denied(Duration.ofHours(4))
    }

    @Test
    fun `should ignore mails older than one day`() {
        val sent = (1..10).map { ago(86_400L + it) }
        EmailSendPolicy.check(sent, now) shouldBe SendDecision.Allowed
    }
}
