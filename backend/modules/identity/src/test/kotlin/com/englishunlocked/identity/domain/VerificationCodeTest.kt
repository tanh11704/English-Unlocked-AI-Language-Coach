package com.englishunlocked.identity.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

class VerificationCodeTest {
    @Test
    fun `should keep leading zeros`() {
        VerificationCode.fromNumber(42).value shouldBe "000042"
        VerificationCode.fromNumber(999_999).value shouldBe "999999"
    }

    @Test
    fun `should reject numbers outside six digits`() {
        shouldThrow<IllegalArgumentException> { VerificationCode.fromNumber(1_000_000) }
        shouldThrow<IllegalArgumentException> { VerificationCode.fromNumber(-1) }
    }

    @Test
    fun `should parse exactly six ascii digits only`() {
        VerificationCode.parse("012345")?.value shouldBe "012345"
        VerificationCode.parse("12345").shouldBeNull()
        VerificationCode.parse("1234567").shouldBeNull()
        VerificationCode.parse("12a456").shouldBeNull()
        VerificationCode.parse("١٢٣٤٥٦").shouldBeNull() // chữ số Ả Rập
    }

    @Test
    fun `should not reveal code in toString`() {
        VerificationCode.fromNumber(482_913).toString() shouldNotContain "482913"
    }
}
