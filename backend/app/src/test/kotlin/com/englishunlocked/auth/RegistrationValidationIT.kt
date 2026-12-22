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

/** N2: dữ liệu sai trả 400 theo contract, không phải 500; login mật khẩu ngắn vẫn là 401. */
@SpringBootTest(classes = [EnglishUnlockedApplication::class], properties = [AUTH_PROP_JWT, AUTH_PROP_CODE])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig::class)
class RegistrationValidationIT(
    @Autowired private val mvc: MockMvc,
) {
    private fun register(
        email: String = "valid-${System.nanoTime()}@example.com",
        password: String = "mat khau 123",
        displayName: String = "An",
    ) = mvc.post("/api/v1/auth/registrations") {
        contentType = MediaType.APPLICATION_JSON
        content = """{"email":"$email","password":"$password","displayName":"$displayName"}"""
    }

    @Test
    fun `should return 400 IDENTITY_PASSWORD_INVALID when password is too short or too long`() {
        for (password in listOf("short12", "a".repeat(129))) {
            register(password = password).andExpect {
                status { isBadRequest() }
                jsonPath("$.errorCode") { value("IDENTITY_PASSWORD_INVALID") }
            }
        }
    }

    @Test
    fun `should return 400 INVALID_REQUEST when email is rejected by the domain`() {
        register(email = "an@localhost").andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun `should return 400 INVALID_REQUEST when display name is blank`() {
        register(displayName = "   ").andExpect {
            status { isBadRequest() }
            jsonPath("$.errorCode") { value("INVALID_REQUEST") }
        }
    }

    @Test
    fun `should answer a too short login password with the same 401 as a wrong password`() {
        val short =
            mvc
                .post("/api/v1/auth/login") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"email":"nobody@example.com","password":"short"}"""
                }.andReturn()
        val wrong =
            mvc
                .post("/api/v1/auth/login") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"email":"nobody@example.com","password":"sai mat khau dai"}"""
                }.andReturn()

        short.response.status shouldBe 401
        short.response.contentAsString shouldBe wrong.response.contentAsString
    }
}
