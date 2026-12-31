import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    jacoco
    id("eu.module-conventions")
}

// jOOQ codegen từ schema sau Flyway (ADR-014, EUALC-20). Chạy trên máy build/CI, không trong Docker image.
val codegen: SourceSet by sourceSets.creating
val migrationDir = rootProject.layout.projectDirectory.dir("backend/app/src/main/resources/db/migration")
val jooqOutput = layout.buildDirectory.dir("generated/jooq")

val generateJooq by tasks.registering(JavaExec::class) {
    group = "build"
    description = "Sinh jOOQ cho schema ai từ migration Flyway trên Postgres Testcontainers"
    classpath = codegen.runtimeClasspath
    mainClass.set("com.englishunlocked.aigateway.codegen.JooqCodegenKt")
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
    resources.srcDir(rootProject.file("prompts"))
    resources.include("*/registry.properties", "*/*/prompt.md", "*/*/schema.json")
    java.srcDir(generateJooq)
}

dependencies {
    implementation(libs.resilience4j.breaker)
    implementation(libs.resilience4j.retry)
    implementation(libs.json.schema)
    implementation("io.opentelemetry:opentelemetry-api")
    testImplementation("io.opentelemetry:opentelemetry-sdk-testing")
    implementation("org.springframework.boot:spring-boot-starter-jooq")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway")
    testRuntimeOnly("org.flywaydb:flyway-database-postgresql")
    testImplementation("org.postgresql:postgresql")

    "codegenImplementation"(platform(SpringBootPlugin.BOM_COORDINATES))
    "codegenImplementation"("org.jooq:jooq-codegen")
    "codegenImplementation"("org.flywaydb:flyway-core")
    "codegenImplementation"("org.testcontainers:testcontainers-postgresql")
    "codegenRuntimeOnly"("org.flywaydb:flyway-database-postgresql")
    "codegenRuntimeOnly"("org.postgresql:postgresql")
}

tasks.withType<Test>().configureEach {
    val migrations = rootProject.file("backend/app/src/main/resources/db/migration")
    inputs.dir(migrations)
    systemProperty("ai.flyway.locations", "filesystem:${migrations.absolutePath}")
}

// Keep the evaluation harness and its fixture provider out of the production jar.
val evaluationClasspath = sourceSets.test.get().runtimeClasspath
rootProject.tasks.named<Exec>("aiEval") {
    dependsOn(evaluationClasspath)
    doFirst {
        environment("AI_EVAL_CLASSPATH", evaluationClasspath.asPath)
    }
}

val domainClasses =
    sourceSets.main.get().output.classesDirs.asFileTree.matching {
        include("com/englishunlocked/aigateway/domain/**")
    }

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    classDirectories.setFrom(domainClasses)
    reports.xml.required.set(true)
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    classDirectories.setFrom(domainClasses)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}
