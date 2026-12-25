plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.buildmod"
description = "What the build mod says to the proxies and the build server. The mod compiles these sources itself"

dependencies {
    api(project(":datapoint-types"))
    // Velocity, Paper and the game all bring Gson
    compileOnly("com.google.code.gson:gson:2.13.2")
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation("com.google.code.gson:gson:2.13.2")
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
