package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.EmailSendPolicy
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationMail
import com.englishunlocked.identity.domain.SendDecision
import java.time.Instant

internal fun EmailSendLog.decide(
    email: Email,
    now: Instant,
): SendDecision = EmailSendPolicy.check(sentSince(email, now.minus(EmailSendPolicy.LOOKBACK)), now)

internal fun EmailSendLog.send(
    registrationId: RegistrationId,
    mail: RegistrationMail,
    outbox: RegistrationMailOutbox,
    now: Instant,
) {
    val kind =
        when (mail) {
            is RegistrationMail.Code -> EmailSendLog.KIND_CODE
            is RegistrationMail.AlreadyRegistered -> EmailSendLog.KIND_ALREADY_REGISTERED
        }
    record(mail.email, kind, now)
    outbox.enqueue(registrationId, mail)
}
