package com.englishunlocked.identity.domain

import java.text.Normalizer

/** Mật khẩu đã chuẩn hóa NFC, đếm độ dài theo code point. */
class Password private constructor(
    val value: String,
) {
    override fun toString(): String = "Password(***)"

    companion object {
        const val MIN_LENGTH = 8
        const val MAX_LENGTH = 128

        /** Mật khẩu mới: kiểm tra độ dài sau NFC. Thông báo lỗi không chứa mật khẩu. */
        fun of(raw: String): Password {
            val normalized = normalize(raw)
            val length = normalized.codePointCount(0, normalized.length)
            require(length in MIN_LENGTH..MAX_LENGTH) { "Mật khẩu cần từ $MIN_LENGTH đến $MAX_LENGTH ký tự" }
            return Password(normalized)
        }

        /** Mật khẩu người dùng nhập khi đăng nhập: chỉ chuẩn hóa, không kiểm tra độ dài. */
        fun candidate(raw: String): Password = Password(normalize(raw))

        private fun normalize(raw: String): String = Normalizer.normalize(raw, Normalizer.Form.NFC)
    }
}
