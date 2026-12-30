package com.englishunlocked.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class ContractRulesNegativeTest {
    private val base = "com.englishunlocked.architecture.fixtures.contract"

    private fun fixtures(vararg packages: String) = ClassFileImporter().importPackages(packages.map { "$base.$it" })

    @Test
    fun `C1 should fail when a controller is missing a non-blank OpenAPI Tag`() {
        val error =
            shouldThrow<AssertionError> {
                ContractRules.controllersMustHaveOpenApiTagRule().check(fixtures("missingtag"))
            }
        error.message shouldContain "C1 violation"
        error.message shouldContain "ControllerWithoutTag"
        error.message shouldContain "ControllerWithBlankTag"
    }

    @Test
    fun `C2 should fail when an endpoint is missing a non-blank operationId`() {
        val error =
            shouldThrow<AssertionError> {
                ContractRules.endpointsMustHaveOperationIdRule().check(fixtures("missingop"))
            }
        error.message shouldContain "C2 violation"
        error.message shouldContain "ControllerWithMissingOperation"
        error.message shouldContain "blankOperationId"
    }

    @Test
    fun `C3 should fail when two endpoints share the same operationId`() {
        val error =
            shouldThrow<AssertionError> {
                ContractRules.operationIdsMustBeUniqueRule().check(fixtures("duplicateop"))
            }
        error.message shouldContain "C3 violation"
        error.message shouldContain "duplicateAction"
    }
}
