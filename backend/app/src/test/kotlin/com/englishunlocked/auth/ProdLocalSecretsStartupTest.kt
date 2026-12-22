package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder

/** M1: prod bật kèm local không được dùng secret dev mặc định của application-local.yml. */
class ProdLocalSecretsStartupTest {
    @Test
    fun `should refuse to start with prod and local profiles on the default dev secrets`() {
        val error =
            shouldThrowAny {
                SpringApplicationBuilder(EnglishUnlockedApplication::class.java)
                    .profiles("prod", "local")
                    .run(
                        "--server.port=0",
                        "--spring.autoconfigure.exclude=" +
                            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
                    ).close()
            }

        generateSequence(error) { it.cause }.joinToString(" | ") { it.message.orEmpty() } shouldContain
            "app.auth.jwt-secret"
    }
}
