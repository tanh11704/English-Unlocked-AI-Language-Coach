package com.englishunlocked.architecture

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse

/**
 * Layer dependency rules, shared by the production check and the negative tests.
 * A layer is the package segment right after the module: `<root>.<module>.<layer>`.
 */
object LayerRules {
    private val frameworkPrefixes =
        listOf("org.springframework", "org.jooq", "jakarta", "com.fasterxml", "tools.jackson")

    private fun layerOf(
        name: String,
        root: String,
    ): String? = name.removePrefix("$root.").split(".").getOrNull(1)

    private fun List<KoFileDeclaration>.inLayer(
        layer: String,
        root: String,
    ) = filter { file -> file.packagee?.name?.let { layerOf(it, root) } == layer }

    private fun List<KoFileDeclaration>.assertNoImportFromLayers(
        root: String,
        forbidden: Set<String>,
        rule: String,
        message: String,
    ) = assertFalse(additionalMessage = message, testName = rule) { file ->
        file.imports.any { layerOf(it.name, root) in forbidden }
    }

    /** L1: domain must not import Spring, jOOQ, Jakarta or Jackson. */
    fun domainMustNotDependOnFrameworks(
        files: List<KoFileDeclaration>,
        root: String,
    ) = files
        .inLayer(
            "domain",
            root,
        ).assertFalse(
            additionalMessage = "L1 violation: domain imports a framework",
            testName = "L1 domain must not depend on frameworks",
        ) { file ->
            file.imports.any { imp -> frameworkPrefixes.any { imp.name.startsWith(it) } }
        }

    /** L2: application must not import infrastructure or presentation. */
    fun applicationMustNotDependOnInfrastructureOrPresentation(
        files: List<KoFileDeclaration>,
        root: String,
    ) = files.inLayer("application", root).assertNoImportFromLayers(
        root,
        setOf("infrastructure", "presentation"),
        "L2 application must not depend on infrastructure or presentation",
        "L2 violation: application imports infrastructure or presentation",
    )

    /** L3: domain must not import application, infrastructure or presentation. */
    fun domainMustNotDependOnOtherLayers(
        files: List<KoFileDeclaration>,
        root: String,
    ) = files.inLayer("domain", root).assertNoImportFromLayers(
        root,
        setOf("application", "infrastructure", "presentation"),
        "L3 domain must not depend on other layers",
        "L3 violation: domain imports application, infrastructure or presentation",
    )
}
