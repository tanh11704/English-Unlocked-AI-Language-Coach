package com.englishunlocked.platform.logging

import ch.qos.logback.classic.spi.ILoggingEvent
import com.englishunlocked.platform.privacy.PiiMasker
import org.springframework.boot.logging.structured.StructuredLogFormatter
import tools.jackson.databind.json.JsonMapper

class SafeJsonFormatter : StructuredLogFormatter<ILoggingEvent> {
    private val mapper = JsonMapper.builder().build()

    override fun format(event: ILoggingEvent): String {
        // Only forward correlation IDs. Other MDC values and exception messages can contain user data.
        val fields =
            linkedMapOf(
                "@timestamp" to event.instant.toString(),
                "level" to event.level.toString(),
                "logger" to event.loggerName,
                "message" to PiiMasker.mask(event.formattedMessage),
            )
        event.mdcPropertyMap["traceId"]?.let { fields["traceId"] = it }
        event.mdcPropertyMap["spanId"]?.let { fields["spanId"] = it }
        event.throwableProxy?.let { fields["exception"] = it.className }
        return mapper.writeValueAsString(fields) + "\n"
    }
}
