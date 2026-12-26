plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.datapoints"
description = "The datapoints of a world, and reading and writing the files that hold them"

// The server or the plugin that uses the library brings these
dependencies {
    compileOnly(libs.bundles.paper)
    compileOnly(libs.jackson.databind)
    compileOnly(libs.jackson.annotations)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation(libs.bundles.test)
    testImplementation(libs.jackson.databind)
    testImplementation(libs.jackson.annotations)
    // The files have to stay readable for it, both ways
    testImplementation(libs.mapper)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
