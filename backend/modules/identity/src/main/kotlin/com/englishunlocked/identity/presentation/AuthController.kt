package com.englishunlocked.identity.presentation

import com.englishunlocked.contract.api.AuthApi
import com.englishunlocked.contract.model.LoginRequest
import com.englishunlocked.contract.model.RegistrationResponse
import com.englishunlocked.contract.model.StartRegistrationRequest
import com.englishunlocked.contract.model.TokenResponse
import com.englishunlocked.contract.model.VerifyRegistrationRequest
import com.englishunlocked.identity.application.LoginUseCase
import com.englishunlocked.identity.application.RegisterWithPasswordCommand
import com.englishunlocked.identity.application.RegisterWithPasswordUseCase
import com.englishunlocked.identity.application.ResendVerificationUseCase
import com.englishunlocked.identity.application.TokenPair
import com.englishunlocked.identity.application.VerifyRegistrationUseCase
import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.RegistrationId
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import java.time.Duration
import java.util.Locale
import java.util.UUID

@RestController
class AuthController(
    private val register: RegisterWithPasswordUseCase,
    private val resend: ResendVerificationUseCase,
    private val verify: VerifyRegistrationUseCase,
    private val loginUseCase: LoginUseCase,
) : AuthApi {
    override fun startRegistration(
        startRegistrationRequest: StartRegistrationRequest,
        acceptLanguage: String?,
    ): ResponseEntity<RegistrationResponse> {
        val started =
            register.register(
                RegisterWithPasswordCommand(
                    email = startRegistrationRequest.email,
                    password = startRegistrationRequest.password,
                    displayName = startRegistrationRequest.displayName,
                    locale = mailLocale(acceptLanguage),
                ),
            )
        return ResponseEntity
            .status(HttpStatus.ACCEPTED)
            .body(RegistrationResponse(started.id.value, ceilSeconds(started.resendAfter)))
    }

    override fun verifyRegistration(
        registrationId: UUID,
        verifyRegistrationRequest: VerifyRegistrationRequest,
    ): ResponseEntity<TokenResponse> =
        ResponseEntity.ok(verify.verify(RegistrationId(registrationId), verifyRegistrationRequest.code).toResponse())

    override fun resendVerification(
        registrationId: UUID,
        acceptLanguage: String?,
    ): ResponseEntity<Unit> {
        resend.resend(RegistrationId(registrationId), mailLocale(acceptLanguage))
        return ResponseEntity.status(HttpStatus.ACCEPTED).build()
    }

    override fun login(loginRequest: LoginRequest): ResponseEntity<TokenResponse> =
        ResponseEntity.ok(loginUseCase.login(loginRequest.email, loginRequest.password).toResponse())

    private fun TokenPair.toResponse() =
        TokenResponse(accessToken, refreshToken, TokenResponse.TokenType.Bearer, expiresInSeconds)

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L

        /** Ngôn ngữ thư theo Accept-Language: tiếng Anh nếu ưu tiên đầu là en, còn lại tiếng Việt. */
        fun mailLocale(acceptLanguage: String?): MailLocale {
            val first =
                runCatching { Locale.LanguageRange.parse(acceptLanguage.orEmpty()) }
                    .getOrDefault(emptyList())
                    .firstOrNull()
                    ?.range
                    ?.substringBefore('-')
            return if (first == "en") MailLocale.EN else MailLocale.VI
        }

        fun ceilSeconds(duration: Duration): Long {
            val millis = duration.toMillis().coerceAtLeast(0)
            return (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
        }
    }
}
