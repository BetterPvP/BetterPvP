plugins {
    `java-library`
}

version = "1.0.0"
group = "me.mykindos.betterpvp.hotswap"
description = "The Java agent that swaps changed plugin classes into a running test box server, see deploy/README.md"

dependencies {
    testImplementation(libs.junit.jupiter)
    testImplementation("net.bytebuddy:byte-buddy-agent:1.18.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.jar {
    manifest.attributes(
        "Premain-Class" to "me.mykindos.betterpvp.hotswap.HotSwapAgent",
        "Can-Redefine-Classes" to "true",
    )
}

tasks.test {
    // JarSyncTest runs it
    inputs.file(rootDir.resolve("deploy/dev/JarSync.java"))
    // The tests take their Instrumentation from an agent attached to their own JVM
    jvmArgs("-Djdk.attach.allowAttachSelf=true", "-XX:+EnableDynamicAgentLoading")
    // JaCoCo adds a method to a class as it loads but not as it is redefined, so the JVM would refuse every swap
    extensions.configure<JacocoTaskExtension> {
        excludes = listOf("plugin.*")
    }
}
