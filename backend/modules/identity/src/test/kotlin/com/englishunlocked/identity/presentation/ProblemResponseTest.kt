package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.GetUserUseCase
import com.englishunlocked.identity.application.RegisterUserUseCase
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.EmailAlreadyUsedException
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

@WebMvcTest(UserController::class)
@ContextConfiguration(classes = [UserController::class, ProblemDetailsHandler::class])
class ProblemResponseTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @MockkBean
    private lateinit var registerUser: RegisterUserUseCase

    @MockkBean
    private lateinit var getUser: GetUserUseCase

    @Test
    fun missingUserReturnsProblem() {
        val id = UserId.new()
        every { getUser.get(id) } throws UserNotFoundException(id)

        mockMvc.get("/api/v1/users/${id.value}").andExpect {
            status { isNotFound() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.status") { value(404) }
            jsonPath("$.errorCode") { value("IDENTITY_USER_NOT_FOUND") }
        }
    }

    @Test
    fun conflictHidesEmail() {
        val email = "an@example.com"
        every { registerUser.register(any()) } throws EmailAlreadyUsedException(Email.of(email))

        register(email)
            .andExpect {
                status { isConflict() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.errorCode") { value("IDENTITY_EMAIL_ALREADY_USED") }
                jsonPath("$.status") { value(409) }
                content { string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(email))) }
            }
    }

    @Test
    fun invalidEmailReturnsProblem() {
        register("invalid")
            .andExpect {
                status { isBadRequest() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(400) }
                jsonPath("$.errorCode") { isNotEmpty() }
            }
    }

    @Test
    fun unexpectedFailureHidesInternalDetails() {
        every { registerUser.register(any()) } throws IllegalStateException("internal-marker")

        register("an@example.com")
            .andExpect {
                status { isInternalServerError() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(500) }
                jsonPath("$.errorCode") { isNotEmpty() }
                content { string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("internal-marker"))) }
            }
    }

    private fun register(email: String) =
        mockMvc.post("/api/v1/users") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"$email","displayName":"An"}"""
        }
}
