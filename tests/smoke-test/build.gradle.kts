import org.gradle.api.tasks.testing.logging.TestExceptionFormat

description = "End-to-end smoke tests: bots play on a real server image. Needs Docker and an image, see README.md"

// The tests live in their own source set, so ./gradlew test never needs a server
val smokeTest: SourceSet by sourceSets.creating

dependencies {
    "smokeTestImplementation"(libs.junit.jupiter)
    "smokeTestImplementation"(libs.testcontainers)
    "smokeTestImplementation"(libs.testcontainers.postgresql)
    "smokeTestImplementation"(libs.testcontainers.junit)
    "smokeTestImplementation"(libs.postgres)
    "smokeTestImplementation"(libs.mcprotocollib)
    "smokeTestCompileOnly"(libs.lombok)
    "smokeTestAnnotationProcessor"(libs.lombok)
    "smokeTestRuntimeOnly"("org.junit.platform:junit-platform-launcher")
}

tasks.shadowJar {
    enabled = false
}

tasks.register<Test>("smokeTest") {
    description = "Boots the server image with Postgres and runs bots against it. Needs Docker."
    group = "verification"
    testClassesDirs = smokeTest.output.classesDirs
    classpath = smokeTest.runtimeClasspath
    useJUnitPlatform()
    // Read by SmokeServer, so a CI run and a local run pick their own image
    systemProperty("smoke.image", providers.environmentVariable("SMOKE_IMAGE").getOrElse("ghcr.io/betterpvp/server:local"))
    systemProperty("smoke.logs", layout.buildDirectory.dir("smoke-logs").get().asFile.absolutePath)
    systemProperty("smoke.baseline", file("startup-baseline.properties").absolutePath)
    inputs.file("startup-baseline.properties")
    outputs.upToDateWhen { false }
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
