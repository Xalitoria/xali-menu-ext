package mc.xalitoria.menuext.essentials

import net.xalitoria.menu.ExtensionContext
import net.xalitoria.menu.MenuExtension
import java.lang.reflect.Proxy
import java.net.URLClassLoader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EssentialsExtensionsTest {
    /** Loads the module's classes where no class of EssentialsX can be found, as XaliMenu does before EssentialsX has enabled. */
    private class WithoutEssentials(urls: Array<java.net.URL>) : URLClassLoader(urls, EssentialsExtensionsTest::class.java.classLoader) {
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

    private fun create(loader: ClassLoader, name: String): MenuExtension {
        val type = Class.forName(name, true, loader)
        val field = runCatching { type.getDeclaredField("INSTANCE") }.getOrNull()
        return (field?.get(null) ?: type.getDeclaredConstructor().newInstance()) as MenuExtension
    }

    private val location = EssentialsKitsExtension::class.java.protectionDomain.codeSource.location
    private val javaLocation = EssentialsExtension::class.java.protectionDomain.codeSource.location

    @Test
    fun theExtensionsAreCreatedAndDescribedWithoutEssentialsX() {
        WithoutEssentials(arrayOf(location, javaLocation)).use { loader ->
            for (name in listOf("mc.xalitoria.menuext.essentials.EssentialsExtension", "mc.xalitoria.menuext.essentials.EssentialsKitsExtension")) {
                val extension = create(loader, name)
                assertEquals(listOf("Essentials"), extension.requiredPlugins, name)
                assertTrue(extension.identifier.matches(Regex("[a-z0-9_.-]+")), name)
                assertTrue(extension.canRegister(), name)
            }
        }
    }

    @Test
    fun theIdentifiersAreDifferent() {
        assertEquals(setOf("essentials", "kits"), setOf(EssentialsExtension().identifier, EssentialsKitsExtension.identifier))
    }

    /** What each extension adds, by the name it registers (XaliMenu adds `identifier:`): menu files rely on these, so a change here is a deliberate one. */
    @Test
    fun theyAddWhatTheMenuFilesUse() {
        val added = sortedSetOf<String>()
        val context = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(ExtensionContext::class.java)) { _, method, args ->
            val kind = method.name.removePrefix("register")
            when {
                kind == "ItemSource" -> added += kind
                method.name.startsWith("register") && args != null && args[0] is String -> added += "$kind ${args[0]}"
            }
            null
        } as ExtensionContext
        EssentialsExtension().register(context)
        EssentialsKitsExtension.register(context)

        val expected = listOf(
            // essentials
            "Action warp", "Action home", "Action sethome", "Action delhome", "Action kit", "Action back", "Action afk",
            "Catalog warps", "Catalog homes", "Catalog kits", "Condition state", "Condition home", "Condition kit",
            // kits
            "Action claim", "Action create", "Action add-held", "Action import-inventory", "Action remove-item", "Action give-item",
            "Action set-delay", "Action delete", "Catalog items", "Condition authorized", "Condition exists", "Condition ready",
            "ItemProperty kit-info", "ItemProperty kit-preview", "ItemProperty append-lore", "ItemProperty kit-preview",
            "Completer kits", "Completer preview", "Completer preview-usable", "Completer editor", "ItemSource",
        )
        val missing = expected.filter { it !in added }
        assertTrue(missing.isEmpty(), "missing $missing from $added")
    }
}
