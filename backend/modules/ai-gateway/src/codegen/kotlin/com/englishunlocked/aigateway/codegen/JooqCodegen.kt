package com.englishunlocked.aigateway.codegen

import org.flywaydb.core.Flyway
import org.jooq.codegen.GenerationTool
import org.jooq.meta.jaxb.Configuration
import org.jooq.meta.jaxb.Database
import org.jooq.meta.jaxb.Generate
import org.jooq.meta.jaxb.Generator
import org.jooq.meta.jaxb.Jdbc
import org.jooq.meta.jaxb.Target
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

/**
 * Sinh jOOQ từ schema thật: Postgres (Testcontainers) → Flyway migrate → GenerationTool (ADR-014).
 * args: <migration dir> <output dir>
 */
fun main(args: Array<String>) {
    require(args.size == 2) { "Cách dùng: JooqCodegen <migration dir> <output dir>" }
    val (migrations, output) = args
    val image = DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres")
    PostgreSQLContainer(image).use { db ->
        db.start()
        Flyway
            .configure()
            .dataSource(db.jdbcUrl, db.username, db.password)
            .locations("filesystem:$migrations")
            .load()
            .migrate()
        GenerationTool.generate(configuration(db, output))
    }
}

private fun configuration(
    db: PostgreSQLContainer,
    output: String,
): Configuration =
    Configuration()
        .withJdbc(
            Jdbc()
                .withDriver("org.postgresql.Driver")
                .withUrl(db.jdbcUrl)
                .withUser(db.username)
                .withPassword(db.password),
        ).withGenerator(
            Generator()
                .withDatabase(
                    Database()
                        .withName("org.jooq.meta.postgres.PostgresDatabase")
                        .withInputSchema("ai")
                        .withIncludes("ai_model_config|ai_usage_log|budget|budget_audit"),
                ).withGenerate(
                    Generate()
                        .withJavaTimeTypes(true)
                        .withRecords(true)
                        .withPojos(false)
                        .withDaos(false)
                        .withGeneratedAnnotation(false),
                ).withTarget(
                    Target()
                        .withPackageName("com.englishunlocked.aigateway.infrastructure.jooq")
                        .withDirectory(output)
                        .withClean(true),
                ),
        )
