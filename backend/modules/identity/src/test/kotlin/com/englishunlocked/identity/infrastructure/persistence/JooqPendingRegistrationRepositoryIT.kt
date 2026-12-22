package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.PasswordHash
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationId
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/** AC1-persist + thiết kế B, C: UPDATE nguyên tử trên Postgres thật. */
class JooqPendingRegistrationRepositoryIT {
    private val repo = JooqPendingRegistrationRepository(IdentityPostgres.dsl)
    private val t0 = Instant.parse("2026-12-22T02:00:00Z")
    private val email = Email.of("an@example.com")

    @BeforeEach
    fun clean() = IdentityPostgres.reset()

    private fun row(
        createdAt: Instant = t0,
        decoy: Boolean = false,
    ): PendingRegistration {
        val id = RegistrationId.new()
        return PendingRegistration(
            id = id,
            email = email,
            displayName = "An",
            passwordHash = if (decoy) null else PasswordHash("\$argon2id\$x"),
            codeHash = CodeHash("hmac-${id.value}"),
            failedAttempts = 0,
            expiresAt = createdAt.plus(PendingRegistration.CODE_TTL),
            createdAt = createdAt,
            consumedAt = null,
            invalidatedAt = null,
            decoy = decoy,
        ).also { repo.save(it) }
    }

    private fun <T> parallel(
        n: Int,
        task: () -> T,
    ): List<T> {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(n)
        try {
            val futures =
                (1..n).map {
                    pool.submit(
                        Callable {
                            start.await()
                            task()
                        },
                    )
                }
            start.countDown()
            return futures.map { it.get() }
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun `should round-trip real and decoy registrations`() {
        val real = row()
        val decoy = row(decoy = true)

        repo.findById(real.id) shouldBe real
        repo.findById(decoy.id) shouldBe decoy
    }

    @Test
    fun `should count exactly five failures under 20 parallel wrong guesses`() {
        val r = row()

        val results = parallel(20) { repo.recordFailedAttempt(r.id) }

        results.filterNotNull() shouldContainExactlyInAnyOrder listOf(1, 2, 3, 4, 5)
        repo.findById(r.id).shouldNotBeNull().failedAttempts shouldBe 5
    }

    @Test
    fun `should reissue keeping id with new code reset attempts and expiry`() {
        val r = row()
        repeat(5) { repo.recordFailedAttempt(r.id) }
        val newExpiry = t0.plus(1, ChronoUnit.HOURS)

        repo.reissue(r.id, CodeHash("new"), newExpiry)

        val after = repo.findById(r.id).shouldNotBeNull()
        after.codeHash shouldBe CodeHash("new")
        after.failedAttempts shouldBe 0
        after.expiresAt shouldBe newExpiry
    }

    @Test
    fun `should let only one of two parallel verifications consume the registration`() {
        val r = row()

        parallel(2) { repo.markConsumed(r.id, t0) }.count { it } shouldBe 1
    }

    @Test
    fun `should invalidate other open registrations of the email only`() {
        val keep = row()
        val other = row()
        val foreign =
            PendingRegistration(
                RegistrationId.new(),
                Email.of("b@example.com"),
                "B",
                PasswordHash("p"),
                CodeHash("c"),
                0,
                t0.plusSeconds(900),
                t0,
                null,
                null,
                false,
            ).also { repo.save(it) }

        repo.invalidateOthers(email, keep.id, t0) shouldBe 1

        repo.findById(other.id).shouldNotBeNull().invalidatedAt shouldBe t0
        repo.findById(keep.id).shouldNotBeNull().invalidatedAt shouldBe null
        repo.findById(foreign.id).shouldNotBeNull().invalidatedAt shouldBe null
    }

    @Test
    fun `should list newest open non-decoy registrations including expired ones`() {
        val old = row(createdAt = t0.minus(2, ChronoUnit.DAYS)) // đã hết hạn
        val a = row(createdAt = t0)
        row(createdAt = t0.plusSeconds(5), decoy = true)
        val b = row(createdAt = t0.plusSeconds(10))

        @Suppress("UnusedPrivateProperty") // biến đặt tên để test dễ đọc (chỉ thêm suppress)
        val consumed = row(createdAt = t0.plusSeconds(20)).also { repo.markConsumed(it.id, t0) }

        repo.findLatestOpen(email, 3).map { it.id } shouldContainExactly listOf(b.id, a.id, old.id)
        repo.findLatestOpen(email, 2).map { it.id } shouldContainExactly listOf(b.id, a.id)
    }
}
