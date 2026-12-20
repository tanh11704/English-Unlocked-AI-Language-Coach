plugins {
    id("eu.module-conventions")
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation(project(":platform"))
    implementation(project(":modules:identity"))
    testImplementation(libs.konsist)
}
