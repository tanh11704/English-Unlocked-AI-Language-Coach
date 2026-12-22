package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.Password
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationMail
import com.englishunlocked.identity.domain.SendDecision
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionOperations
import java.time.Clock

/**
 * Đăng ký luôn trả cùng dạng kết quả cho email mới, email chưa xác thực và email đã có tài khoản.
 * Hash Argon2id chạy trước khi mở transaction để không giữ kết nối DB trong lúc hash.
 */
@Service
// Cần đủ 8 port và TransactionOperations; gộp port chỉ để giảm số tham số sẽ che phụ thuộc.
@Suppress("LongParameterList")
class RegisterWithPasswordService(
    private val users: UserRepository,
    private val registrations: PendingRegistrationRepository,
    private val sendLog: EmailSendLog,
    private val passwordHasher: PasswordHasher,
    private val codeHasher: VerificationCodeHasher,
    private val codes: VerificationCodeGenerator,
    private val outbox: RegistrationMailOutbox,
    private val clock: Clock,
    private val tx: TransactionOperations = TransactionOperations.withoutTransaction(),
) : RegisterWithPasswordUseCase {
    override fun register(command: RegisterWithPasswordCommand): RegistrationStarted {
        val password = Password.of(command.password)
        val email = Email.of(command.email)
        val passwordHash = passwordHasher.hash(password)
        val code = codes.next()
        return checkNotNull(
            tx.execute {
                sendLog.lock(email)
                val now = clock.instant()
                val hasAccount = users.findByEmail(email)?.emailVerified == true
                val registration =
                    if (hasAccount) {
                        PendingRegistration.decoy(email, command.displayName, now) { codeHasher.hash(it, code) }
                    } else {
                        PendingRegistration.start(
                            email,
                            command.displayName,
                            passwordHash,
                            now,
                        ) { codeHasher.hash(it, code) }
                    }
                registrations.save(registration)
                if (sendLog.decide(email, now) is SendDecision.Allowed) {
                    val mail =
                        if (hasAccount) {
                            RegistrationMail.AlreadyRegistered(email, command.locale)
                        } else {
                            RegistrationMail.Code(email, command.locale, code)
                        }
                    sendLog.send(registration.id, mail, outbox, now)
                }
                RegistrationStarted(registration.id, sendLog.decide(email, now).retryAfter)
            },
        )
    }
}
