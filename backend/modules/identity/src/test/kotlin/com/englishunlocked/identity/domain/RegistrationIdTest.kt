package com.englishunlocked.identity.domain

import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import java.time.Instant

/** Điểm 1: id decoy và id thật đều là UUIDv7 sinh từ cùng một hàm. */
class RegistrationIdTest {
    private val now = Instant.parse("2026-12-22T02:00:00.123Z")

    @Test
    fun `should be version 7 with RFC 4122 variant and millisecond timestamp`() {
        val id = RegistrationId.new(now).value

        id.version() shouldBe 7
        id.variant() shouldBe 2
        (id.mostSignificantBits ushr 16) shouldBe now.toEpochMilli()
    }

    @Test
    fun `should be unique and ordered by time`() {
        val a = RegistrationId.new(now).value
        val b = RegistrationId.new(now).value
        val later = RegistrationId.new(now.plusMillis(1)).value

        a shouldNotBe b
        a.toString().compareTo(later.toString()) shouldBeLessThan 0
    }

    @Test
    fun `should give decoy and real registrations ids of the same shape`() {
        val email = Email.of("an@example.com")
        val real = PendingRegistration.start(email, "An", PasswordHash("h"), CodeHash("c"), now)
        val decoy = PendingRegistration.decoy(email, "An", CodeHash("c"), now)

        real.id.value.version() shouldBe decoy.id.value.version()
        (real.id.value.mostSignificantBits ushr 16) shouldBe (decoy.id.value.mostSignificantBits ushr 16)
    }
}
