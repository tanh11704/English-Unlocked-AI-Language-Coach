package com.englishunlocked.identity.infrastructure.mail

import com.englishunlocked.identity.application.fakes.fromNumberForTest
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.RegistrationMail
import com.englishunlocked.identity.domain.VerificationCode
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldNotContainIgnoringCase
import org.junit.jupiter.api.Test

/** Kiểm tra tự động phần đo được; nội dung sư phạm vẫn cần người dạy/PO rà thủ công. */
class RegistrationMailTemplatesTest {
    private val email = Email.of("an@example.com")
    private val code = VerificationCode.fromNumberForTest(482_913)

    @Test
    fun `should put code in Vietnamese body with relative expiry and not in subject`() {
        val mail = RegistrationMailTemplates.render(RegistrationMail.Code(email, MailLocale.VI, code))

        mail.text shouldContain "482913"
        mail.text shouldContain "15 phút"
        mail.text shouldContain "Nếu không phải bạn"
        mail.subject shouldNotContain "482913"
        mail.text shouldNotContainIgnoringCase "OTP"
        mail.text shouldNotContain "UTC"
        mail.text shouldNotContain email.value
    }

    @Test
    fun `should render English code mail when locale is en`() {
        val mail = RegistrationMailTemplates.render(RegistrationMail.Code(email, MailLocale.EN, code))

        mail.text shouldContain "482913"
        mail.text shouldContain "15 minutes"
        mail.subject shouldNotContain "482913"
        mail.text shouldNotContainIgnoringCase "OTP"
    }

    @Test
    fun `should send already-registered mail without any code and without forgot-password while it does not exist`() {
        for (locale in MailLocale.entries) {
            val mail = RegistrationMailTemplates.render(RegistrationMail.AlreadyRegistered(email, locale))

            Regex("\\d{6}").containsMatchIn(mail.text) shouldBeFalse locale
            mail.text shouldNotContainIgnoringCase "quên mật khẩu"
            mail.text shouldNotContainIgnoringCase "forgot"
        }
        RegistrationMailTemplates
            .render(RegistrationMail.AlreadyRegistered(email, MailLocale.VI))
            .text shouldContain "Đăng nhập"
    }

    private infix fun Boolean.shouldBeFalse(locale: MailLocale) {
        if (this) throw AssertionError("Thư 'đã có tài khoản' ($locale) không được chứa dãy 6 chữ số")
    }
}
