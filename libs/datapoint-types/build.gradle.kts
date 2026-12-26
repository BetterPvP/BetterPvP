plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.datapoint"
description = "What kinds of datapoints there are. The plugins that read them define them, and the build server offers them"

// The server brings these
dependencies {
    compileOnly(libs.bundles.paper)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation(libs.bundles.test)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
