package mc.xalitoria.menuext.essentials

import net.xalitoria.menu.ExtensionContext
import net.xalitoria.menu.MenuExtension
import java.io.File
import java.lang.reflect.Proxy
import java.net.URL
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EssentialsExtensionsTest {
    /** Loads the module's classes where no class of EssentialsX can be found, as XaliMenu does before EssentialsX has enabled. */
    private class WithoutEssentials(urls: Array<URL>) : URLClassLoader(urls, EssentialsExtensionsTest::class.java.classLoader) {
        override fun loadClass(name: String, resolve: Boolean): Class<*> {
            if (name.startsWith("com.earth2me.") || name.startsWith("net.ess3.")) throw ClassNotFoundException(name)
            if (name.startsWith("mc.xalitoria.menuext.")) {
                synchronized(getClassLoadingLock(name)) {
                    val loaded = findLoadedClass(name) ?: findClass(name)
                    if (resolve) resolveClass(loaded)
                    return loaded
                }
            }
            return super.loadClass(name, resolve)
        }
    }

    private fun fakeContext(
        id: String,
        dataFolder: Path,
        added: MutableCollection<String>,
        registeredFolders: MutableCollection<File>,
    ): ExtensionContext {
        val logger = Logger.getLogger("test-$id").also { it.useParentHandlers = false }
        return Proxy.newProxyInstance(javaClass.classLoader, arrayOf(ExtensionContext::class.java)) { _, method, args ->
            when (method.name) {
                "getDataFolder" -> dataFolder.toFile()
                "getLogger" -> logger
                "registerMenuFolder" -> {
                    registeredFolders += args[0] as File
                    id
                }
                else -> {
                    val kind = method.name.removePrefix("register")
                    when {
                        kind == "ItemSource" -> added += kind
                        method.name.startsWith("register") && args != null && args[0] is String -> added += "$kind ${args[0]}"
                    }
                    null
                }
            }
        } as ExtensionContext
    }

    private val location = EssentialsKitsExtension::class.java.protectionDomain.codeSource.location
    private val javaLocation = EssentialsExtension::class.java.protectionDomain.codeSource.location

    @Test
    fun `the extensions are created and described without EssentialsX`() {
        WithoutEssentials(arrayOf(location, javaLocation)).use { loader ->
            for (name in ["mc.xalitoria.menuext.essentials.EssentialsExtension", "mc.xalitoria.menuext.essentials.EssentialsKitsExtension"]) {
                val type = Class.forName(name, true, loader)
                val field = runCatching { type.getDeclaredField("INSTANCE") }.getOrNull()
                val extension = (field?.get(null) ?: type.getDeclaredConstructor().newInstance()) as MenuExtension
                assertEquals(["Essentials"], extension.requiredPlugins, name)
                assertTrue(extension.identifier.matches(Regex("[a-z0-9_.-]+")), name)
                assertTrue(extension.canRegister(), name)
            }
        }
    }

    @Test
    fun `the identifiers are different`() {
        assertEquals(setOf("essentials", "kits"), setOf(EssentialsExtension().identifier, EssentialsKitsExtension.identifier))
    }

    /** What each extension adds, by the name it registers (XaliMenu adds `identifier:`): menu files rely on these, so a change here is a deliberate one. */
    @Test
    fun `they add what the menu files use`() {
        val root = Files.createTempDirectory("menu-ext-test")
        try {
            val added = sortedSetOf<String>()
            val folders = ArrayList<File>()
            val essDir = root.resolve("extensions/essentials")
            val kitsDir = root.resolve("extensions/kits")
            EssentialsExtension().register(fakeContext("essentials", essDir, added, folders))
            EssentialsKitsExtension.register(fakeContext("kits", kitsDir, added, folders))

            val expected = [
                // essentials
                "Action warp", "Action home", "Action sethome", "Action delhome", "Action kit", "Action back", "Action afk",
                "Catalog warps", "Catalog homes", "Catalog kits", "Condition state", "Condition home", "Condition kit",
                // kits
                "Action claim", "Action create", "Action add-held", "Action import-inventory", "Action remove-item", "Action give-item",
                "Action set-delay", "Action delete", "Catalog items", "Condition authorized", "Condition exists", "Condition ready",
                "ItemProperty kit-info", "ItemProperty kit-preview", "ItemProperty append-lore",
                "Completer kits", "Completer preview", "Completer preview-usable", "Completer editor", "ItemSource",
            ]
            val missing = expected.filter { it !in added }
            assertTrue(missing.isEmpty(), "missing $missing from $added")

            assertEquals([essDir.resolve("menus").toFile(), kitsDir.resolve("menus").toFile()], folders)
            for (name in ShippedMenus.ESSENTIALS) assertTrue(essDir.resolve("menus/$name.conf").exists(), "missing shipped menu essentials:$name")
            for (name in ShippedMenus.KITS) assertTrue(kitsDir.resolve("menus/$name.conf").exists(), "missing shipped menu kits:$name")
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `shipped menus keep admin edits and detect manual copies`() {
        val root = Files.createTempDirectory("menu-ext-shipped")
        try {
            val folder = root.resolve("extensions/kits/menus")
            val defaults = ShippedMenus.read("kits", ShippedMenus.KITS)
            assertEquals(ShippedMenus.KITS, ShippedMenus.write(folder, defaults))

            // Cross-menu opens in shipped kits menus address each other by full namespace id, and kits.conf claims /kit and /kits.
            assertTrue("commands = [\"kit\", \"kits\"]" in defaults.getValue("kits"))
            assertTrue("menu = \"kits:kitpreview\"" in defaults.getValue("kits"))
            assertTrue("menu = \"kits:kiteditor\"" in defaults.getValue("kits"))
            assertTrue("menu = \"kits:kits\"" in defaults.getValue("kitpreview"))
            assertTrue("kit = [\"@kits:preview-usable\"]" in defaults.getValue("kitpreview"))
            assertTrue("condition { type = \"kits:exists\", name = \"{kit}\", permitted = true }" in defaults.getValue("kitpreview"))
            assertTrue("menu = \"kits:kits\"" in defaults.getValue("kiteditor"))

            // An admin's edits are never overwritten automatically.
            val edited = folder.resolve("kits.conf")
            edited.writeText("# customized\ntitle = \"Custom Kits\"\n")
            assertEquals([], ShippedMenus.write(folder, defaults))
            assertEquals("# customized\ntitle = \"Custom Kits\"\n", edited.readText())

            // Replacing backs up the admin's file beside the restored default.
            assertEquals(["kits"], ShippedMenus.write(folder, defaults, replace = true))
            assertEquals("# customized\ntitle = \"Custom Kits\"\n", folder.resolve("kits.conf.bak").readText())
            assertEquals(defaults.getValue("kits"), edited.readText())

            // Earlier manual copies in plugins/XaliMenu/menus are detected without touching them.
            val rootMenus = root.resolve("menus").also { it.createDirectories() }
            rootMenus.resolve("kits.conf").writeText("title = \"Old\"\n")
            assertEquals(["kits"], ShippedMenus.leftovers(rootMenus, ShippedMenus.KITS))
            assertTrue(rootMenus.resolve("kits.conf").exists())
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
