package com.englishunlocked.platform.outbox

interface OutboxHandler {
    val handlerId: String
    val eventType: String

    fun handle(event: OutboxEvent)
}
