package com.englishunlocked.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ContractRulesTest {
    private val productionClasses =
        ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.englishunlocked")

    @Test
    fun `should find generated contract interfaces when importing production classes`() {
        productionClasses.any { it.packageName == ContractRules.CONTRACT_API_PACKAGE && it.isInterface } shouldBe true
    }

    @Test
    fun `C1 should pass when generated contract interfaces have no default methods`() {
        ContractRules.noDefaultMethodsRule().check(productionClasses)
    }

    @Test
    fun `C2 should pass when every rest controller implements a contract interface`() {
        ContractRules.controllersImplementContractRule().check(productionClasses)
    }

    @Test
    fun `C3 should pass when rest controllers declare no mappings outside the spec`() {
        ContractRules.controllersDeclareNoOwnMappingRule().check(productionClasses)
    }

    @Test
    fun `C4 should pass when every contract interface has exactly one controller`() {
        ContractRules.everyContractInterfaceHasOneControllerRule().check(productionClasses)
    }
}
