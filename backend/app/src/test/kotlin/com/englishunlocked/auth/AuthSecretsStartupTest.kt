package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder

/** AC1-e (mục 7): ngoài local/test, thiếu secret hoặc dùng secret dev thì app không khởi động. */
class AuthSecretsStartupTest {
    private fun start(vararg args: String) =
        SpringApplicationBuilder(EnglishUnlockedApplication::class.java)
            .profiles("prod")
            .run(
                "--server.port=0",
                "--spring.autoconfigure.exclude=" +
                    "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
                *args,
            ).close()

    private fun causes(t: Throwable) = generateSequence(t) { it.cause }.joinToString(" | ") { it.message.orEmpty() }

    @Test
    fun `should refuse to start in prod without jwt secret`() {
        causes(shouldThrowAny { start("--app.auth.code-hmac-key=$TEST_CODE_KEY") }) shouldContain "app.auth.jwt-secret"
    }

    @Test
    fun `should refuse to start in prod with the dev jwt secret`() {
        causes(
            shouldThrowAny {
                start(
                    "--app.auth.jwt-secret=local-dev-only-jwt-secret-change-me-0123456789",
                    "--app.auth.code-hmac-key=$TEST_CODE_KEY",
                )
            },
        ) shouldContain "app.auth.jwt-secret"
    }
}
