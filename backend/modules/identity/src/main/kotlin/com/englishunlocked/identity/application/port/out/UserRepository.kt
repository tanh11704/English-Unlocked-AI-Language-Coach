package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId

interface UserRepository {
    fun findById(id: UserId): UserAccount?

    fun findByEmail(email: Email): UserAccount?

    fun existsByEmail(email: Email): Boolean

    fun save(user: UserAccount)

    /** Chỉ cập nhật khi tài khoản hiện tại có email_verified = false. Trả false nếu không cập nhật. */
    fun completeUnverified(user: UserAccount): Boolean
}
