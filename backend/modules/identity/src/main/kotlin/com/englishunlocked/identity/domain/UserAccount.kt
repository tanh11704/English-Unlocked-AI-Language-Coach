package com.englishunlocked.identity.domain

import java.time.Instant

data class UserAccount(
    val id: UserId,
    val email: Email,
    val displayName: String,
    val createdAt: Instant,
) {
    init {
        require(displayName.isNotBlank()) { "Tên hiển thị không được rỗng" }
        require(displayName.length <= MAX_DISPLAY_NAME_LENGTH) {
            "Tên hiển thị tối đa $MAX_DISPLAY_NAME_LENGTH ký tự"
        }
    }

    companion object {
        const val MAX_DISPLAY_NAME_LENGTH = 50

        fun register(
            email: Email,
            displayName: String,
            now: Instant,
        ): UserAccount = UserAccount(UserId.new(), email, displayName.trim(), now)
    }
}
