package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationMail
import com.englishunlocked.identity.domain.RegistrationNotFoundException
import com.englishunlocked.identity.domain.ResendTooSoonException
import com.englishunlocked.identity.domain.SendDecision
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/** Resend giữ id, thay mã, đặt lại lượt và hạn. Lần đăng ký đã đóng nhận thư "đã có tài khoản". */
@Service
class ResendVerificationService(
    private val registrations: PendingRegistrationRepository,
    private val sendLog: EmailSendLog,
    private val codeHasher: VerificationCodeHasher,
    private val codes: VerificationCodeGenerator,
    private val outbox: RegistrationMailOutbox,
    private val clock: Clock,
) : ResendVerificationUseCase {
    @Transactional
    override fun resend(
        id: RegistrationId,
        locale: MailLocale,
    ) {
        val registration = registrations.findById(id) ?: throw RegistrationNotFoundException(id)
        val email = registration.email
        sendLog.lock(email)
        val now = clock.instant()
        val decision = sendLog.decide(email, now)
        if (decision is SendDecision.Denied) throw ResendTooSoonException(decision.retryAfter)

        val code = codes.next()
        registrations.reissue(id, codeHasher.hash(id, code), now.plus(PendingRegistration.CODE_TTL))
        val mail =
            if (registration.closed) {
                RegistrationMail.AlreadyRegistered(email, locale)
            } else {
                RegistrationMail.Code(email, locale, code)
            }
        sendLog.send(id, mail, outbox, now)
    }
}
