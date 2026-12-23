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
        val added = newLines(rootDir, base)
        val rows = reports.flatMap { (moduleDir, report) ->
            val sources = moduleDir.relativeTo(rootDir).invariantSeparatorsPath + "/src/main/java/"
            val new = added.filterKeys { it.startsWith(sources) }
            // Gradle writes no report for a module without tests, so its statements count as untested
            val coverage = if (report.isFile) lineCoverage(report) else null
            new.map { (path, lines) ->
                val counted = if (coverage == null) lines.values.filter(::isStatement).map { false }
                else coverage[path.removePrefix(sources)].orEmpty().filterKeys { it in lines }.values
                Row(path, counted.count { it }, counted.size)
            }.filter { it.total > 0 }
        }
        val result = Result(rows)
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(result, rows))
        return result
    }

    /**
     * The new lines of each file, with their text. Unmoved lines of a renamed file are not new, and neither are lines
     * that only changed their indentation or were taken out somewhere else in the same change.
     */
    private fun newLines(rootDir: File, base: String): Map<String, Map<Int, String>> {
        val mergeBase = git(rootDir, "merge-base", base, "HEAD").trim()
        val added = mutableMapOf<String, MutableMap<Int, String>>()
        val removed = mutableMapOf<String, Int>()
        var file = ""
        var number = 0
        var oldLeft = 0
        var newLeft = 0
        // The options undo whatever the machine's git config does to the format
        for (line in git(rootDir, "diff", "--unified=0", "--find-renames", "-w", "--no-color", "--no-ext-diff",
                "--src-prefix=a/", "--dst-prefix=b/", mergeBase, "--", "*.java").lines()) {
            val hunk = HUNK.find(line)
            when {
                oldLeft > 0 && line.startsWith("-") -> {
                    removed.merge(line.drop(1).trim(), 1, Int::plus)
                    oldLeft--
                }
                newLeft > 0 && line.startsWith("+") -> {
                    added.getOrPut(file, ::mutableMapOf)[number++] = line.drop(1).trim()
                    newLeft--
                }
                line.startsWith("+++ ") -> file = line.removePrefix("+++ b/").trim()
                hunk != null -> {
                    oldLeft = hunk.groupValues[1].ifEmpty { "1" }.toInt()
                    number = hunk.groupValues[2].toInt()
                    newLeft = hunk.groupValues[3].ifEmpty { "1" }.toInt()
                }
            }
        }
        // Files nobody has added to git yet, so a local run counts what CI will
        git(rootDir, "ls-files", "--others", "--exclude-standard", "--", "*.java").lines().filter { it.isNotEmpty() }
            .forEach { path ->
                added[path] = File(rootDir, path).readLines().withIndex()
                    .associateTo(mutableMapOf()) { (index, text) -> index + 1 to text.trim() }
            }
        added.values.forEach { lines ->
            lines.values.removeIf { text ->
                val moved = (removed[text] ?: 0) > 0
                if (moved) removed.merge(text, -1, Int::plus)
                moved
            }
        }
        return added
    }

    private val HUNK = Regex("""^@@ -\d+(?:,(\d+))? \+(\d+)(?:,(\d+))? @@""")

    private fun git(rootDir: File, vararg command: String): String {
        val errors = File.createTempFile("git", ".err")
        try {
            val process = ProcessBuilder("git", "-c", "core.quotepath=off", *command).directory(rootDir)
                .redirectError(errors).start()
            val output = process.inputStream.bufferedReader().readText()
            check(process.waitFor() == 0) { "git ${command.joinToString(" ")} failed: ${errors.readText().trim()}" }
            return output
        } finally {
            errors.delete()
        }
    }

    private fun isStatement(line: String) =
        line.endsWith(";") && !line.startsWith("import ") && !line.startsWith("package ") && !line.startsWith("*")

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
