package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.EmailAlreadyUsedException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class RegisterUserServiceTest {
    private val users = mockk<UserRepository>(relaxUnitFun = true)
    private val clock = Clock.fixed(Instant.parse("2026-12-22T02:00:00Z"), ZoneOffset.UTC)
    private val service = RegisterUserService(users, clock)

    @Test
    fun `should save user when email is new`() {
        every { users.existsByEmail(any()) } returns false

        val user = service.register(RegisterUserCommand("an@example.com", "An"))

        user.createdAt shouldBe clock.instant()
        verify { users.save(user) }
    }

    @Test
    fun `should throw when email already used`() {
        every { users.existsByEmail(any()) } returns true

        shouldThrow<EmailAlreadyUsedException> {
            service.register(RegisterUserCommand("an@example.com", "An"))
        }
        verify(exactly = 0) { users.save(any()) }
    }
}
