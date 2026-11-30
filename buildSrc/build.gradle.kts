
plugins {
    `kotlin-dsl`
}

repositories {
    // Google's copy of Maven Central first, since Central rate-limits busy CI runners
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    api("nu.studer:gradle-jooq-plugin:10.2.1")
}
