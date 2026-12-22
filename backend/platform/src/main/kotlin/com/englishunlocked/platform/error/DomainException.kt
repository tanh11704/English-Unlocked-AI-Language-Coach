package com.englishunlocked.platform.error

import java.time.Duration

abstract class DomainException(
    val errorCode: String,
    message: String,
) : RuntimeException(message) {
    /** Trường mở rộng RFC 9457 an toàn để trả cho client, không chứa PII. */
    open val properties: Map<String, Any> get() = emptyMap()
}

abstract class NotFoundException(
    errorCode: String,
    message: String,
) : DomainException(errorCode, message)

abstract class ConflictException(
    errorCode: String,
    message: String,
) : DomainException(errorCode, message)

abstract class BadRequestException(
    errorCode: String,
    message: String,
) : DomainException(errorCode, message)

abstract class UnauthorizedException(
    errorCode: String,
    message: String,
) : DomainException(errorCode, message)

abstract class ForbiddenException(
    errorCode: String,
    message: String,
) : DomainException(errorCode, message)

abstract class TooManyRequestsException(
    errorCode: String,
    message: String,
    val retryAfter: Duration,
) : DomainException(errorCode, message)

/** Dữ liệu vào không hợp lệ theo quy tắc domain; cùng mã với lỗi validation của Spring MVC. */
class InvalidRequestException : BadRequestException("INVALID_REQUEST", "Yêu cầu không hợp lệ.")
