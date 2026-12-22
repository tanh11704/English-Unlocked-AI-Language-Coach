package com.englishunlocked.identity.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

class PasswordTest {
    private val precomposed = "\u1EBF" // ế dựng sẵn
    private val decomposed = "e\u0302\u0301" // e + dấu mũ + dấu sắc
    private val emoji = "\uD83D\uDE00" // 1 code point, 2 char UTF-16

    @Test
    fun `should accept password at minimum length`() {
        Password.of("a".repeat(Password.MIN_LENGTH)).value shouldBe "a".repeat(Password.MIN_LENGTH)
    }

    @Test
    fun `should accept password at maximum length`() {
        Password.of("a".repeat(Password.MAX_LENGTH)).value.length shouldBe Password.MAX_LENGTH
    }

    @Test
    fun `should keep surrounding spaces because they are part of the secret`() {
        Password.of("  secret pass  ").value shouldBe "  secret pass  "
    }

    @Test
    fun `should reject password shorter than minimum length`() {
        shouldThrow<IllegalArgumentException> { Password.of("a".repeat(Password.MIN_LENGTH - 1)) }
    }

    @Test
    fun `should reject password longer than maximum length`() {
        shouldThrow<IllegalArgumentException> { Password.of("a".repeat(Password.MAX_LENGTH + 1)) }
    }

    @Test
    fun `should treat precomposed and decomposed e-circumflex-acute as the same password`() {
        val a = Password.of("m${precomposed}t kh${precomposed}u")
        val b = Password.of("m${decomposed}t kh${decomposed}u")

        a.value shouldBe b.value
        a.value shouldBe "m${precomposed}t kh${precomposed}u"
    }

    @Test
    fun `should count length after NFC so 8 decomposed letters are accepted`() {
        // 8 code point sau NFC, 24 code point trước NFC
        Password.of(decomposed.repeat(Password.MIN_LENGTH)).value shouldBe precomposed.repeat(Password.MIN_LENGTH)
        shouldThrow<IllegalArgumentException> { Password.of(decomposed.repeat(Password.MIN_LENGTH - 1)) }
    }

    @Test
    fun `should count code points not UTF-16 chars`() {
        Password.of(emoji.repeat(Password.MIN_LENGTH)).value shouldBe emoji.repeat(Password.MIN_LENGTH)
        Password.of(emoji.repeat(Password.MAX_LENGTH)).value shouldBe emoji.repeat(Password.MAX_LENGTH)
        shouldThrow<IllegalArgumentException> { Password.of(emoji.repeat(Password.MAX_LENGTH + 1)) }
    }

    @Test
    fun `should not reveal raw password in toString or error message`() {
        val raw = "hunter2-secret"
        Password.of(raw).toString() shouldNotContain raw

        val error = shouldThrow<IllegalArgumentException> { Password.of("short1") }
        (error.message ?: "") shouldNotContain "short1"
    }

    @Test
    fun `should not reveal password hash or code hash in toString`() {
        PasswordHash("\$argon2id\$v=19\$abc").toString() shouldNotContain "argon2id"
        CodeHash("deadbeef").toString() shouldNotContain "deadbeef"
    }
}
