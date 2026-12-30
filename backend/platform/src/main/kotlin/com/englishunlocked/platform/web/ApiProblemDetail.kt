package com.englishunlocked.platform.web

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema

@Schema(name = "ProblemDetail", description = "Lỗi theo RFC 9457")
data class ApiProblemDetail(
    @param:JsonProperty("type")
    val type: String? = null,
    @param:JsonProperty("title")
    val title: String? = null,
    @param:JsonProperty("status")
    val status: Int? = null,
    @param:JsonProperty("detail")
    val detail: String? = null,
    @field:Schema(description = "Mã lỗi ổn định cho client")
    @param:JsonProperty("errorCode")
    val errorCode: ApiErrorCode? = null,
    @field:Schema(description = "Số lượt nhập mã còn lại (IDENTITY_VERIFICATION_CODE_*)")
    @param:JsonProperty("remainingAttempts")
    val remainingAttempts: Int? = null,
)

enum class ApiErrorCode {
    IDENTITY_REGISTRATION_NOT_FOUND,
    IDENTITY_VERIFICATION_CODE_INVALID,
    IDENTITY_VERIFICATION_CODE_EXHAUSTED,
    IDENTITY_VERIFICATION_CODE_EXPIRED,
    IDENTITY_RESEND_TOO_SOON,
    IDENTITY_INVALID_CREDENTIALS,
    IDENTITY_PASSWORD_INVALID,
    UNAUTHENTICATED,
    IDENTITY_EMAIL_ALREADY_USED,
    IDENTITY_USER_NOT_FOUND,
    INVALID_REQUEST,
    INTERNAL_ERROR,
}
