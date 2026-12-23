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

fun Test.onSmokeServer() {
    testClassesDirs = smokeTest.output.classesDirs
    classpath = smokeTest.runtimeClasspath
    // Read by SmokeServer, so a CI run and a local run pick their own image
    systemProperty("smoke.image", providers.environmentVariable("SMOKE_IMAGE").getOrElse("ghcr.io/betterpvp/server:local"))
    systemProperty("smoke.logs", layout.buildDirectory.dir("smoke-logs").get().asFile.absolutePath)
    outputs.upToDateWhen { false }
}

tasks.register<Test>("smokeTest") {
    description = "Boots the server image with Postgres and runs bots against it. Needs Docker."
    group = "verification"
    onSmokeServer()
    useJUnitPlatform { excludeTags("client-view") }
    systemProperty("smoke.baseline", file("startup-baseline.properties").absolutePath)
    inputs.file("startup-baseline.properties")
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

tasks.register<Test>("clientView") {
    description = "Has a real client play the scene in -Pscene (default: tests/client-view/scenes/hub.txt) and takes " +
            "screenshots. Needs Docker."
    group = "verification"
    onSmokeServer()
    useJUnitPlatform { includeTags("client-view") }
    val view = rootDir.resolve("tests/client-view")
    val windows = System.getProperty("os.name").startsWith("Windows")
    systemProperty("view.gradlew", rootDir.resolve(if (windows) "gradlew.bat" else "gradlew").absolutePath)
    systemProperty("view.project", view.absolutePath)
    systemProperty("view.scene", rootDir.resolve(providers.gradleProperty("scene").getOrElse("tests/client-view/scenes/hub.txt")).absolutePath)
    val screens = view.resolve("build/screens")
    systemProperty("view.out", screens.absolutePath)
    doFirst { screens.deleteRecursively() }
    testLogging.showStandardStreams = true
}
