package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.AccountStatus
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.InvalidCredentialsException
import com.englishunlocked.identity.domain.Password
import com.englishunlocked.identity.domain.PasswordHash
import org.springframework.stereotype.Service
import java.time.Clock

/**
 * Chống dò email: mọi lỗi (sai email, sai mật khẩu, mật khẩu sai độ dài, email chưa xác thực,
 * tài khoản không ACTIVE) là cùng một [InvalidCredentialsException], và mọi đường chạy đúng một lần Argon2.
 * Không tra pending_registration. Không mở transaction để hash không giữ kết nối DB.
 */
@Service
class LoginService(
    private val users: UserRepository,
    private val passwordHasher: PasswordHasher,
    private val sessions: SessionIssuer,
    private val clock: Clock,
) : LoginUseCase {
    private val dummyHash: PasswordHash by lazy { passwordHasher.hash(Password.candidate("dummy-password-for-timing")) }

    override fun login(
        email: String,
        password: String,
    ): TokenPair {
        val candidate = Password.candidate(password)
        val user =
            runCatching { Email.of(email) }
                .getOrNull()
                ?.let(users::findByEmail)
                ?.takeIf { it.emailVerified && it.status == AccountStatus.ACTIVE }
        val hash = user?.passwordHash
        val matches = passwordHasher.matches(candidate, hash ?: dummyHash)
        if (user == null || hash == null || !matches) throw InvalidCredentialsException()
        return sessions.issue(user.id, clock.instant())
    }
}
