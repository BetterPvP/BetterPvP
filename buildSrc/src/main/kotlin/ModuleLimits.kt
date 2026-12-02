import java.io.File
import java.util.Properties

/**
 * Reads a setting each module keeps in a file of its own, such as `plugins/core/coverage-floor`, so pull requests that
 * change different modules never edit the same file.
 *
 * Each file holds `key=value` lines. A key is the module itself, or a package of it written `module.package`, such
 * as `core.framework.economy`. A file naming another module's key fails the build, so a line cannot quietly count
 * for the wrong module.
 */
object ModuleLimits {

    /** Every module's `fileName`, merged into one set of keys. Modules without the file have none. */
    fun load(moduleDirs: Map<String, File>, fileName: String): Properties {
        val merged = Properties()
        for ((module, dir) in moduleDirs.toSortedMap()) {
            val file = dir.resolve(fileName)
            if (!file.isFile) {
                continue
            }
            val own = Properties().apply { file.reader().use { load(it) } }
            for (key in own.stringPropertyNames()) {
                require(key == module || key.startsWith("$module.")) {
                    "$module/$fileName names $key, which belongs to another module"
                }
                merged.setProperty(key, own.getProperty(key).trim())
            }
        }
        return merged
    }

    /** Rewrites `key`'s value in its module's `fileName`, keeping the file's other lines and comments. */
    fun write(moduleDir: File, fileName: String, key: String, value: Int) {
        val file = moduleDir.resolve(fileName)
        val lines = file.readLines()
        val updated = lines.map { line -> if (line.substringBefore('=').trim() == key) "$key=$value" else line }
        file.writeText(updated.joinToString("\n", postfix = "\n"))
    }
}
