package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.RefreshSessionUseCase
import com.englishunlocked.identity.domain.UnauthenticatedException
import com.englishunlocked.identity.presentation.dto.RefreshRequest
import com.englishunlocked.identity.presentation.dto.TokenResponse
import com.englishunlocked.platform.web.ApiProblemDetail
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Session")
class SessionController(
    private val sessions: RefreshSessionUseCase,
) {
    @PostMapping("/api/v1/auth/refresh")
    @Operation(
        operationId = "refreshSession",
        description =
            "Đổi refresh token một lần lấy cặp token cùng phiên, hạn refresh trượt 30 ngày. " +
                "Token sai, hết hạn, đã thu hồi hoặc đã đổi trả 401 UNAUTHENTICATED. " +
                "Dùng lại token đã đổi trong 60 giây đầu không thu hồi phiên. " +
                "Từ giây thứ 60, dùng lại token sẽ thu hồi cả phiên.",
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
    fun refreshSession(
        @Valid @RequestBody refreshRequest: RefreshRequest,
    ): ResponseEntity<TokenResponse> {
        val tokens = sessions.refresh(refreshRequest.refreshToken) ?: throw UnauthenticatedException()
        return ResponseEntity.ok(tokens.toResponse())
    }
}
