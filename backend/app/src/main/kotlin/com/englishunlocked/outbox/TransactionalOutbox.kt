package com.englishunlocked.outbox

import com.englishunlocked.platform.outbox.EnqueueEvent
import com.englishunlocked.platform.outbox.OutboxEvent
import org.jobrunr.jobs.annotations.Recurring
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

open class TransactionalOutbox(
    private val db: JdbcTemplate,
    private val tx: TransactionTemplate,
    private val publisher: ApplicationEventPublisher,
) {
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    open fun enqueue(request: EnqueueEvent) {
        val event = request.event
        db.update(
            """
            insert into infra.outbox_event(id, aggregate_type, aggregate_id, event_type, payload)
            values (?, ?, ?, ?, ?::jsonb)
            """.trimIndent(),
            event.id,
            event.aggregateType,
            event.aggregateId,
            event.eventType,
            event.payload,
        )
    }

    @Recurring(id = "outbox-poll", interval = "PT5S")
    open fun poll() {
        repeat(BATCH_SIZE) {
            if (tx.execute { publishNext() } != true) return
        }
    }

    private fun publishNext(): Boolean {
        val event =
            db
                .query(
                    """
                    select id, aggregate_type, aggregate_id, event_type, payload
                    from infra.outbox_event where published_at is null
                    order by occurred_at, id limit 1 for update skip locked
                    """.trimIndent(),
                ) { row, _ ->
                    OutboxEvent(
                        row.getObject("id", UUID::class.java),
                        row.getString("aggregate_type"),
                        row.getObject("aggregate_id", UUID::class.java),
                        row.getString("event_type"),
                        row.getString("payload"),
                    )
                }.firstOrNull() ?: return false
        publisher.publishEvent(event)
        db.update("update infra.outbox_event set published_at = now() where id = ?", event.id)
        return true
    }

    private companion object {
        const val BATCH_SIZE = 50
    }
}
