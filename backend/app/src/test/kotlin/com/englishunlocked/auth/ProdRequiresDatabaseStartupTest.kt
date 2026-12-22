package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder

/** Điểm 5: prod thiếu DataSource phải dừng ngay khi khởi động, không đợi request đầu tiên. */
class ProdRequiresDatabaseStartupTest {
    @Test
    fun `should refuse to start in prod without a DataSource`() {
        val error =
            shouldThrowAny {
                SpringApplicationBuilder(EnglishUnlockedApplication::class.java)
                    .profiles("prod")
                    .run(
                        "--server.port=0",
                        "--spring.autoconfigure.exclude=" +
                            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
                        "--app.auth.jwt-secret=prod-like-jwt-secret-0123456789abcdef0123456789",
                        "--app.auth.code-hmac-key=prod-like-code-key-0123456789abcdef0123456789a",
                    ).close()
            }

        generateSequence(error) { it.cause }.joinToString(" | ") { it.message.orEmpty() } shouldContain "DataSource"
    }
}
