plugins {
    id("eu.module-conventions")
    alias(libs.plugins.openapi.generator)
}

val generatedDir = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
    generatorName.set("kotlin-spring")
    inputSpec.set(rootProject.file("api/API_SPEC.yaml").absolutePath)
    outputDir.set(generatedDir.get().asFile.absolutePath)
    apiPackage.set("com.englishunlocked.contract.api")
    modelPackage.set("com.englishunlocked.contract.model")
    configOptions.set(
        mapOf(
            "interfaceOnly" to "true",
            "skipDefaultInterface" to "true",
            "useTags" to "true",
            "useBeanValidation" to "true",
            "documentationProvider" to "none",
            "useSpringBoot4" to "true",
        ),
    )
}

kotlin.sourceSets.main {
    kotlin.srcDir(generatedDir.map { it.dir("src/main/kotlin") })
}

tasks.named("compileKotlin") {
    dependsOn("openApiGenerate")
}

tasks.matching { it.name.startsWith("runKtlint") }.configureEach {
    dependsOn("openApiGenerate")
}

tasks.matching { it.name.startsWith("detekt") }.configureEach {
    dependsOn("openApiGenerate")
}

ktlint {
    filter {
        exclude { it.file.path.contains("generated") }
    }
}

detekt {
    source.setFrom(files("src/main/kotlin", "src/test/kotlin"))
}
