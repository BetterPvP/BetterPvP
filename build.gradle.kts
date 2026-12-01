import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

val outputBuckets = mapOf(
    "clans" to setOf(
        ":champions",
        ":clans",
        ":core",
        ":private:compatability",
        ":private:dungeons",
        ":private:events",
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

    tasks.withType<JavaCompile>().configureEach {
        options.compilerArgs.add("-Xlint:deprecation")
    }


    // Make tests use JUnit
    tasks {
        test {
            useJUnitPlatform()
            // The plugins' role tests check their section of this doc, and -PupdateFeatureDocs rewrites it
            if (project.name in setOf("champions", "clans", "game", "progression", "shops")) {
                inputs.files(rootProject.file("docs/features-by-role.md")).withPropertyName("featuresByRole")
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

tasks.register("guiceCeilings") {
    description = "Fails when a module uses Guice on more lines than its ceiling in <module>/guice-ceiling. " +
            "-PupdateGuiceCeilings lowers the ceilings to the current counts."
    group = "verification"
    val moduleDirs = subprojects.associate { it.name to it.projectDir }
    val summaryFile = layout.buildDirectory.file("reports/guice/summary.md").get().asFile
    val update = providers.gradleProperty("updateGuiceCeilings").isPresent
    doLast {
        val rows = GuiceCeilings.check(moduleDirs, summaryFile)
        logger.lifecycle(summaryFile.readText())
        val over = rows.filter { it.over }.map { it.module }
        if (over.isNotEmpty()) {
            throw GradleException("More Guice than the ceiling allows in: ${over.joinToString()}. Use Dagger instead.")
        }
        val below = rows.filter { it.stale }
        if (update) {
            GuiceCeilings.lower(moduleDirs, below)
            below.forEach { logger.lifecycle("guice: lowered ${it.module} to ${it.count}") }
        } else {
            below.forEach {
                logger.lifecycle("guice: ${it.module} ${it.count} (ceiling ${it.ceiling}), " +
                        "run ./gradlew guiceCeilings -PupdateGuiceCeilings to lower it")
            }
        }
    }
}

tasks.register("diAllowlist") {
    description = "Fails when a main source outside di-allowlist imports Guice or Reflections, calls getInjector(), " +
            "or looks services up through getPlugin(...).getServices() or a static field. " +
            "-PupdateDiAllowlist drops the entries that are free of them."
    group = "verification"
    val root = rootDir
    val moduleDirs = subprojects.map { it.projectDir }
    val summaryFile = layout.buildDirectory.file("reports/di/summary.md").get().asFile
    val update = providers.gradleProperty("updateDiAllowlist").isPresent
    doLast {
        val result = DiAllowlist.check(root, moduleDirs, summaryFile)
        logger.lifecycle(summaryFile.readText())
        if (result.unlisted.isNotEmpty()) {
            throw GradleException("Guice, getInjector(), Reflections or a service locator in files outside di-allowlist: " +
                    result.unlisted.joinToString() + ". Use Dagger instead.")
        }
        if (update) {
            DiAllowlist.drop(root, result.clean)
            result.clean.forEach { logger.lifecycle("di: dropped $it") }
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


