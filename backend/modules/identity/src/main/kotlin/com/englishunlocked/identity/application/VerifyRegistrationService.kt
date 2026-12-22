package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.CodeAssessment
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.domain.RegistrationNotFoundException
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.VerificationCode
import com.englishunlocked.identity.domain.VerificationCodeExhaustedException
import com.englishunlocked.identity.domain.VerificationCodeExpiredException
import com.englishunlocked.identity.domain.VerificationCodeInvalidException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

/**
 * Xác thực cần registrationId + mã. Lần đăng ký đã đóng (decoy, đã dùng, đã hủy) luôn bị tính như mã sai.
 * Chỉ tạo app_user mới hoặc hoàn tất tài khoản chưa xác thực; không ghi đè tài khoản đã xác thực.
 */
@Service
class VerifyRegistrationService(
    private val users: UserRepository,
    private val registrations: PendingRegistrationRepository,
    private val codeHasher: VerificationCodeHasher,
    private val sessions: SessionIssuer,
    private val clock: Clock,
    private val emailLock: EmailLock,
) : VerifyRegistrationUseCase {
    private val log = LoggerFactory.getLogger(javaClass)

    // Lượt sai phải được lưu dù request trả lỗi.
    @Transactional(noRollbackFor = [VerificationCodeInvalidException::class, VerificationCodeExhaustedException::class])
    override fun verify(
        id: RegistrationId,
        code: String,
    ): TokenPair {
        val registration = registrations.findById(id) ?: throw RegistrationNotFoundException(id)
        val now = clock.instant()
        val parsed = VerificationCode.parse(code)
        val matches = parsed != null && codeHasher.matches(id, parsed, registration.codeHash)
        return when (registration.assess(matches, now)) {
            CodeAssessment.Expired -> throw VerificationCodeExpiredException()
            CodeAssessment.Exhausted -> throw VerificationCodeExhaustedException()
            CodeAssessment.Rejected -> rejectAttempt(id)
            CodeAssessment.Accepted -> accept(registration, now)
        }
    }

    private fun accept(
        registration: PendingRegistration,
        now: Instant,
    ): TokenPair {
        emailLock.lock(registration.email)
        val existing = users.findByEmail(registration.email)
        if (existing?.emailVerified == true) {
            // Email đã xác thực qua đường khác: lần đăng ký này bị hủy hẳn, trả lời như lần đăng ký đã hủy.
            registrations.invalidateOpen(registration.email, now)
            rejectAttempt(registration.id)
        }
        if (!registrations.markConsumed(registration.id, now)) rejectAttempt(registration.id)

        // Từ đây mọi lỗi phải rollback cả consumed_at: không dùng ngoại lệ thuộc noRollbackFor.
        val user =
            if (existing == null) {
                UserAccount.fromRegistration(registration, now).also(users::save)
            } else {
                existing.completeWith(registration).also {
                    if (!users.completeUnverified(it)) {
                        val error = IllegalStateException("Tài khoản đã đổi trạng thái trong lúc xác thực")
                        // Chỉ registrationId và loại lỗi; không ghi email.
                        log.error(
                            "Hoàn tất tài khoản thất bại cho lần đăng ký {}: {}",
                            registration.id.value,
                            error.javaClass.name,
                        )
                        throw error
                    }
                }
            }
        registrations.invalidateOthers(registration.email, registration.id, now)
        return sessions.issue(user.id, now)
    }

    private fun rejectAttempt(id: RegistrationId): Nothing {
        // null: đã hết lượt từ trước (UPDATE nguyên tử không còn khớp)
        val failed = registrations.recordFailedAttempt(id) ?: PendingRegistration.MAX_ATTEMPTS
        throw if (failed >= PendingRegistration.MAX_ATTEMPTS) {
            VerificationCodeExhaustedException()
        } else {
            VerificationCodeInvalidException(PendingRegistration.MAX_ATTEMPTS - failed)
        }
    }
}
