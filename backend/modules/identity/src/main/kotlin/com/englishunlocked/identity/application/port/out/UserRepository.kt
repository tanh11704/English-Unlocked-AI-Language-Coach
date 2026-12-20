package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId

interface UserRepository {
    fun findById(id: UserId): UserAccount?

    fun existsByEmail(email: Email): Boolean

    fun save(user: UserAccount)
}
