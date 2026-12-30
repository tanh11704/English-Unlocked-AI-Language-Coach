package com.englishunlocked.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.stereotype.Controller

class ContractRulesTest {
    private val productionClasses =
        ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.englishunlocked")

    @Test
    fun `should find controllers when importing production classes`() {
        productionClasses.any { !it.isInterface && it.isMetaAnnotatedWith(Controller::class.java) } shouldBe true
    }

    @Test
    fun `C1 should pass when every controller declares an OpenAPI Tag`() {
        ContractRules.controllersMustHaveOpenApiTagRule().check(productionClasses)
    }

    @Test
    fun `C2 should pass when every endpoint declares an Operation with operationId`() {
        ContractRules.endpointsMustHaveOperationIdRule().check(productionClasses)
    }

    @Test
    fun `C3 should pass when all Operation operationIds are globally unique`() {
        ContractRules.operationIdsMustBeUniqueRule().check(productionClasses)
    }
}
