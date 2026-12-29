package com.englishunlocked.srs.api

import java.time.Instant
import java.util.UUID

/** Khởi tạo một lần trong transaction tạo thẻ của bên gọi. */
interface CardStateInitializer {
    fun initialize(
        ownerId: UUID,
        cardIds: List<UUID>,
        createdAt: Instant,
    )
}
