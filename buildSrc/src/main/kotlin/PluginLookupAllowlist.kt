import java.io.File

/**
 * Fails on a main source that looks a plugin up with `JavaPlugin.getPlugin(...)` or `getPlugin(X.class)`. A class gets
 * its plugin through its constructor, from the Dagger-built class that owns it. A plugin's main class is exempt, since
 * it is the entry point that reads other plugins' components. So are the files listed in `plugin-lookup-allowlist` at
 * the repository root, which nothing Dagger-built creates, such as static helpers and data classes made in many places.
 * A listed file that is free of lookups only prints a hint, and `-PupdateDiAllowlist` drops it.
 *
 * `private/` and core's vendored InvUI fork are skipped.
 */
object PluginLookupAllowlist {

    private val LOOKUP = Regex("""\b(JavaPlugin|BPvPPlugin)\.getPlugin\(|\bgetPlugin\(\s*[\w.]+\.class\s*\)""")

    private val MAIN_CLASS = Regex("""\bclass\s+\w+\s+extends\s+(BPvPPlugin|JavaPlugin)\b""")

    private const val VENDORED = "plugins/core/src/main/java/me/mykindos/betterpvp/core/inventory/"

    const val FILE = "plugin-lookup-allowlist"

    fun check(rootDir: File, moduleDirs: Collection<File>, summaryFile: File): DiAllowlist.Result {
        val listed = entries(rootDir.resolve(FILE))
        val offenders = moduleDirs
            .filterNot { relative(rootDir, it).startsWith("private/") }
            .flatMap { sources(it.resolve("src/main")) }
            .filterNot { relative(rootDir, it).startsWith(VENDORED) }
            .filter(::offends)
            .map { relative(rootDir, it) }
            .sorted()
        val result = DiAllowlist.Result(offenders, offenders.filterNot { it in listed },
            listed.filterNot { it in offenders })
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(result))
        return result
    }

    private fun offends(file: File): Boolean {
        val text = file.readText()
        return !MAIN_CLASS.containsMatchIn(text) && LOOKUP.containsMatchIn(text)
    }

    /** Removes the entries that are free of lookups, keeping every comment and the order of the rest. */
    fun drop(rootDir: File, clean: List<String>) {
        val file = rootDir.resolve(FILE)
        val kept = file.readLines().filterNot { it.trim() in clean }
        file.writeText(kept.joinToString("\n", postfix = "\n"))
    }

    private fun entries(file: File): List<String> = file.readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }

    private fun sources(root: File): Sequence<File> = root.walkTopDown()
        .filter { it.isFile && (it.extension == "java" || it.extension == "kt") }

    private fun relative(rootDir: File, file: File): String = file.relativeTo(rootDir).invariantSeparatorsPath

    private fun markdown(result: DiAllowlist.Result): String = buildString {
        appendLine("## Plugin lookups left")
        appendLine()
        appendLine("${result.offenders.size} files look a plugin up, ${result.unlisted.size} of them not allowed.")
        if (result.unlisted.isNotEmpty()) {
            appendLine()
            appendLine("Not in `$FILE` (take the plugin through the constructor instead):")
            result.unlisted.forEach { appendLine("- :x: `$it`") }
        }
        if (result.clean.isNotEmpty()) {
            appendLine()
            appendLine("Free of them now, so `./gradlew diAllowlist -PupdateDiAllowlist` can drop them:")
            result.clean.forEach { appendLine("- :arrow_down: `$it`") }
        }
    }
}
