package com.englishunlocked.identity.domain

import java.util.UUID

@JvmInline
value class UserId(
    val value: UUID,
) {
    companion object {
        // Tạm dùng UUID v4; đổi sang UUIDv7 ở EUALC-15
        fun new(): UserId = UserId(UUID.randomUUID())
    }
}
