// A build of its own, so Fabric's plugin and the client's files are only fetched when someone wants screenshots
pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "client-view"
