import java.io.File
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

/**
 * Checks that tests run most of the lines a change adds or edits, from its git diff and the modules' JaCoCo reports.
 *
 * A module's floor is an average, so a new feature can land untested in a module that is covered well enough. Only
 * lines JaCoCo counts are looked at, which leaves out comments, generated code and `private/`.
 */
object NewCodeCoverage {

    /** The percentage of new lines that tests have to run. */
    const val MINIMUM = 60

    /** A change with fewer new lines passes, since it is mostly edits to code that was there before. */
    const val FROM_LINES = 100

    class Row(val file: String, val covered: Int, val total: Int)

    class Result(rows: List<Row>) {
        val covered = rows.sumOf { it.covered }
        val total = rows.sumOf { it.total }
        val counts = total >= FROM_LINES
        val failed = counts && covered * 100 < MINIMUM * total
    }

    /** [reports] has each module's JaCoCo report by the module's folder. [base] is the commit to compare with. */
    fun check(rootDir: File, reports: Map<File, File>, base: String, summaryFile: File): Result {
        val changed = changedLines(rootDir, base)
        val rows = reports.filterValues { it.isFile }.flatMap { (moduleDir, report) ->
            val sources = moduleDir.relativeTo(rootDir).invariantSeparatorsPath + "/src/main/java/"
            lineCoverage(report).mapNotNull { (path, lines) ->
                val new = changed[sources + path]?.mapNotNull { lines[it] } ?: return@mapNotNull null
                Row(sources + path, new.count { it }, new.size).takeIf { it.total > 0 }
            }
        }
        val result = Result(rows)
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(result, rows))
        return result
    }

    // Unmoved lines of a renamed file are not new, and neither are lines that only changed their indentation
    private fun changedLines(rootDir: File, base: String): Map<String, Set<Int>> {
        val mergeBase = git(rootDir, "merge-base", base, "HEAD").trim()
        val changed = mutableMapOf<String, MutableSet<Int>>()
        var file = ""
        for (line in git(rootDir, "diff", "--unified=0", "--find-renames", "-w", mergeBase, "--", "*.java").lines()) {
            if (line.startsWith("+++ ")) {
                file = line.removePrefix("+++ b/").trim()
            }
            HUNK.find(line)?.let {
                val start = it.groupValues[1].toInt()
                val count = it.groupValues[2].ifEmpty { "1" }.toInt()
                changed.getOrPut(file, ::mutableSetOf) += start until start + count
            }
        }
        return changed
    }

    private val HUNK = Regex("""^@@ -\S+ \+(\d+)(?:,(\d+))? @@""")

    private fun git(rootDir: File, vararg command: String): String {
        val process = ProcessBuilder("git", "-c", "core.quotepath=off", *command).directory(rootDir)
            .redirectError(ProcessBuilder.Redirect.INHERIT).start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor() == 0) { "git ${command.joinToString(" ")} failed" }
        return output
    }

    /** Whether a test ran each counted line, by source file below `src/main/java`. */
    private fun lineCoverage(report: File): Map<String, Map<Int, Boolean>> {
        val factory = XMLInputFactory.newInstance().apply { setProperty(XMLInputFactory.SUPPORT_DTD, false) }
        val files = mutableMapOf<String, MutableMap<Int, Boolean>>()
        report.inputStream().use { input ->
            val reader = factory.createXMLStreamReader(input)
            var packageName = ""
            var lines = mutableMapOf<Int, Boolean>()
            while (reader.hasNext()) {
                if (reader.next() != XMLStreamConstants.START_ELEMENT) continue
                fun attribute(name: String) = reader.getAttributeValue(null, name)
                when (reader.localName) {
                    "package" -> packageName = attribute("name")
                    "sourcefile" -> lines = files.getOrPut("$packageName/${attribute("name")}", ::mutableMapOf)
                    "line" -> lines[attribute("nr").toInt()] = attribute("ci") != "0"
                }
            }
        }
        return files
    }

    private fun markdown(result: Result, rows: List<Row>): String = buildString {
        appendLine()
        appendLine("## New code")
        appendLine()
        if (result.total == 0) {
            appendLine("No new lines of code to cover.")
            return@buildString
        }
        val percent = "%.1f%%".format(result.covered * 100.0 / result.total)
        appendLine("Tests run ${result.covered} of the ${result.total} lines this change adds or edits, $percent. " + when {
            !result.counts -> "The $MINIMUM% minimum starts at $FROM_LINES lines."
            result.failed -> ":x: The minimum is $MINIMUM%."
            else -> "The minimum is $MINIMUM%."
        })
        val worst = rows.filter { it.covered < it.total }.sortedByDescending { it.total - it.covered }.take(10)
        if (worst.isNotEmpty()) {
            appendLine()
            appendLine("| Most untested new lines | Untested | New |")
            appendLine("|---|---:|---:|")
            worst.forEach { appendLine("| `${it.file.substringAfterLast('/')}` | ${it.total - it.covered} | ${it.total} |") }
        }
    }
}
