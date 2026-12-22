package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.application.EmailSendLog
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.infrastructure.jooq.Tables.EMAIL_SEND_LOG
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

/** Giới hạn thư theo email; [lock] dùng advisory lock theo transaction để kiểm tra rồi ghi không bị đua. */
@Repository
class JooqEmailSendLog
    @Autowired
    constructor(
        private val dsl: JooqDsl,
    ) : EmailSendLog {
        constructor(dsl: DSLContext) : this(JooqDsl { dsl })

        override fun lock(email: Email) {
            dsl
                .get()
                .select(
                    DSL.function(
                        "pg_advisory_xact_lock",
                        Any::class.java,
                        DSL.function(
                            "hashtextextended",
                            Long::class.java,
                            DSL.lower(DSL.`val`(email.value)),
                            DSL.inline(0L),
                        ),
                    ),
                ).fetch()
        }

        override fun sentSince(
            email: Email,
            since: Instant,
        ): List<Instant> =
            dsl
                .get()
                .select(EMAIL_SEND_LOG.SENT_AT)
                .from(EMAIL_SEND_LOG)
                .where(EMAIL_SEND_LOG.EMAIL.eq(email.value))
                .and(EMAIL_SEND_LOG.SENT_AT.ge(since.toUtc()))
                .orderBy(EMAIL_SEND_LOG.SENT_AT.asc())
                .fetch { it.value1().toInstant() }

        override fun record(
            email: Email,
            kind: String,
            at: Instant,
        ) {
            dsl
                .get()
                .insertInto(EMAIL_SEND_LOG)
                .set(EMAIL_SEND_LOG.ID, UUID.randomUUID())
                .set(EMAIL_SEND_LOG.EMAIL, email.value)
                .set(EMAIL_SEND_LOG.KIND, kind)
                .set(EMAIL_SEND_LOG.SENT_AT, at.toUtc())
                .execute()
        }
    }
