import java.io.File
import java.util.Properties

/**
 * Counts the lines in each module's main sources that still use Guice and compares them with the module's ceiling in
 * `guice-ceilings.properties`. A ceiling only comes down: going over it fails, and so does leaving it above the count,
 * so every pull request that removes Guice also lowers the ceiling.
 */
object GuiceCeilings {

    private val GUICE = Regex("""com\.google\.inject\.|\bgetInjector\(""")

    class Row(val module: String, val count: Int, val ceiling: Int) {
        val over: Boolean = count > ceiling
        val stale: Boolean = count < ceiling
    }

    fun check(sources: Map<String, File>, ceilingsFile: File, summaryFile: File): List<Row> {
        val ceilings = Properties().apply { ceilingsFile.reader().use { load(it) } }
        val rows = ceilings.stringPropertyNames().sorted().map { module ->
            val root = sources[module] ?: error("guice-ceilings.properties names $module, which is not a module")
            Row(module, count(root), ceilings.getProperty(module).trim().toInt())
        }
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(rows))
        return rows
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
                row.stale -> ":arrow_down: lower the ceiling to ${row.count}"
                row.count == 0 -> ":white_check_mark: free of Guice"
                else -> ""
            }
            appendLine("| ${row.module} | ${row.count} | ${row.ceiling} | $status |")
        }
        appendLine("| **Total** | ${rows.sumOf { it.count }} | ${rows.sumOf { it.ceiling }} | |")
    }
}
