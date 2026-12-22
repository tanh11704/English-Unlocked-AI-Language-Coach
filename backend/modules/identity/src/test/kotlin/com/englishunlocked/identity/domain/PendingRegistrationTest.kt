package com.englishunlocked.identity.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class PendingRegistrationTest {
    private val now = Instant.parse("2026-12-22T02:00:00Z")
    private val email = Email.of("an@example.com")
    private val hash = PasswordHash("\$argon2id\$fake")
    private val code = CodeHash("code-1")

    private fun real(decoy: Boolean = false) =
        PendingRegistration(
            RegistrationId.new(),
            email,
            "An",
            if (decoy) null else hash,
            code,
            0,
            now.plus(PendingRegistration.CODE_TTL),
            now,
            null,
            null,
            decoy,
        )

    // AC1-a
    @Test
    fun `should start open registration with 5 attempts that expires after 15 minutes`() {
        val registration = PendingRegistration.start(email, "  An  ", hash, code, now)

        registration.email shouldBe email
        registration.displayName shouldBe "An"
        registration.passwordHash shouldBe hash
        registration.codeHash shouldBe code
        registration.failedAttempts shouldBe 0
        registration.createdAt shouldBe now
        registration.expiresAt shouldBe Instant.parse("2026-12-22T02:15:00Z")
        registration.decoy shouldBe false
        registration.closed shouldBe false
    }

    @Test
    fun `should give each registration its own id so a password belongs to one attempt`() {
        PendingRegistration.start(email, "An", hash, code, now).id shouldNotBe
            PendingRegistration.start(email, "An", PasswordHash("\$argon2id\$other"), code, now).id
    }

    @Test
    fun `should reject registration when display name is blank`() {
        shouldThrow<IllegalArgumentException> { PendingRegistration.start(email, "   ", hash, code, now) }
    }

    @Test
    fun `should reject registration when display name exceeds 50 characters`() {
        shouldThrow<IllegalArgumentException> {
            PendingRegistration.start(email, "a".repeat(UserAccount.MAX_DISPLAY_NAME_LENGTH + 1), hash, code, now)
        }
    }

    // AC1-b (A): decoy
    @Test
    fun `should build decoy without password that behaves like a closed registration`() {
        val decoy = PendingRegistration.decoy(email, "An", code, now)

        decoy.decoy shouldBe true
        decoy.passwordHash shouldBe null
        decoy.expiresAt shouldBe now.plus(PendingRegistration.CODE_TTL)
        decoy.failedAttempts shouldBe 0
        decoy.closed shouldBe true
    }

    // AC1-d / AC1-f: đánh giá mã
    @Test
    fun `should accept matching code on open registration before expiry`() {
        real().assess(codeMatches = true, now = now.plusSeconds(60)) shouldBe CodeAssessment.Accepted
    }

    @Test
    fun `should reject wrong code while attempts remain`() {
        real().assess(codeMatches = false, now = now) shouldBe CodeAssessment.Rejected
    }

    @Test
    fun `should report expired at exactly 15 minutes even when code matches`() {
        real().assess(codeMatches = true, now = now.plus(Duration.ofMinutes(15))) shouldBe CodeAssessment.Expired
    }

    @Test
    fun `should report exhausted after 5 failures even when code now matches`() {
        real().copy(failedAttempts = 5).assess(codeMatches = true, now = now) shouldBe CodeAssessment.Exhausted
    }

    @Test
    fun `should never accept a closed registration and count it as wrong code`() {
        val decoy = real(decoy = true)
        decoy.assess(codeMatches = true, now = now) shouldBe CodeAssessment.Rejected
        real().copy(consumedAt = now).assess(codeMatches = true, now = now) shouldBe CodeAssessment.Rejected
        real().copy(invalidatedAt = now).assess(codeMatches = true, now = now) shouldBe CodeAssessment.Rejected
    }

    @Test
    fun `should keep exhausted and expired visible on decoy like on a real registration`() {
        val decoy = real(decoy = true)
        decoy.copy(failedAttempts = 5).assess(false, now) shouldBe CodeAssessment.Exhausted
        decoy.assess(false, now.plus(Duration.ofMinutes(15))) shouldBe CodeAssessment.Expired
    }

    @Test
    fun `should reissue with same id new code reset attempts and new expiry`() {
        val later = now.plus(Duration.ofMinutes(20))
        val original = real()
        val reissued = original.copy(failedAttempts = 5).reissue(CodeHash("code-2"), later)

        reissued.id shouldBe original.id
        reissued.codeHash shouldBe CodeHash("code-2")
        reissued.failedAttempts shouldBe 0
        reissued.expiresAt shouldBe later.plus(PendingRegistration.CODE_TTL)
        reissued.invalidatedAt shouldBe null
    }
}
