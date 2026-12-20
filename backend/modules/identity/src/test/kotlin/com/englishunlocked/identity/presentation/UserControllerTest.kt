package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.GetUserUseCase
import com.englishunlocked.identity.application.RegisterUserUseCase
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.EmailAlreadyUsedException
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.domain.UserNotFoundException
import com.englishunlocked.platform.web.ProblemDetailsHandler
import com.ninjasquad.springmockk.MockkBean
import io.mockk.every
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Instant

@WebMvcTest(UserController::class)
@ContextConfiguration(classes = [UserController::class, ProblemDetailsHandler::class])
class UserControllerTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @MockkBean
    private lateinit var registerUser: RegisterUserUseCase

    @MockkBean
    private lateinit var getUser: GetUserUseCase

    @Test
    fun `should return 201 when registration request is valid`() {
        val user = UserAccount.register(Email.of("an@example.com"), "An", Instant.parse("2026-12-22T02:00:00Z"))
        every { registerUser.register(any()) } returns user

        mockMvc
            .post("/api/v1/users") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"an@example.com","displayName":"An"}"""
            }.andExpect {
                status { isCreated() }
                jsonPath("$.id") { value(user.id.value.toString()) }
                jsonPath("$.email") { value("an@example.com") }
                jsonPath("$.displayName") { value("An") }
            }
    }

    @Test
    fun `should return 400 when email is invalid`() {
        mockMvc
            .post("/api/v1/users") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"not-an-email","displayName":"An"}"""
            }.andExpect {
                status { isBadRequest() }
            }
    }

    @Test
    fun `should return 409 with errorCode when email is already used`() {
        every { registerUser.register(any()) } throws EmailAlreadyUsedException(Email.of("an@example.com"))

        mockMvc
            .post("/api/v1/users") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"an@example.com","displayName":"An"}"""
            }.andExpect {
                status { isConflict() }
                jsonPath("$.errorCode") { value("IDENTITY_EMAIL_ALREADY_USED") }
            }
    }

    @Test
    fun `should return 404 with errorCode when user is not found`() {
        val missingId = UserId.new()
        every { getUser.get(missingId) } throws UserNotFoundException(missingId)

        mockMvc
            .get("/api/v1/users/${missingId.value}")
            .andExpect {
                status { isNotFound() }
                jsonPath("$.errorCode") { value("IDENTITY_USER_NOT_FOUND") }
            }
    }
}
