plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

// The run of the workflow that built it. The mod compares it to look for a newer one
version = "1.0.${providers.gradleProperty("build").getOrElse("0")}"
description = "The Fabric mod builders use, see README.md"

dependencies {
    minecraft("com.mojang:minecraft:26.3")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:0.170.0+26.3")
    compileOnly("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

// The protocol's sources, since a jar of them would need the whole repository's build
sourceSets.main {
    java.srcDir("../../protocol/build-mod-protocol/src/main/java")
    java.srcDir("../../libs/datapoint-types/src/main/java")
    // Mapper is a plugin of the server
    java.exclude("**/MapperTags.java")
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "betterpvp-build-test"
        enableGameTests = false
        eula = true
    }
}

tasks.processResources {
    val version = project.version
    inputs.property("version", version)
    filesMatching("fabric.mod.json") { expand("version" to version) }
}
