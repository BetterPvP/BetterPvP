import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * The game server's classes for a plugin's tests. Some tests load them, but the server jar's service files would
 * replace MockBukkit's, so it goes on the test classpath without `META-INF/` and after MockBukkit.
 *
 * The stripped jar is written once per Paper build under the Gradle user home. Every plugin and every worktree shares
 * it, instead of each unpacking tens of thousands of class files into its own `build/`.
 */
@UntrackedTask(because = "Its output is a shared cache outside the project, keyed by the Paper build")
abstract class ServerClassesForTests : DefaultTask() {

    @get:InputFiles
    abstract val server: ConfigurableFileCollection

    /** Where the stripped jar goes, shared by every build on the same Paper build. */
    @get:Internal
    abstract val strippedJar: RegularFileProperty

    @TaskAction
    fun strip() {
        val target = strippedJar.get().asFile
        if (target.isFile) {
            return
        }
        target.parentFile.mkdirs()
        // Another build may be writing the same jar, so each writes its own file and moves it into place.
        val partial = Files.createTempFile(target.parentFile.toPath(), "server-classes", ".partial")
        try {
            ZipFile(server.singleFile).use { zip ->
                ZipOutputStream(Files.newOutputStream(partial)).use { out ->
                    for (entry in zip.entries()) {
                        if (entry.name.startsWith("META-INF/")) {
                            continue
                        }
                        out.putNextEntry(ZipEntry(entry.name))
                        if (!entry.isDirectory) {
                            zip.getInputStream(entry).use { it.copyTo(out) }
                        }
                        out.closeEntry()
                    }
                }
            }
            try {
                Files.move(partial, target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (e: FileSystemException) {
                // Another build wrote it first, from the same server jar, and Windows won't replace it while a test
                // JVM has it open.
                if (!target.isFile) {
                    throw e
                }
            }
        } finally {
            Files.deleteIfExists(partial)
        }
    }
}

/**
 * Puts the server's classes on this project's test classpath, after everything already there. [serverForTests] is the
 * configuration paperweight adds the server to, and [paperVersion] the Paper build it is from.
 */
fun Project.serverClassesForTests(serverForTests: Configuration, paperVersion: String) {
    val task = tasks.register<ServerClassesForTests>("serverClassesForTests") {
        server.from(serverForTests.elements.map { jars ->
            jars.filter { it.asFile.name == "mappedServerJar.jar" }.map { it.asFile }
        })
        strippedJar.set(
            gradle.gradleUserHomeDir.resolve("caches/betterpvp/server-classes-for-tests/$paperVersion/server-classes.jar"))
    }
    val classes = files(task.flatMap { it.strippedJar }).builtBy(task)
    tasks.named<Test>("test") {
        classpath += classes
    }
}
