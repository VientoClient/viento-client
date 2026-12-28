// Build script shared by every versions/<mc> project.
import dev.architectury.pack200.java.Pack200Adapter

buildscript {
    // Java 14 removed Pack200, which old Forge uses.
    repositories { maven("https://maven.architectury.dev/") }
    dependencies { classpath("dev.architectury:architectury-pack200:0.1.3") }
}

plugins {
    java
    id("gg.essential.loom") version "1.10.36"
}

val mc = project.name
version = property("mod_version") as String
base.archivesName = "viento-hud-$mc"

repositories {
    maven("https://maven.minecraftforge.net/") { name = "Forge" }
    mavenCentral()
}

loom {
    forge.pack200Provider.set(Pack200Adapter())
}

dependencies {
    "minecraft"("com.mojang:minecraft:$mc")
    "mappings"("de.oceanlabs.mcp:mcp_stable:${property("mappings")}")
    "forge"("net.minecraftforge:forge:${property("forge_version")}")
}

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

sourceSets.main {
    java.srcDir(rootDir.resolve("src/main/java"))
    resources.srcDir(rootDir.resolve("src/main/resources"))
}

// The old games want .lang files; they are made from the same json files as in the newer HUD.
val lang = tasks.register("vientoLang") {
    val from = rootDir.resolve("src/lang")
    val to = layout.buildDirectory.dir("generated/lang")
    val upper = mc == "1.8.9"
    inputs.dir(from)
    outputs.dir(to)
    doLast {
        val dir = to.get().asFile.resolve("assets/viento-hud/lang").apply { mkdirs() }
        from.listFiles()!!.forEach { file ->
            var name = file.nameWithoutExtension
            // 1.8.9 wants "tr_TR", 1.11 and newer "tr_tr".
            if (upper) name = name.substringBefore('_') + "_" + name.substringAfter('_').uppercase()
            val map = groovy.json.JsonSlurper().parse(file, "UTF-8") as Map<*, *>
            dir.resolve("$name.lang").writeText(map.entries.joinToString("\n") { "${it.key}=${it.value}" } + "\n", Charsets.UTF_8)
        }
    }
}
sourceSets.main { resources.srcDir(lang) }

tasks.withType<JavaCompile>().configureEach {
    // The games run on Java 8.
    options.release = 8
    options.compilerArgs.add("-Xlint:-options")
    options.encoding = "UTF-8"
}

tasks.processResources {
    val values = mapOf("version" to project.version, "mc" to mc, "pack_format" to project.property("pack_format"))
    inputs.properties(values)
    filesMatching(listOf("mcmod.info", "pack.mcmeta")) { expand(values) }
}
