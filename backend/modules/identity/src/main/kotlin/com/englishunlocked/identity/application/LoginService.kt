package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.AccountStatus
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.EmailNotVerifiedException
import com.englishunlocked.identity.domain.InvalidCredentialsException
import com.englishunlocked.identity.domain.Password
import com.englishunlocked.identity.domain.PasswordHash
import org.springframework.stereotype.Service
import java.time.Clock

/**
 * Không mở transaction: các truy vấn chỉ đọc, và hash Argon2id không được giữ kết nối DB.
 * Mọi nhánh thất bại đều chạy ít nhất một lần so khớp hash để thời gian phản hồi không lộ email.
 */
@Service
class LoginService(
    private val users: UserRepository,
    private val registrations: PendingRegistrationRepository,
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
        val address = runCatching { Email.of(email) }.getOrNull()
        val user = address?.let(users::findByEmail)

        if (user != null && user.emailVerified) {
            val hash = user.passwordHash
            val matches = passwordHasher.matches(candidate, hash ?: dummyHash) && hash != null
            if (matches && user.status == AccountStatus.ACTIVE) return sessions.issue(user.id, clock.instant())
            throw InvalidCredentialsException()
        }

        val open = address?.let { registrations.findLatestOpen(it, PENDING_LOOKUP_LIMIT) }.orEmpty()
        if (open.isEmpty()) {
            passwordHasher.matches(candidate, dummyHash)
            throw InvalidCredentialsException()
        }
        val matching = open.firstOrNull { r -> r.passwordHash?.let { passwordHasher.matches(candidate, it) } == true }
        throw matching?.let { EmailNotVerifiedException(it.id) } ?: InvalidCredentialsException()
    }

    companion object {
        const val PENDING_LOOKUP_LIMIT = 3
    }
}
