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

/**
 * M1 + mục 1 (EUALC-24): POST /api/v1/users cũ chỉ mở khi mọi profile đang bật thuộc {local, test}.
 * Các profile còn lại (kể cả không có profile, dev, prod kèm local) trả 404 như đường dẫn không tồn tại.
 */
@SpringBootTest(
    classes = [EnglishUnlockedApplication::class],
    properties = [
        "app.auth.jwt-secret=prod-like-jwt-secret-0123456789abcdef0123456789",
        "app.auth.code-hmac-key=prod-like-code-key-0123456789abcdef0123456789a",
        "spring.mail.host=smtp.invalid",
    ],
)
@AutoConfigureMockMvc
@Import(AuthTestConfig::class)
abstract class LegacyUsersCreationHiddenIT {
    @Autowired private lateinit var mvc: MockMvc

    private fun post(path: String) =
        mvc
            .post(path) {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"legacy-hidden@example.com","displayName":"An"}"""
            }.andReturn()

    @Test
    fun `should hide legacy user creation`() {
        val legacy = post("/api/v1/users")
        val missing = post("/no-such-endpoint") // ngoài /api: không cần JWT, 404 của Spring MVC

        legacy.response.status shouldBe 404
        legacy.response.contentAsString shouldBe missing.response.contentAsString
    }
}

@ActiveProfiles("prod", "local")
class LegacyUsersCreationHiddenProdLocalIT : LegacyUsersCreationHiddenIT()

@ActiveProfiles("dev")
class LegacyUsersCreationHiddenDevIT : LegacyUsersCreationHiddenIT()

class LegacyUsersCreationHiddenNoProfileIT : LegacyUsersCreationHiddenIT()
