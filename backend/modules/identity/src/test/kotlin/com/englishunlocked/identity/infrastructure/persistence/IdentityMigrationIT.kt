package com.englishunlocked.identity.infrastructure.persistence

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import org.jooq.exception.DataAccessException
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.util.UUID

/** AC1-persist: schema theo DATABASE DESIGN §2.1 (EUALC-24). */
class IdentityMigrationIT {
    private val dsl get() = IdentityPostgres.dsl

    @BeforeEach
    fun clean() = IdentityPostgres.reset()

    private fun columns(table: String): Set<String> =
        dsl
            .fetch(
                "select column_name || ':' || udt_name || ':' || is_nullable c from information_schema.columns " +
                    "where table_schema = 'identity' and table_name = ?",
                table,
            ).map { it.get("c", String::class.java) }
            .toSet()

    @Test
    fun `should name new migrations with a timestamp`() {
        val dir = File(System.getProperty("identity.flyway.locations").removePrefix("filesystem:"))
        requireNotNull(dir.listFiles()) { "Không đọc được thư mục migration" }
            .map { it.name }
            .filter { it != "V1__baseline.sql" }
            .also { it.isNotEmpty() shouldBe true }
            .forEach { it shouldMatch Regex("^V\\d{12}__[a-z0-9_]+\\.sql$") }
    }

    @Test
    fun `should add nullable password hash to app_user`() {
        columns("app_user") shouldContainAll setOf("password_hash:text:YES")
    }

    @Test
    fun `should create pending_registration with decoy flag and attempt counter`() {
        columns("pending_registration") shouldContainAll
            setOf(
                "id:uuid:NO",
                "email:citext:NO",
                "display_name:text:NO",
                "password_hash:text:YES",
                "code_hash:text:NO",
                "failed_attempts:int2:NO",
                "is_decoy:bool:NO",
                "expires_at:timestamptz:NO",
                "consumed_at:timestamptz:YES",
                "invalidated_at:timestamptz:YES",
                "created_at:timestamptz:NO",
            )
    }

    @Test
    fun `should require password unless decoy and cap attempts at 5`() {
        val insert =
            "insert into identity.pending_registration " +
                "(id, email, display_name, password_hash, code_hash, failed_attempts, is_decoy, expires_at) " +
                "values (?, 'a@example.com', 'A', ?, 'h', ?, ?, now())"
        shouldThrow<DataAccessException> { dsl.execute(insert, UUID.randomUUID(), null, 0, false) }
        shouldThrow<DataAccessException> { dsl.execute(insert, UUID.randomUUID(), "p", 6, false) }
        dsl.execute(insert, UUID.randomUUID(), null, 0, true) shouldBe 1
    }

    @Test
    fun `should create email_send_log external_identity and refresh_token`() {
        columns("email_send_log") shouldContainAll setOf("email:citext:NO", "kind:text:NO", "sent_at:timestamptz:NO")
        columns("external_identity") shouldContainAll
            setOf("user_id:uuid:NO", "provider:text:NO", "subject:text:NO")
        columns("refresh_token") shouldContainAll
            setOf(
                "user_id:uuid:NO",
                "family_id:uuid:NO",
                "token_hash:bpchar:NO",
                "issued_at:timestamptz:NO",
                "expires_at:timestamptz:NO",
                "rotated_at:timestamptz:YES",
                "replaced_by:uuid:YES",
                "revoked_at:timestamptz:YES",
                "revoke_reason:text:YES",
            )
    }
}
