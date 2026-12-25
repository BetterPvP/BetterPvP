plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.placedmodel"
description = "The models that stand in a world like blocks do. The build server places them, and whatever draws models reads them"

// The server brings these
dependencies {
    compileOnly(libs.bundles.paper)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation(libs.bundles.test)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
