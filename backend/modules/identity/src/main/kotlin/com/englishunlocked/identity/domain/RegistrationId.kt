package com.englishunlocked.identity.domain

import java.security.SecureRandom
import java.time.Instant
import java.util.UUID

@JvmInline
value class RegistrationId(
    val value: UUID,
) {
    companion object {
        private val random = SecureRandom()
        private const val TIMESTAMP_SHIFT = 16
        private const val VERSION_7 = 0x7000L
        private const val RAND_A_MASK = 0x0FFFL
        private const val VARIANT_MASK = 0x3FFF_FFFF_FFFF_FFFFL
        private const val VARIANT_RFC_4122 = Long.MIN_VALUE // bit 10xx…

        /** UUIDv7 theo thời điểm [now]; id thật và decoy sinh cùng cách. */
        fun new(now: Instant): RegistrationId {
            val msb = (now.toEpochMilli() shl TIMESTAMP_SHIFT) or VERSION_7 or (random.nextLong() and RAND_A_MASK)
            val lsb = (random.nextLong() and VARIANT_MASK) or VARIANT_RFC_4122
            return RegistrationId(UUID(msb, lsb))
        }

        /** Chỉ dùng khi không có thời điểm (dữ liệu test). Domain dùng [new] với Clock. */
        fun new(): RegistrationId = new(Instant.EPOCH)
    }
}
