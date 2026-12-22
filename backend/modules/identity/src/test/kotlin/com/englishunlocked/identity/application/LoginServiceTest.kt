package com.englishunlocked.identity.application

import com.englishunlocked.identity.application.fakes.FakePasswordHasher
import com.englishunlocked.identity.application.fakes.FakeRegistrations
import com.englishunlocked.identity.application.fakes.FakeSessions
import com.englishunlocked.identity.application.fakes.FakeUsers
import com.englishunlocked.identity.application.fakes.MutableClock
import com.englishunlocked.identity.application.fakes.pending
import com.englishunlocked.identity.application.fakes.verifiedUser
import com.englishunlocked.identity.domain.AccountStatus
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.InvalidCredentialsException
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant

/** AC1-c + thiết kế D. */
class LoginServiceTest {
    private val t0 = Instant.parse("2026-12-22T02:00:00Z")
    private val clock = MutableClock(t0.plusSeconds(3600))
    private val users = FakeUsers()
    private val registrations = FakeRegistrations()
    private val passwords = FakePasswordHasher()
    private val sessions = FakeSessions()
    private val service = LoginService(users, passwords, sessions, clock)
    private val email = Email.of("an@example.com")

    @Test
    fun `should issue tokens for verified account with right password`() {
        val user = verifiedUser(email, t0, CORRECT).also { users.save(it) }

        service.login("  AN@example.com ", CORRECT)

        sessions.issuedFor shouldBe listOf(user.id)
    }

    @Test
    fun `should refuse wrong password without tokens`() {
        users.save(verifiedUser(email, t0, CORRECT))

        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", WRONG) }

        sessions.issuedFor.shouldBeEmpty()
    }

    @Test
    fun `should run one dummy hash check when email is unknown`() {
        shouldThrow<InvalidCredentialsException> { service.login("ghost@example.com", "bat ky mat khau") }

        passwords.matchCalls shouldBe 1
    }

    @Test
    fun `should run one dummy hash check for oauth-only account without password`() {
        users.save(verifiedUser(email, t0, password = null))

        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", "bat ky mat khau") }

        passwords.matchCalls shouldBe 1
    }

    // N1 (b): login không tra pending_registration; mọi lỗi là cùng một 401
    @Test
    fun `should refuse with 401 and no tokens even when password matches an open registration`() {
        registrations.save(pending(email, t0, password = "cho xac thuc"))

        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", "cho xac thuc") }

        sessions.issuedFor.shouldBeEmpty()
        passwords.matchCalls shouldBe 1
    }

    @Test
    fun `should treat legacy unverified account without registration as wrong credentials`() {
        users.save(UserAccount(UserId.new(), email, "Old", t0))

        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", "bat ky mat khau") }
    }

    // Bổ sung (lượt duyệt Red thứ hai): tài khoản không ACTIVE
    @Test
    fun `should refuse suspended or deleted account with right password like a wrong password`() {
        for (status in listOf(AccountStatus.SUSPENDED, AccountStatus.DELETED)) {
            val other = Email.of("${status.name.lowercase()}@example.com")
            users.save(verifiedUser(other, t0, CORRECT).copy(status = status))

            shouldThrow<InvalidCredentialsException> { service.login(other.value, CORRECT) }
        }
        sessions.issuedFor.shouldBeEmpty()
    }

    // Bổ sung (N1, N2): đúng một lần Argon2 trên mọi đường, mật khẩu ngắn là 401
    @Test
    fun `should run exactly one hash check on every login path`() {
        users.save(verifiedUser(email, t0, CORRECT))
        users.save(UserAccount(UserId.new(), Email.of("legacy@example.com"), "Old", t0))
        users.save(
            verifiedUser(Email.of("suspended@example.com"), t0, CORRECT).copy(status = AccountStatus.SUSPENDED),
        )
        registrations.save(pending(Email.of("pending@example.com"), t0, password = "cho xac thuc"))
        val attempts =
            listOf(
                "an@example.com" to CORRECT,
                "an@example.com" to WRONG,
                "an@example.com" to "short",
                "nobody@example.com" to "bat ky mat khau",
                "not-an-email" to "bat ky mat khau",
                "legacy@example.com" to "bat ky mat khau",
                "suspended@example.com" to CORRECT,
                "pending@example.com" to "cho xac thuc",
            )

        for ((address, password) in attempts) {
            val before = passwords.matchCalls
            runCatching { service.login(address, password) }
            withClue("$address / ${password.length} ký tự") { passwords.matchCalls - before shouldBe 1 }
        }
    }

    @Test
    fun `should refuse a too short password like a wrong password`() {
        users.save(verifiedUser(email, t0, CORRECT))

        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", "short") }

        sessions.issuedFor.shouldBeEmpty()
    }

    private companion object {
        // Cụm từ đăng nhập giả cho fake hasher, không phải thông tin đăng nhập thật.
        const val CORRECT = "dung mat khau"
        const val WRONG = "sai mat khau"
    }
}
