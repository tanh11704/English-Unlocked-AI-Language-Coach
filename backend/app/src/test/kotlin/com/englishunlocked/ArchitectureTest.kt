package com.englishunlocked

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.jupiter.api.Test

private const val ROOT = "com.englishunlocked"
private val SHARED = setOf("platform", "contract")

private fun moduleOf(name: String): String = name.removePrefix("$ROOT.").substringBefore(".")

private fun layerOf(name: String): String? = name.removePrefix("$ROOT.").split(".").getOrNull(1)

class ArchitectureTest {
    private val files =
        Konsist
            .scopeFromProduction()
            .files
            .filter { it.packagee?.name?.startsWith("$ROOT.") == true }

    private fun inLayer(layer: String) = files.filter { layerOf(it.packagee!!.name) == layer }

    @Test
    fun `domain should not depend on frameworks`() {
        inLayer("domain").assertFalse { file ->
            file.imports.any { imp ->
                listOf("org.springframework", "org.jooq", "jakarta", "com.fasterxml", "tools.jackson")
                    .any { imp.name.startsWith(it) }
            }
        }
    }

    @Test
    fun `application should not depend on infrastructure or presentation`() {
        inLayer("application").assertFalse { file ->
            file.imports.any { layerOf(it.name) in setOf("infrastructure", "presentation") }
        }
    }

    @Test
    fun `presentation should not depend on infrastructure`() {
        inLayer("presentation").assertFalse { file ->
            file.imports.any { layerOf(it.name) == "infrastructure" }
        }
    }

    @Test
    fun `module should only use api of other modules`() {
        files.assertTrue { file ->
            val own = moduleOf(file.packagee!!.name)
            file.imports
                .filter { it.name.startsWith("$ROOT.") }
                .all { imp ->
                    val other = moduleOf(imp.name)
                    other == own || other in SHARED || layerOf(imp.name) == "api"
                }
        }
    }
}
