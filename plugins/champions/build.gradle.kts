import org.gradle.kotlin.dsl.support.serviceOf

plugins {
    id("org.flywaydb.flyway")
    id("io.papermc.paperweight.userdev")
    id("jooqdynamic")
}

version = "1.0.0"
group = "me.mykindos.betterpvp.champions"
description = "Champions plugin for BetterPvP"

dependencies {
    compileOnly(libs.bundles.paper)
    paperweight.paperDevBundle(libs.versions.paper)

    compileOnly(libs.libsdisguises)
    compileOnly(project(":core"))
    compileOnly(project(":progression"))
    compileOnly(project(":shops"))
    compileOnly(libs.packetevents)
    compileOnly(libs.modelengine)

    // Core loads the Dagger runtime for every plugin
    compileOnly(libs.dagger)
    compileOnly(libs.jakarta.inject)
    annotationProcessor(libs.dagger.compiler)

    annotationProcessor(libs.lombok)
    compileOnly(libs.lombok)

    testImplementation(libs.bundles.test)
    testImplementation(project(":core"))
    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.dagger)
    // For test components that build Champions' real graph and hand out its multibound sets. The generated
    // component reaches types of the optional plugins through core's services.
    testAnnotationProcessor(libs.dagger.compiler)
    testCompileOnly(libs.packetevents)
    testImplementation("org.mockito:mockito-core:5.23.0")
    // Some skills are built with classes of the optional plugins Champions compiles against, so the real component
    // needs them to create every skill
    testRuntimeOnly(libs.libsdisguises)
    testRuntimeOnly(libs.packetevents)
    testRuntimeOnly(libs.modelengine)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// jooqdynamic keeps jOOQ off the runtime classpath, since core ships it, so tests that load jOOQ types add it here
val jooqTestRuntime: Configuration = configurations.detachedConfiguration(
    project.dependencies.create(
        extensions.getByType<VersionCatalogsExtension>().named("libs")
            .findLibrary("jooq").orElseThrow().get().toString()))

tasks.test {
    classpath += jooqTestRuntime
    // AugmentsDocTest checks this overview of the catalogue, and -PupdateFeatureDocs rewrites it
    inputs.files(rootProject.file("docs/augments.md")).withPropertyName("augmentsDoc")
}

// The server is only compiled against, as in Clans. Some skills load its game classes, but its service files would
// replace MockBukkit's, so the server jar is unpacked without them and put after MockBukkit.
val serverForTests: Configuration by configurations.creating
paperweight {
    addServerDependencyTo = configurations.named(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME)
        .zip(configurations.named("serverForTests")) { compile, tests -> setOf(compile, tests) }
}
val serverClassesForTests = tasks.register<Sync>("serverClassesForTests") {
    val archives = project.serviceOf<ArchiveOperations>()
    val server = configurations.getByName("serverForTests").elements
    from(server.map { jars -> jars.filter { it.asFile.name == "mappedServerJar.jar" }.map { archives.zipTree(it) } })
    exclude("META-INF/**")
    into(layout.buildDirectory.dir("server-classes-for-tests"))
}
tasks.test {
    classpath += files(serverClassesForTests)
}
