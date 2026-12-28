import net.fabricmc.loom.api.LoomGradleExtensionAPI

plugins {
    id("net.fabricmc.fabric-loom") version "1.19-SNAPSHOT" apply false
}

/** Fabric API, first and last game version the jar runs on, Java, name table of Forge (only while Forge used its own names). */
class Target(val api: String, val from: String, val to: String, val java: Int, val srg: String? = null)

val mc = stonecutter.current.version
val target = mapOf(
    "1.16.5" to Target("0.42.0+1.16", "1.16.2", "1.16.5", 8, "1.16.5-20210115.111550"),
    "1.17.1" to Target("0.46.1+1.17", "1.17", "1.17.1", 16, "1.17.1-20210706.113038"),
    "1.18.1" to Target("0.46.6+1.18", "1.18", "1.18.1", 17, "1.18.1-20211210.034407"),
    "1.18.2" to Target("0.77.0+1.18.2", "1.18.2", "1.18.2", 17, "1.18.2-20220404.173914"),
    "1.19" to Target("0.58.0+1.19", "1.19", "1.19", 17, "1.19-20220607.102129"),
    "1.19.2" to Target("0.77.0+1.19.2", "1.19.1", "1.19.2", 17, "1.19.2-20220805.130853"),
    "1.19.3" to Target("0.76.1+1.19.3", "1.19.3", "1.19.3", 17, "1.19.3-20221207.122022"),
    "1.19.4" to Target("0.87.2+1.19.4", "1.19.4", "1.19.4", 17, "1.19.4-20230314.122934"),
    "1.20.1" to Target("0.92.13+1.20.1", "1.20", "1.20.1", 17, "1.20.1-20230612.114412"),
    "1.20.2" to Target("0.91.6+1.20.2", "1.20.2", "1.20.2", 17, "1.20.2-20230921.100330"),
    "1.20.4" to Target("0.97.3+1.20.4", "1.20.3", "1.20.4", 17, "1.20.4-20231207.112700"),
    "1.20.6" to Target("0.100.8+1.20.6", "1.20.5", "1.20.6", 21),
    "1.21.1" to Target("0.116.19+1.21.1", "1.21", "1.21.1", 21),
    "1.21.3" to Target("0.114.1+1.21.3", "1.21.2", "1.21.3", 21),
    "1.21.4" to Target("0.119.4+1.21.4", "1.21.4", "1.21.4", 21),
    "1.21.5" to Target("0.128.2+1.21.5", "1.21.5", "1.21.5", 21),
    "1.21.8" to Target("0.136.1+1.21.8", "1.21.6", "1.21.8", 21),
    "1.21.10" to Target("0.138.4+1.21.10", "1.21.9", "1.21.10", 21),
    "1.21.11" to Target("0.141.7+1.21.11", "1.21.11", "1.21.11", 21),
    "26.1.2" to Target("0.155.5+26.1.2", "26.1", "26.1.99", 25),
    "26.2" to Target("0.161.2+26.2", "26.2", "26.2.99", 25),
    "26.3" to Target("0.170.0+26.3", "26.3", "26.3.99", 25),
    "26.4.1" to Target("0.170.1+26.4.1", "26.4", "26.4.99", 25),
).getValue(mc)

// Forge 1.20.6 has a Mixin that does not know Java 21 yet, and nothing here needs more than 17.
val release = minOf(target.java, 17)

// 26.x is not obfuscated; older versions are compiled with Mojang's names and remapped.
val remap = target.java < 25
apply(plugin = if (remap) "net.fabricmc.fabric-loom-remap" else "net.fabricmc.fabric-loom")

version = property("mod_version") as String
group = property("maven_group") as String
the<BasePluginExtension>().archivesName = "viento-hud-$mc"

repositories {
    exclusiveContent {
        forRepository { maven("https://maven.minecraftforge.net/") }
        filter { includeGroup("de.oceanlabs.mcp") }
    }
}

// Forge's and NeoForge's @Mod annotation, only to compile against.
val stubs = the<SourceSetContainer>().create("stubs") { java.setSrcDirs(listOf(rootProject.file("stubs"))) }

dependencies {
    "compileOnly"(stubs.output)
    val mod = if (remap) "modImplementation" else "implementation"
    "minecraft"("com.mojang:minecraft:$mc")
    if (remap) "mappings"(project.the<LoomGradleExtensionAPI>().officialMojangMappings())
    mod("net.fabricmc:fabric-loader:${property("loader_version")}")
    mod("net.fabricmc.fabric-api:fabric-api:${target.api}")
}

// Newer Fabric Mixin declares @Redirect(at) as a list, and the MixinExtras inside Forge 1.21.10+ crashes on that.
// Compiled against 0.16 the annotation is written the way every loader reads. (The game uses its loader's own Mixin.)
configurations.named("compileClasspath") { resolutionStrategy.force("net.fabricmc:sponge-mixin:0.16.4+mixin.0.8.7") }

tasks.named<ProcessResources>("processResources") {
    val values = mapOf(
        "version" to project.version, "java" to release,
        // Fabric API was called "fabric" until 0.59 (1.19.2); the later builds up to 1.21 still answer to that name.
        "api" to if (mc.startsWith("1.16") || mc.startsWith("1.17") || mc.startsWith("1.18") || mc.startsWith("1.19")) "fabric" else "fabric-api",
        "mc" to ">=${target.from} <=${target.to}", "mcRange" to if (target.from == target.to) "[${target.from}]" else "[${target.from},${target.to}]",
    )
    inputs.properties(values)
    filesMatching(listOf("fabric.mod.json", "viento-hud.mixins.json", "META-INF/*.toml")) { expand(values) }
}

// The same classes for the other loaders. Fabric before 26 wants its own names (remapJar); NeoForge and new Forge
// use Mojang's names, which is the jar as compiled; Forge up to 1.20.4 wants "SRG" names. 26.x: one jar for all.
tasks.named<Jar>("jar") {
    manifest.attributes("MixinConfigs" to "viento-hud.mixins.json", "Implementation-Version" to project.version)
}
if (target.srg != null) {
    val srg = configurations.create("srg")
    dependencies.add("srg", "de.oceanlabs.mcp:mcp_config:${target.srg}@zip")
    val tool = configurations.create("srgTool")
    dependencies.add("srgTool", "net.fabricmc:tiny-remapper:0.15.0")
    dependencies.add("srgTool", "net.fabricmc:mapping-io:0.8.0")
    val forgeJar = tasks.register<JavaExec>("forgeJar") {
        val input = tasks.named<Jar>("jar").flatMap { it.archiveFile }
        val output = layout.buildDirectory.file("libs/viento-hud-$mc-$version-forge.jar")
        val names = configurations.named("compileClasspath")
        inputs.file(input)
        inputs.files(srg)
        inputs.file(rootProject.file("tools/SrgRemap.java"))
        outputs.file(output)
        classpath = tool
        mainClass = rootProject.file("tools/SrgRemap.java").path
        jvmArgs("-Xms32m", "-Xmx1200m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1") // several run at once
        argumentProviders.add {
            val loom = net.fabricmc.loom.LoomGradleExtension.get(project)
            listOf(input.get().asFile, output.get().asFile, srg.singleFile, loom.mappingConfiguration.tinyMappings, stonecutter.eval(mc, ">=1.17"))
                .map { it.toString() } + names.get().files.map { it.path }
        }
    }
    tasks.named("build") { dependsOn(forgeJar) }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = release
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "500"))
}

// Runs the finished jar in the real (production) game, see SelfTest.java. Used by selftest.ps1.
tasks.register<net.fabricmc.loom.task.prod.ClientProductionRunTask>("selfTest") {
    mods.from(configurations.detachedConfiguration(project.dependencies.create("net.fabricmc.fabric-api:fabric-api:${target.api}")).apply { isTransitive = false })
    // -Pviento.mods.<mc>=<folder>: also load the mods of a real profile.
    providers.gradleProperty("viento.mods.$mc").orNull?.let { mods.from(fileTree(it) { include("*.jar"); exclude("viento-hud*") }) }
    // All versions share one asset folder.
    mustRunAfter(rootProject.subprojects.map { "${it.path}:downloadAssets" })
    runDir = layout.buildDirectory.dir("selftest")
    javaLauncher = project.the<JavaToolchainService>().launcherFor {
        languageVersion = JavaLanguageVersion.of(if (target.java < 21) 21 else target.java)
    }
    // Mojang starts 26.3+ with this; without it the game can crash natively while loading.
    if (stonecutter.eval(mc, ">=26.3")) jvmArgs.add("-XX:StackShadowPages=32")
    // Strict check of our own mixins. Other mods have optional ones that fail it, and Sodium 0.5 refuses Loom's newer LWJGL.
    if (providers.gradleProperty("viento.mods.$mc").isPresent) jvmArgs.add("-Dsodium.checks.issue2561=false")
    else jvmArgs.add("-Dmixin.debug.countInjections=true")
    // -Pviento.jvm="-XX:..." adds options for one run.
    providers.gradleProperty("viento.jvm").orNull?.let { jvmArgs.addAll(it.split(" ")) }
    jvmArgs.addAll(
        "-Dviento.selftest=true", "-Xmx2G",
        "-Djava.io.tmpdir=$rootDir/.tmp", "-Djdk.net.unixdomain.tmpdir=$rootDir/.tmp", "-Duser.language=en", "-Duser.country=US",
    )
}
