package com.englishunlocked.identity.infrastructure.mail

import com.englishunlocked.identity.application.RegistrationMailSender
import com.englishunlocked.identity.domain.RegistrationMail
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.MimeMessageHelper
import org.springframework.stereotype.Component

@Component
class SmtpRegistrationMailSender(
    private val mailSender: ObjectProvider<JavaMailSender>,
    @Value("\${app.mail.from:English Unlocked <no-reply@englishunlocked.invalid>}") private val from: String,
) : RegistrationMailSender {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun send(mail: RegistrationMail) {
        val sender = mailSender.getIfAvailable()
        if (sender == null) {
            // Không log địa chỉ hay nội dung thư.
            log.warn("Chưa cấu hình gửi thư; bỏ qua thư {}", mail.javaClass.simpleName)
            return
        }
        val rendered = RegistrationMailTemplates.render(mail)
        val message = sender.createMimeMessage()
        MimeMessageHelper(message, false, Charsets.UTF_8.name()).apply {
            setFrom(from)
            setTo(mail.email.value)
            setSubject(rendered.subject)
            setText(rendered.text, false)
        }
        sender.send(message)
    }
}
