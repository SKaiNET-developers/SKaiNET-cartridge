pluginManagement {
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

rootProject.name = "SKaiNET-cartridge"

include(":cartridge-task-profiles")
include(":cartridge-spec-schemas")
