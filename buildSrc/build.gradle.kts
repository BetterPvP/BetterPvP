
plugins {
    `kotlin-dsl`
}

repositories {
    // Google's copy of Maven Central first, since Central rate-limits busy CI runners. The jOOQ plugin is only on the
    // plugin portal, so the portal comes before Central: a busy Central answers 429 rather than "not found", and
    // Gradle stops looking there instead of moving on to the portal.
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    gradlePluginPortal()
    mavenCentral()
}

dependencies {
    api("nu.studer:gradle-jooq-plugin:10.2.1")
}
