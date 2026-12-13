plugins {
    application
}

version = "1.0.0"
group = "me.mykindos.betterpvp.clans.service"
description = "Standalone service that is the only writer of clans, members, ranks, relations and camp permissions"

dependencies {
    implementation(project(":metrics"))
    implementation(project(":clans-protocol"))
    implementation(project(":network-protocol"))
    implementation(libs.jnats)
    implementation(libs.postgres)
    implementation(libs.hikari.cp)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    compileOnly(libs.annotations)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.testcontainers)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.junit)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.slf4j:slf4j-simple:2.0.16")
}

// The tests build their schema from the Clans plugin's migrations, so a new migration has to rerun them
tasks.test {
    inputs.dir(rootProject.file("plugins/clans/src/main/resources/clans-migrations"))
        .withPropertyName("clansMigrations").withPathSensitivity(PathSensitivity.RELATIVE)
}

application {
    mainClass.set("me.mykindos.betterpvp.clans.service.ClansServiceApplication")
}
