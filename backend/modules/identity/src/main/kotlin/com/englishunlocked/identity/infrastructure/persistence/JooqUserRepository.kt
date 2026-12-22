package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.application.UserRepository
import com.englishunlocked.identity.domain.AccountStatus
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.PasswordHash
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.infrastructure.jooq.Tables.APP_USER
import com.englishunlocked.identity.infrastructure.jooq.tables.records.AppUserRecord
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Repository

@Repository
class JooqUserRepository
    @Autowired
    constructor(
        private val dsl: JooqDsl,
    ) : UserRepository {
        constructor(dsl: DSLContext) : this(JooqDsl { dsl })

        override fun findById(id: UserId): UserAccount? =
            dsl
                .get()
                .selectFrom(APP_USER)
                .where(APP_USER.ID.eq(id.value))
                .fetchOne()
                ?.toDomain()

        override fun findByEmail(email: Email): UserAccount? =
            dsl
                .get()
                .selectFrom(APP_USER)
                .where(APP_USER.EMAIL.eq(email.value))
                .fetchOne()
                ?.toDomain()

        override fun existsByEmail(email: Email): Boolean =
            dsl.get().fetchExists(APP_USER, APP_USER.EMAIL.eq(email.value))

        override fun save(user: UserAccount) {
            dsl
                .get()
                .insertInto(APP_USER)
                .set(APP_USER.ID, user.id.value)
                .set(APP_USER.EMAIL, user.email.value)
                .set(APP_USER.EMAIL_VERIFIED, user.emailVerified)
                .set(APP_USER.DISPLAY_NAME, user.displayName)
                .set(APP_USER.STATUS, user.status.name)
                .set(APP_USER.PASSWORD_HASH, user.passwordHash?.value)
                .set(APP_USER.CREATED_AT, user.createdAt.toUtc())
                .set(APP_USER.UPDATED_AT, user.createdAt.toUtc())
                .execute()
        }

        override fun completeUnverified(user: UserAccount): Boolean =
            dsl
                .get()
                .update(APP_USER)
                .set(APP_USER.EMAIL_VERIFIED, user.emailVerified)
                .set(APP_USER.DISPLAY_NAME, user.displayName)
                .set(APP_USER.PASSWORD_HASH, user.passwordHash?.value)
                .set(APP_USER.UPDATED_AT, DSL.currentOffsetDateTime())
                .where(APP_USER.ID.eq(user.id.value))
                .and(APP_USER.EMAIL_VERIFIED.isFalse)
                .execute() == 1

        private fun AppUserRecord.toDomain() =
            UserAccount(
                id = UserId(id),
                email = Email.of(email),
                displayName = displayName,
                createdAt = createdAt.toInstant(),
                emailVerified = emailVerified,
                passwordHash = passwordHash?.let(::PasswordHash),
                status = AccountStatus.valueOf(status),
            )
    }
