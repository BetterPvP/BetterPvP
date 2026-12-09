plugins {
    application
}

version = "1.0.0"
group = "me.mykindos.betterpvp.placement"
description = "Picks the server for each player, camp and instance"

dependencies {
    implementation(project(":metrics"))
    implementation(libs.jackson.databind)
    implementation("org.tomlj:tomlj:1.1.1")
    implementation(project(":network-protocol"))
    implementation(project(":service-lease"))
    implementation(project(":clans-protocol"))
    // BouncyCastle is only for NKey and JWT sign-in, which the network does not use
    implementation(libs.jnats) {
        exclude(group = "org.bouncycastle")
    }
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.testcontainers)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The deployment test reads the service's chart, so a chart change has to rerun it
tasks.test {
    inputs.file(rootProject.file("deploy/network/templates/services/placement-service.yaml"))
        .withPropertyName("chart").withPathSensitivity(PathSensitivity.RELATIVE)
}

application {
    mainClass.set("me.mykindos.betterpvp.placement.PlacementServiceApplication")
}
