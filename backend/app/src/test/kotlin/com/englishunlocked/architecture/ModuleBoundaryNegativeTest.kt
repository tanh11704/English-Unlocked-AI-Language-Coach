package com.englishunlocked.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class ModuleBoundaryNegativeTest {
    private val fixtureBase = "com.englishunlocked.architecture.fixtures"
    private val fixtureClasses = ClassFileImporter().importPackages(fixtureBase)

    @Test
    fun `R1 should fail when module accesses another module infrastructure`() {
        val error =
            shouldThrow<AssertionError> {
                ModuleBoundaryRules.crossModuleAccessRule(fixtureBase).check(fixtureClasses)
            }
        error.message shouldContain "R1 violation"
    }

    @Test
    fun `R2 should fail when jOOQ generated record is used outside its module infrastructure`() {
        val error =
            shouldThrow<AssertionError> {
                ModuleBoundaryRules.jooqGeneratedCodeRule(fixtureBase).check(fixtureClasses)
            }
        error.message shouldContain "R2 violation"
    }

    @Test
    fun `R3 should fail when srs depends on ai-gateway`() {
        shouldThrow<AssertionError> {
            ModuleBoundaryRules.srsMustNotDependOnAiGatewayRule(fixtureBase).check(fixtureClasses)
        }
    }

    @Test
    fun `R4 should fail when ai-gateway depends on business module`() {
        val error =
            shouldThrow<AssertionError> {
                ModuleBoundaryRules.aiGatewayOnlyDependsOnPlatformRule(fixtureBase).check(fixtureClasses)
            }
        error.message shouldContain "R4 violation"
    }

    @Test
    fun `R5a should fail when event consumer module depends on non-event api`() {
        val error =
            shouldThrow<AssertionError> {
                ModuleBoundaryRules.eventConsumerOnlyConsumesEventsRule(fixtureBase).check(fixtureClasses)
            }
        error.message shouldContain "R5 violation"
    }

    @Test
    fun `R5b should fail when another module depends on event consumer module`() {
        val error =
            shouldThrow<AssertionError> {
                ModuleBoundaryRules.noModuleDependsOnEventConsumersRule(fixtureBase).check(fixtureClasses)
            }
        error.message shouldContain "R5 violation"
    }
}
