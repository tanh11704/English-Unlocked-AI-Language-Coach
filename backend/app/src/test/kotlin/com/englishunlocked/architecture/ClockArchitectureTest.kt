package com.englishunlocked.architecture

import com.englishunlocked.platform.time.ClockConfig
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ClockArchitectureTest {
    private val noSystemTime =
        noClasses()
            .should()
            .callMethod(Instant::class.java, "now")
            .because("business time must come from an injected Clock")

    @Test
    fun clockBeanUsesUtc() {
        AnnotationConfigApplicationContext(ClockConfig::class.java).use { context ->
            context.getBean(Clock::class.java).zone shouldBe ZoneOffset.UTC
        }
    }

    @Test
    fun productionUsesInjectedTime() {
        val production =
            ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.englishunlocked")
        noSystemTime.check(production)
    }

    @Test
    fun detectsDirectSystemTime() {
        val fixture = ClassFileImporter().importClasses(DirectSystemTime::class.java)
        val violation = shouldThrow<AssertionError> { noSystemTime.check(fixture) }
        violation.message shouldContain "DirectSystemTime.timestamp()"
        violation.message shouldContain "java.time.Instant.now()"
    }

    private class DirectSystemTime {
        fun timestamp(): Instant = Instant.now()
    }
}
