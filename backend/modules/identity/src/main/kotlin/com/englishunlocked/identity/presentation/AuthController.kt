package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.LoginUseCase
import com.englishunlocked.identity.application.RegisterWithPasswordCommand
import com.englishunlocked.identity.application.RegisterWithPasswordUseCase
import com.englishunlocked.identity.application.ResendVerificationUseCase
import com.englishunlocked.identity.application.TokenPair
import com.englishunlocked.identity.application.VerifyRegistrationUseCase
import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.presentation.dto.LoginRequest
import com.englishunlocked.identity.presentation.dto.RegistrationResponse
import com.englishunlocked.identity.presentation.dto.StartRegistrationRequest
import com.englishunlocked.identity.presentation.dto.TokenResponse
import com.englishunlocked.identity.presentation.dto.VerifyRegistrationRequest
import com.englishunlocked.platform.web.ApiProblemDetail
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.headers.Header
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import java.time.Duration
import java.util.Locale
import java.util.UUID

@RestController
@Tag(name = "Auth")
class AuthController(
    private val register: RegisterWithPasswordUseCase,
    private val resend: ResendVerificationUseCase,
    private val verify: VerifyRegistrationUseCase,
    private val loginUseCase: LoginUseCase,
) {
    @PostMapping("/api/v1/auth/registrations")
    @Operation(
        operationId = "startRegistration",
        description =
            "Luôn trả 202 với cùng cấu trúc cho email mới, email chưa xác thực và email đã có tài khoản " +
                "(chống dò email). Thư được gửi bất đồng bộ và có giới hạn theo email. " +
                "Mật khẩu sai độ dài (8–128 ký tự sau chuẩn hoá NFC) trả 400 IDENTITY_PASSWORD_INVALID; " +
                "email hoặc tên hiển thị không hợp lệ trả 400 INVALID_REQUEST.",
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "202",
            description = "Accepted",
            content = [
                Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = RegistrationResponse::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
    )
    fun startRegistration(
        @Valid @RequestBody startRegistrationRequest: StartRegistrationRequest,
        @Parameter(description = "vi (mặc định) hoặc en, chọn ngôn ngữ thư")
        @RequestHeader(value = "Accept-Language", required = false) acceptLanguage: String?,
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

    @PostMapping("/api/v1/auth/registrations/{registrationId}/verification")
    @Operation(operationId = "verifyRegistration")
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "Đã xác thực, cấp phiên",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = TokenResponse::class))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
    )
    fun verifyRegistration(
        @PathVariable registrationId: UUID,
        @Valid @RequestBody verifyRegistrationRequest: VerifyRegistrationRequest,
    ): ResponseEntity<TokenResponse> =
        ResponseEntity.ok(verify.verify(RegistrationId(registrationId), verifyRegistrationRequest.code).toResponse())

    @PostMapping("/api/v1/auth/registrations/{registrationId}/resend")
    @Operation(operationId = "resendVerification")
    @ApiResponses(
        ApiResponse(responseCode = "202", description = "Accepted", content = [Content()]),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "404",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "429",
            description = "Gửi lại quá sớm hoặc vượt giới hạn theo email",
            headers = [
                Header(
                    name = "Retry-After",
                    description = "Số giây cần chờ",
                    schema = Schema(type = "integer"),
                ),
            ],
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
    )
    fun resendVerification(
        @PathVariable registrationId: UUID,
        @Parameter(description = "vi (mặc định) hoặc en, chọn ngôn ngữ thư")
        @RequestHeader(value = "Accept-Language", required = false) acceptLanguage: String?,
    ): ResponseEntity<Void> {
        resend.resend(RegistrationId(registrationId), mailLocale(acceptLanguage))
        return ResponseEntity.status(HttpStatus.ACCEPTED).build()
    }

    @PostMapping("/api/v1/auth/login")
    @Operation(
        operationId = "login",
        description =
            "Mọi lỗi đăng nhập (sai email, sai mật khẩu, mật khẩu sai độ dài, email chưa xác thực, " +
                "tài khoản không hoạt động) trả cùng một 401 IDENTITY_INVALID_CREDENTIALS (chống dò email).",
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "OK",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = TokenResponse::class))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "401",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
        ApiResponse(
            responseCode = "500",
            description = "Lỗi theo RFC 9457",
            content = [
                Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = Schema(implementation = ApiProblemDetail::class),
                ),
            ],
        ),
    )
    fun login(
        @Valid @RequestBody loginRequest: LoginRequest,
    ): ResponseEntity<TokenResponse> =
        ResponseEntity.ok(loginUseCase.login(loginRequest.email, loginRequest.password).toResponse())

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

internal fun TokenPair.toResponse() =
    TokenResponse(accessToken, refreshToken, TokenResponse.TokenType.Bearer, expiresInSeconds)
