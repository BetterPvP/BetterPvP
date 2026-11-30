plugins {
    id("org.flywaydb.flyway")
    id("io.papermc.paperweight.userdev")
    id("jooqdynamic")
}

version = "1.0.0"
group = "me.mykindos.betterpvp.game"
description = "Minigame plugin for BetterPvP"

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
    testImplementation(libs.bundles.paper)
    testImplementation(project(":core"))
    testImplementation(testFixtures(project(":core")))
    testImplementation(project(":champions"))
    testImplementation(libs.dagger)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
