package com.englishunlocked.identity.infrastructure.mail

import com.englishunlocked.identity.domain.MailLocale
import com.englishunlocked.identity.domain.RegistrationMail

data class RenderedMail(
    val subject: String,
    val text: String,
)

/**
 * Một hành động chính, một ngôn ngữ, hạn ghi bằng khoảng thời gian, mã chỉ nằm trong thân thư.
 * Nội dung cần người dạy/PO rà thủ công theo tiêu chí trong kế hoạch EUALC-24.
 */
object RegistrationMailTemplates {
    fun render(mail: RegistrationMail): RenderedMail =
        when (mail) {
            is RegistrationMail.Code -> code(mail.locale, mail.code.value)
            is RegistrationMail.AlreadyRegistered -> alreadyRegistered(mail.locale)
        }

    private fun code(
        locale: MailLocale,
        code: String,
    ) = when (locale) {
        MailLocale.VI ->
            RenderedMail(
                "Mã xác nhận English Unlocked",
                "Chào bạn,\n\nMã xác nhận của bạn:\n\n    $code\n\n" +
                    "Nhập mã này trong ứng dụng English Unlocked để bắt đầu học. Mã dùng được trong 15 phút.\n\n" +
                    "Nếu không phải bạn, hãy bỏ qua thư này.\n",
            )
        MailLocale.EN ->
            RenderedMail(
                "Your English Unlocked code",
                "Hi,\n\nYour code:\n\n    $code\n\n" +
                    "Enter it in the English Unlocked app to start learning. It works for 15 minutes.\n\n" +
                    "If this wasn't you, you can ignore this email.\n",
            )
    }

    private fun alreadyRegistered(locale: MailLocale) =
        when (locale) {
            MailLocale.VI ->
                RenderedMail(
                    "Tài khoản English Unlocked của bạn",
                    "Chào bạn,\n\nEmail này đã có tài khoản English Unlocked. " +
                        "Hãy quay lại ứng dụng và chọn Đăng nhập.\n\n" +
                        "Nếu không phải bạn, hãy bỏ qua thư này.\n",
                )
            MailLocale.EN ->
                RenderedMail(
                    "Your English Unlocked account",
                    "Hi,\n\nThis email already has an English Unlocked account. " +
                        "Go back to the app and choose Sign in.\n\n" +
                        "If this wasn't you, you can ignore this email.\n",
                )
        }
}
