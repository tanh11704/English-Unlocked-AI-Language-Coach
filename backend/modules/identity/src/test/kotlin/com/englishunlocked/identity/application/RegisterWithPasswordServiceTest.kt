package com.englishunlocked.identity.application

import com.englishunlocked.identity.application.fakes.FakeCodeHasher
import com.englishunlocked.identity.application.fakes.FakeOutbox
import com.englishunlocked.identity.application.fakes.FakePasswordHasher
import com.englishunlocked.identity.application.fakes.FakeRegistrations
import com.englishunlocked.identity.application.fakes.FakeSendLog
import com.englishunlocked.identity.application.fakes.FakeUsers
import com.englishunlocked.identity.application.fakes.MutableClock
import com.englishunlocked.identity.application.fakes.SequenceCodes
import com.englishunlocked.identity.application.fakes.fromNumberForTest
import com.englishunlocked.identity.application.fakes.verifiedUser
import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.PasswordHash
import com.englishunlocked.identity.domain.PasswordInvalidException
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationMail
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.VerificationCode
import com.englishunlocked.platform.error.InvalidRequestException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.springframework.transaction.support.TransactionOperations
import java.time.Duration
import java.time.Instant

/** AC1-b + thiết kế A, B: phản hồi giống nhau, thư khác nhau, giới hạn theo email. */
class RegisterWithPasswordServiceTest {
    private val clock = MutableClock(Instant.parse("2026-12-22T02:00:00Z"))
    private val users = FakeUsers()
    private val registrations = FakeRegistrations()
    private val sendLog = FakeSendLog()
    private val passwords = FakePasswordHasher()
    private val outbox = FakeOutbox()
    private val codes = SequenceCodes(111_111, 222_222, 333_333)
    private val service =
        RegisterWithPasswordService(
            users,
            registrations,
            sendLog,
            passwords,
            FakeCodeHasher(),
            codes,
            outbox,
            clock,
            TransactionOperations.withoutTransaction(),
        )
    private val email = Email.of("an@example.com")

    private fun command(
        rawEmail: String = "an@example.com",
        password: String = "mat khau 123",
    ) = RegisterWithPasswordCommand(rawEmail, password, "An", MailLocale.VI)

    private fun verifiedUser() = users.save(verifiedUser(email, clock.now, "old"))

    @Test
    fun `should store open registration with this password and enqueue code mail for new email`() {
        val id = service.register(command()).id

        val saved = registrations.findById(id).shouldNotBeNull()
        saved.decoy shouldBe false
        saved.passwordHash shouldBe PasswordHash("hash:mat khau 123")
        saved.codeHash shouldBe CodeHash("${id.value}:111111")
        saved.expiresAt shouldBe clock.now.plus(PendingRegistration.CODE_TTL)
        outbox.mails shouldContainExactly
            listOf(RegistrationMail.Code(email, MailLocale.VI, VerificationCode.fromNumberForTest(111_111)))
        sendLog.entries shouldHaveSize 1
    }

    @Test
    fun `should normalize email before storing`() {
        val id = service.register(command(rawEmail = "  An@Example.COM ")).id

        registrations.findById(id).shouldNotBeNull().email shouldBe email
    }

    @Test
    fun `should start real registration with new code when legacy account is still unverified`() {
        users.save(UserAccount(UserId.new(), email, "Old", clock.now))

        val id = service.register(command()).id

        registrations.findById(id).shouldNotBeNull().decoy shouldBe false
        (outbox.mails.single() is RegistrationMail.Code) shouldBe true
    }

    @Test
    fun `should create a separate registration with its own id when email already has an open one`() {
        val first = service.register(command(password = "first pass")).id
        clock.advanceSeconds(61)

        val second = service.register(command(password = "second pass")).id

        second shouldNotBe first
        registrations.findById(first).shouldNotBeNull().passwordHash shouldBe PasswordHash("hash:first pass")
        registrations.findById(second).shouldNotBeNull().passwordHash shouldBe PasswordHash("hash:second pass")
    }

    @Test
    fun `should store decoy and enqueue already-registered mail when email is verified`() {
        verifiedUser()

        val id = service.register(command()).id

        val decoy = registrations.findById(id).shouldNotBeNull()
        decoy.decoy shouldBe true
        decoy.passwordHash shouldBe null
        outbox.mails shouldContainExactly listOf(RegistrationMail.AlreadyRegistered(email, MailLocale.VI))
        users.findByEmail(email).shouldNotBeNull().passwordHash shouldBe PasswordHash("hash:old")
    }

    @Test
    fun `should hash the password once for decoy too so timing does not reveal the account`() {
        verifiedUser()
        service.register(command())
        val decoyHashCalls = passwords.hashCalls

        service.register(command(rawEmail = "new@example.com"))

        decoyHashCalls shouldBe 1
        passwords.hashCalls shouldBe 2
    }

    @Test
    fun `should still return a stored registration but send nothing when email is rate limited`() {
        service.register(command())
        clock.advanceSeconds(18)

        val id = service.register(command()).id

        registrations.findById(id).shouldNotBeNull()
        outbox.mails shouldHaveSize 1
        sendLog.entries shouldHaveSize 1
    }

    @Test
    fun `should rate limit decoy the same way`() {
        verifiedUser()
        service.register(command())
        clock.advanceSeconds(18)

        service.register(command())

        outbox.mails shouldHaveSize 1
    }

    @Test
    fun `should take the per-email lock before checking the send log`() {
        service.register(command())

        sendLog.locks shouldBe 1
    }

    @Test
    fun `should reject short password before storing anything`() {
        // N2: lỗi domain 400 IDENTITY_PASSWORD_INVALID thay cho IllegalArgumentException (500)
        shouldThrow<PasswordInvalidException> { service.register(command(password = "short")) }

        registrations.byId.values
            .toList()
            .shouldBeEmpty()
        outbox.mails.shouldBeEmpty()
    }

    // Bổ sung (lượt duyệt Red thứ hai): resendAfterSeconds và UUIDv7
    @Test
    fun `should report 60 seconds until next mail when a mail was just sent`() {
        service.register(command()).resendAfter shouldBe Duration.ofSeconds(60)
    }

    @Test
    fun `should report remaining wait when rate limited`() {
        service.register(command())
        clock.advanceSeconds(18)

        service.register(command()).resendAfter shouldBe Duration.ofSeconds(42)
    }

    @Test
    fun `should compute resend wait the same way for decoy`() {
        users.save(verifiedUser(email, clock.now, "old"))

        service.register(command()).resendAfter shouldBe Duration.ofSeconds(60)
        clock.advanceSeconds(18)
        service.register(command()).resendAfter shouldBe Duration.ofSeconds(42)
    }

    @Test
    fun `should generate UUIDv7 ids stamped with now for both real and decoy`() {
        users.save(verifiedUser(Email.of("owner@example.com"), clock.now, "old"))

        val real = service.register(command()).id.value
        val decoy = service.register(command(rawEmail = "owner@example.com")).id.value

        real.version() shouldBe 7
        decoy.version() shouldBe 7
        (real.mostSignificantBits ushr 16) shouldBe clock.now.toEpochMilli()
        (decoy.mostSignificantBits ushr 16) shouldBe clock.now.toEpochMilli()
    }

    // Bổ sung (N2): email và tên hiển thị sai trả mã validation của platform, không lưu, không hash
    @Test
    fun `should reject invalid email or blank display name with INVALID_REQUEST before hashing`() {
        val invalid =
            listOf(
                RegisterWithPasswordCommand("an@localhost", "mat khau 123", "An", MailLocale.VI),
                RegisterWithPasswordCommand("an@example.com", "mat khau 123", "   ", MailLocale.VI),
                RegisterWithPasswordCommand("an@example.com", "mat khau 123", "A".repeat(51), MailLocale.VI),
            )

        for (bad in invalid) {
            shouldThrow<InvalidRequestException> { service.register(bad) }
        }
        passwords.hashCalls shouldBe 0
        registrations.byId.values
            .toList()
            .shouldBeEmpty()
        outbox.mails.shouldBeEmpty()
    }
}
