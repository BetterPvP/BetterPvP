plugins {
    id("org.flywaydb.flyway")
    id("io.papermc.paperweight.userdev")
    id("jooqdynamic")
}

version = "1.0.0"
group = "me.mykindos.betterpvp.game"
description = "Minigame plugin for BetterPvP"

// jooqdynamic strips jOOQ from the runtime classpath because Core loads it. The jOOQ schema test loads the generated
// classes, and a file collection is not touched by that exclude.
val jooqForTests: Configuration = configurations.detachedConfiguration(dependencies.create("org.jooq:jooq:${libs.versions.jooq.get()}"))

dependencies {
    compileOnly(libs.bundles.paper)
    paperweight.paperDevBundle(libs.versions.paper)
    compileOnly(libs.mapper)

    compileOnly(libs.libsdisguises)
    compileOnly(project(":core"))
    compileOnly(project(":champions"))
    compileOnly(libs.packetevents)

    // Core loads the Dagger runtime for every plugin
    compileOnly(libs.dagger)
    compileOnly(libs.jakarta.inject)
    annotationProcessor(libs.dagger.compiler)

    annotationProcessor(libs.lombok)
    compileOnly(libs.lombok)

    testImplementation(libs.bundles.test)
    testImplementation(project(":core"))
    testImplementation(testFixtures(project(":core")))
    testImplementation(project(":champions"))
    testImplementation(libs.dagger)
    testImplementation(libs.mapper)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly(files(jooqForTests))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The dev bundle's server stays off the test classpath, so MockBukkit's registries load
paperweight {
    addServerDependencyTo = configurations.named(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME).map { setOf(it) }
}
