package com.englishunlocked.outbox

import com.englishunlocked.platform.outbox.OutboxEvent
import com.englishunlocked.platform.outbox.OutboxHandler
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

open class OutboxDispatcher(
    private val db: JdbcTemplate,
    handlers: List<OutboxHandler>,
) {
    private val byType = handlers.sortedBy { it.handlerId }.groupBy { it.eventType }

    init {
        byType.values.forEach { group ->
            require(group.all { it.handlerId.isNotBlank() } && group.distinctBy { it.handlerId }.size == group.size) {
                "Outbox handler IDs must be nonblank and unique per event type"
            }
        }
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = [Exception::class])
    open fun dispatch(event: OutboxEvent) {
        byType[event.eventType].orEmpty().forEach { handler ->
            val claimed =
                db.update(
                    """
                    insert into infra.processed_event(event_id, handler) values (?, ?)
                    on conflict (event_id, handler) do nothing
                    """.trimIndent(),
                    event.id,
                    handler.handlerId,
                )
            if (claimed == 1) handler.handle(event)
        }
    }
}
