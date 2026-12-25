package com.englishunlocked.platform.outbox

import java.util.UUID

data class OutboxEvent(
    val id: UUID,
    val aggregateType: String,
    val aggregateId: UUID,
    val eventType: String,
    val payload: String,
)

/** Publish inside the producer transaction. */
data class EnqueueEvent(
    val event: OutboxEvent,
)
