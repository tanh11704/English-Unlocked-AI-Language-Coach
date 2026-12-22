package com.englishunlocked.auth

import com.englishunlocked.EnglishUnlockedApplication
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post

/** Mục 2 (EUALC-24): POST /api/v1/users cũ chỉ có ở profile local/test; prod trả 404 như đường dẫn không tồn tại. */
@SpringBootTest(
    classes = [EnglishUnlockedApplication::class],
    properties = [
        "app.auth.jwt-secret=prod-like-jwt-secret-0123456789abcdef0123456789",
        "app.auth.code-hmac-key=prod-like-code-key-0123456789abcdef0123456789a",
        "spring.mail.host=smtp.invalid",
    ],
)
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Import(AuthTestConfig::class)
class LegacyUsersProdProfileIT(
    @Autowired private val mvc: MockMvc,
) {
    private fun post(path: String) =
        mvc
            .post(path) {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"legacy-prod@example.com","displayName":"An"}"""
            }.andReturn()

    @Test
    fun `should hide legacy user creation outside local and test`() {
        val legacy = post("/api/v1/users")
        val missing = post("/no-such-endpoint") // ngoài /api: không cần JWT, 404 của Spring MVC

        legacy.response.status shouldBe 404
        legacy.response.contentAsString shouldBe missing.response.contentAsString
    }
}
