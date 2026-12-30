package com.englishunlocked.identity.presentation

import com.englishunlocked.identity.application.GetUserUseCase
import com.englishunlocked.identity.application.RegisterUserCommand
import com.englishunlocked.identity.application.RegisterUserUseCase
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.presentation.dto.RegisterUserRequest
import com.englishunlocked.identity.presentation.dto.UserResponse
import com.englishunlocked.platform.web.ApiProblemDetail
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.time.ZoneOffset
import java.util.UUID

@RestController
@Tag(name = "Users")
class UserController(
    private val registerUser: RegisterUserUseCase,
    private val getUser: GetUserUseCase,
) {
    @Deprecated("Thay bằng /api/v1/auth/registrations.")
    @PostMapping("/api/v1/users")
    @Operation(
        operationId = "registerUser",
        deprecated = true,
        description =
            "Thay bằng /api/v1/auth/registrations. Chỉ có ở profile local/test; các profile khác trả 404. " +
                "Gỡ trước lần deploy đầu tiên (ticket follow-up).",
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "201",
            description = "Created",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = UserResponse::class))],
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
            responseCode = "409",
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
    fun registerUser(
        @Valid @RequestBody registerUserRequest: RegisterUserRequest,
    ): ResponseEntity<UserResponse> {
        val user =
            registerUser.register(
                RegisterUserCommand(registerUserRequest.email, registerUserRequest.displayName),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(user.toResponse())
    }

    @Deprecated("Client mới dùng GET /api/v1/me.")
    @GetMapping("/api/v1/users/{id}")
    @Operation(
        operationId = "getUser",
        deprecated = true,
        description =
            "Client mới dùng GET /api/v1/me. Cần JWT; chỉ trả khi id trùng sub của token, id khác trả 404 " +
                "giống hệt id không tồn tại. Gỡ trước lần deploy đầu tiên (ticket follow-up).",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "OK",
            content = [Content(mediaType = "application/json", schema = Schema(implementation = UserResponse::class))],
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
    fun getUser(
        @PathVariable id: UUID,
    ): ResponseEntity<UserResponse> = ResponseEntity.ok(getUser.get(UserId(id)).toResponse())
}

private fun UserAccount.toResponse(): UserResponse =
    UserResponse(
        id = id.value,
        email = email.value,
        displayName = displayName,
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
    )
