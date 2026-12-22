package com.englishunlocked.identity.domain

sealed interface RegistrationMail {
    val email: Email
    val locale: MailLocale

    data class Code(
        override val email: Email,
        override val locale: MailLocale,
        val code: VerificationCode,
    ) : RegistrationMail

    data class AlreadyRegistered(
        override val email: Email,
        override val locale: MailLocale,
    ) : RegistrationMail
}

enum class MailLocale { VI, EN }
