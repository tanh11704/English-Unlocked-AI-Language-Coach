package com.englishunlocked.identity.domain

import java.time.Duration
import java.time.Instant

/**
 * Một lần đăng ký chờ xác thực. Mật khẩu gắn với đúng lần đăng ký này.
 * Decoy dùng cho email đã có tài khoản: chạy như thật nhưng không bao giờ xác thực được.
 */
data class PendingRegistration(
    val id: RegistrationId,
    val email: Email,
    val displayName: String,
    val passwordHash: PasswordHash?,
    val codeHash: CodeHash,
    val failedAttempts: Int,
    val expiresAt: Instant,
    val createdAt: Instant,
    val consumedAt: Instant?,
    val invalidatedAt: Instant?,
    val decoy: Boolean,
) {
    init {
        require(displayName.isNotBlank()) { "Tên hiển thị không được rỗng" }
        require(displayName.length <= UserAccount.MAX_DISPLAY_NAME_LENGTH) {
            "Tên hiển thị tối đa ${UserAccount.MAX_DISPLAY_NAME_LENGTH} ký tự"
        }
        require(failedAttempts in 0..MAX_ATTEMPTS) { "Số lượt sai không hợp lệ" }
        require(decoy || passwordHash != null) { "Lần đăng ký thật phải có mật khẩu" }
    }

    /** Lần đăng ký không thể dẫn tới tài khoản: decoy, đã dùng hoặc đã hủy. */
    val closed: Boolean get() = decoy || consumedAt != null || invalidatedAt != null

    fun reissue(
        newCodeHash: CodeHash,
        now: Instant,
    ): PendingRegistration = copy(codeHash = newCodeHash, failedAttempts = 0, expiresAt = now.plus(CODE_TTL))

    /** Quyết định trước khi tính lượt sai; [codeMatches] là kết quả so sánh constant-time. */
    fun assess(
        codeMatches: Boolean,
        now: Instant,
    ): CodeAssessment =
        when {
            !now.isBefore(expiresAt) -> CodeAssessment.Expired
            failedAttempts >= MAX_ATTEMPTS -> CodeAssessment.Exhausted
            codeMatches && !closed -> CodeAssessment.Accepted
            else -> CodeAssessment.Rejected
        }

    companion object {
        val CODE_TTL: Duration = Duration.ofMinutes(15)
        const val MAX_ATTEMPTS = 5

        fun start(
            email: Email,
            displayName: String,
            passwordHash: PasswordHash,
            codeHash: CodeHash,
            now: Instant,
        ): PendingRegistration = start(email, displayName, passwordHash, now) { codeHash }

        /** Mã băm phụ thuộc id nên nhận hàm tính từ id vừa sinh. */
        fun start(
            email: Email,
            displayName: String,
            passwordHash: PasswordHash,
            now: Instant,
            codeHashFor: (RegistrationId) -> CodeHash,
        ): PendingRegistration = create(email, displayName, passwordHash, now, codeHashFor)

        fun decoy(
            email: Email,
            displayName: String,
            codeHash: CodeHash,
            now: Instant,
        ): PendingRegistration = decoy(email, displayName, now) { codeHash }

        fun decoy(
            email: Email,
            displayName: String,
            now: Instant,
            codeHashFor: (RegistrationId) -> CodeHash,
        ): PendingRegistration = create(email, displayName, null, now, codeHashFor)

        private fun create(
            email: Email,
            displayName: String,
            passwordHash: PasswordHash?,
            now: Instant,
            codeHashFor: (RegistrationId) -> CodeHash,
        ): PendingRegistration {
            // Decoy là lần đăng ký không có mật khẩu (email đã có tài khoản)
            val id = RegistrationId.new(now)
            return PendingRegistration(
                id = id,
                email = email,
                displayName = displayName.trim(),
                passwordHash = passwordHash,
                codeHash = codeHashFor(id),
                failedAttempts = 0,
                expiresAt = now.plus(CODE_TTL),
                createdAt = now,
                consumedAt = null,
                invalidatedAt = null,
                decoy = passwordHash == null,
            )
        }
    }
}

sealed interface CodeAssessment {
    data object Accepted : CodeAssessment

    /** Sai mã, cần tăng lượt sai nguyên tử. */
    data object Rejected : CodeAssessment

    data object Expired : CodeAssessment

    data object Exhausted : CodeAssessment
}
