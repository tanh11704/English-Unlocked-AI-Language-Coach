package com.englishunlocked.architecture

import com.englishunlocked.EnglishUnlockedApplication
import org.junit.jupiter.api.Test
import org.springframework.modulith.core.ApplicationModules
import org.springframework.modulith.docs.Documenter

class ModularityTest {
    private val modules = ApplicationModules.of(EnglishUnlockedApplication::class.java)

    @Test
    fun `should verify module structure and absence of cycles`() {
        modules.verify()
    }

    @Test
    fun `should generate module documentation diagrams`() {
        Documenter(modules)
            .writeModulesAsPlantUml()
            .writeIndividualModulesAsPlantUml()
    }
}
