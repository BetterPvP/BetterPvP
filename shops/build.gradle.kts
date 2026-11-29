plugins {
    id("org.flywaydb.flyway")
    id("io.papermc.paperweight.userdev")
    id("jooqdynamic")
}

version = "1.0.0"
group = "me.mykindos.betterpvp.shops"
description = "Shops plugin for BetterPvP"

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
    testImplementation(libs.bundles.paper)
    testImplementation(project(":core"))
    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.dagger)
    testImplementation(libs.mapper)
    testImplementation(libs.modelengine)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
