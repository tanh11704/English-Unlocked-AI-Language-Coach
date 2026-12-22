package com.englishunlocked.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaModifier
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.RequestMapping

/**
 * Rules keeping the server in sync with interfaces generated from api/API_SPEC.yaml.
 */
object ContractRules {
    const val CONTRACT_API_PACKAGE = "com.englishunlocked.contract.api"

    private fun inPackage(
        javaClass: JavaClass,
        packageName: String,
    ) = javaClass.packageName == packageName || javaClass.packageName.startsWith("$packageName.")

    /**
     * C1: generated contract interfaces must not contain default method bodies, otherwise a controller
     * missing an endpoint still compiles. Kotlin may compile bodies to JVM default methods or to a
     * nested `DefaultImpls` class, so both are rejected.
     */
    fun noDefaultMethodsRule(contractApiPackage: String = CONTRACT_API_PACKAGE): ArchRule =
        classes()
            .that()
            .resideInAPackage("$contractApiPackage..")
            .should(
                object : ArchCondition<JavaClass>("not provide default implementations") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        if (item.simpleName == "DefaultImpls") {
                            val message = "C1 violation: ${item.name} holds default bodies of a contract interface"
                            events.add(SimpleConditionEvent.violated(item, message))
                        }
                        if (!item.isInterface) return
                        item.methods
                            .filter { JavaModifier.ABSTRACT !in it.modifiers && JavaModifier.STATIC !in it.modifiers }
                            .filter { JavaModifier.SYNTHETIC !in it.modifiers }
                            .forEach { method ->
                                val message = "C1 violation: ${method.fullName} has a default body"
                                events.add(SimpleConditionEvent.violated(method, message))
                            }
                    }
                },
            ).allowEmptyShould(true)
            .because("C1: generated interfaces must force controllers to implement every endpoint")

    /** C2: every controller (@RestController, or @Controller and @ResponseBody) implements a contract interface. */
    fun controllersImplementContractRule(contractApiPackage: String = CONTRACT_API_PACKAGE): ArchRule =
        classes()
            .that()
            .areMetaAnnotatedWith(Controller::class.java)
            .and()
            .areNotInterfaces()
            .should(
                object : ArchCondition<JavaClass>("implement an interface from $contractApiPackage") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        if (item.allRawInterfaces.none { inPackage(it, contractApiPackage) }) {
                            val message =
                                "C2 violation: ${item.name} does not implement an interface from $contractApiPackage"
                            events.add(SimpleConditionEvent.violated(item, message))
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("C2: endpoints must come from api/API_SPEC.yaml")

    /** C3: controllers must not declare request mappings outside the spec. */
    fun controllersDeclareNoOwnMappingRule(): ArchRule =
        classes()
            .that()
            .areMetaAnnotatedWith(Controller::class.java)
            .and()
            .areNotInterfaces()
            .should(
                object : ArchCondition<JavaClass>("not declare their own request mappings") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        if (item.isMetaAnnotatedWith(RequestMapping::class.java)) {
                            val message = "C3 violation: ${item.name} declares a class-level request mapping"
                            events.add(SimpleConditionEvent.violated(item, message))
                        }
                        item.methods
                            .filter { it.isMetaAnnotatedWith(RequestMapping::class.java) }
                            .forEach { method ->
                                val message = "C3 violation: ${method.fullName} declares a request mapping"
                                events.add(SimpleConditionEvent.violated(method, message))
                            }
                    }
                },
            ).allowEmptyShould(true)
            .because("C3: mappings must be inherited from the generated contract interface")

    private fun isController(javaClass: JavaClass) =
        !javaClass.isInterface && javaClass.isMetaAnnotatedWith(Controller::class.java)

    /**
     * C4: every interface generated from the spec is implemented by exactly one controller, so an endpoint
     * added to api/API_SPEC.yaml (for example under a new tag) cannot ship without a server implementation.
     */
    fun everyContractInterfaceHasOneControllerRule(contractApiPackage: String = CONTRACT_API_PACKAGE): ArchRule =
        classes()
            .that()
            .resideInAPackage("$contractApiPackage..")
            .and()
            .areInterfaces()
            .should(
                object : ArchCondition<JavaClass>("be implemented by exactly one controller") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        val controllers =
                            item.allSubclasses
                                .filter(::isController)
                                .map { it.name }
                                .sorted()
                        if (controllers.size != 1) {
                            val message =
                                "C4 violation: ${item.name} is implemented by ${controllers.size} " +
                                    "controllers $controllers"
                            events.add(SimpleConditionEvent.violated(item, message))
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("C4: every endpoint in api/API_SPEC.yaml needs exactly one server implementation")
}
