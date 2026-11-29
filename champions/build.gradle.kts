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
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// jooqdynamic keeps jOOQ off the runtime classpath, since core ships it, so tests that load jOOQ types add it here
val jooqTestRuntime: Configuration = configurations.detachedConfiguration(
    project.dependencies.create(
        extensions.getByType<VersionCatalogsExtension>().named("libs")
            .findLibrary("jooq").orElseThrow().get().toString()))

tasks.test {
    classpath += jooqTestRuntime
}
