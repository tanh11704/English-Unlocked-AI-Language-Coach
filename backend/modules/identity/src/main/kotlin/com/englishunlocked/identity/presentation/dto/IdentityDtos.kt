package com.englishunlocked.identity.presentation.dto

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.OffsetDateTime
import java.util.UUID

@Schema(name = "StartRegistrationRequest")
data class StartRegistrationRequest(
    @field:Email
    @field:Schema(format = "email")
    @param:JsonProperty("email")
    val email: String,
    @field:Size(min = 1, max = 512)
    @field:Schema(
        format = "password",
        description = "8–128 code point sau chuẩn hóa NFC, kiểm tra ở domain",
    )
    @param:JsonProperty("password")
    val password: String,
    @field:Size(min = 1, max = 50)
    @param:JsonProperty("displayName")
    val displayName: String,
)

@Schema(name = "RegistrationResponse")
data class RegistrationResponse(
    @param:JsonProperty("registrationId")
    val registrationId: UUID,
    @field:Min(0)
    @field:Schema(
        description =
            "Số giây đến lần gửi thư tiếp theo được phép cho email này " +
                "(tính giống nhau cho mọi lượt đăng ký)",
    )
    @param:JsonProperty("resendAfterSeconds")
    val resendAfterSeconds: Long,
)

@Schema(name = "VerifyRegistrationRequest")
data class VerifyRegistrationRequest(
    @field:Pattern(regexp = "^[0-9]{6}$")
    @param:JsonProperty("code")
    val code: String,
)

@Schema(name = "LoginRequest")
data class LoginRequest(
    @field:Email
    @field:Schema(format = "email")
    @param:JsonProperty("email")
    val email: String,
    @field:Size(min = 1, max = 512)
    @field:Schema(format = "password")
    @param:JsonProperty("password")
    val password: String,
)

@Schema(name = "RefreshRequest")
data class RefreshRequest(
    @field:Size(min = 1, max = 512)
    @param:JsonProperty("refreshToken")
    val refreshToken: String,
)

@Schema(name = "TokenResponse")
data class TokenResponse(
    @param:JsonProperty("accessToken")
    val accessToken: String,
    @param:JsonProperty("refreshToken")
    val refreshToken: String,
    @param:JsonProperty("tokenType")
    val tokenType: TokenType,
    @field:Schema(description = "Số giây access token còn hiệu lực")
    @param:JsonProperty("expiresIn")
    val expiresIn: Long,
) {
    enum class TokenType {
        Bearer,
    }
}

@Schema(name = "RegisterUserRequest")
data class RegisterUserRequest(
    @field:Email
    @field:Schema(format = "email")
    @param:JsonProperty("email")
    val email: String,
    @field:Size(min = 1, max = 50)
    @param:JsonProperty("displayName")
    val displayName: String,
)

@Schema(name = "UserResponse")
data class UserResponse(
    @param:JsonProperty("id")
    val id: UUID,
    @param:JsonProperty("email")
    val email: String,
    @param:JsonProperty("displayName")
    val displayName: String,
    @param:JsonProperty("createdAt")
    val createdAt: OffsetDateTime,
)
