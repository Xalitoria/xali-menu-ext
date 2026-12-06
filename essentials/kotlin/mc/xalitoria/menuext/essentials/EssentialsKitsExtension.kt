package mc.xalitoria.menuext.essentials

import com.earth2me.essentials.Kit
import com.earth2me.essentials.MetaItemStack
import com.earth2me.essentials.User
import com.earth2me.essentials.craftbukkit.Inventories
import net.ess3.api.IEssentials
import net.ess3.api.TranslatableException
import net.ess3.provider.SerializationProvider
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.xalitoria.menu.Action
import net.xalitoria.menu.Catalog
import net.xalitoria.menu.Condition
import net.xalitoria.menu.ExtensionContext
import net.xalitoria.menu.ItemProperty
import net.xalitoria.menu.ItemSource
import net.xalitoria.menu.MenuContext
import net.xalitoria.menu.MenuExtension
import net.xalitoria.menu.ValidatedItemProperty
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import java.util.Base64
import java.util.Locale
import java.util.TreeSet
import java.util.concurrent.ConcurrentHashMap

/**
 * All-in-one XaliMenu extension for EssentialsX kits: kit list/selector (`kits.conf`), kit preview (`kitpreview.conf`),
 * and in-game kit editor (`kiteditor.conf`).
 *
 * One of the two extensions in the jar of the `menu-ext/essentials` module, which goes into `plugins/XaliMenu/extensions`; XaliMenu's
 * API, EssentialsX and the Kotlin runtime are not shaded.
 *
 * - Completers: `@kits:kits` (claimable kits), `@kits:preview` (`essentials.showkit`), `@kits:preview-usable`
 *   (`essentials.showkit` + `essentials.kits.<name>`), `@kits:editor` (`essentials.createkit`).
 * - Conditions: `kits:authorized` (`node`), `kits:exists` (`name`, optional `permitted = false`), `kits:ready` (`name`).
 * - Catalogs: `kits:kits` (`usable = false`, requires `essentials.kit`), `kits:items` (`kit`, `mode = preview|editor`).
 * - Item source: `kits:<kit>/<slot>` producing the exact parsed `ItemStack` EssentialsX gives for that entry.
 * - Item properties: `kits:kit-info` (`kit`), `kits:kit-preview` (`kit`, optional `prefix`), `kits:append-lore` (`lines`).
 * - Actions: `kits:claim` (`essentials.kit` + `essentials.kits.<name>`), `kits:create` / `add-held` / `import-inventory` /
 *   `remove-item` / `give-item` / `set-delay` (`essentials.createkit`), and `kits:delete` (`essentials.delkit` + `essentials.kits.<name>`).
 *
 * All EssentialsX references stay inside [KitsSupport] so this object loads cleanly before EssentialsX enables.
 */
object EssentialsKitsExtension : MenuExtension() {
    override val identifier = "kits"
    override val author = "xalitoria"
    override val version = "1.1.0"
    override val requiredPlugins = listOf("Essentials")

    override fun register(context: ExtensionContext) {
        KitsSupport.register(context)
    }
}

/** Everything that touches EssentialsX classes. */
private object KitsSupport {
    private val KIT_NAME = Regex("[a-z0-9_-]+")
    private val SPACES = Regex(" +")

    /** One parsed item entry paired with its index in EssentialsX's raw `items` list. */
    data class ParsedItem(val rawIndex: Int, val stack: ItemStack)
    private class CachedKit(val rawRef: Any?, val lines: List<String>, val entries: List<ParsedItem>)
    private val parsedCache = ConcurrentHashMap<String, CachedKit>()

    /** Registers all kit completers, conditions, catalogs, item sources, item properties, actions, and shipped menus. */
    fun register(context: ExtensionContext) {
        // Completers.
        context.registerCompleter("kits") { sender -> usableKitNames(sender) }
        context.registerCompleter("preview") { sender -> previewKitNames(sender, usableOnly = false) }
        context.registerCompleter("preview-usable") { sender -> previewKitNames(sender, usableOnly = true) }
        context.registerCompleter("editor") { sender -> editorKitNames(sender) }

        // Conditions.
        context.registerCondition("authorized") { s ->
            val node = s.requireString("node")
            Condition { ctx ->
                val ess = essentials() ?: return@Condition false
                val perm = ctx.parse(node).trim()
                perm.isNotEmpty() && ess.getUser(ctx.player).isAuthorized(perm)
            }
        }
        context.registerCondition("exists") { s ->
            val name = s.requireString("name")
            val permitted = s.boolean("permitted", false)
            Condition { ctx ->
                val ess = essentials() ?: return@Condition false
                val resolved = ctx.parse(name).trim()
                if (resolved.isEmpty()) return@Condition false
                val match = ess.kits.matchKit(resolved) ?: return@Condition false
                !permitted || permitted(match, ess.getUser(ctx.player))
            }
        }
        context.registerCondition("ready") { s ->
            val name = s.requireString("name")
            Condition { ctx ->
                val ess = essentials() ?: return@Condition false
                val match = ess.kits.matchKit(ctx.parse(name).trim()) ?: return@Condition false
                val user = ess.getUser(ctx.player)
                if (!user.isAuthorized("essentials.kit") || !permitted(match, user)) return@Condition false
                runCatching { ready(Kit(match, ess), user) }.getOrDefault(false)
            }
        }

        // Catalogs.
        context.registerCatalog(
            "kits",
            mapOf(
                "name" to "tools",
                "delay" to "600",
                "delay_text" to "10m",
                "items" to "4",
                "permitted" to "true",
                "ready" to "true",
                "wait" to "0",
                "wait_text" to "Ready",
                "status" to "Ready",
                "icon" to "kits:tools/0",
            ),
            mapOf("usable" to "false"),
        ) { s ->
            val usable = s.boolean("usable", false)
            Catalog { ctx -> kitsCatalog(ctx, usable) }
        }
        context.registerCatalog(
            "items",
            mapOf("kit" to "tools", "slot" to "0", "amount" to "1", "material" to "stone_sword"),
            mapOf("kit" to "{kit}", "mode" to "preview"),
        ) { s ->
            val kitExpr = s.requireString("kit")
            val mode = s.string("mode", "preview").lowercase(Locale.ROOT)
            val perm = when (mode) {
                "preview" -> "essentials.showkit"
                "editor" -> "essentials.createkit"
                else -> throw IllegalArgumentException("'mode' must be preview or editor, not '$mode'")
            }
            Catalog { ctx -> kitItemsCatalog(ctx, kitExpr, perm) }
        }

        // Item source.
        context.registerItemSource(object : ItemSource {
            override val prefix = "kits"

            override fun item(id: String): ItemStack? {
                val ess = essentials() ?: return null
                val slash = id.lastIndexOf('/')
                if (slash <= 0 || slash == id.length - 1) return null
                val kitName = id.substring(0, slash)
                val index = id.substring(slash + 1).toIntOrNull() ?: return null
                if (index < 0) return null
                val entries = parseEntries(ess, kitName)
                val copy = entries.getOrNull(index)?.stack?.clone() ?: return null
                stripLivePdc(copy)
                return copy
            }
        })

        // Item properties.
        context.registerItemProperty("kit-info", mapOf("kit" to "{kit}")) { s ->
            KitInfoProperty(s.requireString("kit"))
        }
        context.registerItemProperty("kit-preview", mapOf("kit" to "tools", "prefix" to "&7- ")) { s ->
            KitPreviewProperty(s.requireString("kit"), s.string("prefix", "&7- "))
        }
        context.registerItemProperty("append-lore", mapOf("lines" to "[\"&7Line\"]")) { s ->
            val lines = s.strings("lines")
            ItemProperty { item, ctx ->
                if (lines.isEmpty()) return@ItemProperty
                val extra = lines.map { noItalic(ctx.component(it)) }
                item.editMeta { meta ->
                    val lore = meta.lore()?.toMutableList() ?: mutableListOf()
                    lore.addAll(extra)
                    meta.lore(lore)
                }
            }
        }

        // Actions.
        context.registerAction("claim") { s ->
            val kitExpr = s.requireString("kit")
            Action { ctx -> claimKit(ctx, kitExpr) }
        }
        context.registerAction("create") { s ->
            val kitExpr = s.requireString("kit")
            val delay = s.long("delay", 0L)
            if (delay < -1) throw IllegalArgumentException("'delay' must be -1 (one-time) or 0 and above, not $delay")
            Action { ctx -> createKit(ctx, kitExpr, delay) }
        }
        context.registerAction("add-held") { s ->
            val kitExpr = s.requireString("kit")
            Action { ctx -> addHeldItem(ctx, kitExpr) }
        }
        context.registerAction("import-inventory") { s ->
            val kitExpr = s.requireString("kit")
            Action { ctx -> importInventory(ctx, kitExpr) }
        }
        context.registerAction("remove-item") { s ->
            val kitExpr = s.requireString("kit")
            val slotExpr = s.requireString("slot")
            Action { ctx -> removeItem(ctx, kitExpr, slotExpr) }
        }
        context.registerAction("give-item") { s ->
            val kitExpr = s.requireString("kit")
            val slotExpr = s.requireString("slot")
            Action { ctx -> giveItem(ctx, kitExpr, slotExpr) }
        }
        context.registerAction("set-delay") { s ->
            val kitExpr = s.requireString("kit")
            val delayExpr = s.requireString("delay")
            Action { ctx -> setDelay(ctx, kitExpr, delayExpr) }
        }
        context.registerAction("delete") { s ->
            val kitExpr = s.requireString("kit")
            Action { ctx -> deleteKit(ctx, kitExpr) }
        }

        ShippedMenus.install(context, "kits", ShippedMenus.KITS)
    }

    // Helpers.

    private fun essentials(): IEssentials? = Bukkit.getPluginManager().getPlugin("Essentials") as? IEssentials

    private fun noItalic(component: Component): Component =
        component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)

    private fun permitted(kitName: String, user: User): Boolean =
        user.isAuthorized("essentials.kits.${kitName.lowercase(Locale.ROOT)}")

    private fun nextUse(kit: Kit, user: User): Long = runCatching { kit.getNextUse(user) }.getOrDefault(-1L)

    private fun ready(kit: Kit, user: User): Boolean = nextUse(kit, user) == 0L

    private fun waiting(nextUseMs: Long): Long =
        if (nextUseMs <= 0L) 0L else maxOf(0L, (nextUseMs - System.currentTimeMillis() + 999L) / 1000L)

    private fun delayOf(ess: IEssentials, match: String): Long {
        val kit = ess.kits.getKit(match) ?: return 0L
        val value = kit["delay"] ?: return 0L
        return when (value) {
            is Number -> value.toLong()
            else -> value.toString().trim().toLongOrNull() ?: 0L
        }
    }

    private fun formatDelay(seconds: Long): String {
        if (seconds < 0L) return "One-time"
        if (seconds == 0L) return "None"
        val d = seconds / 86400
        val h = (seconds % 86400) / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return buildString {
            if (d > 0) append(d).append("d ")
            if (h > 0) append(h).append("h ")
            if (m > 0) append(m).append("m ")
            if (s > 0 || isEmpty()) append(s).append("s")
        }.trim()
    }

    private fun currencyOf(ess: IEssentials): String =
        ess.settings.currencySymbol?.takeIf { it.isNotEmpty() } ?: "$"

    private fun isNonItemLine(line: String, currency: String): Boolean =
        line.isEmpty() || line.startsWith("/") || line.startsWith("$") || line.startsWith(currency)

    /** The kit's raw `items` lines; an empty kit is an empty list, but a kit that cannot be read is `null`, so no write replaces it with nothing. */
    private fun rawLines(ess: IEssentials, match: String): MutableList<String>? =
        runCatching { Kit(match, ess).items?.toMutableList() ?: mutableListOf() }.getOrNull()

    private fun unreadable(ctx: MenuContext, kit: String) {
        ctx.player.sendMessage(ctx.component("&cKit &e$kit &ccannot be read, so it was left unchanged."))
        ctx.abort()
    }

    private fun countItemLines(lines: List<String>?, currency: String): Int {
        if (lines.isNullOrEmpty()) return 0
        var count = 0
        for (line in lines) {
            if (!isNonItemLine(line.trim(), currency)) count++
        }
        return count
    }

    /** Strips custom PersistentDataContainer keys recursively (including containers/bundles) from preview stacks. */
    private fun stripLivePdc(stack: ItemStack) {
        val meta = stack.itemMeta ?: return
        val pdc = meta.persistentDataContainer
        for (key in pdc.keys.toList()) pdc.remove(key)
        if (meta is org.bukkit.inventory.meta.BlockStateMeta && meta.hasBlockState()) {
            val state = meta.blockState
            if (state is org.bukkit.block.Container) {
                for (child in state.inventory.contents) if (child != null) stripLivePdc(child)
                meta.blockState = state
            }
        }
        if (meta is org.bukkit.inventory.meta.BundleMeta) {
            val cleaned = meta.items.map { it.clone().also(::stripLivePdc) }
            meta.setItems(cleaned)
        }
        stack.itemMeta = meta
    }

    /** Parses the real items of [kitName], keeping each item's original index in the kit's raw `items` list. */
    private fun parseEntries(ess: IEssentials, kitName: String): List<ParsedItem> = synchronized(ess.kits) {
        val match = ess.kits.matchKit(kitName) ?: return emptyList()
        val rawMap = ess.kits.getKit(match)
        val rawRef = rawMap?.get("items")
        val cached = parsedCache[match]
        if (cached != null && rawRef != null && cached.rawRef === rawRef) return cached.entries

        val lines = rawLines(ess, match)
        if (lines.isNullOrEmpty()) {
            parsedCache.remove(match)
            return emptyList()
        }
        if (cached != null && cached.lines == lines) return cached.entries

        val currency = currencyOf(ess)
        val allowUnsafe = ess.settings.allowUnsafeEnchantments()
        val serializer = ess.provider(SerializationProvider::class.java)

        val result = ArrayList<ParsedItem>()
        for (rawIndex in lines.indices) {
            var line = lines[rawIndex].trim()
            if (isNonItemLine(line, currency)) continue
            if (line.startsWith("slot:")) {
                val space = line.indexOf(' ')
                if (space != -1) line = line.substring(space + 1).trim()
            }
            val stack = runCatching {
                if (line.startsWith("@")) {
                    serializer?.deserializeItem(Base64.getMimeDecoder().decode(line.substring(1)))
                } else {
                    val parts = line.split(SPACES)
                    if (parts.isEmpty() || parts[0].isEmpty()) return@runCatching null
                    val amount = if (parts.size > 1) parts[1].toInt() else 1
                    val base = ess.itemDb.get(parts[0], amount)
                    if (base == null || base.type == Material.AIR) return@runCatching null
                    val meta = MetaItemStack(base)
                    if (parts.size > 2) meta.parseStringMeta(null, allowUnsafe, parts.toTypedArray(), 2, ess)
                    meta.itemStack
                }
            }.getOrNull()
            if (stack != null && stack.type != Material.AIR) {
                result.add(ParsedItem(rawIndex, stack))
            }
        }
        if (parsedCache.size > 256 && !parsedCache.containsKey(match)) parsedCache.clear()
        parsedCache[match] = CachedKit(rawRef, lines.toList(), result)
        return result
    }

    /** Serializes [stack] in EssentialsX's `@<base64>` format when available, falling back to `IItemDb.serialize`. */
    private fun serializeItem(ess: IEssentials, stack: ItemStack, slot: Int): String {
        val serializer = ess.provider(SerializationProvider::class.java)
        val encoded = if (serializer != null) {
            "@" + Base64.getEncoder().encodeToString(serializer.serializeItem(stack))
        } else {
            ess.itemDb.serialize(stack)
        }
        return if (slot >= 0) "slot:$slot $encoded" else encoded
    }

    private fun requirePerm(ctx: MenuContext, permission: String): Boolean {
        val ess = essentials() ?: return false
        val user = ess.getUser(ctx.player)
        if (!user.isAuthorized(permission)) {
            user.sendTl("noAccessCommand")
            return false
        }
        return true
    }

    private fun fail(ess: IEssentials, user: User, error: Throwable) {
        if (error is TranslatableException) {
            user.sendTl(error.tlKey, *error.args)
        } else {
            ess.showError(user.source, error, "xalimenu")
        }
    }

    // Completer implementations.

    private fun usableKitNames(sender: CommandSender): List<String> {
        val ess = essentials() ?: return emptyList()
        val user = (sender as? Player)?.let { ess.getUser(it) }
        if (user != null && !user.isAuthorized("essentials.kit")) return emptyList()
        return TreeSet(ess.kits.kitKeys).filter { user == null || permitted(it, user) }
    }

    private fun previewKitNames(sender: CommandSender, usableOnly: Boolean): List<String> {
        val ess = essentials() ?: return emptyList()
        val user = (sender as? Player)?.let { ess.getUser(it) }
        if (user != null && !user.isAuthorized("essentials.showkit")) return emptyList()
        return TreeSet(ess.kits.kitKeys).filter { !usableOnly || user == null || permitted(it, user) }
    }

    private fun editorKitNames(sender: CommandSender): List<String> {
        val ess = essentials() ?: return emptyList()
        if (sender is Player && !ess.getUser(sender).isAuthorized("essentials.createkit")) return emptyList()
        return TreeSet(ess.kits.kitKeys).toList()
    }

    // Catalog implementations.

    private fun kitsCatalog(ctx: MenuContext, usable: Boolean): List<Map<String, String>> {
        val ess = essentials() ?: return emptyList()
        val user = ess.getUser(ctx.player)
        if (!user.isAuthorized("essentials.kit")) return emptyList()

        val currency = currencyOf(ess)
        val rows = ArrayList<Map<String, String>>()
        for (name in TreeSet(ess.kits.kitKeys)) {
            runCatching {
                val allowed = permitted(name, user)
                if (usable && !allowed) return@runCatching
                val kit = Kit(name, ess)
                val delay = delayOf(ess, name)
                val itemCount = countItemLines(kit.items, currency)
                val next = nextUse(kit, user)
                val wait = waiting(next)
                val isReady = allowed && next == 0L
                val status = when {
                    !allowed -> "Locked"
                    isReady -> "Ready"
                    next < 0L -> "Claimed"
                    else -> "Cooldown (${formatDelay(wait)})"
                }
                val waitText = when {
                    isReady -> "Ready"
                    next < 0L -> "Claimed"
                    else -> formatDelay(wait)
                }
                rows.add(
                    linkedMapOf(
                        "name" to name,
                        "delay" to delay.toString(),
                        "delay_text" to formatDelay(delay),
                        "items" to itemCount.toString(),
                        "permitted" to allowed.toString(),
                        "ready" to isReady.toString(),
                        "wait" to wait.toString(),
                        "wait_text" to waitText,
                        "status" to status,
                        "icon" to if (itemCount == 0) "chest" else "kits:$name/0",
                    ),
                )
            }
        }
        return rows
    }

    private fun kitItemsCatalog(ctx: MenuContext, kitExpr: String, permission: String): List<Map<String, String>> {
        val ess = essentials() ?: return emptyList()
        if (!ess.getUser(ctx.player).isAuthorized(permission)) return emptyList()
        val match = ess.kits.matchKit(ctx.parse(kitExpr).trim()) ?: return emptyList()
        val entries = parseEntries(ess, match)
        return entries.mapIndexed { i, entry ->
            linkedMapOf(
                "kit" to match,
                "slot" to i.toString(),
                "amount" to maxOf(1, entry.stack.amount).toString(),
                "material" to entry.stack.type.key.key,
            )
        }
    }

    // Validated item properties.

    private class KitInfoProperty(private val kit: String) : ValidatedItemProperty {
        override fun validate(): List<String> {
            if ('{' in kit || '%' in kit) return emptyList()
            val ess = essentials()
            return if (ess != null && ess.kits.matchKit(kit) == null) listOf("kit '$kit' does not exist") else emptyList()
        }

        override fun apply(item: ItemStack, ctx: MenuContext) {
            val ess = essentials() ?: return
            val match = ess.kits.matchKit(ctx.parse(kit).trim()) ?: return
            val delay = delayOf(ess, match)
            val count = parseEntries(ess, match).size
            val extra = listOf(
                noItalic(ctx.component("&7Delay: &f${formatDelay(delay)} &8(${delay}s)")),
                noItalic(ctx.component("&7Items: &f$count")),
            )
            item.editMeta { meta ->
                val lore = meta.lore()?.toMutableList() ?: mutableListOf()
                lore.addAll(0, extra)
                meta.lore(lore)
            }
        }
    }

    private class KitPreviewProperty(private val kit: String, private val prefix: String) : ValidatedItemProperty {
        override fun validate(): List<String> {
            if ('{' in kit || '%' in kit) return emptyList()
            val ess = essentials()
            return if (ess != null && ess.kits.matchKit(kit) == null) listOf("kit '$kit' does not exist") else emptyList()
        }

        override fun apply(item: ItemStack, ctx: MenuContext) {
            val ess = essentials() ?: return
            val match = ess.kits.matchKit(ctx.parse(kit).trim()) ?: return
            val entries = parseEntries(ess, match)
            if (entries.isEmpty()) return
            val extra = entries.map { entry ->
                noItalic(ctx.component("$prefix${entry.stack.type.key.key} x${maxOf(1, entry.stack.amount)}"))
            }
            item.editMeta { meta ->
                val lore = meta.lore()?.toMutableList() ?: mutableListOf()
                lore.addAll(extra)
                meta.lore(lore)
            }
        }
    }

    // Action implementations.

    private fun claimKit(ctx: MenuContext, kitExpr: String) {
        if (!ctx.player.isOnline || ctx.player.isDead) return ctx.abort()
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.kit")) return ctx.abort()
        val user = ess.getUser(ctx.player)
        if (user.isJailed) {
            user.sendTl("jailMessage")
            return ctx.abort()
        }
        try {
            val match = ess.kits.matchKit(ctx.parse(kitExpr).trim())
            if (match == null) {
                user.sendTl("kitNotFound")
                return ctx.abort()
            }
            val kit = Kit(match, ess)
            kit.checkPerms(user)
            kit.checkDelay(user)
            kit.checkAffordable(user)
            val claimEvent = net.ess3.api.events.KitClaimEvent(user, kit)
            Bukkit.getPluginManager().callEvent(claimEvent)
            if (claimEvent.isCancelled) return ctx.abort()
            kit.chargeUser(user)
            kit.setTime(user)
            val fits = kit.expandItems(user)
            user.sendTl("kitReceive", match)
            if (!fits) user.sendTl("kitInvFull")
        } catch (error: Exception) {
            fail(ess, user, error)
            ctx.abort()
        }
    }

    private fun checkKitPerm(ess: IEssentials, ctx: MenuContext, kitName: String): Boolean {
        val user = ess.getUser(ctx.player)
        return try {
            Kit(kitName, ess).checkPerms(user)
            true
        } catch (error: Exception) {
            fail(ess, user, error)
            false
        }
    }

    private fun createKit(ctx: MenuContext, kitExpr: String, delay: Long) {
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.createkit")) return ctx.abort()
        val name = ctx.parse(kitExpr).trim().lowercase(Locale.ENGLISH)
        if (!KIT_NAME.matches(name)) {
            ctx.player.sendMessage(ctx.component("&cInvalid kit name. Use letters, digits, _ or -."))
            ctx.abort()
            return
        }
        synchronized(ess.kits) {
            if (ess.kits.matchKit(name) != null) {
                ctx.player.sendMessage(ctx.component("&cKit '$name' already exists."))
                ctx.abort()
                return
            }
            ess.kits.addKit(name, ArrayList(), delay)
        }
        ctx.player.sendMessage(ctx.component("&aCreated kit &e$name&a."))
    }

    private fun addHeldItem(ctx: MenuContext, kitExpr: String) {
        if (!ctx.player.isOnline || ctx.player.isDead) return ctx.abort()
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.createkit")) return ctx.abort()
        val held = ctx.player.inventory.itemInMainHand
        if (held.type == Material.AIR || held.amount <= 0) {
            ctx.player.sendMessage(ctx.component("&cHold an item in your main hand to add it."))
            return ctx.abort()
        }
        val match = synchronized(ess.kits) {
            val found = ess.kits.matchKit(ctx.parse(kitExpr).trim())
            if (found == null) {
                ctx.player.sendMessage(ctx.component("&cKit not found."))
                return ctx.abort()
            }
            if (!checkKitPerm(ess, ctx, found)) return ctx.abort()
            val lines = rawLines(ess, found)
            if (lines == null) {
                unreadable(ctx, found)
                return ctx.abort()
            }
            lines.add(serializeItem(ess, held.clone(), -1))
            ess.kits.addKit(found, lines, delayOf(ess, found))
            parsedCache.remove(found)
            found
        }
        ctx.player.sendMessage(ctx.component("&aAdded &f${held.type.key.key} x${held.amount} &ato kit &e$match&a."))
        ctx.refresh()
    }

    private fun importInventory(ctx: MenuContext, kitExpr: String) {
        if (!ctx.player.isOnline || ctx.player.isDead) return ctx.abort()
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.createkit")) return ctx.abort()
        val contents = Inventories.getInventory(ctx.player, true)
        val added = ArrayList<String>()
        for (slot in contents.indices) {
            val stack = contents[slot] ?: continue
            if (stack.type == Material.AIR || stack.amount <= 0) continue
            added.add(serializeItem(ess, stack.clone(), slot))
        }
        if (added.isEmpty()) {
            ctx.player.sendMessage(ctx.component("&cYour inventory is empty."))
            return ctx.abort()
        }
        val importedCount = added.size
        val match = synchronized(ess.kits) {
            val found = ess.kits.matchKit(ctx.parse(kitExpr).trim())
            if (found == null) {
                ctx.player.sendMessage(ctx.component("&cKit not found."))
                return ctx.abort()
            }
            if (!checkKitPerm(ess, ctx, found)) return ctx.abort()
            // Keep existing command and currency lines so editing items does not wipe kit commands or money rewards.
            val currency = currencyOf(ess)
            val existing = rawLines(ess, found)
            if (existing == null) {
                unreadable(ctx, found)
                return ctx.abort()
            }
            for (raw in existing) {
                val trimmed = raw.trim()
                if (trimmed.isNotEmpty() && isNonItemLine(trimmed, currency)) added.add(raw)
            }
            ess.kits.addKit(found, added, delayOf(ess, found))
            parsedCache.remove(found)
            found
        }
        ctx.player.sendMessage(ctx.component("&aImported &f$importedCount &aitem(s) into kit &e$match&a."))
        ctx.refresh()
    }

    private fun removeItem(ctx: MenuContext, kitExpr: String, slotExpr: String) {
        if (!ctx.player.isOnline || ctx.player.isDead) return ctx.abort()
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.createkit")) return ctx.abort()
        val index = ctx.parse(slotExpr).trim().toIntOrNull() ?: return ctx.abort()
        val match = synchronized(ess.kits) {
            val found = ess.kits.matchKit(ctx.parse(kitExpr).trim()) ?: return ctx.abort()
            if (!checkKitPerm(ess, ctx, found)) return ctx.abort()
            val entries = parseEntries(ess, found)
            if (index !in entries.indices) return ctx.abort()
            val rawIndex = entries[index].rawIndex
            val lines = rawLines(ess, found)
            if (lines == null) {
                unreadable(ctx, found)
                return ctx.abort()
            }
            if (rawIndex !in lines.indices) return ctx.abort()
            lines.removeAt(rawIndex)
            ess.kits.addKit(found, lines, delayOf(ess, found))
            parsedCache.remove(found)
            found
        }
        ctx.player.sendMessage(ctx.component("&eRemoved item from kit &f$match&e."))
        ctx.refresh()
    }

    private fun giveItem(ctx: MenuContext, kitExpr: String, slotExpr: String) {
        if (!ctx.player.isOnline || ctx.player.isDead) return ctx.abort()
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.createkit")) return ctx.abort()
        val match = ess.kits.matchKit(ctx.parse(kitExpr).trim()) ?: return ctx.abort()
        if (!checkKitPerm(ess, ctx, match)) return ctx.abort()
        val index = ctx.parse(slotExpr).trim().toIntOrNull() ?: return ctx.abort()
        val entries = parseEntries(ess, match)
        if (index !in entries.indices) return ctx.abort()
        val copy = entries[index].stack.clone()
        val player = ctx.player
        for (leftover in player.inventory.addItem(copy).values) {
            player.world.dropItemNaturally(player.location, leftover)
        }
    }

    private fun setDelay(ctx: MenuContext, kitExpr: String, delayExpr: String) {
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.createkit")) return ctx.abort()
        val seconds = ctx.parse(delayExpr).trim().toLongOrNull()
        if (seconds == null) {
            ctx.player.sendMessage(ctx.component("&cDelay must be a whole number of seconds (-1 for one-time)."))
            ctx.abort()
            return
        }
        if (seconds < -1L) {
            ctx.player.sendMessage(ctx.component("&cDelay must be -1 (one-time) or 0 and above."))
            ctx.abort()
            return
        }
        val match = synchronized(ess.kits) {
            val found = ess.kits.matchKit(ctx.parse(kitExpr).trim())
            if (found == null) {
                ctx.player.sendMessage(ctx.component("&cKit not found."))
                ctx.abort()
                return
            }
            if (!checkKitPerm(ess, ctx, found)) {
                ctx.abort()
                return
            }
            val lines = rawLines(ess, found)
            if (lines == null) {
                unreadable(ctx, found)
                return
            }
            ess.kits.addKit(found, lines, seconds)
            parsedCache.remove(found)
            found
        }
        ctx.player.sendMessage(ctx.component("&aSet delay of kit &e$match &ato &f${formatDelay(seconds)}&a."))
    }

    private fun deleteKit(ctx: MenuContext, kitExpr: String) {
        val ess = essentials() ?: return ctx.abort()
        if (!requirePerm(ctx, "essentials.delkit")) return ctx.abort()
        val user = ess.getUser(ctx.player)
        val match = synchronized(ess.kits) {
            val found = ess.kits.matchKit(ctx.parse(kitExpr).trim())
            if (found == null) {
                user.sendTl("kitNotFound")
                ctx.abort()
                return
            }
            // Match EssentialsX's Commanddelkit: deleting a kit also requires essentials.kits.<name>.
            try {
                Kit(found, ess).checkPerms(user)
            } catch (error: Exception) {
                fail(ess, user, error)
                ctx.abort()
                return
            }
            ess.kits.removeKit(found)
            parsedCache.remove(found)
            found
        }
        ctx.player.sendMessage(ctx.component("&cDeleted kit &e$match&c."))
    }
}
