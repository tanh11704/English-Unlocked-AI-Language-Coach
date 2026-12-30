package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.LogoutUseCase
import com.englishunlocked.identity.presentation.dto.RefreshRequest
import com.englishunlocked.platform.web.ApiProblemDetail
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Logout")
class LogoutController(
    private val sessions: LogoutUseCase,
) {
    @PostMapping("/api/v1/auth/logout")
    @Operation(
        operationId = "logout",
        description =
            "Thu hồi family của refresh token trên thiết bị hiện tại, kể cả khi JWT đã hết hạn. " +
                "Token không tồn tại hoặc đã thu hồi cũng trả 204. JWT đã cấp còn hiệu lực đến khi hết hạn.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "204", description = "Đã đăng xuất phiên hiện tại.", content = [Content()]),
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
    fun logout(
        @Valid @RequestBody refreshRequest: RefreshRequest,
    ): ResponseEntity<Void> {
        sessions.logout(refreshRequest.refreshToken)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/api/v1/auth/logout-all")
    @Operation(
        operationId = "logoutAll",
        description =
            "Thu hồi mọi refresh token của chủ JWT, trên tất cả thiết bị. " +
                "JWT đã cấp còn hiệu lực đến khi hết hạn.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "204",
            description = "Đã thu hồi mọi phiên làm mới của tài khoản.",
            content = [Content()],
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
    fun logoutAll(): ResponseEntity<Void> {
        sessions.logoutAll(currentUserId())
        return ResponseEntity.noContent().build()
    }
}
