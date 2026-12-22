package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Password
import com.englishunlocked.identity.domain.PasswordHash

interface PasswordHasher {
    fun hash(password: Password): PasswordHash

    fun matches(
        password: Password,
        hash: PasswordHash,
    ): Boolean
}
