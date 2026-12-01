import java.io.File

/**
 * Counts the lines in each module's main sources that still use Guice and compares them with the module's ceiling in
 * `<module>/guice-ceiling`. Going over a ceiling fails. A count below its ceiling only prints a hint, so pull requests
 * that remove Guice don't have to touch it. `-PupdateGuiceCeilings` lowers the ceilings, never raises.
 */
object GuiceCeilings {

    private val GUICE = Regex("""com\.google\.inject\.|\bgetInjector\(""")

    class Row(val module: String, val count: Int, val ceiling: Int) {
        val over: Boolean = count > ceiling
        val stale: Boolean = count < ceiling
    }

    const val FILE = "guice-ceiling"

    fun check(moduleDirs: Map<String, File>, summaryFile: File): List<Row> {
        val ceilings = ModuleLimits.load(moduleDirs, FILE)
        val rows = ceilings.stringPropertyNames().sorted().map { module ->
            Row(module, count(moduleDirs.getValue(module).resolve("src/main")), ceilings.getProperty(module).toInt())
        }
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(rows))
        return rows
    }

    fun lower(moduleDirs: Map<String, File>, rows: List<Row>) {
        rows.forEach { ModuleLimits.write(moduleDirs.getValue(it.module), FILE, it.module, it.count) }
    }

    private fun count(root: File): Int = root.walkTopDown()
        .filter { it.isFile && (it.extension == "java" || it.extension == "kt") }
        .sumOf { file -> file.useLines { lines -> lines.count { GUICE.containsMatchIn(it) } } }

    private fun markdown(rows: List<Row>): String = buildString {
        appendLine("## Guice left in Dagger modules")
        appendLine()
        appendLine("| Module | Lines using Guice | Ceiling | |")
        appendLine("|---|---:|---:|---|")
        for (row in rows) {
            val status = when {
                row.over -> ":x: over the ceiling"
                row.stale -> ":arrow_down: can lower to ${row.count}"
                row.count == 0 -> ":white_check_mark: free of Guice"
                else -> ""
            }
            appendLine("| ${row.module} | ${row.count} | ${row.ceiling} | $status |")
        }
        appendLine("| **Total** | ${rows.sumOf { it.count }} | ${rows.sumOf { it.ceiling }} | |")
    }
}
