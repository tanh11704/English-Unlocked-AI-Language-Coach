package com.englishunlocked.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

class ContractRulesNegativeTest {
    private val base = "com.englishunlocked.architecture.fixtures.contract"

    private fun fixtures(vararg packages: String) = ClassFileImporter().importPackages(packages.map { "$base.$it" })

    @Test
    fun `C1 should fail when a contract interface has a default method`() {
        val error =
            shouldThrow<AssertionError> {
                ContractRules.noDefaultMethodsRule("$base.api").check(fixtures("api"))
            }
        error.message shouldContain "C1 violation"
        error.message shouldContain "FakeDefaultApi"
    }

    @Test
    fun `C2 should fail when a controller does not implement a contract interface`() {
        val error =
            shouldThrow<AssertionError> {
                ContractRules.controllersImplementContractRule("$base.api").check(fixtures("api", "nocontract"))
            }
        error.message shouldContain "C2 violation"
        error.message shouldContain "nocontract.ControllerWithoutContract"
        error.message shouldContain "ResponseBodyControllerWithoutContract"
    }

    @Test
    fun `C3 should fail when a controller declares its own mapping`() {
        val error =
            shouldThrow<AssertionError> {
                ContractRules.controllersDeclareNoOwnMappingRule().check(fixtures("api", "extramapping"))
            }
        error.message shouldContain "C3 violation"
        error.message shouldContain "ControllerWithExtraMapping"
        error.message shouldContain "ControllerWithClassMapping"
        error.message shouldContain "ResponseBodyControllerWithMapping"
    }

    @Test
    fun `C4 should fail when a contract interface has no controller or more than one`() {
        val error =
            shouldThrow<AssertionError> {
                ContractRules
                    .everyContractInterfaceHasOneControllerRule("$base.coverage.api")
                    .check(fixtures("coverage"))
            }
        error.message shouldContain "C4 violation"
        error.message shouldContain "coverage.api.UnimplementedApi"
        error.message shouldContain "coverage.api.TwiceImplementedApi"
        error.message shouldNotContain "coverage.api.ImplementedApi "
    }
}
