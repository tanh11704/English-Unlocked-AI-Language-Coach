package com.englishunlocked.identity.application

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.transaction.support.TransactionOperations
import java.time.Clock

/** T1: transaction và khóa email không được có giá trị mặc định âm thầm; thiếu bean thì app không khởi động. */
class ServiceWiringTest {
    private val ports =
        ApplicationContextRunner()
            .withBean(UserRepository::class.java, { mockk<UserRepository>() })
            .withBean(PendingRegistrationRepository::class.java, { mockk<PendingRegistrationRepository>() })
            .withBean(PasswordHasher::class.java, { mockk<PasswordHasher>() })
            .withBean(VerificationCodeHasher::class.java, { mockk<VerificationCodeHasher>() })
            .withBean(VerificationCodeGenerator::class.java, { mockk<VerificationCodeGenerator>() })
            .withBean(RegistrationMailOutbox::class.java, { mockk<RegistrationMailOutbox>() })
            .withBean(SessionIssuer::class.java, { mockk<SessionIssuer>() })
            .withBean(Clock::class.java, { Clock.systemUTC() })

    @Test
    fun `should refuse to start registration without a transaction template`() {
        ports
            .withBean(EmailSendLog::class.java, { mockk<EmailSendLog>() })
            .withBean(RegisterWithPasswordService::class.java)
            .run { it.startupFailure.shouldNotBeNull() }
    }

    @Test
    fun `should start registration when a transaction template exists`() {
        ports
            .withBean(EmailSendLog::class.java, { mockk<EmailSendLog>() })
            .withBean(TransactionOperations::class.java, { TransactionOperations.withoutTransaction() })
            .withBean(RegisterWithPasswordService::class.java)
            .run { it.startupFailure.shouldBeNull() }
    }

    @Test
    fun `should refuse to start verification without an email lock`() {
        ports
            .withBean(VerifyRegistrationService::class.java)
            .run { it.startupFailure.shouldNotBeNull() }
    }
}
