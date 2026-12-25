package com.englishunlocked.outbox

import com.englishunlocked.EnglishUnlockedApplication
import com.englishunlocked.auth.AuthTestConfig
import com.englishunlocked.platform.outbox.EnqueueEvent
import com.englishunlocked.platform.outbox.OutboxEvent
import io.kotest.matchers.shouldBe
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Import
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue

@SpringBootTest(classes = [EnglishUnlockedApplication::class])
@ActiveProfiles("test")
@Import(AuthTestConfig::class, RecordingHandler::class)
class TransactionalOutboxIT(
    @Autowired private val publisher: ApplicationEventPublisher,
    @Autowired private val db: JdbcTemplate,
    @Autowired private val tx: TransactionTemplate,
    @Autowired private val handler: RecordingHandler,
) {
    private val event = OutboxEvent(UUID.randomUUID(), "Fixture", UUID.randomUUID(), "FixtureSaved", "{}")

    private fun count() =
        db.queryForObject("select count(*) from infra.outbox_event where id = ?", Long::class.java, event.id)

    @Test
    fun commitPersistsEvent() {
        tx.executeWithoutResult { publisher.publishEvent(EnqueueEvent(event)) }
        count() shouldBe 1L
    }

    @Test
    fun rollbackDiscardsPendingEvent() {
        tx.executeWithoutResult {
            publisher.publishEvent(EnqueueEvent(event))
            count() shouldBe 1L
            it.setRollbackOnly()
        }
        count() shouldBe 0L
        handler.received.contains(event) shouldBe false
    }

    @Test
    fun pollerDeliversCommittedEvent() {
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
        await().atMost(Duration.ofSeconds(20)).untilAsserted {
            handler.received.contains(event) shouldBe true
            db.queryForObject(
                "select published_at is not null from infra.outbox_event where id = ?",
                Boolean::class.java,
                event.id,
            ) shouldBe true
        }
    }
}

class RecordingHandler {
    val received = ConcurrentLinkedQueue<OutboxEvent>()

    @EventListener
    fun record(event: OutboxEvent) {
        received.add(event)
    }
}
