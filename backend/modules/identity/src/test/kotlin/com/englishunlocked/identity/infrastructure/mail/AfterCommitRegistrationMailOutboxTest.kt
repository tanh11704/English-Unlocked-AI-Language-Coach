package com.englishunlocked.identity.infrastructure.mail

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationMail
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.core.task.SyncTaskExecutor
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

/** Thiết kế E: gửi sau commit, lỗi gửi không lan ra nghiệp vụ, rollback thì không gửi. */
class AfterCommitRegistrationMailOutboxTest {
    private val sent = mutableListOf<RegistrationMail>()
    private val mail = RegistrationMail.AlreadyRegistered(Email.of("an@example.com"), MailLocale.VI)
    private val id = RegistrationId.new()

    @AfterEach
    fun clear() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    private fun finish(status: Int) {
        val syncs = TransactionSynchronizationManager.getSynchronizations()
        if (status == TransactionSynchronization.STATUS_COMMITTED) syncs.forEach { it.afterCommit() }
        syncs.forEach { it.afterCompletion(status) }
    }

    @Test
    fun `should send only after commit`() {
        val outbox = AfterCommitRegistrationMailOutbox({ sent += it }, SyncTaskExecutor())
        TransactionSynchronizationManager.initSynchronization()

        outbox.enqueue(id, mail)
        sent.shouldBeEmpty()
        finish(TransactionSynchronization.STATUS_COMMITTED)

        sent shouldContainExactly listOf(mail)
    }

    @Test
    fun `should not send when transaction rolls back`() {
        val outbox = AfterCommitRegistrationMailOutbox({ sent += it }, SyncTaskExecutor())
        TransactionSynchronizationManager.initSynchronization()

        outbox.enqueue(id, mail)
        finish(TransactionSynchronization.STATUS_ROLLED_BACK)

        sent.shouldBeEmpty()
    }

    @Test
    fun `should swallow sender failure so registration is not broken`() {
        val outbox = AfterCommitRegistrationMailOutbox({ error("smtp down") }, SyncTaskExecutor())
        TransactionSynchronizationManager.initSynchronization()

        outbox.enqueue(id, mail)
        finish(TransactionSynchronization.STATUS_COMMITTED) // không được ném lỗi
    }

    // Bổ sung (EUALC-24, mục 5): log chỉ ghi loại lỗi và registrationId
    @Test
    @ExtendWith(OutputCaptureExtension::class)
    fun `should log only error type and registration id when sending fails`(output: CapturedOutput) {
        val outbox =
            AfterCommitRegistrationMailOutbox(
                { throw IllegalStateException("smtp rejected an@example.com") },
                SyncTaskExecutor(),
            )

        outbox.enqueue(id, mail)

        output.all shouldContain id.value.toString()
        output.all shouldContain "IllegalStateException"
        output.all shouldNotContain "an@example.com"
        output.all shouldNotContain "smtp rejected"
    }

    // Bổ sung (T2): hàng đợi đầy thì bỏ thư và ghi log, không gửi trên thread của request
    @Test
    @ExtendWith(OutputCaptureExtension::class)
    fun `should drop the mail and log when the executor is saturated without sending on the caller thread`(
        output: CapturedOutput,
    ) {
        val release = java.util.concurrent.CountDownLatch(1)
        val executor =
            org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor().apply {
                corePoolSize = 1
                maxPoolSize = 1
                queueCapacity = 0
                initialize()
            }
        try {
            executor.execute { release.await() } // chiếm luồng duy nhất
            val callers = mutableListOf<Thread>()
            val outbox = AfterCommitRegistrationMailOutbox({ callers += Thread.currentThread() }, executor)

            outbox.enqueue(id, mail)

            callers.shouldBeEmpty()
            output.all shouldContain id.value.toString()
            output.all shouldContain "TaskRejectedException"
        } finally {
            release.countDown()
            executor.shutdown()
        }
    }
}
