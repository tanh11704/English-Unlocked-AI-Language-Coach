package com.englishunlocked.identity.infrastructure.security

import com.englishunlocked.identity.application.PasswordHasher
import com.englishunlocked.identity.domain.Password
import com.englishunlocked.identity.domain.PasswordHash
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder
import org.springframework.stereotype.Component

/** Argon2id theo tham số mặc định Spring Security 5.8 (m=16 MiB, t=2, p=1). */
@Component
class Argon2idPasswordHasher : PasswordHasher {
    private val encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()

    override fun hash(password: Password): PasswordHash =
        PasswordHash(
            requireNotNull(encoder.encode(password.value)) {
                "Argon2 không trả hash"
            },
        )

    override fun matches(
        password: Password,
        hash: PasswordHash,
    ): Boolean = encoder.matches(password.value, hash.value)
}
