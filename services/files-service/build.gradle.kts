plugins {
    application
}

version = "1.0.0"
group = "me.mykindos.betterpvp.files"
description = "A web page to browse, download and upload files in the network's running pods"

dependencies {
    implementation(libs.jackson.databind)
    compileOnly(libs.annotations)
    testCompileOnly(libs.annotations)

    testImplementation(libs.junit.jupiter)
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("me.mykindos.betterpvp.files.FilesServiceApplication")
}
