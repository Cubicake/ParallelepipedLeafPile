rootProject.name = "leafpile"

pluginManagement {
    includeBuild("build-logic")
}

include(
    "common",
    "concurrentutil",
)

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
