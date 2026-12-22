package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.VerificationCode

interface VerificationCodeHasher {
    fun hash(
        id: RegistrationId,
        code: VerificationCode,
    ): CodeHash

    /** So sánh constant-time. */
    fun matches(
        id: RegistrationId,
        code: VerificationCode,
        hash: CodeHash,
    ): Boolean
}
