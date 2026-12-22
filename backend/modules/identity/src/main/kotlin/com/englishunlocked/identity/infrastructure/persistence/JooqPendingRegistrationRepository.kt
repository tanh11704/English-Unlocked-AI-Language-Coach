package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.application.PendingRegistrationRepository
import com.englishunlocked.identity.domain.CodeHash
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.PasswordHash
import com.englishunlocked.identity.domain.PendingRegistration
import com.englishunlocked.identity.domain.RegistrationId
import com.englishunlocked.identity.infrastructure.jooq.Tables.PENDING_REGISTRATION
import com.englishunlocked.identity.infrastructure.jooq.tables.records.PendingRegistrationRecord
import org.jooq.DSLContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Repository
import java.time.Instant

/** Mọi thay đổi trạng thái là một UPDATE … WHERE … nguyên tử (thiết kế B, C). */
@Repository
class JooqPendingRegistrationRepository
    @Autowired
    constructor(
        private val dsl: JooqDsl,
    ) : PendingRegistrationRepository {
        constructor(dsl: DSLContext) : this(JooqDsl { dsl })

        private val t = PENDING_REGISTRATION

        override fun save(registration: PendingRegistration) {
            dsl
                .get()
                .insertInto(t)
                .set(t.ID, registration.id.value)
                .set(t.EMAIL, registration.email.value)
                .set(t.DISPLAY_NAME, registration.displayName)
                .set(t.PASSWORD_HASH, registration.passwordHash?.value)
                .set(t.CODE_HASH, registration.codeHash.value)
                .set(t.FAILED_ATTEMPTS, registration.failedAttempts.toShort())
                .set(t.IS_DECOY, registration.decoy)
                .set(t.EXPIRES_AT, registration.expiresAt.toUtc())
                .set(t.CONSUMED_AT, registration.consumedAt?.toUtc())
                .set(t.INVALIDATED_AT, registration.invalidatedAt?.toUtc())
                .set(t.CREATED_AT, registration.createdAt.toUtc())
                .execute()
        }

        override fun findById(id: RegistrationId): PendingRegistration? =
            dsl
                .get()
                .selectFrom(t)
                .where(t.ID.eq(id.value))
                .fetchOne()
                ?.toDomain()

        override fun recordFailedAttempt(id: RegistrationId): Int? =
            dsl
                .get()
                .update(t)
                .set(t.FAILED_ATTEMPTS, t.FAILED_ATTEMPTS.plus(1.toShort()))
                .where(t.ID.eq(id.value))
                .and(t.FAILED_ATTEMPTS.lt(PendingRegistration.MAX_ATTEMPTS.toShort()))
                .returning(t.FAILED_ATTEMPTS)
                .fetchOne()
                ?.get(t.FAILED_ATTEMPTS)
                ?.toInt()

        override fun reissue(
            id: RegistrationId,
            codeHash: CodeHash,
            expiresAt: Instant,
        ) {
            dsl
                .get()
                .update(t)
                .set(t.CODE_HASH, codeHash.value)
                .set(t.FAILED_ATTEMPTS, 0.toShort())
                .set(t.EXPIRES_AT, expiresAt.toUtc())
                .where(t.ID.eq(id.value))
                .execute()
        }

        override fun markConsumed(
            id: RegistrationId,
            now: Instant,
        ): Boolean =
            dsl
                .get()
                .update(t)
                .set(t.CONSUMED_AT, now.toUtc())
                .where(t.ID.eq(id.value))
                .and(t.CONSUMED_AT.isNull)
                .and(t.INVALIDATED_AT.isNull)
                .and(t.IS_DECOY.isFalse)
                .execute() == 1

        override fun invalidateOthers(
            email: Email,
            except: RegistrationId,
            now: Instant,
        ): Int =
            dsl
                .get()
                .update(t)
                .set(t.INVALIDATED_AT, now.toUtc())
                .where(t.EMAIL.eq(email.value))
                .and(t.ID.ne(except.value))
                .and(t.CONSUMED_AT.isNull)
                .and(t.INVALIDATED_AT.isNull)
                .execute()

        override fun findLatestOpen(
            email: Email,
            limit: Int,
        ): List<PendingRegistration> =
            dsl
                .get()
                .selectFrom(t)
                .where(t.EMAIL.eq(email.value))
                .and(t.CONSUMED_AT.isNull)
                .and(t.INVALIDATED_AT.isNull)
                .and(t.IS_DECOY.isFalse)
                .orderBy(t.CREATED_AT.desc(), t.ID.desc())
                .limit(limit)
                .fetch { it.toDomain() }

        private fun PendingRegistrationRecord.toDomain() =
            PendingRegistration(
                id = RegistrationId(id),
                email = Email.of(email),
                displayName = displayName,
                passwordHash = passwordHash?.let(::PasswordHash),
                codeHash = CodeHash(codeHash),
                failedAttempts = failedAttempts.toInt(),
                expiresAt = expiresAt.toInstant(),
                createdAt = createdAt.toInstant(),
                consumedAt = consumedAt?.toInstant(),
                invalidatedAt = invalidatedAt?.toInstant(),
                decoy = isDecoy,
            )
    }
