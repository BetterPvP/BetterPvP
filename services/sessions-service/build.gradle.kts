plugins {
    application
}

version = "1.0.0"
group = "me.mykindos.betterpvp.sessions.service"
description = "Standalone sessions service, which decides which server owns each player"

dependencies {
    implementation(project(":metrics"))
    implementation(project(":sessions"))
    implementation(project(":service-lease"))
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    compileOnly(libs.annotations)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.testcontainers)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The deployment test reads the service's chart, so a chart change has to rerun it
tasks.test {
    inputs.file(rootProject.file("deploy/network/templates/services/sessions-service.yaml"))
        .withPropertyName("chart").withPathSensitivity(PathSensitivity.RELATIVE)
}

application {
    mainClass.set("me.mykindos.betterpvp.sessions.service.SessionsServiceApplication")
}
