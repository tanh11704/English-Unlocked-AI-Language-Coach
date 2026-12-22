package com.englishunlocked.identity.application

import com.englishunlocked.identity.domain.Email
import java.time.Instant

/** Khóa theo email trong transaction hiện tại, để kiểm tra giới hạn và xác thực không bị đua. */
fun interface EmailLock {
    fun lock(email: Email)

    companion object {
        /** Dùng khi không có DB (unit test service). */
        val NONE = EmailLock { }
    }
}

interface EmailSendLog : EmailLock {
    fun sentSince(
        email: Email,
        since: Instant,
    ): List<Instant>

    fun record(
        email: Email,
        kind: String,
        at: Instant,
    )

    companion object {
        const val KIND_CODE = "VERIFICATION_CODE"
        const val KIND_ALREADY_REGISTERED = "ALREADY_REGISTERED"
    }
}
