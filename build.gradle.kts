import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

val outputBuckets = mapOf(
    "clans" to setOf(
        ":buildserver",
        ":champions",
        ":clans",
        ":core",
        ":private:compatability",
        ":private:dungeons",
        ":private:events",
        ":private:modeldrawer",
        ":private:store",
        ":progression",
        ":shops",
    ),
    "champions" to setOf(
        ":champions",
        ":core",
        ":game",
        ":private:store",
        ":private:compatability"
    ),
)

@Suppress("DSL_SCOPE_VIOLATION")
plugins {
    java apply true
    `version-catalog` apply true
    id("com.gradleup.shadow") version "9.4.1" apply false // Building fat jar
    id("io.papermc.paperweight.userdev") version libs.versions.paperweight apply false // NMS Paper
    id("org.flywaydb.flyway") version "12.5.0" apply false // Flyway
    id("me.champeau.jmh") version "0.7.3" apply false // JMH micro-benchmarks
    id("org.sonarqube") version "7.3.0.8198" apply true
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    // Google's copy of Maven Central first, since Central rate-limits busy CI runners
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    mavenLocal()
    mavenCentral()
}

val jacocoVersion = libs.versions.jacoco.get()

val golemToken: String = providers.environmentVariable("GOLEM_PACKAGES_TOKEN")
    .orElse(providers.gradleProperty("golemPackagesToken")).getOrElse("")

subprojects {
    if (project.name == "private") {
        return@subprojects
    }

    repositories {
        // Google's copy of Maven Central first, since Central rate-limits busy CI runners. The plugin portal and Central
        // come last, so a library from another repository never waits on them, and the portal before Central: a busy
        // Central answers 429 rather than "not found", and Gradle would stop there before reaching the portal.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenLocal()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://oss.sonatype.org/content/repositories/snapshots/")
        maven("https://mvn.lumine.io/repository/maven-public/")
        maven("https://repo.xenondevs.xyz/releases")
        maven("https://repo.spongepowered.org/maven/")
        maven("https://repo.opencollab.dev/maven-releases/")
        maven("https://mvn.lib.co.nz/public")
        maven("https://jitpack.io")
        maven("https://repo.viaversion.com")
        maven("https://repo.opencollab.dev/main/")
        maven("https://repo.codemc.io/repository/maven-releases/")
        maven("https://repo.codemc.io/repository/maven-snapshots/")
        maven("https://repo.opencollab.dev/main/")
        maven("https://repo.polar.top/repository/polar/")
        maven("https://repo.minehub.live/releases")
        maven("https://mvn.lib.co.nz/public/")
        maven {
          url =  uri("http://repo.mykindos.me:8081/repository/maven-public/")
            isAllowInsecureProtocol = true
        }
        // Golem is in a private package, so reading it takes a GitHub token with read:packages. One published to the local
        // Maven folder comes first.
        exclusiveContent {
            forRepositories(mavenLocal(), maven("https://maven.pkg.github.com/betterpvp/Golem") {
                name = "Golem"
                credentials {
                    username = "token"
                    password = golemToken
                }
            })
            filter { includeGroup("dev.brauw.golem") }
        }
        gradlePluginPortal()
        mavenCentral()
    }

    // Set java language version
    plugins.apply("java-library")
    plugins.apply("com.gradleup.shadow")
    java {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    }

    // Shadow
    tasks.withType<ShadowJar>().configureEach {
        relocate("com.github.benmanes.caffeine", "me.mykindos.betterpvp.caffeine")
        relocate("com.jeff_media.morepersistentdatatypes", "me.mykindos.morepersistentdatatypes")
        relocate("io.nats", "me.mykindos.betterpvp.nats")
        archiveBaseName.set(project.name)
        archiveVersion.set("")
        archiveClassifier.set("")
        destinationDirectory.set(file("$rootDir/build/"))
        mergeServiceFiles()
        duplicatesStrategy = DuplicatesStrategy.INCLUDE // required for flywayg
    }

    // A separate task, because a shadowJar restored from the build cache skips its own actions
    val shadowJar = tasks.named<ShadowJar>("shadowJar")
    outputBuckets.filterValues { project.path in it }.keys.forEach { bucket ->
        val copyToBucket = tasks.register<Copy>("copyShadowJarTo${bucket.replaceFirstChar(Char::titlecase)}") {
            from(shadowJar)
            into(rootDir.resolve("build/$bucket"))
        }
        shadowJar.configure { finalizedBy(copyToBucket) }
    }

    tasks.assemble.configure {
        dependsOn(tasks.withType<ShadowJar>())
    }

    // Tests that read the repository's other files (charts, another module's migrations) resolve them from here,
    // so they don't depend on how deep their module sits
    tasks.withType<Test>().configureEach {
        systemProperty("repo.root", rootDir.absolutePath)
    }

    tasks.withType<JavaCompile>().configureEach {
        options.compilerArgs.add("-Xlint:deprecation")
    }

    // Lists each <name>-migrations folder's migrations in its versions.list, so a server can tell from the history
    // tables alone that a module has nothing to apply and skip Flyway (core's SchemaMigrator)
    val migrationResources = layout.projectDirectory.dir("src/main/resources")
    val migrationFiles = fileTree(migrationResources) { include("*-migrations/**/V*__*.sql") }
    val migrationVersions = tasks.register("migrationVersions") {
        val output = layout.buildDirectory.dir("generated/migration-versions")
        inputs.files(migrationFiles).withPropertyName("migrations")
        outputs.dir(output)
        doLast {
            val root = output.get().asFile
            root.deleteRecursively()
            val paths = mutableListOf<String>()
            migrationFiles.visit { if (!isDirectory) paths += relativePath.pathString }
            paths.groupBy({ it.substringBefore('/') }, { it.substringAfter('/') }).forEach { (folder, files) ->
                root.resolve("$folder/versions.list").apply {
                    parentFile.mkdirs()
                    writeText(files.sorted().joinToString("\n", postfix = "\n"))
                }
            }
        }
    }
    the<SourceSetContainer>()["main"].resources.srcDir(migrationVersions)


    // Make tests use JUnit
    tasks {
        test {
            useJUnitPlatform()
            // Each booted test server holds MockBukkit's 26.3 registries, and Clans boots hundreds of them in one JVM,
            // which outgrows Gradle's 512 MB default
            maxHeapSize = "2g"
            // A test JVM lives a minute or two, mostly loading classes and booting servers, and the optimising
            // compiler's work never pays back in that time. Clans' tests ran about a tenth faster without it.
            jvmArgs("-XX:TieredStopAtLevel=1")
            // Core and Clans have the most tests and finish last, so each runs them in two JVMs, or in -PtestForks,
            // which CI raises on the runners that test one of them alone. One when the feature doc is being
            // rewritten, so two JVMs don't write it at once.
            if (project.name in setOf("core", "clans") && !providers.gradleProperty("updateFeatureDocs").isPresent) {
                maxParallelForks = providers.gradleProperty("testForks").map(String::toInt).getOrElse(2)
            }
            // The plugins' role tests check their section of this doc, and -PupdateFeatureDocs rewrites it
            if (project.name in setOf("champions", "clans", "game", "progression", "shops")) {
                inputs.files(rootProject.file("docs/features-by-role.md")).withPropertyName("featuresByRole")
                systemProperty("featureDocs.file", rootProject.file("docs/features-by-role.md").absolutePath)
                systemProperty("featureDocs.update", providers.gradleProperty("updateFeatureDocs").isPresent)
            }
        }


    }

    plugins.apply("jacoco")
    extensions.configure<JacocoPluginExtension> {
        toolVersion = jacocoVersion
    }

    // Reads whatever test and networkTest left behind, since networkTest only runs where Docker is
    val mainClassesDirs = the<SourceSetContainer>()["main"].output.classesDirs
    tasks.named<JacocoReport>("jacocoTestReport") {
        mustRunAfter(tasks.withType<Test>())
        executionData.setFrom(fileTree(layout.buildDirectory.dir("jacoco")).include("*.exec"))
        classDirectories.setFrom(mainClassesDirs.asFileTree.matching { exclude("**/database/jooq/**") })
        reports {
            xml.required.set(true)
            xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/jacocoTestReport.xml"))
            html.required.set(true)
        }
    }

}

// The jars the server image holds. docker/server/stage.sh takes them from build/clans, so building only these skips
// the services, the proxy and Game. The private modules count when private/ is checked out.
tasks.register("clansJars") {
    description = "Builds the plugin jars of the server image into build/clans."
    group = "build"
    dependsOn(outputBuckets.getValue("clans").mapNotNull { findProject(it) }.map { "${it.path}:shadowJar" })
}

tasks.register("coverageFloors") {
    description = "Fails when line coverage drops below a module's floor in <module>/coverage-floor, and shows its " +
            "target from <module>/coverage-target."
    group = "verification"
    val modules = subprojects.filter { it.name != "private" }
    dependsOn(modules.map { "${it.path}:jacocoTestReport" })
    val reports = modules.associate {
        it.name to it.layout.buildDirectory.file("reports/jacoco/jacocoTestReport.xml").get().asFile
    }
    val moduleDirs = modules.associate { it.name to it.projectDir }
    inputs.files(modules.flatMap { listOf(it.file("coverage-floor"), it.file("coverage-target")) }.filter { it.isFile })
    val summaryFile = layout.buildDirectory.file("reports/coverage/summary.md").get().asFile
    doLast {
        val floors = ModuleLimits.load(moduleDirs, "coverage-floor")
        val targets = ModuleLimits.load(moduleDirs, "coverage-target")
        val rows = CoverageFloors.check(reports, floors, targets, summaryFile)
        logger.lifecycle(summaryFile.readText())
        val failed = rows.filter { it.failed }.map { it.name }
        if (failed.isNotEmpty()) {
            throw GradleException("Line coverage is below the floor for: ${failed.joinToString()}")
        }
    }
}

tasks.register("newCodeCoverage") {
    description = "Fails when tests run too few of the lines added since -PcoverageBase (default: origin/camps/main)."
    group = "verification"
    val modules = subprojects.filter { it.name != "private" }
    dependsOn(modules.map { "${it.path}:jacocoTestReport" })
    val reports = modules.associate {
        it.projectDir to it.layout.buildDirectory.file("reports/jacoco/jacocoTestReport.xml").get().asFile
    }
    val root = rootDir
    val base = providers.gradleProperty("coverageBase").getOrElse("origin/camps/main")
    val summaryFile = layout.buildDirectory.file("reports/coverage/new-code.md").get().asFile
    doLast {
        val result = NewCodeCoverage.check(root, reports, base, summaryFile)
        logger.lifecycle(summaryFile.readText())
        if (result.failed) {
            throw GradleException("Tests run ${result.covered} of the ${result.total} new lines, below " +
                    "${NewCodeCoverage.MINIMUM}%. Boot the plugin with its harness and test the new code's flow.")
        }
    }
}

tasks.register("diAllowlist") {
    description = "Fails when a main source outside di-allowlist imports Guice or Reflections, calls getInjector(), " +
            "or looks services up through getPlugin(...).getServices() or a static field, and when one outside " +
            "plugin-lookup-allowlist looks a plugin up with getPlugin(...). " +
            "-PupdateDiAllowlist drops the entries that are free of them."
    group = "verification"
    val root = rootDir
    val moduleDirs = subprojects.map { it.projectDir }
    val summaryFile = layout.buildDirectory.file("reports/di/summary.md").get().asFile
    val lookupSummaryFile = layout.buildDirectory.file("reports/di/plugin-lookups.md").get().asFile
    val update = providers.gradleProperty("updateDiAllowlist").isPresent
    doLast {
        val result = DiAllowlist.check(root, moduleDirs, summaryFile)
        logger.lifecycle(summaryFile.readText())
        val lookups = PluginLookupAllowlist.check(root, moduleDirs, lookupSummaryFile)
        logger.lifecycle(lookupSummaryFile.readText())
        val failures = buildList {
            if (result.unlisted.isNotEmpty()) {
                add("Guice, getInjector(), Reflections or a service locator in files outside di-allowlist: " +
                        result.unlisted.joinToString() + ". Use Dagger instead.")
            }
            if (lookups.unlisted.isNotEmpty()) {
                add("Plugin lookups in files outside ${PluginLookupAllowlist.FILE}: " +
                        lookups.unlisted.joinToString() + ". Take the plugin through the constructor instead.")
            }
        }
        if (failures.isNotEmpty()) {
            throw GradleException(failures.joinToString("\n"))
        }
        if (update) {
            DiAllowlist.drop(root, result.clean)
            result.clean.forEach { logger.lifecycle("di: dropped $it") }
            PluginLookupAllowlist.drop(root, lookups.clean)
            lookups.clean.forEach { logger.lifecycle("di: dropped $it from ${PluginLookupAllowlist.FILE}") }
        }
    }
}

sonar {
    properties {
        property("sonar.projectKey", "Mykindos_BetterPvP")
        property("sonar.organization", "mykindos")
        property("sonar.exclusions", "*.sql")
    }
}


