package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.LoginUseCase
import com.englishunlocked.identity.application.RegisterWithPasswordCommand
import com.englishunlocked.identity.application.RegisterWithPasswordUseCase
import com.englishunlocked.identity.application.RegistrationStarted
import com.englishunlocked.identity.application.ResendVerificationUseCase
import com.englishunlocked.identity.application.TokenPair
import com.englishunlocked.identity.application.VerifyRegistrationUseCase
import com.englishunlocked.identity.domain.EmailNotVerifiedException
import com.englishunlocked.identity.domain.InvalidCredentialsException
import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.ResendTooSoonException
import com.englishunlocked.identity.domain.VerificationCodeExhaustedException
import com.englishunlocked.identity.domain.VerificationCodeInvalidException
import com.englishunlocked.platform.web.ProblemDetailsHandler
import com.ninjasquad.springmockk.MockkBean
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.runs
import io.mockk.slot
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.util.UUID

@WebMvcTest(AuthController::class)
@ContextConfiguration(classes = [AuthController::class, ProblemDetailsHandler::class])
class AuthControllerTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @MockkBean private lateinit var register: RegisterWithPasswordUseCase

    @MockkBean private lateinit var resend: ResendVerificationUseCase

    @MockkBean private lateinit var verify: VerifyRegistrationUseCase

    @MockkBean private lateinit var login: LoginUseCase

    private val id = RegistrationId(UUID.fromString("0193f0aa-0000-7000-8000-000000000001"))
    private val tokens = TokenPair("acc", "ref", 900)

    @Test
    fun `should return 202 with registration id and pick mail locale from Accept-Language`() {
        val command = slot<RegisterWithPasswordCommand>()
        every { register.register(capture(command)) } returns RegistrationStarted(id, Duration.ofSeconds(60))

        mockMvc
            .post("/api/v1/auth/registrations") {
                contentType = MediaType.APPLICATION_JSON
                header("Accept-Language", "en-US,en;q=0.9")
                content = """{"email":"an@example.com","password":"mat khau 123","displayName":"An"}"""
            }.andExpect {
                status { isAccepted() }
                jsonPath("$.registrationId") { value(id.value.toString()) }
            }
        command.captured.locale shouldBe MailLocale.EN
    }

    @Test
    fun `should default mail locale to Vietnamese`() {
        val command = slot<RegisterWithPasswordCommand>()
        every { register.register(capture(command)) } returns RegistrationStarted(id, Duration.ofSeconds(60))

        mockMvc.post("/api/v1/auth/registrations") {
            contentType = MediaType.APPLICATION_JSON
            header("Accept-Language", "fr-FR")
            content = """{"email":"an@example.com","password":"mat khau 123","displayName":"An"}"""
        }
        command.captured.locale shouldBe MailLocale.VI
    }

    @Test
    fun `should return 200 bearer tokens when code is verified`() {
        every { verify.verify(id, "123456") } returns tokens

        mockMvc
            .post("/api/v1/auth/registrations/${id.value}/verification") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"code":"123456"}"""
            }.andExpect {
                status { isOk() }
                jsonPath("$.accessToken") { value("acc") }
                jsonPath("$.refreshToken") { value("ref") }
                jsonPath("$.tokenType") { value("Bearer") }
                jsonPath("$.expiresIn") { value(900) }
            }
    }

    @Test
    fun `should return 400 with remaining attempts when code is wrong`() {
        every { verify.verify(id, "123456") } throws VerificationCodeInvalidException(3)

        mockMvc
            .post("/api/v1/auth/registrations/${id.value}/verification") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"code":"123456"}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.errorCode") { value("IDENTITY_VERIFICATION_CODE_INVALID") }
                jsonPath("$.remainingAttempts") { value(3) }
            }
    }

    @Test
    fun `should return 400 with zero attempts when code is exhausted`() {
        every { verify.verify(id, "123456") } throws VerificationCodeExhaustedException()

        mockMvc
            .post("/api/v1/auth/registrations/${id.value}/verification") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"code":"123456"}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.errorCode") { value("IDENTITY_VERIFICATION_CODE_EXHAUSTED") }
                jsonPath("$.remainingAttempts") { value(0) }
            }
    }

    @Test
    fun `should return 202 on resend and 429 with Retry-After when too soon`() {
        every { resend.resend(id, MailLocale.VI) } just runs
        mockMvc.post("/api/v1/auth/registrations/${id.value}/resend").andExpect { status { isAccepted() } }

        every { resend.resend(id, MailLocale.VI) } throws ResendTooSoonException(Duration.ofSeconds(42))
        mockMvc.post("/api/v1/auth/registrations/${id.value}/resend").andExpect {
            status { isTooManyRequests() }
            header { string("Retry-After", "42") }
            jsonPath("$.errorCode") { value("IDENTITY_RESEND_TOO_SOON") }
        }
    }

    @Test
    fun `should return tokens on login`() {
        every { login.login("an@example.com", "mat khau 123") } returns tokens

        mockMvc
            .post("/api/v1/auth/login") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"an@example.com","password":"mat khau 123"}"""
            }.andExpect {
                status { isOk() }
                jsonPath("$.tokenType") { value("Bearer") }
            }
    }

    @Test
    fun `should return 401 without email in body when credentials are wrong`() {
        every { login.login(any(), any()) } throws InvalidCredentialsException()

        mockMvc
            .post("/api/v1/auth/login") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"an@example.com","password":"sai mat khau"}"""
            }.andExpect {
                status { isUnauthorized() }
                jsonPath("$.errorCode") { value("IDENTITY_INVALID_CREDENTIALS") }
                content { string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("an@example.com"))) }
            }
    }

    @Test
    fun `should return 403 with registration id when email is not verified`() {
        every { login.login(any(), any()) } throws EmailNotVerifiedException(id)

        mockMvc
            .post("/api/v1/auth/login") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"an@example.com","password":"mat khau 123"}"""
            }.andExpect {
                status { isForbidden() }
                jsonPath("$.errorCode") { value("IDENTITY_EMAIL_NOT_VERIFIED") }
                jsonPath("$.registrationId") { value(id.value.toString()) }
            }
    }

    // Bổ sung (lượt duyệt Red thứ hai)
    @Test
    fun `should return resendAfterSeconds rounded up to whole seconds`() {
        every { register.register(any()) } returns RegistrationStarted(id, Duration.ofMillis(41_200))

        mockMvc
            .post("/api/v1/auth/registrations") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"an@example.com","password":"mat khau 123","displayName":"An"}"""
            }.andExpect {
                status { isAccepted() }
                jsonPath("$.resendAfterSeconds") { value(42) }
            }
    }
}
