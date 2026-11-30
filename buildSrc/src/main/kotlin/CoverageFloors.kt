import java.io.File
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.floor
import org.w3c.dom.Element

/**
 * Compares JaCoCo line coverage with the floors in `coverage-floors.properties`, shows the targets from
 * `coverage-targets.properties` beside them, and writes a Markdown table of the result.
 *
 * A key is a module, such as `core`, or a package of one written `module.package`, such as `core.framework.economy`
 * for `me.mykindos.betterpvp.core.framework.economy` and everything below it.
 */
object CoverageFloors {

    class Row(val name: String, val covered: Int, val total: Int, val floor: Int?, val target: Int?) {
        val percent: Double? = if (total == 0) null else covered * 100.0 / total
        val failed: Boolean = floor != null && (percent ?: 0.0) < floor
        val canRise: Boolean = floor != null && percent != null && floor(percent).toInt() > floor
        val module: Boolean = !name.contains('.')
    }

    fun check(reports: Map<String, File>, floorsFile: File, targetsFile: File, summaryFile: File): List<Row> {
        val floors = load(floorsFile)
        val targets = load(targetsFile)
        val packages = (floors.stringPropertyNames() + targets.stringPropertyNames()).filter { it.contains('.') }.toSet()

        val rows = mutableListOf<Row>()
        for ((module, report) in reports.toSortedMap()) {
            val root = if (report.isFile) parse(report) else null
            val (covered, total) = root?.let { lineCounter(it) } ?: (0 to 0)
            rows += Row(module, covered, total, floors.intOrNull(module), targets.intOrNull(module))
            for (key in packages.filter { it.substringBefore('.') == module }.sorted()) {
                val prefix = "me/mykindos/betterpvp/$module/" + key.substringAfter('.').replace('.', '/')
                val (packageCovered, packageTotal) = root?.let { packageLines(it, prefix) } ?: (0 to 0)
                rows += Row(key, packageCovered, packageTotal, floors.intOrNull(key), targets.intOrNull(key))
            }
        }
        summaryFile.parentFile.mkdirs()
        summaryFile.writeText(markdown(rows))
        return rows
    }

    private fun load(file: File): Properties = Properties().apply { if (file.isFile) file.reader().use { load(it) } }

    private fun Properties.intOrNull(key: String): Int? = getProperty(key)?.trim()?.toInt()

    private fun parse(report: File): Element {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }
        return factory.newDocumentBuilder().parse(report).documentElement
    }

    private fun lineCounter(parent: Element): Pair<Int, Int> {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && node.tagName == "counter" && node.getAttribute("type") == "LINE") {
                val covered = node.getAttribute("covered").toInt()
                return covered to covered + node.getAttribute("missed").toInt()
            }
        }
        return 0 to 0
    }

    private fun packageLines(root: Element, prefix: String): Pair<Int, Int> {
        var covered = 0
        var total = 0
        val children = root.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && node.tagName == "package") {
                val name = node.getAttribute("name")
                if (name == prefix || name.startsWith("$prefix/")) {
                    val (c, t) = lineCounter(node)
                    covered += c
                    total += t
                }
            }
        }
        return covered to total
    }

    private fun markdown(rows: List<Row>): String = buildString {
        appendLine("## Line coverage")
        appendLine()
        appendLine("| Module | Lines covered | Coverage | Floor | Target | |")
        appendLine("|---|---:|---:|---:|---:|---|")
        for (row in rows) {
            val coverage = row.percent?.let { "%.1f%%".format(it) } ?: "no tests"
            val floor = row.floor?.let { "$it%" } ?: "none"
            val target = row.target?.let { "$it%" } ?: ""
            val status = when {
                row.failed -> ":x: below floor"
                row.canRise -> ":arrow_up: floor can rise to ${floor(row.percent!!).toInt()}%"
                else -> ""
            }
            val name = if (row.module) row.name else "&nbsp;&nbsp;${row.name}"
            appendLine("| $name | ${row.covered} / ${row.total} | $coverage | $floor | $target | $status |")
        }
        val modules = rows.filter { it.module }
        val covered = modules.sumOf { it.covered }
        val total = modules.sumOf { it.total }
        if (total > 0) {
            appendLine("| **All modules** | $covered / $total | ${"%.1f%%".format(covered * 100.0 / total)} | | | |")
        }
    }
}
