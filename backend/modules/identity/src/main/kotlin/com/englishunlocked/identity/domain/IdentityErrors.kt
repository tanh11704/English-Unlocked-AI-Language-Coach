package com.englishunlocked.identity.domain

import com.englishunlocked.platform.error.BadRequestException
import com.englishunlocked.platform.error.ConflictException
import com.englishunlocked.platform.error.ForbiddenException
import com.englishunlocked.platform.error.NotFoundException
import com.englishunlocked.platform.error.TooManyRequestsException
import com.englishunlocked.platform.error.UnauthorizedException
import java.time.Duration

class EmailAlreadyUsedException(
    @Suppress("UnusedPrivateProperty") email: Email,
) : ConflictException("IDENTITY_EMAIL_ALREADY_USED", "Email đã được dùng.")

class UserNotFoundException(
    @Suppress("UnusedPrivateProperty") id: UserId,
) : NotFoundException("IDENTITY_USER_NOT_FOUND", "Không tìm thấy người dùng.")

class RegistrationNotFoundException(
    @Suppress("UnusedPrivateProperty") id: RegistrationId,
) : NotFoundException("IDENTITY_REGISTRATION_NOT_FOUND", "Không tìm thấy lượt đăng ký.")

class VerificationCodeInvalidException(
    val remainingAttempts: Int,
) : BadRequestException("IDENTITY_VERIFICATION_CODE_INVALID", "Mã chưa đúng.") {
    override val properties: Map<String, Any> get() = mapOf("remainingAttempts" to remainingAttempts)
}

class VerificationCodeExhaustedException :
    BadRequestException("IDENTITY_VERIFICATION_CODE_EXHAUSTED", "Mã này không dùng được nữa.") {
    override val properties: Map<String, Any> get() = mapOf("remainingAttempts" to 0)
}

class VerificationCodeExpiredException : BadRequestException("IDENTITY_VERIFICATION_CODE_EXPIRED", "Mã đã hết hạn.")

class ResendTooSoonException(
    retryAfter: Duration,
) : TooManyRequestsException("IDENTITY_RESEND_TOO_SOON", "Vui lòng chờ trước khi gửi lại mã.", retryAfter)

class InvalidCredentialsException :
    UnauthorizedException("IDENTITY_INVALID_CREDENTIALS", "Email hoặc mật khẩu chưa đúng.")

class EmailNotVerifiedException(
    val registrationId: RegistrationId,
) : ForbiddenException("IDENTITY_EMAIL_NOT_VERIFIED", "Bạn cần xác nhận email để bắt đầu học.") {
    override val properties: Map<String, Any> get() = mapOf("registrationId" to registrationId.value.toString())
}

class UnauthenticatedException : UnauthorizedException("UNAUTHENTICATED", "Bạn cần đăng nhập để tiếp tục.")
