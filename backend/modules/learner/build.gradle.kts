import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    jacoco
    id("eu.module-conventions")
}

// jOOQ codegen từ schema sau Flyway (ADR-014, EUALC-26). Chạy trên máy build/CI, không trong Docker image.
val codegen: SourceSet by sourceSets.creating
val migrationDir = rootProject.layout.projectDirectory.dir("backend/app/src/main/resources/db/migration")
val jooqOutput = layout.buildDirectory.dir("generated/jooq")

val generateJooq by tasks.registering(JavaExec::class) {
    group = "build"
    description = "Sinh jOOQ cho schema learner từ migration Flyway trên Postgres Testcontainers"
    classpath = codegen.runtimeClasspath
    mainClass.set("com.englishunlocked.learner.codegen.JooqCodegenKt")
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

val domainClasses =
    sourceSets.main.get().output.classesDirs.asFileTree.matching {
        include("com/englishunlocked/learner/domain/**")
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
