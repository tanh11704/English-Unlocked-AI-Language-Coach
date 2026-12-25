package com.englishunlocked.outbox

import com.englishunlocked.EnglishUnlockedApplication
import com.englishunlocked.auth.AuthTestConfig
import com.englishunlocked.platform.outbox.OutboxEvent
import com.englishunlocked.platform.outbox.OutboxHandler
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@SpringBootTest(classes = [EnglishUnlockedApplication::class])
@ActiveProfiles("test")
@Import(AuthTestConfig::class, FirstHandler::class, SecondHandler::class)
class IdempotentHandlerIT(
    @Autowired private val db: JdbcTemplate,
    @Autowired private val tx: TransactionTemplate,
    @Autowired private val publisher: ApplicationEventPublisher,
    @Autowired private val first: FirstHandler,
    @Autowired private val second: SecondHandler,
) {
    private val event = OutboxEvent(UUID.randomUUID(), "Fixture", UUID.randomUUID(), "FixtureSaved", "{}")

    private fun publish() = tx.executeWithoutResult { publisher.publishEvent(event) }

    @Test
    fun recordsEachHandlerIndependently() {
        publish()
        db.queryForList(
            "select handler from infra.processed_event where event_id = ? order by handler",
            String::class.java,
            event.id,
        ) shouldBe listOf("first", "second")
    }

    @Test
    fun repeatedPublishRunsEachHandlerOnce() {
        publish()
        publish()
        assertHandledOnce()
    }

    @Test
    fun concurrentPublishRunsEachHandlerOnce() {
        val start = CyclicBarrier(2)
        Executors.newFixedThreadPool(2).use { pool ->
            val tasks =
                List(2) {
                    pool.submit(
                        Callable {
                            start.await(10, TimeUnit.SECONDS)
                            publish()
                        },
                    )
                }
            tasks.forEach { it.get(15, TimeUnit.SECONDS) }
        }
        assertHandledOnce()
    }

    private fun assertHandledOnce() {
        listOf(first, second).map { handler -> handler.calls.count { it == event.id } } shouldBe listOf(1, 1)
    }
}

abstract class CountingHandler(
    override val handlerId: String,
) : OutboxHandler {
    override val eventType = "FixtureSaved"
    val calls = ConcurrentLinkedQueue<UUID>()

    override fun handle(event: OutboxEvent) {
        calls.add(event.id)
    }
}

class FirstHandler : CountingHandler("first")

class SecondHandler : CountingHandler("second")
