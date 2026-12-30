package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.GetUserUseCase
import com.englishunlocked.identity.domain.AccountStatus
import com.englishunlocked.identity.domain.UnauthenticatedException
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.presentation.dto.UserResponse
import com.englishunlocked.platform.error.NotFoundException
import com.englishunlocked.platform.web.ApiProblemDetail
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
@Tag(name = "Me")
class MeController(
    private val getUser: GetUserUseCase,
) {
    @GetMapping("/api/v1/me")
    @Operation(
        operationId = "getMe",
        description = "Thiếu/sai JWT hoặc tài khoản không còn ACTIVE trả 401 UNAUTHENTICATED.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "OK",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = UserResponse::class))],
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
    fun getMe(): ResponseEntity<UserResponse> {
        val user =
            try {
                getUser.get(currentUserId())
            } catch (_: NotFoundException) {
                throw UnauthenticatedException()
            }.takeIf { it.status == AccountStatus.ACTIVE } ?: throw UnauthenticatedException()
        return ResponseEntity.ok(
            UserResponse(
                id = user.id.value,
                email = user.email.value,
                displayName = user.displayName,
                createdAt = user.createdAt.atOffset(ZoneOffset.UTC),
            ),
        )
    }
}

internal fun currentUserId(): UserId {
    val subject =
        (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)
            ?.token
            ?.subject ?: throw UnauthenticatedException()
    return UserId(runCatching { UUID.fromString(subject) }.getOrNull() ?: throw UnauthenticatedException())
}
