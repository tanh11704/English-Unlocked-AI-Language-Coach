package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.application.VerificationCodeHasher
import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.VerificationCode
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.util.HexFormat
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** code_hash = HMAC-SHA256(khóa riêng, registrationId + mã). Khóa khác JWT secret, kiểm tra khi khởi động. */
@Component
class HmacVerificationCodeHasher(
    @Value("\${app.auth.code-hmac-key:}") private val key: String,
) : VerificationCodeHasher {
    private val keySpec by lazy { SecretKeySpec(key.toByteArray(Charsets.UTF_8), ALGORITHM) }

    override fun hash(
        id: RegistrationId,
        code: VerificationCode,
    ): CodeHash = CodeHash(HexFormat.of().formatHex(mac(id, code)))

    override fun matches(
        id: RegistrationId,
        code: VerificationCode,
        hash: CodeHash,
    ): Boolean {
        val expected = runCatching { HexFormat.of().parseHex(hash.value) }.getOrNull() ?: return false
        return MessageDigest.isEqual(mac(id, code), expected)
    }

    private fun mac(
        id: RegistrationId,
        code: VerificationCode,
    ): ByteArray =
        Mac.getInstance(ALGORITHM).run {
            init(keySpec)
            doFinal("${id.value}:${code.value}".toByteArray(Charsets.UTF_8))
        }

    private companion object {
        const val ALGORITHM = "HmacSHA256"
    }
}
