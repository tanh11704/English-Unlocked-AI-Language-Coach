plugins {
    id("eu.module-conventions")
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation(project(":platform"))
    implementation(project(":modules:identity"))
    testImplementation(libs.konsist)
    testImplementation(libs.archunit.junit5)
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
}
