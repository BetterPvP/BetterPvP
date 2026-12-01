import java.io.File

/**
 * The end state of the move to Dagger: no main source imports Guice or Reflections or calls `getInjector()`, except
 * the files listed in `di-allowlist` at the repository root. A file that uses them and isn't listed fails the check.
 * A listed file that is free of them only prints a hint, so pull requests that clean up a file don't all have to
 * edit the one shared list. `-PupdateDiAllowlist` drops those entries. Nothing ever adds one.
 *
 * `private/` is skipped: its paths don't belong in a public file.
 */
object DiAllowlist {

    private val PATTERN = Regex("""^import (static )?(com\.google\.inject|org\.reflections)\.|\bgetInjector\(""")

    const val FILE = "di-allowlist"

    class Result(val offenders: List<String>, val unlisted: List<String>, val clean: List<String>)

    fun check(rootDir: File, moduleDirs: Collection<File>, summaryFile: File): Result {
        val listed = entries(rootDir.resolve(FILE))
        val offenders = moduleDirs
            .filterNot { relative(rootDir, it).startsWith("private/") }
            .flatMap { sources(it.resolve("src/main")) }
            .filter { file -> file.useLines { lines -> lines.any { PATTERN.containsMatchIn(it.trim()) } } }
            .map { relative(rootDir, it) }
            .sorted()
        val result = Result(offenders, offenders.filterNot { it in listed }, listed.filterNot { it in offenders })
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(result))
        return result
    }

    /** Removes the entries that are free of them, keeping every comment and the order of the rest. */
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

    private fun markdown(result: Result): String = buildString {
        appendLine("## Guice, getInjector and Reflections left")
        appendLine()
        appendLine("${result.offenders.size} files still use them, ${result.unlisted.size} of them not allowed.")
        if (result.unlisted.isNotEmpty()) {
            appendLine()
            appendLine("Not in `di-allowlist` (use Dagger instead):")
            result.unlisted.forEach { appendLine("- :x: `$it`") }
        }
        if (result.clean.isNotEmpty()) {
            appendLine()
            appendLine("Free of them now, so `./gradlew diAllowlist -PupdateDiAllowlist` can drop them:")
            result.clean.forEach { appendLine("- :arrow_down: `$it`") }
        }
    }
}
