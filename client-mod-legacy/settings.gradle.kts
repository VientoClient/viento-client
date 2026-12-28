pluginManagement {
    repositories {
        maven("https://repo.essential.gg/repository/maven-public/") { name = "Essential" }
        maven("https://maven.architectury.dev/") { name = "Architectury" }
        maven("https://maven.minecraftforge.net/") { name = "Forge" }
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "viento-hud-legacy"

// One code base, one jar per game version. Differences live in versions/<mc>/src.
listOf("1.8.9", "1.12.2").forEach {
    include(":$it")
    project(":$it").projectDir = file("versions/$it")
    project(":$it").buildFileName = "../../mod.gradle.kts"
}
