package com.englishunlocked.srs.application

import com.englishunlocked.srs.api.CardStateInitializer
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

interface NewStateStore {
    fun insert(
        ownerId: UUID,
        cardIds: List<UUID>,
        createdAt: Instant,
    )
}

@Service
class InitializeCardStates(
    private val store: NewStateStore,
) : CardStateInitializer {
    @Transactional(propagation = Propagation.MANDATORY)
    override fun initialize(
        ownerId: UUID,
        cardIds: List<UUID>,
        createdAt: Instant,
    ) {
        store.insert(ownerId, cardIds, createdAt)
    }
}
