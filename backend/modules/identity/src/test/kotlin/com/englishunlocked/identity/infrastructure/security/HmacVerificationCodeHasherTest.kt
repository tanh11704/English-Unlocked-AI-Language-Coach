package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.application.fakes.fromNumberForTest
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.VerificationCode
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

/** Thiết kế E: code_hash = HMAC(khóa riêng, registrationId + mã). */
class HmacVerificationCodeHasherTest {
    private val key = "k".repeat(AuthSecrets.MIN_BYTES)
    private val hasher = HmacVerificationCodeHasher(key)
    private val id = RegistrationId.new()
    private val code = VerificationCode.fromNumberForTest(123_456)

    @Test
    fun `should match only same registration and code`() {
        val hash = hasher.hash(id, code)

        hasher.matches(id, code, hash) shouldBe true
        hasher.matches(id, VerificationCode.fromNumberForTest(123_457), hash) shouldBe false
        hasher.matches(RegistrationId.new(), code, hash) shouldBe false
    }

    @Test
    fun `should bind the hash to the registration id`() {
        hasher.hash(id, code) shouldNotBe hasher.hash(RegistrationId.new(), code)
    }

    @Test
    fun `should depend on the secret key`() {
        HmacVerificationCodeHasher("x".repeat(AuthSecrets.MIN_BYTES)).hash(id, code) shouldNotBe hasher.hash(id, code)
    }

    @Test
    fun `should not contain the code in clear`() {
        hasher.hash(id, code).value shouldNotContain "123456"
    }
}
