package com.englishunlocked.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class LayerRulesNegativeTest {
    private val root = "com.englishunlocked.architecture.fixtures.layers"
    private val classes = ClassFileImporter().importPackages(root)

    @Test
    fun `should load every layer fixture when importing the fixture package`() {
        classes.map { it.simpleName } shouldContainAll
            listOf(
                "DomainUsesFramework",
                "DomainUsesJooq",
                "DomainUsesFrameworkByName",
                "DomainUsesApplication",
                "DomainUsesApplicationByName",
                "DomainUsesInfrastructure",
                "DomainUsesPresentation",
                "ApplicationUsesInfrastructure",
                "ApplicationUsesPresentation",
            )
    }

    @Test
    fun `L1 should fail when domain depends on a framework`() {
        val error =
            shouldThrow<AssertionError> {
                LayerRules.domainMustNotDependOnFrameworks(root).check(classes)
            }
        error.message shouldContain "DomainUsesFramework"
        error.message shouldContain "DomainUsesJooq"
        error.message shouldContain "DomainUsesFrameworkByName"
    }

    @Test
    fun `L2 should fail when application depends on infrastructure or presentation`() {
        val error =
            shouldThrow<AssertionError> {
                LayerRules.applicationMustNotDependOnInfrastructureOrPresentation(root).check(classes)
            }
        error.message shouldContain "ApplicationUsesInfrastructure"
        error.message shouldContain "ApplicationUsesPresentation"
    }

    @Test
    fun `L3 should fail when domain depends on another layer`() {
        val error =
            shouldThrow<AssertionError> {
                LayerRules.domainMustNotDependOnOtherLayers(root).check(classes)
            }
        error.message shouldContain "DomainUsesApplication"
        error.message shouldContain "DomainUsesInfrastructure"
        error.message shouldContain "DomainUsesPresentation"
        error.message shouldContain "DomainUsesApplicationByName"
    }
}
