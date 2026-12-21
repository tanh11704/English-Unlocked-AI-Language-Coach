plugins {
    id("eu.module-conventions")
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    implementation(project(":platform"))
    implementation(project(":modules:identity"))
    testImplementation(libs.konsist)
    testImplementation(libs.archunit.junit5)
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
}
