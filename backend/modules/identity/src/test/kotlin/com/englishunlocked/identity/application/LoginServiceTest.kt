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
import com.englishunlocked.identity.domain.EmailNotVerifiedException
import com.englishunlocked.identity.domain.InvalidCredentialsException
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import io.kotest.assertions.throwables.shouldThrow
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
    private val service = LoginService(users, registrations, passwords, sessions, clock)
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

    @Test
    fun `should return 403 with registration id when password matches an open registration even if code expired`() {
        val r = pending(email, t0, password = "cho xac thuc").also { registrations.save(it) }

        val error = shouldThrow<EmailNotVerifiedException> { service.login("an@example.com", "cho xac thuc") }

        error.registrationId shouldBe r.id
        sessions.issuedFor.shouldBeEmpty()
    }

    @Test
    fun `should find the matching registration among the 3 newest open ones`() {
        pending(email, t0, password = "p1").also { registrations.save(it) }
        val match = pending(email, t0.plusSeconds(60), password = "p2").also { registrations.save(it) }
        pending(email, t0.plusSeconds(120), password = "p3").also { registrations.save(it) }
        pending(email, t0.plusSeconds(180), password = "p4").also { registrations.save(it) }

        shouldThrow<EmailNotVerifiedException> { service.login("an@example.com", "p2") }.registrationId shouldBe
            match.id
    }

    @Test
    fun `should not look beyond the 3 newest open registrations`() {
        pending(email, t0, password = "oldest").also { registrations.save(it) }
        (1..3).forEach {
            val phrase = "newer $it"
            pending(email, t0.plusSeconds(it * 60L), password = phrase).also { r ->
                registrations.save(r)
            }
        }

        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", "oldest") }
    }

    @Test
    fun `should ignore cancelled and consumed registrations`() {
        registrations.save(pending(email, t0, password = "huy", invalidatedAt = t0))
        registrations.save(pending(email, t0, password = "dung roi", consumedAt = t0))

        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", "huy") }
        shouldThrow<InvalidCredentialsException> { service.login("an@example.com", "dung roi") }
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

    private companion object {
        // Cụm từ đăng nhập giả cho fake hasher, không phải thông tin đăng nhập thật.
        const val CORRECT = "dung mat khau"
        const val WRONG = "sai mat khau"
    }
}
