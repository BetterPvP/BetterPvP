import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.flywaydb.flyway")
    id("io.papermc.paperweight.userdev")
    `maven-publish`
    id("jooqdynamic")
    id("me.champeau.jmh")
    `java-test-fixtures`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.core"
description = "Core plugin for BetterPvP"

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId = "me.mykindos.betterpvp"
            artifactId = "core"
            version = "1.0"
            from(components["java"])
        }
    }
}

dependencies {

    paperweight.paperDevBundle(libs.versions.paper)
    api(project(":ledger"))
    api(project(":structure-format"))
    api(project(":datapoint-types"))
    api(project(":placed-models"))
    implementation(libs.hikari.cp)
    implementation(project(":network-protocol"))
    implementation(project(":sessions"))
    implementation(project(":metrics"))
    implementation(project(":service-lease"))
    // BouncyCastle is only for NKey and JWT sign-in, which the network does not use
    implementation(libs.jnats) {
        exclude(group = "org.bouncycastle")
    }
    api(libs.sidebar.api)
    runtimeOnly(libs.sidebar.impl)

    api(libs.prettytime)
    api(libs.bundles.data)
    api(libs.bundles.utils)

    api(libs.mini.placeholders)
    api(libs.caffeine)

    compileOnly(libs.lombok)
    compileOnly(libs.mythic)
    compileOnly(libs.mapper)
    compileOnly(libs.modelengine)
    compileOnly(libs.golem)
    compileOnly(libs.packetevents)
    compileOnly(libs.packetevents)
    compileOnly(libs.bundles.paper)
    compileOnly(libs.fawe)
    compileOnly("live.minehub:polarpaper:2.3.1") {
        isTransitive = false
    }
    compileOnly(libs.fawebukkit) {
        exclude(group = "org.lz4", module = "lz4-java")
    }

    // Dagger builds core's services. Paper loads its runtime (paperLibrary below).
    compileOnly(libs.dagger)
    compileOnly(libs.jakarta.inject)
    annotationProcessor(libs.dagger.compiler)

    annotationProcessor(libs.lombok)
    testImplementation(libs.bundles.test)
    // Tests that check what each feature takes read class names without loading the classes
    testImplementation(libs.reflections)
    testImplementation(libs.dagger)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)
    // Mapper is compileOnly for the plugin (it is a server dependency), but the schematic tests build real regions.
    testImplementation(libs.mapper)
    // MythicMobs mobs wear ModelEngine models. Everything else wears Golem's.
    testImplementation(libs.modelengine)
    testImplementation(libs.mythic)
    testImplementation(libs.golem)
    testImplementation(libs.packetevents)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
    // Real Postgres and NATS servers for the store and transport tests, which skip when Docker is not running
    testImplementation(libs.testcontainers)
    // Site storage tests run their statements and migrations against a real Postgres.
    testImplementation("io.zonky.test:embedded-postgres:2.1.0")
    // The handoff tests run two servers against a real sessions service
    testImplementation(project(":sessions-service"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // FeatureChecks, which every plugin's feature binding and role tests use
    testFixturesImplementation(libs.reflections)
    testFixturesImplementation(libs.dagger)
    testFixturesCompileOnly(libs.bundles.paper)
    // PluginHarness, which boots a plugin's component in MockBukkit over an embedded Postgres
    testFixturesApi(libs.bundles.test)
    testFixturesApi("org.mockito:mockito-core:5.23.0")
    // TestPostgres pools each database's connections, as a server's database does
    testFixturesImplementation(libs.hikari.cp)
    // OptionalPlugins makes a plugin instance without running its constructor, the version Mockito brings
    testFixturesImplementation("org.objenesis:objenesis:3.3")
    // CoreServices hands out services built on PacketEvents, and a proxy of it loads every type it returns
    testFixturesImplementation(libs.packetevents)
    // PluginHarness stands in for every core service, and the class of one has Golem's types in it
    testFixturesRuntimeOnly(libs.golem)
    testFixturesImplementation(libs.jooq)
    testFixturesImplementation(libs.postgres)
    testFixturesImplementation("io.zonky.test:embedded-postgres:2.1.0")
    testFixturesCompileOnly(libs.lombok)
    testFixturesAnnotationProcessor(libs.lombok)
}

// Libraries Paper downloads at startup (see CoreLoader) instead of shading them into the jar
val paperLibrary: Configuration by configurations.creating {
    isTransitive = false
    shouldResolveConsistentlyWith(configurations.compileClasspath.get())
}

dependencies {
    paperLibrary(libs.jooq)
    paperLibrary(libs.jooq.meta)
    paperLibrary(libs.jackson.core)
    paperLibrary(libs.jackson.annotations)
    paperLibrary(libs.jackson.databind)
    paperLibrary(libs.dagger)
    paperLibrary(libs.commons.text)
    paperLibrary(libs.commons.math3)
    paperLibrary(libs.jexl3)
    paperLibrary(libs.okhttp)
    paperLibrary(libs.prettytime)
    paperLibrary(libs.zip4j)
    paperLibrary(libs.json)
}

// The plugin jar's classpath. Kept apart from runtimeClasspath so tests and benchmarks still get every library.
val shadedRuntimeClasspath: Configuration by configurations.creating {
    isCanBeConsumed = false
    extendsFrom(configurations.implementation.get(), configurations.runtimeOnly.get())
    attributes.addAllLater(configurations.runtimeClasspath.get().attributes)
    paperLibrary.dependencies.forEach { exclude(group = it.group!!, module = it.name) }
    // Provided by the server, which plugin classloaders always ask first
    exclude(group = "com.google.guava")
    exclude(group = "com.google.code.gson")
}

tasks.shadowJar {
    configurations.set(listOf(shadedRuntimeClasspath))
}

val generatePaperLibraries by tasks.registering {
    val coordinates = paperLibrary.incoming.resolutionResult.rootComponent.map { root ->
        root.dependencies.filterIsInstance<ResolvedDependencyResult>()
            .filterNot { it.isConstraint }
            .map { it.selected.moduleVersion.toString() }
            .sorted()
    }
    val outputDir = layout.buildDirectory.dir("generated/paper-libraries")
    inputs.property("coordinates", coordinates)
    outputs.dir(outputDir)
    doLast {
        outputDir.get().file("paper-libraries.txt").asFile.writeText(coordinates.get().joinToString("\n"))
    }
}

sourceSets.main {
    resources.srcDir(generatePaperLibraries)
}

paperweight {
    addServerDependencyTo = configurations.named(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME).map { setOf(it) }
}

publishing {
    publications {
        create<MavenPublication>("publishCore") {
            groupId = "me.mykindos.betterpvp"
            artifactId = "core"
            version = "1.0"
            artifact(tasks.getByName("jar"))
        }
    }
}

// LogStatementsSubmitTest reads every plugin's source, and the private plugins' when they are checked out. Without
// them as inputs, a change to another plugin restores this task from the build cache and the check never runs.
// Each tree starts at a project's src/main, since a tree over plugins/ or private/ takes in the build output of the
// projects there, and Gradle refuses a test that reads another task's output without depending on it.
val pluginSources = rootProject.allprojects
    .filter { it.projectDir.parentFile in setOf(rootProject.file("plugins"), rootProject.file("private")) }
    .map { fileTree(it.projectDir.resolve("src/main")) { include("**/*.java") } }
tasks.test {
    inputs.files(pluginSources).withPropertyName("pluginSources").withPathSensitivity(PathSensitivity.RELATIVE)
    // RoleAssetsTest, PullAssetsTest, UsedModelsTest and DefaultWorldTest run the scripts that set a server's worlds up
    inputs.files(listOf("role-assets.sh", "worlds.json", "pull-assets.sh", "used-models.sh", "default-world.sh", "default-worlds.json")
        .map { rootProject.file("docker/server/$it") })
        .withPropertyName("roleAssets").withPathSensitivity(PathSensitivity.RELATIVE)
    // IdleHeapTest runs with the Java options in it
    inputs.file(rootProject.file("deploy/network/templates/servers.yaml"))
        .withPropertyName("serversChart").withPathSensitivity(PathSensitivity.RELATIVE)
}

// Cross-service tests against real NATS, Postgres and network services, run by networkTest instead of test
val networkTest: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + sourceSets.test.get().output
    runtimeClasspath += sourceSets.main.get().output + sourceSets.test.get().output
}
configurations.named(networkTest.implementationConfigurationName) {
    extendsFrom(configurations.testImplementation.get())
}
configurations.named(networkTest.runtimeOnlyConfigurationName) {
    extendsFrom(configurations.testRuntimeOnly.get())
}
configurations.named(networkTest.compileOnlyConfigurationName) {
    extendsFrom(configurations.testCompileOnly.get(), configurations.compileOnly.get())
}
configurations.named(networkTest.annotationProcessorConfigurationName) {
    extendsFrom(configurations.testAnnotationProcessor.get())
}

dependencies {
    "networkTestImplementation"(project(":placement-service"))
    "networkTestImplementation"(project(":ledger-service"))
    "networkTestImplementation"(project(":clans-service"))
    "networkTestImplementation"(project(":clans-protocol"))
}

tasks.register<Test>("networkTest") {
    description = "Runs the cross-service tests. Needs Docker."
    group = "verification"
    testClassesDirs = networkTest.output.classesDirs
    classpath = networkTest.runtimeClasspath
    useJUnitPlatform()
    shouldRunAfter(tasks.test)
    // The network builds the clans schema from the Clans plugin's migrations
    inputs.dir(rootProject.file("plugins/clans/src/main/resources/clans-migrations"))
        .withPropertyName("clansMigrations").withPathSensitivity(PathSensitivity.RELATIVE)
    // A failure prints its causes, so a Docker refusal shows its own message
    testLogging {
        events("failed")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

// The network and its fixtures, for the cross-service tests of modules that build on core
val networkTestJar by tasks.registering(Jar::class) {
    archiveClassifier.set("network-test")
    from(networkTest.output, sourceSets.test.get().output)
}
val networkTestFixtures: Configuration by configurations.creating {
    isCanBeConsumed = true
    isCanBeResolved = false
    extendsFrom(configurations[networkTest.implementationConfigurationName],
        configurations[networkTest.runtimeOnlyConfigurationName])
    // Its own capability, so a module can depend on it and on core itself
    outgoing.capability("${project.group}:core-network-test:${project.version}")
}
artifacts {
    add(networkTestFixtures.name, networkTestJar)
}
