plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.buildserver"
description = "The plugin the build server runs. It uses none of the other plugins, Core included"

dependencies {
    compileOnly(libs.bundles.paper)
    compileOnly(libs.fawe)
    compileOnly(libs.fawebukkit) {
        exclude(group = "org.lz4", module = "lz4-java")
    }
    // Only string constants, which the compiler copies in
    compileOnly(project(":network-protocol"))
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    implementation(project(":build-mod-protocol"))
    // Core is not there to load Dagger, so the jar carries it
    implementation(libs.dagger)
    implementation(libs.jakarta.inject)
    // Mapper is a plugin there, and nothing else has Jackson
    implementation(project(":structure-format"))
    implementation(libs.jackson.databind)
    implementation(libs.jackson.annotations)
    compileOnly(libs.mapper)
    // Reads the files builders upload. Paper has the libraries it needs
    implementation(libs.adventure.nbt) {
        isTransitive = false
    }
    annotationProcessor(libs.dagger.compiler)

    testImplementation(libs.bundles.test)
    testImplementation(libs.mapper)
    testImplementation(project(":network-protocol"))
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The places builds can go live as and the sets of structures, from the plugin they belong to
tasks.processResources {
    from(rootDir.resolve("plugins/clans/src/main/resources")) {
        include("places.json", "structure-sets.json")
    }
}

tasks.test {
    useJUnitPlatform()
    // RoleJarsTest and PublishKeyTest read these, so a change to one reruns the tests
    inputs.files(rootDir.resolve("docker/server/roles.json"), rootDir.resolve("docker/server/plugins.json"),
        rootDir.resolve("build.gradle.kts"),
        fileTree(rootDir.resolve("deploy")) { include("**/*.yaml", "**/*.tpl") }).withPathSensitivity(PathSensitivity.RELATIVE)
}
