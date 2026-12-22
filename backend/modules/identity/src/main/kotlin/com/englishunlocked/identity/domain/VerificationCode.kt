package com.englishunlocked.identity.domain

/** Mã 6 chữ số gửi qua email. Không log, không lưu dạng rõ. */
class VerificationCode private constructor(
    val value: String,
) {
    override fun toString(): String = "VerificationCode(***)"

    override fun equals(other: Any?): Boolean = other is VerificationCode && other.value == value

    override fun hashCode(): Int = value.hashCode()

    companion object {
        const val LENGTH = 6
        private const val UPPER_BOUND = 1_000_000
        private val PATTERN = Regex("^[0-9]{6}$")

        /** Trả null khi không phải đúng 6 chữ số ASCII. */
        fun parse(raw: String): VerificationCode? = if (PATTERN.matches(raw)) VerificationCode(raw) else null

        /** [randomBelowOneMillion] trả số trong [0, 1_000_000). */
        fun fromNumber(randomBelowOneMillion: Int): VerificationCode {
            require(randomBelowOneMillion in 0 until UPPER_BOUND) { "Mã phải có đúng $LENGTH chữ số" }
            return VerificationCode(randomBelowOneMillion.toString().padStart(LENGTH, '0'))
        }
    }
}
