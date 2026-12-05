package mc.xalitoria.menuext.essentials

import net.xalitoria.menu.ExtensionContext
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * Default menus shipped inside the extension jar (`resources/menus/<namespace>/<name>.conf`) and extracted on first
 * load into each extension's own `menus/` folder (`plugins/XaliMenu/extensions/<namespace>/menus/`). Files already on
 * disk belong to the server admin and are never overwritten automatically.
 */
object ShippedMenus {
    @JvmField
    val ESSENTIALS: List<String> = ["es", "esw", "esh", "esk"]

    @JvmField
    val KITS: List<String> = ["kits", "kitpreview", "kiteditor"]

    /** Reads the bundled `.conf` files for [namespace] from this jar's classpath. */
    fun read(namespace: String, names: List<String>): Map<String, String> = buildMap {
        val loader = ShippedMenus::class.java.classLoader
        for (name in names) {
            val resource = "menus/$namespace/$name.conf"
            val text = loader.getResourceAsStream(resource)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Missing bundled menu resource: $resource")
            put(name, text)
        }
    }

    /** Renames `<name>.conf` in [folder] to `<name>.conf.bak`, replacing an earlier backup; false if there is no such file. */
    @Synchronized
    fun backUp(folder: Path, name: String): Boolean {
        val file = folder.resolve("$name.conf")
        if (!file.exists()) return false
        file.moveTo(folder.resolve("$name.conf.bak"), overwrite = true)
        return true
    }

    /**
     * Writes each of [menus] as `<name>.conf` into [folder] where there is no such file. Existing files are left untouched
     * unless [replace] is true (backing up the previous file to `<name>.conf.bak`). Returns the menu names written.
     */
    @Synchronized
    fun write(folder: Path, menus: Map<String, String>, replace: Boolean = false): List<String> {
        folder.createDirectories()
        val written = ArrayList<String>()
        for ([name, text] in menus) {
            val file = folder.resolve("$name.conf")
            if (file.exists() && (!replace || file.readText(Charsets.UTF_8) == text)) continue
            put(folder, name, text)
            written.add(name)
        }
        return written
    }

    private fun put(folder: Path, name: String, text: String) {
        val staged = folder.resolve("$name.conf.tmp")
        try {
            staged.writeText(text, Charsets.UTF_8)
            backUp(folder, name)
            staged.moveTo(folder.resolve("$name.conf"), overwrite = true)
        } finally {
            staged.deleteIfExists()
        }
    }

    /** Names of menus that also exist directly in XaliMenu's root `menus/` folder from an earlier manual copy. */
    fun leftovers(xaliMenuMenus: Path, names: List<String>): List<String> =
        names.filter { xaliMenuMenus.resolve("$it.conf").exists() }

    /**
     * Extracts missing shipped menus for [namespace] into `context.dataFolder/menus` and registers that folder with
     * XaliMenu. Returns the namespace XaliMenu assigned to the registered folder.
     */
    @JvmStatic
    fun install(context: ExtensionContext, namespace: String, names: List<String>): String {
        val folder = context.dataFolder.toPath().resolve("menus")
        val written = write(folder, read(namespace, names))
        if (written.isNotEmpty()) {
            context.logger.info("Wrote default menus (${written.joinToString()}) into $folder.")
        }
        val rootMenus = context.dataFolder.toPath().parent?.parent?.resolve("menus")
        if (rootMenus != null) {
            val dupes = leftovers(rootMenus, names)
            if (dupes.isNotEmpty()) {
                context.logger.info(
                    "Found earlier manual copies in $rootMenus (${dupes.joinToString { "$it.conf" }}); " +
                        "the extension now ships its own menus in $folder (namespace '$namespace'). " +
                        "Remove the copies in $rootMenus if you want the shipped ones to handle their commands.",
                )
            }
        }
        return context.registerMenuFolder(folder.toFile())
    }
}
