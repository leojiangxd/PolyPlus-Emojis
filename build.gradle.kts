@file:Suppress("UnstableApiUsage")

import dev.detekt.gradle.Detekt
import dev.kikugie.loomx.LoomCompatDependencyExtension
import dev.kikugie.loomx.LoomCompatProjectExtension
import dev.kikugie.stonecutter.build.StonecutterBuildExtension
import net.fabricmc.loom.api.LoomGradleExtensionAPI
import net.ltgt.gradle.errorprone.errorprone
import net.ornithemc.ploceus.api.PloceusGradleExtensionApi
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.getByName
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    java
    `maven-publish`
    kotlin("jvm")
    id("dev.kikugie.loom-back-compat")
    id("net.fabricmc.fabric-loom-remap") version "1.19-SNAPSHOT" apply false
    id("ploceus") version "1.17.4" apply false
    id("me.modmuss50.mod-publish-plugin")
    id("dev.detekt") version "2.0.0-alpha.6"
    id("net.ltgt.errorprone") version "5.1.1"
    checkstyle
}

val stonecutter = extensions.getByName("stonecutter") as StonecutterBuildExtension
val loomx = extensions.getByType<LoomCompatProjectExtension>()
val mcVersion = stonecutter.current.version
val isOrnithe = mcVersion == "1.8.9"
val loader = if (isOrnithe) "ornithe" else "fabric"
val ploceus = if (isOrnithe) {
    pluginManager.apply("net.fabricmc.fabric-loom-remap")
    pluginManager.apply("ploceus")

    configurations.configureEach {
        exclude(group = "org.lwjgl.lwjgl")
    }

    extensions.getByType<PloceusGradleExtensionApi>().apply {
        setIntermediaryGeneration(2)
    }
} else {
    null
}

run {
    val (version, loader) = stonecutter.current.project.split("-", limit = 2)
    stonecutter.properties.tags(version, loader)
}

fun optionalProperty(vararg names: String): String? =
    names.firstNotNullOfOrNull { name -> findProperty(name)?.toString()?.takeIf { it.isNotBlank() } }

val minecraftPredicate = property("mod.mc_compat") as String

val fabricLoaderVersion = property("deps.fabric_loader") as String
val fabricLanguageKotlinVersion = property("deps.fabric_language_kotlin") as String
val kotlinVersion = property("deps.kotlin") as String
val mixinExtrasVersion = property("deps.mixin_extras") as String
val junitVersion = property("deps.junit") as String

val flkProvidedModules = setOf(
    "org.jetbrains.kotlinx:kotlinx-serialization-core-jvm",
    "org.jetbrains.kotlinx:kotlinx-serialization-json-jvm",
    "org.jetbrains.kotlinx:kotlinx-serialization-cbor-jvm",
    "org.jetbrains.kotlinx:kotlinx-io-core-jvm",
    "org.jetbrains.kotlinx:kotlinx-io-bytestring-jvm",
)

group = property("mod.group") as String
version = "${property("mod.version")}+${stonecutter.current.version}"
base.archivesName = property("mod.id") as String
val oneconfigVersion = property("deps.oneconfig") as String

repositories {
    if (isOrnithe) {
        exclusiveContent {
            forRepository { mavenCentral() }
            filter { includeGroup("org.lwjgl") }
        }
    }
    fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) { name = alias } }
        filter { groups.forEach(::includeGroup) }
    }

    mavenCentral()
    google()
    maven("https://repo.polyfrost.org/releases")
    maven("https://repo.polyfrost.org/snapshots")
    maven("https://redirector.kotlinlang.org/maven/compose-dev") {
        content { includeGroupAndSubgroups("org.jetbrains") }
    }
    maven("https://maven.cloverclient.com/releases")
    maven("https://jitpack.io") {
        content { includeGroupAndSubgroups("com.github") }
    }
    maven("https://maven.fabricmc.net/") {
        content { includeGroupAndSubgroups("net.fabricmc") }
    }
    maven("https://central.sonatype.com/repository/maven-snapshots") {
        content { includeGroup("net.kyori") }
    }
    // OneConfig's transitive dependencies
    strictMaven("https://maven.terraformersmc.com/releases/", "TerraformersMC", "com.terraformersmc")
    strictMaven("https://api.modrinth.com/maven", "Modrinth", "maven.modrinth")
    mavenLocal()
}

val flkProvidedVersions: Map<String, String> = run {
    configurations.detachedConfiguration(
        dependencies.create("net.fabricmc:fabric-language-kotlin:$fabricLanguageKotlinVersion"),
    ).resolvedConfiguration.resolvedArtifacts
        .map { it.moduleVersion.id }
        .filter { "${it.group}:${it.name}" in flkProvidedModules }
        .associate { "${it.group}:${it.name}" to it.version }
        .also { resolved ->
            val missing = flkProvidedModules - resolved.keys
            check(missing.isEmpty()) {
                "fabric-language-kotlin $fabricLanguageKotlinVersion no longer ships $missing; " +
                        "drop them from flkProvidedModules so they get bundled again"
            }
        }
}

configurations.all {
    resolutionStrategy.eachDependency {
        flkProvidedVersions["${requested.group}:${requested.name}"]?.let { useVersion(it) }
        // OneConfig 1.2.0 for 26.2 declares a snapshot that Sonatype has since purged; the
        // release build targets the same game range. This mod never touches this API directly.
        if (requested.group == "net.kyori" && requested.name == "adventure-platform-fabric" && requested.version == "7.0.0-SNAPSHOT") {
            useVersion("7.0.0")
        }
    }
}

if (isOrnithe) {
    sourceSets.main {
        val excluded = listOf("**/mixin/MixinGuiMessage.java")
        java.exclude(excluded)
        kotlin.exclude(excluded)
    }
}

val javaVersion = when {
    isOrnithe || stonecutter.current.parsed >= "26.1" -> 25
    else -> 21
}

configure<KotlinJvmExtension> {
    jvmToolchain(javaVersion)
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)

    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(javaVersion)
    }
}

val loomExt = extensions.getByName<LoomGradleExtensionAPI>("loom")

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")

    if (isOrnithe) {
        mappings(ploceus!!.featherMappings(property("feather_build") as String))
        modImplementation("net.ornithemc.osl-gen2:core:${property("deps.osl_core")}")
        modImplementation("net.ornithemc.osl-gen2:keybinds:${property("deps.osl_keybinds")}")
    } else {
        dependencies.extensions.getByType<LoomCompatDependencyExtension>().applyMojangMappings()
    }

    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")
    annotationProcessor("io.github.llamalad7:mixinextras-common:$mixinExtrasVersion")

    if (!isOrnithe) {
        modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    }
    modImplementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    // This is a library, not a traditional mod. It must not use modRuntimeOnly,
    // or it does not get properly loaded into the test environment on 1.21.x.
    runtimeOnly("net.fabricmc:fabric-language-kotlin:$fabricLanguageKotlinVersion")

    modImplementation("org.polyfrost.oneconfig:$mcVersion-$loader:$oneconfigVersion") {
        // Loom strips the nested Kotlin jars from a remapped copy, so the plain copy above must stay the only candidate
        exclude(group = "net.fabricmc", module = "fabric-language-kotlin")
    }
    for ((module, version) in flkProvidedVersions) {
        compileOnly("$module:$version")
        testCompileOnly("$module:$version")
    }

    testImplementation("org.junit.jupiter:junit-jupiter:$junitVersion")
    testImplementation("net.fabricmc:fabric-loader-junit:$fabricLoaderVersion")

    errorprone("com.google.errorprone:error_prone_core:${property("deps.errorprone")}")
}

tasks.withType<JavaCompile>().configureEach {
    options.errorprone {
        disableAllChecks = true
        error("UnnecessarilyFullyQualified")
    }
    val sourceSetName = sourceSets.find { it.compileJavaTaskName == name }!!.name
    finalizedBy("checkstyle${sourceSetName.capitalize()}")
}

abstract class KotlinCompileLimit : BuildService<BuildServiceParameters.None>

val kotlinCompileLimit = gradle.sharedServices.registerIfAbsent("kotlinCompileLimit", KotlinCompileLimit::class) {
    maxParallelUsages = 3
}

tasks.withType<KotlinCompile>().configureEach {
    usesService(kotlinCompileLimit)
}

// the enabled Detekt rules need type resolution, which only the per-compilation tasks have
tasks.named<Detekt>("detekt") {
    enabled = false
    dependsOn(tasks.withType<Detekt>().matching { it.name != "detekt" && !it.name.endsWith("SourceSet") })
}

loomExt.uncompressNestedJars = true

val modId = property("mod.id") as String
loomExt.decompilerOptions.named("vineflower") {
    options.put("mark-corresponding-synthetics", "1") // Adds names to lambdas - useful for mixins
}

val modOutputGroup = sourceSets.main.get().output
    .let { files(it.classesDirs, it.resourcesDir) }
    .joinToString(File.pathSeparator) { it.absolutePath }

loomExt.runs.configureEach {
    ideConfigGenerated(true)
    // Shares the run directory between modern versions; 1.8.9 rewrites options.txt in a format they can't read
    runDir(if (isOrnithe) "../../run/ornithe" else "../../run")
    vmArg("-Dfabric.classPathGroups=$modOutputGroup")
}
loomExt.runs.named("client") {
    client()
    if (isOrnithe && System.getProperty("os.name").startsWith("Mac")) vmArg("-XstartOnFirstThread")
}

tasks.test {
    useJUnitPlatform()
    systemProperty("fabric.classPathGroups", modOutputGroup)
    testLogging {
        showStackTraces = true
        exceptionFormat = TestExceptionFormat.FULL
    }
}

tasks.withType<ProcessResources>().configureEach {
    val isOrnithe = isOrnithe // required for configuration cache
    if (!isOrnithe) exclude("assets/minecraft/font/default.json")
    val modId = modId // required for configuration cache
    val modName = project.property("mod.name") as String
    val modVersion = project.property("mod.version") as String
    val minecraftPredicate = minecraftPredicate // required for configuration cache
    val oneconfigVersion = oneconfigVersion // required for configuration cache
    inputs.property("modId", modId)
    inputs.property("modName", modName)
    inputs.property("modVersion", modVersion)
    inputs.property("minorMcVersion", minecraftPredicate)
    inputs.property("oneconfigVersion", oneconfigVersion)
    filesMatching("fabric.mod.json") {
        if (isOrnithe) filter { line ->
            line.takeUnless { "\"fabric-api\"" in it }?.replace("\"java\": \">=21\"", "\"java\": \">=25\"")
        }
        expand(
            mapOf(
                "mod_id" to modId,
                "mod_name" to modName,
                "mod_version" to modVersion,
                "mod_description" to "Standalone version of the PolyPlus chat emoji",
                "minor_mc_version" to minecraftPredicate,
                "oneconfig_version" to oneconfigVersion,
            ),
        )
    }
    filesMatching("mixins.*.json") {
        expand("id" to modId)
    }
}

tasks.named<Jar>("sourcesJar") {
    exclude("**/*.png")
    exclude("assets/**")
}

tasks.matching { it.name == "createMinecraftArtifacts" }.configureEach {
    dependsOn("stonecutterGenerate")
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds mod jars and copies results to `build/libs/{mod version}/`"

    inputs.property("version", project.property("mod.version"))
    from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
    into(rootProject.layout.buildDirectory.dir("libs/${project.property("mod.version")}"))
}

val modVersion = property("mod.version") as String

// these intentionally support multiple different properties, do not remove
val modrinthId = optionalProperty("oneconfig.publish.modrinth", "publish.modrinth")
val modrinthToken = optionalProperty("oneconfig.publish.modrinth.token", "publish.modrinth.token", "modrinth.token")
val curseforgeId = optionalProperty("oneconfig.publish.curseforge", "publish.curseforge")
val curseforgeToken = optionalProperty("oneconfig.publish.curseforge.token", "publish.curseforge.token", "curseforge.token")

val minecraftVersion = (property("mod.mc_releases") as String).split(",").map { it.trim() }
val changelogFile = rootProject.file("CHANGELOG.md")

fun currentChangelogSection(): String? {
    if (!changelogFile.exists()) return null
    val headingPattern = Regex("^##\\s+\\[?v?" + Regex.escape(modVersion) + "]?(\\s.*)?$")
    val lines = changelogFile.readLines()
    val start = lines.indexOfFirst { headingPattern.matches(it.trimEnd()) }
    if (start < 0) return null
    val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("## ") } ?: lines.size
    val section = lines.subList(start + 1, end)
    if (section.none { it.isNotBlank() && !it.trimStart().startsWith("#") }) return null
    return section.joinToString("\n").trim()
}

val validateChangelog = tasks.register("validateChangelog") {
    description = "Validates that the changelog is written for the current version."
    doLast {
        if (currentChangelogSection() == null) {
            throw GradleException("Changelog for version $modVersion not found.")
        }
    }
}

tasks.matching { it.name == "publishMods" || it.name == "publishModrinth" || it.name == "publishCurseforge" }.configureEach {
    dependsOn(validateChangelog)
}

publishMods {
    file = loomx.modJar.flatMap { it.archiveFile }

    displayName = modVersion
    version = "v$modVersion"
    changelog = providers.provider { currentChangelogSection() ?: throw GradleException("Changelog for version $modVersion not found.") }
    type = STABLE

    modLoaders.add(loader)

    dryRun = modrinthId == null || modrinthToken == null || (curseforgeId != null && curseforgeToken == null)

    if (modrinthId != null) {
        modrinth {
            projectId = modrinthId
            accessToken = modrinthToken.orEmpty()

            minecraftVersions.addAll(minecraftVersion)

            requires("oneconfig")
            requires("fabric-language-kotlin")
        }
    }

    if (curseforgeId != null && !isOrnithe) {
        curseforge {
            projectId = curseforgeId
            accessToken = curseforgeToken.orEmpty()

            minecraftVersions.addAll(minecraftVersion)
            client = true

            requires("oneconfig")
            requires("fabric-language-kotlin")
        }
    }
}

val snapshotRelease = modVersion.endsWith("-SNAPSHOT")

publishing {
    repositories {
        val repoName = if (snapshotRelease) "snapshots" else "releases"
        maven("https://repo.polyfrost.org/$repoName") {
            name = repoName
            credentials {
                username = providers.gradleProperty("polyfrostRepoUsername")
                    .orElse(providers.environmentVariable("POLYFROST_REPO_USERNAME")).orNull
                password = providers.gradleProperty("polyfrostRepoToken")
                    .orElse(providers.environmentVariable("POLYFROST_REPO_TOKEN")).orNull
            }
            authentication { create<BasicAuthentication>("basic") }
        }
    }
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = modId
            if (snapshotRelease) version = "${modVersion.removeSuffix("-SNAPSHOT")}+$mcVersion-SNAPSHOT"
            artifact(loomx.modJar.flatMap { it.archiveFile })
            artifact(loomx.modSourcesJar.flatMap { it.archiveFile }) { classifier = "sources" }
        }
    }
}
