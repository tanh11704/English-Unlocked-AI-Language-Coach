package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationId
import java.time.Instant

interface PendingRegistrationRepository {
    fun save(registration: PendingRegistration)

    fun findById(id: RegistrationId): PendingRegistration?

    /** UPDATE nguyên tử: tăng lượt sai khi còn < 5. Trả số lượt sai mới, hoặc null nếu đã hết lượt. */
    fun recordFailedAttempt(id: RegistrationId): Int?

    /** Thay mã, đặt lại lượt và hạn, giữ nguyên id. */
    fun reissue(
        id: RegistrationId,
        codeHash: CodeHash,
        expiresAt: Instant,
    )

    /** Đánh dấu đã dùng nếu chưa dùng và chưa hủy. Trả false nếu thua cuộc đua. */
    fun markConsumed(
        id: RegistrationId,
        now: Instant,
    ): Boolean

    /** Hủy hẳn mọi lần đăng ký mở khác của email. */
    fun invalidateOthers(
        email: Email,
        except: RegistrationId,
        now: Instant,
    ): Int

    /** Hủy hẳn mọi lần đăng ký mở của email (dùng khi email đã được xác thực qua đường khác). */
    fun invalidateOpen(
        email: Email,
        now: Instant,
    ): Int
}
