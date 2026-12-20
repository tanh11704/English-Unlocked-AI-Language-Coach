package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.UserNotFoundException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.Instant

class GetUserServiceTest {
    private val users = mockk<UserRepository>()
    private val service = GetUserService(users)

    @Test
    fun `should return user when user exists`() {
        val user = UserAccount.register(Email.of("an@example.com"), "An", Instant.parse("2026-12-22T02:00:00Z"))
        every { users.findById(user.id) } returns user

        service.get(user.id) shouldBe user
    }

    @Test
    fun `should throw when user does not exist`() {
        val missingId = UserId.new()
        every { users.findById(missingId) } returns null

        shouldThrow<UserNotFoundException> {
            service.get(missingId)
        }
    }
}
