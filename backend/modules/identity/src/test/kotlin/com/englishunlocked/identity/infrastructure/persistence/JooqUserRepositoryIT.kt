package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.PasswordHash
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

/** AC1-persist + thiết kế C: chỉ cập nhật tài khoản chưa xác thực. */
class JooqUserRepositoryIT {
    private val repo = JooqUserRepository(IdentityPostgres.dsl)
    private val t0 = Instant.parse("2026-12-22T02:00:00Z")
    private val email = Email.of("an@example.com")

    @BeforeEach
    fun clean() = IdentityPostgres.reset()

    @Test
    fun `should round-trip verified account with password and find it case-insensitively`() {
        val user = UserAccount(UserId.new(), email, "An", t0, emailVerified = true, passwordHash = PasswordHash("h"))
        repo.save(user)

        repo.findById(user.id) shouldBe user
        repo.findByEmail(Email.of("an@example.com")) shouldBe user
        repo.existsByEmail(email) shouldBe true
    }

    @Test
    fun `should complete unverified account only once`() {
        val legacy = UserAccount(UserId.new(), email, "Old", t0)
        repo.save(legacy)
        val completed = legacy.copy(emailVerified = true, passwordHash = PasswordHash("first"))

        repo.completeUnverified(completed) shouldBe true
        repo.completeUnverified(completed.copy(passwordHash = PasswordHash("second"))) shouldBe false

        repo.findById(legacy.id).shouldNotBeNull().passwordHash shouldBe PasswordHash("first")
    }

    @Test
    fun `should reject a second account with the same email`() {
        repo.save(UserAccount(UserId.new(), email, "A", t0))

        shouldThrow<Exception> { repo.save(UserAccount(UserId.new(), Email.of("an@example.com"), "B", t0)) }
    }
}
