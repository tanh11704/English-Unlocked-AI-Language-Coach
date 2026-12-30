pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "english-unlocked"

include(":app", ":platform", ":api-contract", ":modules:identity")

project(":app").projectDir = file("backend/app")
project(":platform").projectDir = file("backend/platform")
project(":api-contract").projectDir = file("backend/api-contract")
project(":modules:identity").projectDir = file("backend/modules/identity")

include(":modules:ai-gateway")
project(":modules:ai-gateway").projectDir = file("backend/modules/ai-gateway")

include(":modules:learner")
project(":modules:learner").projectDir = file("backend/modules/learner")

include(":modules:vocabulary")
project(":modules:vocabulary").projectDir = file("backend/modules/vocabulary")

include(":modules:srs")
project(":modules:srs").projectDir = file("backend/modules/srs")
