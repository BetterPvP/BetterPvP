import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.support.serviceOf

project.ext["jooqPackageName"] = "me.mykindos.betterpvp.clans.database.jooq"
project.ext["jooqOutputDir"] = "src/main/java"

plugins {
    id("org.flywaydb.flyway")
    id("io.papermc.paperweight.userdev")
    id("jooqdynamic")
}

version = "1.0.0"
group = "me.mykindos.betterpvp.clans"
description = "Clans plugin for BetterPvP"

dependencies {
    compileOnly(libs.bundles.paper)
    paperweight.paperDevBundle(libs.versions.paper)
    implementation(project(":clans-protocol"))

    compileOnly(project(":core"))
    // The network roster answers with these, and core ships them
    compileOnly(project(":sessions"))
    // Core carries it at runtime
    compileOnly(project(":service-lease"))
    compileOnly(project(":progression"))
    compileOnly(project(":champions"))
    compileOnly(project(":shops"))
    compileOnly(libs.mapper)
    compileOnly(libs.packetevents)
    compileOnly(libs.modelengine)

    // Core loads the Dagger runtime for every plugin
    compileOnly(libs.dagger)
    compileOnly(libs.jakarta.inject)
    annotationProcessor(libs.dagger.compiler)

    annotationProcessor(libs.lombok)
    compileOnly(libs.lombok)

    testImplementation(libs.bundles.test)
    // ClanCommandsModuleTest finds the sub-command classes it checks
    testImplementation(libs.reflections)
    testImplementation(project(":core"))
    testImplementation(project(":sessions"))
    testImplementation(project(":service-lease"))
    testImplementation(project(":champions"))
    testImplementation(project(":progression"))
    testImplementation(project(":shops"))
    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.dagger)
    testImplementation(libs.mapper)
    testImplementation(libs.modelengine)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// jooqdynamic excludes org.jooq from this module's runtimeOnly/runtimeClasspath (it ships only via :core's shaded
// jar at real server runtime), and that exclusion also taints testRuntimeClasspath since it extends testRuntimeOnly
// -> runtimeOnly. Tests that touch classes referencing jOOQ types (e.g. IslandInstanceRepository) still need those
// classes to *load*, so they are resolved into a detached configuration and appended straight to the test task's
// classpath, bypassing the excluding hierarchy entirely.
val jooqTestRuntime: Configuration = configurations.detachedConfiguration(
    project.dependencies.create(
        extensions.getByType<VersionCatalogsExtension>().named("libs")
            .findLibrary("jooq").orElseThrow().get().toString()))

tasks.test {
    classpath += jooqTestRuntime
}

// Cross-service tests against real NATS, Postgres and network services, run by networkTest instead of test
val networkTest: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + sourceSets.test.get().output
    runtimeClasspath += sourceSets.main.get().output + sourceSets.test.get().output
}
// Not the test configurations, which carry the server's own API at a version MockBukkit does not know
configurations.named(networkTest.implementationConfigurationName) {
    extendsFrom(configurations.implementation.get())
}
configurations.named(networkTest.runtimeOnlyConfigurationName) {
    extendsFrom(configurations.testRuntimeOnly.get())
}
configurations.named(networkTest.compileOnlyConfigurationName) {
    extendsFrom(configurations.compileOnly.get())
}
configurations.named(networkTest.annotationProcessorConfigurationName) {
    extendsFrom(configurations.annotationProcessor.get())
}

dependencies {
    "networkTestImplementation"(project(path = ":core", configuration = "networkTestFixtures"))
    "networkTestImplementation"(project(":core"))
    // Mocking Clans loads the linked plugins' services its main class names
    "networkTestImplementation"(project(":champions"))
    "networkTestImplementation"(project(":progression"))
    "networkTestImplementation"(project(":shops"))
    "networkTestImplementation"(libs.bundles.test)
    "networkTestImplementation"("org.mockito:mockito-core:5.23.0")
}

tasks.register<Test>("networkTest") {
    description = "Runs the cross-service tests. Needs Docker."
    group = "verification"
    testClassesDirs = networkTest.output.classesDirs
    classpath = networkTest.runtimeClasspath + jooqTestRuntime
    useJUnitPlatform()
    shouldRunAfter(tasks.test)
    // A failure prints its causes, so a Docker refusal shows its own message
    testLogging {
        events("failed")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

// The server is only compiled against. Tests need its game classes, such as the map colours ClanRelation holds, but its
// service files would replace MockBukkit's, so the server jar is unpacked without them and put after MockBukkit.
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
