package com.englishunlocked.identity.domain

import java.time.Instant

data class UserAccount(
    val id: UserId,
    val email: Email,
    val displayName: String,
    val createdAt: Instant,
    val emailVerified: Boolean = false,
    val passwordHash: PasswordHash? = null,
    val status: AccountStatus = AccountStatus.ACTIVE,
) {
    init {
        require(displayName.isNotBlank()) { "Tên hiển thị không được rỗng" }
        require(displayName.length <= MAX_DISPLAY_NAME_LENGTH) {
            "Tên hiển thị tối đa $MAX_DISPLAY_NAME_LENGTH ký tự"
        }
    }

    /** Hoàn tất tài khoản chưa xác thực (tạo từ POST /users cũ) bằng đúng lần đăng ký. */
    fun completeWith(registration: PendingRegistration): UserAccount {
        check(!emailVerified) { "Không ghi đè tài khoản đã xác thực" }
        return copy(
            displayName = registration.displayName,
            emailVerified = true,
            passwordHash = registration.verifiedPassword(),
        )
    }

    companion object {
        const val MAX_DISPLAY_NAME_LENGTH = 50

        /** Tên hiển thị (đã trim) không rỗng và tối đa [MAX_DISPLAY_NAME_LENGTH] ký tự. */
        fun isValidDisplayName(value: String): Boolean = value.isNotBlank() && value.length <= MAX_DISPLAY_NAME_LENGTH

        fun register(
            email: Email,
            displayName: String,
            now: Instant,
        ): UserAccount = UserAccount(UserId.new(), email, displayName.trim(), now)

        fun fromRegistration(
            registration: PendingRegistration,
            now: Instant,
        ): UserAccount =
            UserAccount(
                id = UserId.new(),
                email = registration.email,
                displayName = registration.displayName,
                createdAt = now,
                emailVerified = true,
                passwordHash = registration.verifiedPassword(),
            )

        private fun PendingRegistration.verifiedPassword(): PasswordHash {
            check(!decoy) { "Decoy không tạo được tài khoản" }
            return checkNotNull(passwordHash) { "Lần đăng ký không có mật khẩu" }
        }
    }
}
