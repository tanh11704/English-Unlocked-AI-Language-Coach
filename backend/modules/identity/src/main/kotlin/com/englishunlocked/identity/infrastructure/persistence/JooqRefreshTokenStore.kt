package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.application.NewRefreshToken
import com.englishunlocked.identity.application.RefreshTokenStore
import com.englishunlocked.identity.infrastructure.jooq.Tables.REFRESH_TOKEN
import org.jooq.DSLContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Repository

/** AC1 chỉ chèn phiên mới; xoay vòng/thu hồi nguyên tử thuộc AC3. */
@Repository
class JooqRefreshTokenStore
    @Autowired
    constructor(
        private val dsl: JooqDsl,
    ) : RefreshTokenStore {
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
    }
