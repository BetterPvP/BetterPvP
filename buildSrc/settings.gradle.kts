// Google's copy of Maven Central first, since Central rate-limits busy CI runners
pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
    }
}
