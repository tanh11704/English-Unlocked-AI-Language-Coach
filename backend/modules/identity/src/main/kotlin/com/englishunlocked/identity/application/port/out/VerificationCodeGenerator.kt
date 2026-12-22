package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.VerificationCode

fun interface VerificationCodeGenerator {
    fun next(): VerificationCode
}
