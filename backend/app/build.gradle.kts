import java.security.SecureRandom
import java.util.Base64

plugins {
    id("eu.module-conventions")
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation(libs.jobrunr)
    implementation(libs.springdoc.openapi.ui)
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    implementation(project(":platform"))
    implementation(project(":modules:identity"))
    implementation(project(":modules:learner"))
    implementation(project(":modules:vocabulary"))
    implementation(project(":modules:ai-gateway"))
    testImplementation(libs.konsist)
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.springframework.boot:spring-boot-starter-mail")
    testImplementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    testImplementation(libs.archunit.junit5)
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
}

val openapi: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + configurations.runtimeClasspath.get()
    runtimeClasspath += output + compileClasspath
}

val generateOpenApiSpec by tasks.registering(JavaExec::class) {
    group = "documentation"
    description = "Xuất api/API_SPEC.yaml từ SpringDoc 3.x không cần Database"
    dependsOn(openapi.classesTaskName)
    classpath = openapi.runtimeClasspath
    mainClass.set("com.englishunlocked.OpenApiExporterKt")
    args(rootProject.file("api/API_SPEC.yaml").absolutePath)
    outputs.file(rootProject.file("api/API_SPEC.yaml"))
}

// ObservabilityTest khởi động app không bật profile: cần secret thật sự (không phải giá trị test/dev),
// cấp qua biến môi trường ở task riêng. Secret sinh ngẫu nhiên mỗi lần chạy, không ghi cứng trong repo.
// Đặt trong doFirst nên không thành input của task, cache Gradle vẫn dùng được.
val noProfileTestClasses = "com.englishunlocked.configuration.ObservabilityTest"

tasks.test {
    filter { excludeTestsMatching(noProfileTestClasses) }
}

val noProfileTest by tasks.registering(Test::class) {
    description = "Chạy test khởi động app không bật profile, với secret qua biến môi trường"
    group = "verification"
    testClassesDirs =
        sourceSets.test
            .get()
            .output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    filter { includeTestsMatching(noProfileTestClasses) }
    doFirst {
        val random = SecureRandom()
        val encoder = Base64.getEncoder()

        fun randomSecret(): String = ByteArray(48).also(random::nextBytes).let(encoder::encodeToString)
        environment("AUTH_JWT_SECRET", randomSecret())
        environment("AUTH_CODE_HMAC_KEY", randomSecret())
    }
}

tasks.check {
    dependsOn(noProfileTest)
}
