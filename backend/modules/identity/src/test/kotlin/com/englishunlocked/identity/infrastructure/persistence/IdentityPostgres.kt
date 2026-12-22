package com.englishunlocked.identity.infrastructure.persistence

import org.flywaydb.core.Flyway
import org.jooq.DSLContext
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.postgresql.ds.PGSimpleDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

/** Một container dùng chung cho repository IT của identity, chạy đúng migration của app. */
object IdentityPostgres {
    private val container: PostgreSQLContainer by lazy {
        PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
            .also { it.start() }
    }

    val dataSource by lazy {
        PGSimpleDataSource()
            .apply {
                setURL(container.jdbcUrl)
                user = container.username
                password = container.password
            }.also {
                Flyway
                    .configure()
                    .dataSource(it)
                    .locations(System.getProperty("identity.flyway.locations"))
                    .load()
                    .migrate()
            }
    }

    val dsl: DSLContext by lazy { DSL.using(dataSource, SQLDialect.POSTGRES) }

    fun reset() {
        dsl.execute(
            "truncate identity.refresh_token, identity.external_identity, identity.email_send_log, " +
                "identity.pending_registration, identity.app_user cascade",
        )
    }
}
