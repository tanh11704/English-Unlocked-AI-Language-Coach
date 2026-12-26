package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.application.NewRefreshToken
import com.englishunlocked.identity.application.RefreshTokenStore
import com.englishunlocked.identity.application.SessionRotation
import com.englishunlocked.identity.application.StoredRefreshToken
import com.englishunlocked.identity.domain.UserId
import com.englishunlocked.identity.infrastructure.jooq.Tables.APP_USER
import com.englishunlocked.identity.infrastructure.jooq.Tables.REFRESH_TOKEN
import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Repository
class JooqRefreshTokenStore
    @Autowired
    constructor(
        private val dsl: JooqDsl,
    ) : RefreshTokenStore,
        SessionRotation {
        constructor(dsl: DSLContext) : this(JooqDsl { dsl })

        override fun insert(token: NewRefreshToken) {
            dsl
                .get()
                .insertInto(REFRESH_TOKEN)
                .set(REFRESH_TOKEN.ID, token.id)
                .set(REFRESH_TOKEN.USER_ID, token.userId.value)
                .set(REFRESH_TOKEN.FAMILY_ID, token.familyId)
                .set(REFRESH_TOKEN.TOKEN_HASH, token.tokenHash)
                .set(REFRESH_TOKEN.ISSUED_AT, token.issuedAt.toUtc())
                .set(REFRESH_TOKEN.EXPIRES_AT, token.expiresAt.toUtc())
                .execute()
        }

        // Khóa tài khoản trước rồi đọc lại token ở statement mới để thấy lần xoay vừa commit.
        override fun lockActiveSession(tokenHash: String): StoredRefreshToken? {
            val db = dsl.get()
            val user =
                lockOwner(tokenHash, APP_USER.STATUS.eq("ACTIVE").and(APP_USER.EMAIL_VERIFIED.isTrue)) ?: return null
            return db
                .selectFrom(REFRESH_TOKEN)
                .where(REFRESH_TOKEN.TOKEN_HASH.eq(tokenHash))
                .and(REFRESH_TOKEN.USER_ID.eq(user))
                .and(REFRESH_TOKEN.REVOKED_AT.isNull)
                .fetchOne { row ->
                    StoredRefreshToken(
                        row.id,
                        UserId(user),
                        row.familyId,
                        row.expiresAt.toInstant(),
                        row.rotatedAt?.toInstant(),
                    )
                }
        }

        override fun markRotated(
            id: UUID,
            successor: UUID,
            now: Instant,
        ) {
            val updated =
                dsl
                    .get()
                    .update(REFRESH_TOKEN)
                    .set(REFRESH_TOKEN.ROTATED_AT, now.toUtc())
                    .set(REFRESH_TOKEN.REPLACED_BY, successor)
                    .where(REFRESH_TOKEN.ID.eq(id))
                    .and(REFRESH_TOKEN.ROTATED_AT.isNull)
                    .and(REFRESH_TOKEN.REVOKED_AT.isNull)
                    .and(REFRESH_TOKEN.EXPIRES_AT.gt(now.toUtc()))
                    .execute()
            check(updated == 1)
        }

        override fun revokeReusedFamily(
            familyId: UUID,
            now: Instant,
        ) {
            revoke(REFRESH_TOKEN.FAMILY_ID.eq(familyId), "REUSE", now)
        }

        override fun logout(
            tokenHash: String,
            now: Instant,
        ) {
            val db = dsl.get()
            val user = lockOwner(tokenHash) ?: return
            val family =
                db
                    .select(REFRESH_TOKEN.FAMILY_ID)
                    .from(REFRESH_TOKEN)
                    .where(REFRESH_TOKEN.TOKEN_HASH.eq(tokenHash))
            revoke(REFRESH_TOKEN.USER_ID.eq(user).and(REFRESH_TOKEN.FAMILY_ID.eq(family)), "LOGOUT", now)
        }

        override fun logoutAll(
            userId: UserId,
            now: Instant,
        ) {
            dsl
                .get()
                .select(APP_USER.ID)
                .from(APP_USER)
                .where(APP_USER.ID.eq(userId.value))
                .forUpdate()
                .fetchOne() ?: return
            revoke(REFRESH_TOKEN.USER_ID.eq(userId.value), "LOGOUT_ALL", now)
        }

        private fun lockOwner(
            tokenHash: String,
            eligibility: Condition = DSL.noCondition(),
        ): UUID? {
            val db = dsl.get()
            val owner =
                db
                    .select(REFRESH_TOKEN.USER_ID)
                    .from(REFRESH_TOKEN)
                    .where(REFRESH_TOKEN.TOKEN_HASH.eq(tokenHash))
            return db
                .select(APP_USER.ID)
                .from(APP_USER)
                .where(APP_USER.ID.eq(owner))
                .and(eligibility)
                .forUpdate()
                .fetchOne(APP_USER.ID)
        }

        private fun revoke(
            scope: Condition,
            reason: String,
            now: Instant,
        ) {
            dsl
                .get()
                .update(REFRESH_TOKEN)
                .set(REFRESH_TOKEN.REVOKED_AT, now.toUtc())
                .set(REFRESH_TOKEN.REVOKE_REASON, reason)
                .where(scope)
                .and(REFRESH_TOKEN.REVOKED_AT.isNull)
                .execute()
        }
    }
