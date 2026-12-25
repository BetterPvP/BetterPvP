plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

description = "A real Minecraft client that plays a scene on the smoke server and takes screenshots, see README.md"

dependencies {
    minecraft("com.mojang:minecraft:26.3")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:0.170.0+26.3")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

fabricApi {
    configureTests {
        enableGameTests = false
        username = "Viewer"
    }
}
