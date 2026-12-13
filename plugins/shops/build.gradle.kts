plugins {
    id("org.flywaydb.flyway")
    id("io.papermc.paperweight.userdev")
    id("jooqdynamic")
}

version = "1.0.0"
group = "me.mykindos.betterpvp.shops"
description = "Shops plugin for BetterPvP"

// jooqdynamic strips jOOQ from the runtime classpath because Core loads it. Tests that mock a repository need it, and a
// file collection is not touched by that exclude.
val jooqForTests: Configuration = configurations.detachedConfiguration(dependencies.create("org.jooq:jooq:${libs.versions.jooq.get()}"))

dependencies {
    compileOnly(libs.bundles.paper)
    paperweight.paperDevBundle(libs.versions.paper)

    compileOnly(project(":core"))
    compileOnly(libs.libsdisguises)
    compileOnly(libs.mapper)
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
    testImplementation(libs.mapper)
    testImplementation(libs.modelengine)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly(files(jooqForTests))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

paperweight {
    addServerDependencyTo = configurations.named(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME).map { setOf(it) }
}
