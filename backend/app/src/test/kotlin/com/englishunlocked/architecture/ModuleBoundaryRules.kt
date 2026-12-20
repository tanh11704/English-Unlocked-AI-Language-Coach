package com.englishunlocked.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses

object ModuleBoundaryRules {
    private val sharedPackages = setOf("platform", "contract")
    private val eventConsumerModules = setOf("analytics", "gamification", "notification")
    private val aiGatewayPackages = setOf("aigateway", "ai_gateway")

    private fun moduleName(
        packageName: String,
        basePackage: String,
    ): String? {
        val prefix = "$basePackage."
        if (!packageName.startsWith(prefix)) return null
        val rest = packageName.removePrefix(prefix)
        val segment = rest.substringBefore(".")
        return segment.takeIf { it.isNotBlank() && it != "architecture" }
    }

    private fun subPackageAfterModule(
        packageName: String,
        basePackage: String,
    ): String {
        val prefix = "$basePackage."
        if (!packageName.startsWith(prefix)) return ""
        val rest = packageName.removePrefix(prefix)
        return rest.substringAfter(".", missingDelimiterValue = "")
    }

    private fun isBusinessModuleClass(basePackage: String): DescribedPredicate<JavaClass> =
        object : DescribedPredicate<JavaClass>("reside in a business module under $basePackage") {
            override fun test(input: JavaClass): Boolean {
                val module = moduleName(input.packageName, basePackage) ?: return false
                return module !in sharedPackages
            }
        }

    private fun otherModuleDeps(
        item: JavaClass,
        ownModule: String,
        basePackage: String,
    ) = item.directDependenciesFromSelf.mapNotNull { dep ->
        val targetModule = moduleName(dep.targetClass.packageName, basePackage)
        if (targetModule == null || targetModule == ownModule || targetModule in sharedPackages) {
            null
        } else {
            dep to targetModule
        }
    }

    /**
     * R1: Classes in module A may only depend on `..b.api..` (including `api.events`) of another module B.
     * Accessing B's `domain`, `application`, `infrastructure`, or `presentation` is forbidden.
     */
    fun crossModuleAccessRule(basePackage: String = "com.englishunlocked"): ArchRule =
        classes()
            .that(isBusinessModuleClass(basePackage))
            .should(
                object : ArchCondition<JavaClass>("only access ..<other>.api.. of other modules") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        val ownModule = moduleName(item.packageName, basePackage) ?: return
                        for ((dep, targetModule) in otherModuleDeps(item, ownModule, basePackage)) {
                            val subPkg = subPackageAfterModule(dep.targetClass.packageName, basePackage)
                            val isApi = subPkg == "api" || subPkg.startsWith("api.")
                            if (!isApi) {
                                val message =
                                    "R1 violation: ${item.name} (module '$ownModule') depends on " +
                                        "${dep.targetClass.name} (module '$targetModule') outside '.api'"
                                events.add(SimpleConditionEvent.violated(dep, message))
                            }
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("R1: Cross-module dependencies must go through '<module>.api' (including 'api.events').")

    /**
     * R2: jOOQ generated code for module B's schema may only be used inside module B's `infrastructure`.
     */
    fun jooqGeneratedCodeRule(basePackage: String = "com.englishunlocked"): ArchRule =
        classes()
            .that()
            .resideInAnyPackage("$basePackage.*.infrastructure.jooq..", "$basePackage.jooq.*..")
            .should(
                object : ArchCondition<JavaClass>("only be accessed from its own module's infrastructure") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        val jooqModule =
                            if (item.packageName.startsWith("$basePackage.jooq.")) {
                                item.packageName.removePrefix("$basePackage.jooq.").substringBefore(".")
                            } else {
                                moduleName(item.packageName, basePackage)
                            } ?: return

                        for (dep in item.directDependenciesToSelf) {
                            val caller = dep.originClass
                            if (!caller.packageName.startsWith("$basePackage.")) continue
                            val callerModule = moduleName(caller.packageName, basePackage)
                            val callerSubPkg = subPackageAfterModule(caller.packageName, basePackage)
                            val isSameModuleInfra =
                                callerModule == jooqModule &&
                                    (callerSubPkg == "infrastructure" || callerSubPkg.startsWith("infrastructure."))
                            if (!isSameModuleInfra) {
                                val message =
                                    "R2 violation: ${caller.name} accesses jOOQ generated class ${item.name} " +
                                        "outside '$jooqModule.infrastructure'"
                                events.add(SimpleConditionEvent.violated(dep, message))
                            }
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("R2: jOOQ generated code belongs strictly to its module's infrastructure layer.")

    /**
     * R3: `srs` must not depend on `ai-gateway`, including `ai-gateway.api`.
     */
    fun srsMustNotDependOnAiGatewayRule(basePackage: String = "com.englishunlocked"): ArchRule =
        noClasses()
            .that()
            .resideInAPackage("$basePackage.srs..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("$basePackage.aigateway..", "$basePackage.ai_gateway..")
            .allowEmptyShould(true)
            .because("R3: srs must stay independent of ai-gateway (reviews must work when AI is down).")

    /**
     * R4: `ai-gateway` may only depend on `platform`/libraries, never on business modules.
     */
    fun aiGatewayOnlyDependsOnPlatformRule(basePackage: String = "com.englishunlocked"): ArchRule =
        classes()
            .that()
            .resideInAnyPackage("$basePackage.aigateway..", "$basePackage.ai_gateway..")
            .should(
                object : ArchCondition<JavaClass>("not depend on any business module") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        val ownModule = moduleName(item.packageName, basePackage) ?: return
                        for ((dep, targetModule) in otherModuleDeps(item, ownModule, basePackage)) {
                            if (targetModule in aiGatewayPackages) continue
                            val message =
                                "R4 violation: ai-gateway class ${item.name} depends on " +
                                    "business module '$targetModule' (${dep.targetClass.name})"
                            events.add(SimpleConditionEvent.violated(dep, message))
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("R4: ai-gateway may only depend on platform and external libraries.")

    /**
     * R5a: `analytics`, `gamification`, `notification` may only depend on `*.api.events` of other modules.
     */
    fun eventConsumerOnlyConsumesEventsRule(basePackage: String = "com.englishunlocked"): ArchRule =
        classes()
            .that()
            .resideInAnyPackage(
                "$basePackage.analytics..",
                "$basePackage.gamification..",
                "$basePackage.notification..",
            ).should(
                object : ArchCondition<JavaClass>("only depend on *.api.events of other modules") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        val ownModule = moduleName(item.packageName, basePackage) ?: return
                        for ((dep, _) in otherModuleDeps(item, ownModule, basePackage)) {
                            val subPkg = subPackageAfterModule(dep.targetClass.packageName, basePackage)
                            val isEvents = subPkg == "api.events" || subPkg.startsWith("api.events.")
                            if (!isEvents) {
                                val message =
                                    "R5 violation: event-consumer '$ownModule' (${item.name}) depends on " +
                                        "${dep.targetClass.name}, which is not in '*.api.events'"
                                events.add(SimpleConditionEvent.violated(dep, message))
                            }
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("R5: analytics, gamification, and notification may only consume *.api.events from other modules.")

    /**
     * R5b: No other module may depend on `analytics`, `gamification`, or `notification`.
     */
    fun noModuleDependsOnEventConsumersRule(basePackage: String = "com.englishunlocked"): ArchRule =
        classes()
            .that(isBusinessModuleClass(basePackage))
            .should(
                object : ArchCondition<JavaClass>("not depend on analytics, gamification, or notification") {
                    override fun check(
                        item: JavaClass,
                        events: ConditionEvents,
                    ) {
                        val ownModule = moduleName(item.packageName, basePackage) ?: return
                        if (ownModule in eventConsumerModules) return
                        for ((dep, targetModule) in otherModuleDeps(item, ownModule, basePackage)) {
                            if (targetModule in eventConsumerModules) {
                                val message =
                                    "R5 violation: module '$ownModule' (${item.name}) depends on " +
                                        "event-consumer module '$targetModule' (${dep.targetClass.name})"
                                events.add(SimpleConditionEvent.violated(dep, message))
                            }
                        }
                    }
                },
            ).allowEmptyShould(true)
            .because("R5: No module may depend on analytics, gamification, or notification.")
}
