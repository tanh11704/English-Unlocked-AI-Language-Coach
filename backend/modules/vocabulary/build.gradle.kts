import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("eu.module-conventions")
}

// jOOQ codegen từ schema sau Flyway (ADR-014, EUALC-31). Chạy trên máy build/CI, không trong Docker image.
val codegen: SourceSet by sourceSets.creating
val migrationDir = rootProject.layout.projectDirectory.dir("backend/app/src/main/resources/db/migration")
val jooqOutput = layout.buildDirectory.dir("generated/jooq")

val generateJooq by tasks.registering(JavaExec::class) {
    group = "build"
    description = "Sinh jOOQ cho schema vocab từ migration Flyway trên Postgres Testcontainers"
    classpath = codegen.runtimeClasspath
    mainClass.set("com.englishunlocked.vocabulary.codegen.JooqCodegenKt")
    inputs.dir(migrationDir).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("migrations")
    inputs.files(codegen.runtimeClasspath).withNormalizer(ClasspathNormalizer::class.java)
    outputs.dir(jooqOutput).withPropertyName("jooqSources")
    outputs.cacheIf { true }
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf(migrationDir.asFile.absolutePath, jooqOutput.get().asFile.absolutePath)
        },
    )
}

sourceSets.main {
    java.srcDir(generateJooq)
}

dependencies {
    implementation(project(":platform"))
    implementation(project(":modules:identity"))
    implementation(project(":modules:srs"))
    implementation(project(":api-contract"))
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-jooq")

    "codegenImplementation"(platform(SpringBootPlugin.BOM_COORDINATES))
    "codegenImplementation"("org.jooq:jooq-codegen")
    "codegenImplementation"("org.flywaydb:flyway-core")
    "codegenImplementation"("org.testcontainers:testcontainers-postgresql")
    "codegenRuntimeOnly"("org.flywaydb:flyway-database-postgresql")
    "codegenRuntimeOnly"("org.postgresql:postgresql")
}
