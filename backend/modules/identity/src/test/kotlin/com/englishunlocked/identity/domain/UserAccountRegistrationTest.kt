package com.englishunlocked.identity.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant

class UserAccountRegistrationTest {
    private val now = Instant.parse("2026-12-22T02:00:00Z")
    private val email = Email.of("an@example.com")

    private fun pending(
        password: String?,
        decoy: Boolean = false,
    ) = PendingRegistration(
        RegistrationId.new(),
        email,
        "An",
        password?.let { PasswordHash(it) },
        CodeHash("c"),
        0,
        now.plus(PendingRegistration.CODE_TTL),
        now,
        null,
        null,
        decoy,
    )

    private val registration = pending("\$argon2id\$mine")

    @Test
    fun `should create verified account carrying the password of this registration`() {
        val user = UserAccount.fromRegistration(registration, now)

        user.email shouldBe email
        user.displayName shouldBe "An"
        user.emailVerified shouldBe true
        user.passwordHash shouldBe PasswordHash("\$argon2id\$mine")
        user.createdAt shouldBe now
    }

    @Test
    fun `should complete legacy unverified account with this registration password`() {
        val legacy = UserAccount.register(email, "Old", now.minusSeconds(3600))

        val completed = legacy.completeWith(registration)

        completed.id shouldBe legacy.id
        completed.emailVerified shouldBe true
        completed.passwordHash shouldBe PasswordHash("\$argon2id\$mine")
    }

    @Test
    fun `should refuse to overwrite an already verified account`() {
        val verified = UserAccount.fromRegistration(registration, now)
        val other = pending("\$argon2id\$attacker")

        shouldThrow<IllegalStateException> { verified.completeWith(other) }
    }

    @Test
    fun `should refuse to build account from decoy`() {
        shouldThrow<IllegalStateException> {
            UserAccount.fromRegistration(pending(null, decoy = true), now)
        }
    }

    // Bổ sung (EUALC-24 vòng review): dùng tên hiển thị vừa nhập
    @Test
    fun `should take the display name entered in this registration when completing a legacy account`() {
        val legacy = UserAccount.register(email, "Old", now.minusSeconds(3600))

        legacy.completeWith(registration).displayName shouldBe "An"
    }
}
