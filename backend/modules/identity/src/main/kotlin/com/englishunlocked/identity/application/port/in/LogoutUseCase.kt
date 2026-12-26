package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserId

interface LogoutUseCase {
    fun logout(token: String)

    fun logoutAll(userId: UserId)
}
