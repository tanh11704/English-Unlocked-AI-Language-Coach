package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.RegistrationMail

fun interface RegistrationMailSender {
    fun send(mail: RegistrationMail)
}
