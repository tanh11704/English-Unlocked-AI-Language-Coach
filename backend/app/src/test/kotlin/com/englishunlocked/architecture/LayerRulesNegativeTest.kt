package com.englishunlocked.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.core.exception.KoAssertionFailedException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class LayerRulesNegativeTest {
    private val root = "com.englishunlocked.architecture.fixtures.layers"
    private val files =
        Konsist
            .scopeFromDirectory("backend/app/src/test/kotlin/com/englishunlocked/architecture/fixtures/layers")
            .files

    @Test
    fun `should load every layer fixture when scanning the fixture directory`() {
        files shouldHaveSize 9
    }

    @Test
    fun `L1 should fail when domain depends on a framework`() {
        val error =
            shouldThrow<KoAssertionFailedException> {
                LayerRules.domainMustNotDependOnFrameworks(files, root)
            }
        error.message shouldContain "DomainUsesFramework"
    }

    @Test
    fun `L2 should fail when application depends on infrastructure or presentation`() {
        val error =
            shouldThrow<KoAssertionFailedException> {
                LayerRules.applicationMustNotDependOnInfrastructureOrPresentation(files, root)
            }
        error.message shouldContain "ApplicationUsesInfrastructure"
        error.message shouldContain "ApplicationUsesPresentation"
    }

    @Test
    fun `L3 should fail when domain depends on another layer`() {
        val error =
            shouldThrow<KoAssertionFailedException> {
                LayerRules.domainMustNotDependOnOtherLayers(files, root)
            }
        error.message shouldContain "DomainUsesApplication"
        error.message shouldContain "DomainUsesInfrastructure"
        error.message shouldContain "DomainUsesPresentation"
    }
}
