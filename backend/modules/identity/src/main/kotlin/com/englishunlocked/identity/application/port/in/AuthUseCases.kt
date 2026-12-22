package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.RegistrationId
import java.time.Duration

data class RegisterWithPasswordCommand(
    val email: String,
    val password: String,
    val displayName: String,
    val locale: MailLocale,
)

/** [resendAfter]: thời gian đến lần gửi thư tiếp theo được phép cho email, giống nhau cho id thật và decoy. */
data class RegistrationStarted(
    val id: RegistrationId,
    val resendAfter: Duration,
)

interface RegisterWithPasswordUseCase {
    fun register(command: RegisterWithPasswordCommand): RegistrationStarted
}

interface ResendVerificationUseCase {
    fun resend(
        id: RegistrationId,
        locale: MailLocale,
    )
}

interface VerifyRegistrationUseCase {
    fun verify(
        id: RegistrationId,
        code: String,
    ): TokenPair
}

interface LoginUseCase {
    fun login(
        email: String,
        password: String,
    ): TokenPair
}
