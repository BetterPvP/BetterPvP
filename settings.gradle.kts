@file:Suppress("UnstableApiUsage")


// Projects
rootProject.name = "BetterPvP"
// Projects, grouped by kind. Each keeps its name, so project(":core") works wherever its directory is.
listOf("core", "clans", "champions", "progression", "shops", "game", "proxy", "buildserver").forEach {
    include(":$it")
    project(":$it").projectDir = file("plugins/$it")
}
listOf("placement-service", "sessions-service", "clans-service", "ledger-service", "files-service").forEach {
    include(":$it")
    project(":$it").projectDir = file("services/$it")
}
listOf("build-mod-protocol", "network-protocol", "clans-protocol", "sessions", "ledger").forEach {
    include(":$it")
    project(":$it").projectDir = file("protocol/$it")
}
listOf("structure-format", "datapoint-types", "datapoints", "placed-models", "metrics", "service-lease", "hotswap-agent").forEach {
    include(":$it")
    project(":$it").projectDir = file("libs/$it")
}
listOf("smoke-test").forEach {
    include(":$it")
    project(":$it").projectDir = file("tests/$it")
}

if (File("./private/").exists()) {
    include(":private:events")
    include(":private:dungeons")
    include(":private:store")
    include(":private:store-proxy")
    include(":private:compatability")
    include(":private:modeldrawer")
}

pluginManagement {
    repositories {
        // Google's copy of Maven Central first, since Central rate-limits busy CI runners
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
        mavenLocal()
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://oss.sonatype.org/content/repositories/snapshots/")
        maven("https://mvn.lumine.io/repository/maven-public/")
        maven("https://repo.xenondevs.xyz/releases")
        maven("https://mvn.lib.co.nz/public")
        maven("https://repo.codemc.io/repository/maven-releases/")
        maven("https://jitpack.io")
        maven {
            url = uri("http://repo.mykindos.me:8081/repository/maven-public/")
            isAllowInsecureProtocol = true
        }
    }
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            // Versions
            // Exact builds, so every build uses the same Paper and none has to list the repository's versions to pick one
            version("paper", "26.3.build.272-stable")
            version("paperweight", "2.0.0-beta.24")
            version("jackson", "2.17.2")
            version("sidebar", "2.8.3")
            version("mockbukkit", "4.134.1")
            version("jacoco", "0.8.14")
            version("junit", "5.13.0-M2")
            version("jooq", "3.19.3")
            version("postgres", "42.7.4")
            version("velocity", "4.3.1")

            // Library - PostgreSQL
            library("postgres", "org.postgresql", "postgresql").versionRef("postgres")

            // Library - Velocity
            library("velocity-api", "com.velocitypowered", "velocity-api").versionRef("velocity")

            // Library - jOOQ
            library("jooq", "org.jooq", "jooq").versionRef("jooq")
            library("jooq-codegen", "org.jooq", "jooq-codegen").versionRef("jooq")
            library("jooq-meta", "org.jooq", "jooq-meta").versionRef("jooq")
            library("jooq-meta-extensions", "org.jooq", "jooq-meta-extensions").versionRef("jooq")

            // Library - lombok
            library("lombok", "org.projectlombok", "lombok").version("1.18.48")

            // Library - Tests
            library("junit-jupiter", "org.junit.jupiter", "junit-jupiter").versionRef("junit")
            library("reflections", "org.reflections:reflections:0.10.2")
            // MockBukkit for 26.3, so tests run on the same Paper build the plugins compile against
            library("mockbukkit", "org.mockbukkit.mockbukkit", "mockbukkit-v26.3").versionRef("mockbukkit")
            library("paper-api-test", "io.papermc.paper", "paper-api").versionRef("paper")

            // Library - Paper
            library("paper-api", "io.papermc.paper", "paper-api").versionRef("paper")
            plugin("paperweight-userdev", "io.papermc.paperweight.userdev").versionRef("paperweight")

            // Library - Kyori Adventure (does not come with Paper)
            library("adventure-nbt", "net.kyori:adventure-nbt:5.2.0")
            library("mini-placeholders", "io.github.miniplaceholders:miniplaceholders-api:3.1.0")

            // Library - Jackson
            library("jackson-core", "com.fasterxml.jackson.core", "jackson-core").versionRef("jackson")
            library("jackson-annotations", "com.fasterxml.jackson.core", "jackson-annotations").versionRef("jackson")
            library("jackson-databind", "com.fasterxml.jackson.core", "jackson-databind").versionRef("jackson")

            // Libraries - Data Management
            library("flyway-core", "org.flywaydb", "flyway-core").version("11.20.1")
            library("flyway-mysql", "org.flywaydb", "flyway-mysql").version("11.20.1")
            library("flyway-postgres", "org.flywaydb", "flyway-database-postgresql").version("11.20.1")
            library("hikari-cp", "com.zaxxer", "HikariCP").version("5.1.0")

            // Libraries - Utilities
            library("persistent-data-types", "com.jeff-media", "MorePersistentDataTypes").version("2.4.0")
            library("glowapi", "fr.skytasul", "glowingentities").version("2.0.2")
            library("commons-text", "org.apache.commons", "commons-text").version("1.10.0")
            library("commons-lang3", "org.apache.commons", "commons-lang3").version("3.12.0")
            library("commons-math3", "org.apache.commons", "commons-math3").version("3.6.1")
            library("annotations", "org.jetbrains", "annotations").version("24.0.1")
            library("jsr305", "com.google.code.findbugs", "jsr305").version("3.0.2")
            library("caffeine", "com.github.ben-manes.caffeine", "caffeine").version("3.1.8")
            library("okhttp", "com.squareup.okhttp3", "okhttp").version("4.10.0")
            library("prettytime", "org.ocpsoft.prettytime", "prettytime").version("5.0.4.Final")
            library("zip4j", "net.lingala.zip4j", "zip4j").version("2.11.5")
            library("json", "org.json", "json").version("20250107")
            library("jexl3", "org.apache.commons", "commons-jexl3").version("3.4.0")

            // Library - Mapper
            library("mapper", "com.github.BetterPvP", "Mapper").version("2.0.1")

            // Library - UI
            library("sidebar-api", "net.megavex", "scoreboard-library-api").versionRef("sidebar")
            library("sidebar-impl", "net.megavex", "scoreboard-library-implementation").versionRef("sidebar")

            // Library - WorldEdit
            library("fawe", "com.fastasyncworldedit", "FastAsyncWorldEdit-Core").version("2.16.1")
            library("fawebukkit", "com.fastasyncworldedit", "FastAsyncWorldEdit-Bukkit").version("2.16.1")
            library("fawelibs", "com.fastasyncworldedit", "FastAsyncWorldEdit-Libs-Core").version("2.16.1")

            // Library - Mythic
            library("mythic", "io.lumine", "Mythic-Dist").version("5.14.0-SNAPSHOT")

            library("modelengine", "com.ticxo.modelengine", "ModelEngine").version("R4.2.0")

            // The API of Golem, our model plugin. docker/server/plugins.json pins the jar of the same commit, and says so in api.
            library("golem", "dev.brauw.golem", "golem-api").version("0.1.0")

            // Library - McPets
            library("mcpets", "fr.nocsy", "mcpets").version("4.1.10")

            // Library - Protocol
            library("libsdisguises", "me.libraryaddict.disguises", "libsdisguises").version("26.9.26")
            library("packetevents", "com.github.retrooper", "packetevents-spigot").version("2.14.0")

            // Library - Dagger
            version("dagger", "2.60.1")
            library("dagger", "com.google.dagger", "dagger").versionRef("dagger")
            library("dagger-compiler", "com.google.dagger", "dagger-compiler").versionRef("dagger")
            library("jakarta-inject", "jakarta.inject", "jakarta.inject-api").version("2.0.1")

            // Library - NATS
            library("jnats", "io.nats", "jnats").version("2.27.0")
            library("testcontainers", "org.testcontainers", "testcontainers").version("2.0.5")
            library("testcontainers-postgresql", "org.testcontainers", "testcontainers-postgresql").version("2.0.5")
            library("testcontainers-junit", "org.testcontainers", "testcontainers-junit-jupiter").version("2.0.5")

            // Library - Metrics
            library("micrometer-prometheus", "io.micrometer", "micrometer-registry-prometheus").version("1.18.0")

            // Bundled Libraries
            bundle("test", listOf("junit-jupiter", "mockbukkit", "paper-api-test"))
            bundle("paper", listOf("paper-api"))
            bundle(
                "utils",
                listOf(
                    "commons-text",
                    "persistent-data-types",
                    "glowapi",
                    "commons-lang3",
                    "commons-math3",
                    "annotations",
                    "jsr305",
                    "jackson-core",
                    "jackson-annotations",
                    "jackson-databind",
                    "okhttp",
                    "zip4j",
                    "json",
                    "jexl3"))
            bundle("data", listOf("flyway-core", "flyway-mysql", "flyway-postgres"))
        }
    }
}
