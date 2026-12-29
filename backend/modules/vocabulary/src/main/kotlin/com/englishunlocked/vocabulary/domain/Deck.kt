package com.englishunlocked.vocabulary.domain

import com.englishunlocked.platform.error.InvalidRequestException
import java.time.Instant
import java.util.UUID

@JvmInline
value class OwnerId(
    val value: UUID,
)

@JvmInline
value class DeckId(
    val value: UUID,
) {
    companion object {
        fun new(now: Instant): DeckId = DeckId(VocabularyIds.new(now))
    }
}

data class DeckDetails(
    val name: String,
    val description: String?,
) {
    init {
        if (name.isBlank()) throw InvalidRequestException()
    }
}

data class Deck(
    val id: DeckId,
    val details: DeckDetails,
)

internal object VocabularyIds {
    private const val TIME_SHIFT = 16
    private const val VERSION_7 = 0x7000L
    private const val RANDOM_BITS = 0x0FFFL

    fun new(now: Instant): UUID {
        val random = UUID.randomUUID()
        val high = (now.toEpochMilli() shl TIME_SHIFT) or VERSION_7 or (random.mostSignificantBits and RANDOM_BITS)
        return UUID(high, random.leastSignificantBits)
    }
}
