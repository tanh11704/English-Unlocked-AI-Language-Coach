package com.englishunlocked.identity.infrastructure.security

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

/** AC1-e (mục 7) + E: kiểm tra bí mật khi khởi động. */
class AuthSecretsTest {
    private val strongJwt = "J".repeat(AuthSecrets.MIN_BYTES)
    private val strongCode = "C".repeat(AuthSecrets.MIN_BYTES)

    @Test
    fun `should accept two distinct strong secrets in prod`() {
        shouldNotThrowAny { AuthSecrets.validate(setOf("prod"), strongJwt, strongCode) }
    }

    @Test
    fun `should refuse missing secrets outside local and test`() {
        listOf(emptySet(), setOf("dev"), setOf("prod")).forEach { profiles ->
            shouldThrow<IllegalStateException> { AuthSecrets.validate(profiles, null, strongCode) }
                .message shouldContain "app.auth.jwt-secret"
            shouldThrow<IllegalStateException> { AuthSecrets.validate(profiles, strongJwt, "") }
                .message shouldContain "app.auth.code-hmac-key"
        }
    }

    @Test
    fun `should refuse secrets shorter than 256 bits`() {
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(setOf("prod"), "J".repeat(AuthSecrets.MIN_BYTES - 1), strongCode)
        }
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(setOf("prod"), strongJwt, "C".repeat(AuthSecrets.MIN_BYTES - 1))
        }
    }

    @Test
    fun `should count bytes in UTF-8 not characters`() {
        // 16 ký tự "ế" = 48 byte UTF-8 → đủ 256 bit
        shouldNotThrowAny { AuthSecrets.validate(setOf("prod"), "\u1EBF".repeat(16), strongCode) }
    }

    @Test
    fun `should refuse dev secrets outside local and test`() {
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(
                setOf("prod"),
                AuthSecrets.DEV_JWT_SECRET,
                strongCode,
            )
        }
        shouldThrow<IllegalStateException> { AuthSecrets.validate(setOf("dev"), strongJwt, AuthSecrets.DEV_CODE_KEY) }
    }

    @Test
    fun `should refuse using the same value for both keys`() {
        shouldThrow<IllegalStateException> { AuthSecrets.validate(setOf("prod"), strongJwt, strongJwt) }
    }

    @Test
    fun `should allow dev secrets in local and test profiles`() {
        shouldNotThrowAny { AuthSecrets.validate(setOf("local"), AuthSecrets.DEV_JWT_SECRET, AuthSecrets.DEV_CODE_KEY) }
        shouldNotThrowAny { AuthSecrets.validate(setOf("test"), AuthSecrets.DEV_JWT_SECRET, AuthSecrets.DEV_CODE_KEY) }
    }

    @Test
    fun `should not echo the secret value in the error`() {
        val weak = "weak-secret-value"
        shouldThrow<IllegalStateException> { AuthSecrets.validate(setOf("prod"), weak, strongCode) }
            .message shouldNotContain weak
    }

    // Bổ sung (lượt duyệt Red thứ hai)
    @Test
    fun `should refuse test-only secrets outside local and test`() {
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(
                setOf("prod"),
                AuthSecrets.TEST_JWT_SECRET,
                strongCode,
            )
        }
        shouldThrow<IllegalStateException> { AuthSecrets.validate(emptySet(), strongJwt, AuthSecrets.TEST_CODE_KEY) }
        shouldNotThrowAny {
            AuthSecrets.validate(
                setOf("test"),
                AuthSecrets.TEST_JWT_SECRET,
                AuthSecrets.TEST_CODE_KEY,
            )
        }
    }

    // Bổ sung (M1): chỉ nới lỏng khi có ít nhất một profile và mọi profile thuộc {local, test}
    @Test
    fun `should refuse dev or test secrets when a non-local profile is active alongside local or test`() {
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(setOf("prod", "local"), AuthSecrets.DEV_JWT_SECRET, AuthSecrets.DEV_CODE_KEY)
        }.message shouldContain "app.auth.jwt-secret"
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(setOf("staging", "test"), AuthSecrets.TEST_JWT_SECRET, AuthSecrets.TEST_CODE_KEY)
        }.message shouldContain "app.auth.jwt-secret"
    }

    @Test
    fun `should refuse dev or test secrets when no profile is active`() {
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(emptySet(), AuthSecrets.DEV_JWT_SECRET, AuthSecrets.DEV_CODE_KEY)
        }
        shouldThrow<IllegalStateException> {
            AuthSecrets.validate(emptySet(), AuthSecrets.TEST_JWT_SECRET, AuthSecrets.TEST_CODE_KEY)
        }
    }

    @Test
    fun `should stay relaxed when only local and test are active together`() {
        shouldNotThrowAny {
            AuthSecrets.validate(setOf("local", "test"), AuthSecrets.DEV_JWT_SECRET, AuthSecrets.DEV_CODE_KEY)
        }
    }
}
