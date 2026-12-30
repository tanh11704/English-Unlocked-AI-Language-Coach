import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("eu.kotlin-conventions")
    id("org.jetbrains.kotlin.plugin.spring")
}

val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    implementation(platform(libs.findLibrary("spring-modulith-bom").get()))
    implementation("org.springframework.modulith:spring-modulith-api")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework:spring-tx")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation(libs.findLibrary("swagger-annotations").get())
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation(libs.findLibrary("springmockk").get())
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
