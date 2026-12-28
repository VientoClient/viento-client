pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
}

rootProject.name = "viento-hud"

// One code base for every version: differences are marked with "//? if" comments (Stonecutter).
// Each entry is the version a jar is built against; build.gradle.kts says which versions it covers.
stonecutter {
    create(rootProject) {
        versions(
            "1.16.5", "1.17.1", "1.18.1", "1.18.2", "1.19", "1.19.2", "1.19.3", "1.19.4",
            "1.20.1", "1.20.2", "1.20.4", "1.20.6",
            "1.21.1", "1.21.3", "1.21.4", "1.21.5", "1.21.8", "1.21.10", "1.21.11",
            "26.1.2", "26.2", "26.3", "26.4.1",
        )
        vcsVersion = "26.3"
    }
}
