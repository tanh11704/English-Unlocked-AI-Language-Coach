package com.englishunlocked.identity.application

import com.englishunlocked.identity.application.fakes.FakeCodeHasher
import com.englishunlocked.identity.application.fakes.FakeRegistrations
import com.englishunlocked.identity.application.fakes.FakeSessions
import com.englishunlocked.identity.application.fakes.FakeUsers
import com.englishunlocked.identity.application.fakes.MutableClock
import com.englishunlocked.identity.application.fakes.fromNumberForTest
import com.englishunlocked.identity.application.fakes.pending
import com.englishunlocked.identity.application.fakes.verifiedUser
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.PasswordHash
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationNotFoundException
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.VerificationCode
import com.englishunlocked.identity.domain.VerificationCodeExhaustedException
import com.englishunlocked.identity.domain.VerificationCodeExpiredException
import com.englishunlocked.identity.domain.VerificationCodeInvalidException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import kotlin.reflect.jvm.javaMethod

/** AC1-d, AC1-f, thiết kế C: xác thực cần registrationId + mã, không ghi đè tài khoản. */
class VerifyRegistrationServiceTest {
    private val t0 = Instant.parse("2026-12-22T02:00:00Z")
    private val clock = MutableClock(t0.plusSeconds(30))
    private val users = FakeUsers()
    private val registrations = FakeRegistrations()
    private val sessions = FakeSessions()
    private val service =
        VerifyRegistrationService(users, registrations, FakeCodeHasher(), sessions, clock, EmailLock.NONE)
    private val email = Email.of("an@example.com")
    private val right = "111111"
    private val wrong = "999999"

    private fun seeded(
        password: String = "mat khau 123",
        code: Int = 111_111,
        decoy: Boolean = false,
        failedAttempts: Int = 0,
        createdAt: Instant = t0,
    ) = pending(
        email,
        createdAt,
        password = if (decoy) null else password,
        code = VerificationCode.fromNumberForTest(code),
        decoy = decoy,
        failedAttempts = failedAttempts,
    ).also { registrations.save(it) }.id

    @Test
    fun `should create verified account with this registration password and issue tokens`() {
        val id = seeded()

        val tokens = service.verify(id, right)

        val user = users.findByEmail(email).shouldNotBeNull()
        user.emailVerified shouldBe true
        user.passwordHash shouldBe PasswordHash("hash:mat khau 123")
        sessions.issuedFor shouldBe listOf(user.id)
        tokens.accessToken shouldBe "access-${user.id.value}"
        registrations.findById(id).shouldNotBeNull().consumedAt shouldBe clock.now
    }

    @Test
    fun `should cancel every other open registration of the email in the same call`() {
        val other = seeded(password = "other pass", code = 222_222)
        val id = seeded()

        service.verify(id, right)

        registrations.findById(other).shouldNotBeNull().invalidatedAt shouldBe clock.now
    }

    @Test
    fun `should count wrong code and report remaining attempts`() {
        val id = seeded()

        val error = shouldThrow<VerificationCodeInvalidException> { service.verify(id, wrong) }

        error.remainingAttempts shouldBe 4
        registrations.findById(id).shouldNotBeNull().failedAttempts shouldBe 1
        users.byId.values
            .toList()
            .shouldBeEmpty()
    }

    @Test
    fun `should invalidate code on the fifth wrong guess`() {
        val id = seeded(failedAttempts = 4)

        shouldThrow<VerificationCodeExhaustedException> { service.verify(id, wrong) }

        registrations.findById(id).shouldNotBeNull().failedAttempts shouldBe 5
    }

    @Test
    fun `should keep refusing even the right code after five wrong guesses`() {
        val id = seeded(failedAttempts = 5)

        shouldThrow<VerificationCodeExhaustedException> { service.verify(id, right) }

        users.findByEmail(email).shouldBeNull()
    }

    @Test
    fun `should report expired code after 15 minutes without counting an attempt`() {
        val id = seeded()
        clock.now = t0.plusSeconds(15 * 60)

        shouldThrow<VerificationCodeExpiredException> { service.verify(id, right) }

        registrations.findById(id).shouldNotBeNull().failedAttempts shouldBe 0
    }

    @Test
    fun `should treat malformed code as a counted wrong guess`() {
        val id = seeded()

        val error = shouldThrow<VerificationCodeInvalidException> { service.verify(id, "12a456") }

        error.remainingAttempts shouldBe 4
    }

    @Test
    fun `should never verify a decoy and count it exactly like a wrong guess`() {
        val id = seeded(decoy = true)

        val error = shouldThrow<VerificationCodeInvalidException> { service.verify(id, right) }

        error.remainingAttempts shouldBe 4
        sessions.issuedFor.shouldBeEmpty()
    }

    @Test
    fun `should complete legacy unverified account keeping its id`() {
        val legacy = UserAccount(UserId.new(), email, "Old", t0.minusSeconds(3600))
        users.save(legacy)
        val id = seeded()

        service.verify(id, right)

        val user = users.findById(legacy.id).shouldNotBeNull()
        user.emailVerified shouldBe true
        user.passwordHash shouldBe PasswordHash("hash:mat khau 123")
    }

    @Test
    fun `should reject second registration verified later and keep the first password`() {
        val first = seeded(password = "first pass", code = 111_111)
        val second = seeded(password = "second pass", code = 222_222)
        service.verify(first, "111111")

        shouldThrow<VerificationCodeInvalidException> { service.verify(second, "222222") }

        users.findByEmail(email).shouldNotBeNull().passwordHash shouldBe PasswordHash("hash:first pass")
        sessions.issuedFor.size shouldBe 1
    }

    @Test
    fun `should not overwrite an account verified by another path`() {
        users.save(verifiedUser(email, t0, "oauth or earlier"))
        val id = seeded()

        shouldThrow<VerificationCodeInvalidException> { service.verify(id, right) }

        users.findByEmail(email).shouldNotBeNull().passwordHash shouldBe PasswordHash("hash:oauth or earlier")
        sessions.issuedFor.shouldBeEmpty()
    }

    @Test
    fun `should report unknown registration`() {
        shouldThrow<RegistrationNotFoundException> { service.verify(RegistrationId(UUID.randomUUID()), right) }
    }

    // Bổ sung (T4): lỗi khi tạo tài khoản thì rollback cả consumed_at
    private val keptOnRollback: Set<Class<*>> by lazy {
        VerifyRegistrationService::verify
            .javaMethod
            .shouldNotBeNull()
            .getAnnotation(Transactional::class.java)
            .shouldNotBeNull()
            .noRollbackFor
            .map { it.java }
            .toSet()
    }

    @Test
    fun `should cancel this registration without consuming it when the email was verified by another path`() {
        users.save(verifiedUser(email, t0, "oauth or earlier"))
        val id = seeded()

        shouldThrow<VerificationCodeInvalidException> { service.verify(id, right) }

        val after = registrations.findById(id).shouldNotBeNull()
        after.invalidatedAt shouldBe clock.instant()
        after.consumedAt.shouldBeNull()
    }

    @Test
    fun `should roll back the whole verification when completing the legacy account fails`() {
        users.save(UserAccount.register(email, "Old", t0.minusSeconds(3600)))
        users.refuseCompleteUnverified = true
        val id = seeded()

        val error = shouldThrow<RuntimeException> { service.verify(id, right) }

        (error.javaClass in keptOnRollback) shouldBe false
        sessions.issuedFor.shouldBeEmpty()
    }

    @Test
    fun `should roll back the whole verification when creating the account fails`() {
        users.failOnSave = IllegalStateException("duplicate key")
        val id = seeded()

        val error = shouldThrow<IllegalStateException> { service.verify(id, right) }

        (error.javaClass in keptOnRollback) shouldBe false
        sessions.issuedFor.shouldBeEmpty()
    }

    @Test
    fun `should only keep wrong-guess counting when rolling back is skipped`() {
        keptOnRollback shouldBe
            setOf(VerificationCodeInvalidException::class.java, VerificationCodeExhaustedException::class.java)
    }
}
