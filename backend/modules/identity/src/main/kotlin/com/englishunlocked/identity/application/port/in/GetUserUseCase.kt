package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId

interface GetUserUseCase {
    fun get(id: UserId): UserAccount
}
