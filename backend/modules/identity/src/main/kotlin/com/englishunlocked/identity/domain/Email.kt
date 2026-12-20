package com.englishunlocked.identity.domain

@JvmInline
value class Email(
    val value: String,
) {
    init {
        require(value == value.trim().lowercase()) { "Email phải được chuẩn hoá trước" }
        require(PATTERN.matches(value)) { "Email không hợp lệ: $value" }
    }

    companion object {
        private val PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

        fun of(raw: String): Email = Email(raw.trim().lowercase())
    }
}
