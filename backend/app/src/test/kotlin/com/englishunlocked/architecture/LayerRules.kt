package com.englishunlocked.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes

/**
 * Layer dependency rules, shared by the production check and the negative tests.
 * A layer is the package segment right after the module: `<root>.<module>.<layer>`.
 * Rules read bytecode, so fully qualified names and annotations count, not only imports.
 */
object LayerRules {
    const val ROOT = "com.englishunlocked"

    private val frameworkPackages =
        listOf("org.springframework", "org.jooq", "jakarta", "com.fasterxml", "tools.jackson")

    private fun layerOf(
        packageName: String,
        root: String,
    ): String? =
        packageName
            .takeIf { it.startsWith("$root.") }
            ?.removePrefix("$root.")
            ?.split(".")
            ?.getOrNull(1)

    private fun inLayer(
        layer: String,
        root: String,
    ) = object : DescribedPredicate<JavaClass>("reside in layer '$layer'") {
        override fun test(input: JavaClass) = layerOf(input.packageName, root) == layer
    }

    private fun layerRule(
        id: String,
        layer: String,
        root: String,
        description: String,
        forbidden: (JavaClass) -> Boolean,
    ): ArchRule =
        classes()
            .that(inLayer(layer, root))
            .should(
                object : ArchCondition<JavaClass>(description) {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        item.directDependenciesFromSelf
                            .filter { forbidden(it.targetClass) }
                            .forEach { dep ->
                                val message = "$id violation: ${item.name} depends on ${dep.targetClass.name}"
                                events.add(SimpleConditionEvent.violated(dep, message))
                            }
                    }
                },
            ).allowEmptyShould(true)
            .because("$id: $layer must $description")

    /** L1: domain must not depend on Spring, jOOQ, Jakarta or Jackson. */
    fun domainMustNotDependOnFrameworks(root: String = ROOT): ArchRule =
        layerRule("L1", "domain", root, "not depend on frameworks") { target ->
            frameworkPackages.any { target.packageName.startsWith(it) }
        }

    /** L2: application must not depend on infrastructure or presentation. */
    fun applicationMustNotDependOnInfrastructureOrPresentation(root: String = ROOT): ArchRule =
        layerRule("L2", "application", root, "not depend on infrastructure or presentation") {
            layerOf(it.packageName, root) in setOf("infrastructure", "presentation")
        }

    /** L3: domain must not depend on application, infrastructure or presentation. */
    fun domainMustNotDependOnOtherLayers(root: String = ROOT): ArchRule =
        layerRule("L3", "domain", root, "not depend on application, infrastructure or presentation") {
            layerOf(it.packageName, root) in setOf("application", "infrastructure", "presentation")
        }
}
