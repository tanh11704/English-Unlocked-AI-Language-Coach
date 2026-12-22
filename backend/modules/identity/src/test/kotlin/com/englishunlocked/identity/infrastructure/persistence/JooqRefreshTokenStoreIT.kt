package com.englishunlocked.identity.infrastructure.persistence

import com.englishunlocked.identity.application.NewRefreshToken
import com.englishunlocked.identity.domain.Email
import com.englishunlocked.identity.domain.UserAccount
import com.englishunlocked.identity.domain.UserId
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

class JooqRefreshTokenStoreIT {
    private val t0 = Instant.parse("2026-12-22T02:00:00Z")

    @BeforeEach
    fun clean() = IdentityPostgres.reset()

    @Test
    fun `should insert a refresh token row holding only the hash`() {
        val user = UserAccount(UserId.new(), Email.of("an@example.com"), "An", t0, emailVerified = true)
        JooqUserRepository(IdentityPostgres.dsl).save(user)
        val token =
            NewRefreshToken(UUID.randomUUID(), user.id, UUID.randomUUID(), "a".repeat(64), t0, t0.plusSeconds(60))

        JooqRefreshTokenStore(IdentityPostgres.dsl).insert(token)

        requireNotNull(
            IdentityPostgres.dsl
                .fetchOne("select token_hash, family_id from identity.refresh_token where id = ?", token.id),
        ) { "Không tìm thấy refresh token" }
            .let { it.get(0, String::class.java) to it.get(1, UUID::class.java) } shouldBe
            ("a".repeat(64) to token.familyId)
    }
}
