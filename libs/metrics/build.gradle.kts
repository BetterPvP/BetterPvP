plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.metrics"
description = "Micrometer metrics served to Prometheus, shared by the servers and the network services"

// No Bukkit here, so the standalone services can use it too.
dependencies {
    api(libs.micrometer.prometheus)
    compileOnly(libs.jnats)
    compileOnly(libs.annotations)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.jnats)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The memory test reads the services' image and charts, so a change to either has to rerun it
tasks.test {
    inputs.file(rootProject.file("docker/service/Dockerfile"))
        .withPropertyName("serviceImage").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("deploy/network/templates/services"))
        .withPropertyName("serviceCharts").withPathSensitivity(PathSensitivity.RELATIVE)
}
