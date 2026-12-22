package com.englishunlocked.identity.infrastructure.persistence

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

internal fun Instant.toUtc(): OffsetDateTime = atOffset(ZoneOffset.UTC)
