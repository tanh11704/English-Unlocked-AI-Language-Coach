package com.englishunlocked.identity.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant

class UserAccountTest {
    private val now = Instant.parse("2026-12-22T02:00:00Z")
    private val email = Email.of("an@example.com")

    @Test
    fun `should trim display name when registering user`() {
        val user = UserAccount.register(email, "  An Nguyen  ", now)

        user.email shouldBe email
        user.displayName shouldBe "An Nguyen"
        user.createdAt shouldBe now
    }

    @Test
    fun `should reject user when display name is blank`() {
        shouldThrow<IllegalArgumentException> {
            UserAccount.register(email, "   ", now)
        }
    }

    @Test
    fun `should reject user when display name exceeds 50 characters`() {
        val tooLong = "a".repeat(UserAccount.MAX_DISPLAY_NAME_LENGTH + 1)

        shouldThrow<IllegalArgumentException> {
            UserAccount.register(email, tooLong, now)
        }
    }
}
