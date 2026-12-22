package com.englishunlocked.identity.application

import com.englishunlocked.identity.application.fakes.FakeCodeHasher
import com.englishunlocked.identity.application.fakes.FakeOutbox
import com.englishunlocked.identity.application.fakes.FakeRegistrations
import com.englishunlocked.identity.application.fakes.FakeSendLog
import com.englishunlocked.identity.application.fakes.MutableClock
import com.englishunlocked.identity.application.fakes.SequenceCodes
import com.englishunlocked.identity.application.fakes.fromNumberForTest
import com.englishunlocked.identity.application.fakes.pending
import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationMail
import com.englishunlocked.identity.domain.RegistrationNotFoundException
import com.englishunlocked.identity.domain.ResendTooSoonException
import com.englishunlocked.identity.domain.VerificationCode
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** AC1-f + thiết kế B: resend giữ id, thay mã, đặt lại lượt và hạn; giới hạn tính chung theo email. */
class ResendVerificationServiceTest {
    private val t0 = Instant.parse("2026-12-22T02:00:00Z")
    private val clock = MutableClock(t0)
    private val registrations = FakeRegistrations()
    private val sendLog = FakeSendLog()
    private val outbox = FakeOutbox()
    private val codes = SequenceCodes(222_222, 333_333, 444_444, 555_555, 666_666)
    private val resend = ResendVerificationService(registrations, sendLog, FakeCodeHasher(), codes, outbox, clock)
    private val email = Email.of("an@example.com")

    private fun seeded(
        failedAttempts: Int = 0,
        decoy: Boolean = false,
        invalidatedAt: Instant? = null,
    ): RegistrationId {
        val r =
            pending(
                email,
                t0,
                password = if (decoy) null else "mat khau 123",
                failedAttempts = failedAttempts,
                decoy = decoy,
                invalidatedAt = invalidatedAt,
            )
        registrations.save(r)
        sendLog.record(email, "VERIFICATION_CODE", t0)
        return r.id
    }

    @Test
    fun `should keep id replace code reset attempts and expiry then send new code`() {
        val id = seeded(failedAttempts = 5)
        clock.advanceSeconds(60)

        resend.resend(id, MailLocale.EN)

        val r = registrations.findById(id).shouldNotBeNull()
        r.codeHash shouldBe CodeHash("${id.value}:222222")
        r.failedAttempts shouldBe 0
        r.expiresAt shouldBe clock.now.plus(PendingRegistration.CODE_TTL)
        outbox.mails.single() shouldBe
            RegistrationMail.Code(email, MailLocale.EN, VerificationCode.fromNumberForTest(222_222))
        sendLog.entries shouldHaveSize 2
        sendLog.locks shouldBe 1
    }

    @Test
    fun `should refuse resend within 60 seconds of any mail to this email with exact wait`() {
        val other = seeded()
        val id = pending(email, t0.plusSeconds(30)).also { registrations.save(it) }.id
        clock.advanceSeconds(42)

        val error = shouldThrow<ResendTooSoonException> { resend.resend(id, MailLocale.VI) }

        error.retryAfter shouldBe Duration.ofSeconds(18)
        outbox.mails.shouldBeEmpty()
        registrations.findById(other).shouldNotBeNull()
    }

    @Test
    fun `should not change the code when resend is refused`() {
        val id = seeded()
        val before = registrations.findById(id)
        clock.advanceSeconds(10)

        shouldThrow<ResendTooSoonException> { resend.resend(id, MailLocale.VI) }

        registrations.findById(id) shouldBe before
    }

    @Test
    fun `should refuse sixth mail within an hour until the window frees`() {
        val id = seeded()
        repeat(4) {
            clock.advanceSeconds(60)
            resend.resend(id, MailLocale.VI)
        }
        clock.advanceSeconds(60)

        val error = shouldThrow<ResendTooSoonException> { resend.resend(id, MailLocale.VI) }

        error.retryAfter shouldBe Duration.ofSeconds(3600 - 300)
        outbox.mails shouldHaveSize 4
    }

    @Test
    fun `should send already-registered mail and still reissue for a decoy`() {
        val id = seeded(failedAttempts = 3, decoy = true)
        clock.advanceSeconds(60)

        resend.resend(id, MailLocale.VI)

        outbox.mails.single() shouldBe RegistrationMail.AlreadyRegistered(email, MailLocale.VI)
        registrations.findById(id).shouldNotBeNull().failedAttempts shouldBe 0
    }

    @Test
    fun `should treat a cancelled registration like a decoy`() {
        val id = seeded(invalidatedAt = t0)
        clock.advanceSeconds(60)

        resend.resend(id, MailLocale.VI)

        outbox.mails.single() shouldBe RegistrationMail.AlreadyRegistered(email, MailLocale.VI)
    }

    @Test
    fun `should report unknown registration`() {
        shouldThrow<RegistrationNotFoundException> {
            resend.resend(RegistrationId(UUID.randomUUID()), MailLocale.VI)
        }
    }
}
