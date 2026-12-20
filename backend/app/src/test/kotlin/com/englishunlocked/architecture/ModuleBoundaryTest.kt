package com.englishunlocked.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import org.junit.jupiter.api.Test

class ModuleBoundaryTest {
    private val productionClasses =
        ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.englishunlocked")

    @Test
    fun `R1 cross-module access must go through api package`() {
        ModuleBoundaryRules.crossModuleAccessRule().check(productionClasses)
    }

    @Test
    fun `R2 jOOQ generated code must stay inside its module infrastructure`() {
        ModuleBoundaryRules.jooqGeneratedCodeRule().check(productionClasses)
    }

    @Test
    fun `R3 srs must not depend on ai-gateway`() {
        ModuleBoundaryRules.srsMustNotDependOnAiGatewayRule().check(productionClasses)
    }

    @Test
    fun `R4 ai-gateway must not depend on business modules`() {
        ModuleBoundaryRules.aiGatewayOnlyDependsOnPlatformRule().check(productionClasses)
    }

    @Test
    fun `R5a event consumer modules must only consume api events`() {
        ModuleBoundaryRules.eventConsumerOnlyConsumesEventsRule().check(productionClasses)
    }

    @Test
    fun `R5b no module may depend on event consumer modules`() {
        ModuleBoundaryRules.noModuleDependsOnEventConsumersRule().check(productionClasses)
    }
}
