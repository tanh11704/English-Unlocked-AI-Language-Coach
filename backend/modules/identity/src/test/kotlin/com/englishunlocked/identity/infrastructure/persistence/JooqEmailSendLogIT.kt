package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.domain.Email
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/** Thiết kế B: giới hạn theo email, khóa chống đua giữa các request đăng ký/resend. */
class JooqEmailSendLogIT {
    private val dsl = IdentityPostgres.dsl
    private val t0 = Instant.parse("2026-12-22T02:00:00Z")
    private val email = Email.of("an@example.com")

    @BeforeEach
    fun clean() = IdentityPostgres.reset()

    @Test
    fun `should return send times since a moment for this email only, case-insensitively`() {
        val log = JooqEmailSendLog(dsl)
        log.record(email, "VERIFICATION_CODE", t0.minusSeconds(100))
        log.record(email, "ALREADY_REGISTERED", t0)
        log.record(Email.of("other@example.com"), "VERIFICATION_CODE", t0)

        log.sentSince(Email.of("an@example.com"), t0.minusSeconds(50)) shouldContainExactly listOf(t0)
    }

    @Test
    fun `should serialize check-then-record per email across parallel transactions`() {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(8)
        try {
            val futures =
                (1..8).map {
                    pool.submit(
                        Callable {
                            start.await()
                            dsl.transactionResult { cfg ->
                                val log = JooqEmailSendLog(cfg.dsl())
                                log.lock(email)
                                val allowed = log.sentSince(email, t0.minusSeconds(60)).isEmpty()
                                Thread.sleep(50)
                                if (allowed) log.record(email, "VERIFICATION_CODE", t0)
                                allowed
                            }
                        },
                    )
                }
            start.countDown()
            futures.count { it.get() } shouldBe 1
        } finally {
            pool.shutdownNow()
        }
        JooqEmailSendLog(dsl).sentSince(email, t0.minusSeconds(60)).size shouldBe 1
    }
}
