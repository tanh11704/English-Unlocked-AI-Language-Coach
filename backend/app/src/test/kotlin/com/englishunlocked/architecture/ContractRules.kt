package com.englishunlocked.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaMethod
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.RequestMapping

/**
 * Code-first OpenAPI rules keeping SpringDoc 3.x annotations clean and deterministic across controllers.
 */
object ContractRules {
    private fun isController(javaClass: JavaClass): Boolean =
        !javaClass.isInterface && javaClass.isMetaAnnotatedWith(Controller::class.java)

    private fun isEndpoint(method: JavaMethod): Boolean = method.isMetaAnnotatedWith(RequestMapping::class.java)

    /** C1: every controller (@RestController, or @Controller) declares @Tag with a non-blank name. */
    fun controllersMustHaveOpenApiTagRule(): ArchRule =
        classes()
            .that()
            .areMetaAnnotatedWith(Controller::class.java)
            .and()
            .areNotInterfaces()
            .should(
                object : ArchCondition<JavaClass>("be annotated with @Tag having a non-blank name") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        val tag = item.tryGetAnnotationOfType(Tag::class.java).orElse(null)
                        if (tag == null || tag.name.isBlank()) {
                            val message = "C1 violation: ${item.name} must declare @Tag(name = \"...\")"
                            events.add(SimpleConditionEvent.violated(item, message))
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("C1: every controller must group its endpoints under a non-blank OpenAPI @Tag")

    /** C2: every request-mapping handler method declares @Operation with a non-blank operationId. */
    fun endpointsMustHaveOperationIdRule(): ArchRule =
        classes()
            .that()
            .areMetaAnnotatedWith(Controller::class.java)
            .and()
            .areNotInterfaces()
            .should(
                object : ArchCondition<JavaClass>("declare @Operation(operationId) on every endpoint method") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        item.methods
                            .filter(::isEndpoint)
                            .forEach { method ->
                                val op = method.tryGetAnnotationOfType(Operation::class.java).orElse(null)
                                if (op == null || op.operationId.isBlank()) {
                                    val message =
                                        "C2 violation: ${method.fullName} must declare " +
                                            "@Operation(operationId = \"...\")"
                                    events.add(SimpleConditionEvent.violated(method, message))
                                }
                            }
                    }
                },
            ).allowEmptyShould(true)
            .because("C2: every endpoint must have an explicit @Operation(operationId) for client codegen")

    /** C3: all declared @Operation(operationId) values across controllers must be globally unique. */
    fun operationIdsMustBeUniqueRule(): ArchRule =
        classes()
            .that()
            .areMetaAnnotatedWith(Controller::class.java)
            .and()
            .areNotInterfaces()
            .should(
                object : ArchCondition<JavaClass>("have globally unique @Operation operationIds") {
                    private val seen = mutableMapOf<String, MutableList<String>>()

                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        if (!isController(item)) return
                        item.methods
                            .filter(::isEndpoint)
                            .forEach { method ->
                                val op = method.tryGetAnnotationOfType(Operation::class.java).orElse(null)
                                val id = op?.operationId?.takeIf { it.isNotBlank() } ?: return@forEach
                                seen.getOrPut(id) { mutableListOf() }.add(method.fullName)
                            }
                    }

                    override fun finish(events: ConditionEvents) {
                        seen
                            .filter { (_, owners) -> owners.size > 1 }
                            .toSortedMap()
                            .forEach { (id, owners) ->
                                val message = "C3 violation: duplicate operationId '$id' on ${owners.sorted()}"
                                events.add(SimpleConditionEvent.violated(id, message))
                            }
                    }
                },
            ).allowEmptyShould(true)
            .because("C3: duplicate operationIds break Orval and swift-openapi-generator client generation")
}
