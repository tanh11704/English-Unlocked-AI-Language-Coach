package com.englishunlocked.srs.infrastructure

import com.englishunlocked.srs.application.NewStateStore
import com.englishunlocked.srs.infrastructure.jooq.Tables.CARD_STATE
import org.jooq.DSLContext
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

@Repository
class JooqNewStateStore(
    private val contexts: ObjectProvider<DSLContext>,
) : NewStateStore {
    override fun insert(
        ownerId: UUID,
        cardIds: List<UUID>,
        createdAt: Instant,
    ) {
        val db = contexts.getObject()
        val time = createdAt.atOffset(ZoneOffset.UTC)
        val rows =
            cardIds.map { id ->
                db.newRecord(CARD_STATE).apply {
                    cardId = id
                    userId = ownerId
                    due = time
                    schedulerVersion = "FSRS-5@default"
                    this.createdAt = time
                    updatedAt = time
                }
            }
        db.batchInsert(rows).execute()
    }
}
