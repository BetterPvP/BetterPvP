plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.service.lease"
description = "The lease that lets only one instance of a service answer at a time"

dependencies {
    api(libs.jnats) {
        exclude(group = "org.bouncycastle")
    }
    compileOnly(libs.annotations)

    testImplementation(libs.junit.jupiter)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation(libs.testcontainers)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
