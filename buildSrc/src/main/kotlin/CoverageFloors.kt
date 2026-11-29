import java.io.File
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.floor
import org.w3c.dom.Element

/**
 * Compares each module's JaCoCo line coverage with its floor in `coverage-floors.properties`
 * and writes a Markdown table of the result.
 */
object CoverageFloors {

    class Row(val module: String, val covered: Int, val total: Int, val floor: Int?) {
        val percent: Double? = if (total == 0) null else covered * 100.0 / total
        val failed: Boolean = floor != null && (percent ?: 0.0) < floor
        val canRise: Boolean = floor != null && percent != null && floor(percent).toInt() > floor
    }

    fun check(reports: Map<String, File>, floorsFile: File, summaryFile: File): List<Row> {
        val floors = Properties().apply { floorsFile.reader().use { load(it) } }
        val rows = reports.toSortedMap().map { (module, report) ->
            val (covered, total) = if (report.isFile) lineCounter(report) else 0 to 0
            Row(module, covered, total, floors.getProperty(module)?.trim()?.toInt())
        }
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(rows))
        return rows
    }

    private fun lineCounter(report: File): Pair<Int, Int> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }
        val root = factory.newDocumentBuilder().parse(report).documentElement
        val counters = root.childNodes
        for (i in 0 until counters.length) {
            val node = counters.item(i)
            if (node is Element && node.tagName == "counter" && node.getAttribute("type") == "LINE") {
                val covered = node.getAttribute("covered").toInt()
                return covered to covered + node.getAttribute("missed").toInt()
            }
        }
        return 0 to 0
    }

    private fun markdown(rows: List<Row>): String = buildString {
        appendLine("## Line coverage")
        appendLine()
        appendLine("| Module | Lines covered | Coverage | Floor | |")
        appendLine("|---|---:|---:|---:|---|")
        for (row in rows) {
            val coverage = row.percent?.let { "%.1f%%".format(it) } ?: "no tests"
            val floor = row.floor?.let { "$it%" } ?: "none"
            val status = when {
                row.failed -> ":x: below floor"
                row.canRise -> ":arrow_up: floor can rise to ${floor(row.percent!!).toInt()}%"
                else -> ""
            }
            appendLine("| ${row.module} | ${row.covered} / ${row.total} | $coverage | $floor | $status |")
        }
        val covered = rows.sumOf { it.covered }
        val total = rows.sumOf { it.total }
        if (total > 0) {
            appendLine("| **All modules** | $covered / $total | ${"%.1f%%".format(covered * 100.0 / total)} | | |")
        }
    }
}
