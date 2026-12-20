package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.UserAccount

data class RegisterUserCommand(
    val email: String,
    val displayName: String,
)

interface RegisterUserUseCase {
    fun register(command: RegisterUserCommand): UserAccount
}
