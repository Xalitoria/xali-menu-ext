# Development

Build your own XaliMenu extension or contribute a new module to `xali-menu-ext`. This guide covers the project layout, adding a submodule, `compileOnly` rules, classloading isolation, bundling default menus, and running tests.

## Repository Layout

Submodules place `kotlin/`, `java/`, `resources/`, and `test/` directly inside each module folder instead of `src/main/...`:

```text
xali-menu-ext/
├── build.gradle.kts                     # Sets subproject group ("mc.xalitoria.menuext") and version
├── settings.gradle.kts                  # Resolves build conventions and version catalog
├── gradle.properties                    # Kotlin version and Gradle flags
└── essentials/
    ├── build.gradle.kts                 # compileOnly deps and JUnit 5 setup
    ├── java/mc/xalitoria/menuext/essentials/
    │   └── EssentialsExtension.java     # Java MenuExtension ("essentials")
    ├── kotlin/mc/xalitoria/menuext/essentials/
    │   ├── EssentialsKitsExtension.kt   # Kotlin object MenuExtension ("kits")
    │   └── ShippedMenus.kt              # Menu extraction and backup helper
    ├── resources/menus/
    │   ├── essentials/                  # es.conf, esw.conf, esh.conf, esk.conf
    │   └── kits/                        # kits.conf, kitpreview.conf, kiteditor.conf
    ├── test/mc/xalitoria/menuext/essentials/
    │   └── EssentialsExtensionsTest.kt  # Classloading, registration, and menu tests
    └── live/bot/
        ├── essentials.js                # Mineflayer test for essentials:*
        └── kits.js                      # Mineflayer test for kits:* (admin and nonop)
```

Each submodule builds a single thin jar for `plugins/XaliMenu/extensions/`. No submodule uses `plugin.yml`, `paper-plugin.yml`, or the Shadow plugin.

## Adding a Submodule

1. Create a folder named after the target plugin (for example `towny/`).
2. Add a `build.gradle.kts` declaring `compileOnly` for runtime APIs and `testImplementation` for unit tests.
3. Add `include("towny")` to [`settings.gradle.kts`](https://github.com/Xalitoria/xali-menu-ext/blob/main/settings.gradle.kts).
4. Add one or more `MenuExtension` classes under `kotlin/` or `java/`. XaliMenu finds every `MenuExtension` class in the jar automatically.
5. Add unit tests verifying classloading without the target plugin on the classpath, registered names, and default menu extraction.

## Dependency Rules (`compileOnly`)

Extension jars must hold only your extension's own classes and default `.conf` files. Never bundle (shade) libraries that the server or XaliMenu already provides:

- `libs.xali.menu.api` (provided by XaliMenu)
- `libs.folia.api` or Paper API (provided by the server)
- The Kotlin runtime (shared from XaliMenu's classloader)
- The target plugin (loaded by the server)

**File:** `essentials/build.gradle.kts`
```kotlin
dependencies {
    compileOnly(libs.xali.menu.api)
    compileOnly(libs.folia.api)
    // Disable transitives if the target plugin pulls an older Paper/Spigot API that clashes with Folia.
    compileOnly(libs.essentialsx) { isTransitive = false }
    compileOnly(libs.essentialsx.providers) { isTransitive = false }

    testImplementation(libs.xali.menu.api)
    testImplementation(libs.folia.api)
    testImplementation(libs.essentialsx) { isTransitive = false }
    testImplementation(libs.essentialsx.providers) { isTransitive = false }
}

tasks.test {
    useJUnitPlatform()
}
```

> [!NOTE]
> If an extension bundles a small third-party library not installed on the server, list each `MenuExtension` class in `resources/META-INF/services/net.xalitoria.menu.MenuExtension` using the full class name including its package (for example, `mc.xalitoria.menuext.towny.TownyExtension`), one per line. When present, XaliMenu loads only the listed classes instead of scanning every `.class` file in the jar.

## Implementing `MenuExtension`

Extend `net.xalitoria.menu.MenuExtension` as a Kotlin `object` or a public Java class with a public no-arg constructor, keeping all target-plugin calls inside a separate bridge class (`ExampleBridge`).

### Kotlin

**File:** `example/kotlin/mc/xalitoria/menuext/example/ExampleExtension.kt`
```kotlin
package mc.xalitoria.menuext.example

import net.xalitoria.menu.Action
import net.xalitoria.menu.Condition
import net.xalitoria.menu.ExtensionContext
import net.xalitoria.menu.MenuExtension

object ExampleExtension : MenuExtension() {
    override val identifier = "example"          // Lowercase [a-z0-9_.-], unique
    override val author = "Xalitoria"
    override val version = "1.0.0"
    override val requiredPlugins = listOf("ExamplePlugin")

    override fun register(context: ExtensionContext) {
        ExampleSupport.register(context)
    }
}

private object ExampleSupport {
    fun register(context: ExtensionContext) {
        context.registerCondition("ready") { s ->
            val target = s.requireString("name")
            Condition { ctx ->
                val resolved = ctx.parse(target).trim()
                ExampleBridge.isReady(ctx.player, resolved)
            }
        }
        context.registerAction("run") { s ->
            val target = s.requireString("name")
            Action { ctx ->
                val resolved = ctx.parse(target).trim()
                if (!ExampleBridge.run(ctx.player, resolved)) {
                    ctx.abort()
                }
            }
        }
    }
}
```

**File:** `example/kotlin/mc/xalitoria/menuext/example/ExampleBridge.kt`
```kotlin
package mc.xalitoria.menuext.example

import com.example.plugin.ExampleAPI
import org.bukkit.Bukkit
import org.bukkit.entity.Player

internal object ExampleBridge {
    private fun api(): ExampleAPI? =
        Bukkit.getPluginManager().getPlugin("ExamplePlugin") as? ExampleAPI

    fun isReady(player: Player, name: String): Boolean =
        api()?.isReady(player, name) == true

    fun run(player: Player, name: String): Boolean =
        api()?.trigger(player, name) == true
}
```

### Java

**File:** `example/java/mc/xalitoria/menuext/example/ExampleExtension.java`
```java
package mc.xalitoria.menuext.example;

import java.util.List;
import net.xalitoria.menu.ExtensionContext;
import net.xalitoria.menu.MenuExtension;

public final class ExampleExtension extends MenuExtension {
    @Override public String getIdentifier() { return "example"; }
    @Override public String getAuthor() { return "Xalitoria"; }
    @Override public String getVersion() { return "1.0.0"; }
    @Override public List<String> getRequiredPlugins() { return List.of("ExamplePlugin"); }

    @Override
    public void register(ExtensionContext context) {
        ExampleSupport.register(context);
    }

    private static final class ExampleSupport {
        static void register(ExtensionContext context) {
            context.registerCondition("ready", settings -> {
                String target = settings.requireString("name");
                return ctx -> ExampleBridge.isReady(ctx.getPlayer(), ctx.parse(target).trim());
            });
            context.registerAction("run", settings -> {
                String target = settings.requireString("name");
                return ctx -> {
                    if (!ExampleBridge.run(ctx.getPlayer(), ctx.parse(target).trim())) {
                        ctx.abort();
                    }
                };
            });
        }
    }
}
```

**File:** `example/java/mc/xalitoria/menuext/example/ExampleBridge.java`
```java
package mc.xalitoria.menuext.example;

import com.example.plugin.ExampleAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

final class ExampleBridge {
    private ExampleBridge() {}

    private static ExampleAPI api() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("ExamplePlugin");
        return plugin instanceof ExampleAPI api ? api : null;
    }

    static boolean isReady(Player player, String name) {
        ExampleAPI api = api();
        return api != null && api.isReady(player, name);
    }

    static boolean run(Player player, String name) {
        ExampleAPI api = api();
        return api != null && api.trigger(player, name);
    }
}
```

### API Rules

See [XaliMenu — Extensions](https://wiki.xalitoria.com/xali-menu/extensions/) for the full API reference:

- **Parse dynamic settings with `ctx.parse(...)`** — `Settings` returns raw `.conf` text. Catalog placeholders (`{name}`, `{slot}`), menu `args`, and PlaceholderAPI values expand only when parsed at runtime.
- **Call `ctx.abort()` on expected denials** — Abort instead of throwing when an action fails (missing permission, low balance, invalid target) so later actions in the click list do not run.
- **Stay Folia-safe and non-blocking** — Actions run on the player's region thread; conditions, catalogs, and item properties run on every refresh and must stay fast.
- **Pass editor metadata** — Supply example placeholder and setting maps to `registerCatalog` and `registerItemProperty` so XaliMenu's web editor shows labeled fields and placeholder hints.
- **Validate static values** — Implement `ValidatedItemProperty` when fixed config values (without `{` or `%`) can be checked by `/xmenu validate`.
- **Register through `ExtensionContext`** — Names passed to `context.registerAction("claim", ...)` get `<identifier>:` automatically. Listeners (`context.registerListener`) and menu folders (`context.registerMenuFolder`) clean up automatically on unload.

## Classloading Isolation

XaliMenu creates an instance of your `MenuExtension` class to read `identifier` and `requiredPlugins` **before** checking whether the target plugin is installed. Because Java checks field types and supertypes as soon as a class loads, referencing a target-plugin class directly on your `MenuExtension` fails with `NoClassDefFoundError` instead of entering `waiting for <Plugin>`.

**Problem** — target-plugin type stored directly on `MenuExtension`:

```kotlin
import com.example.plugin.ExampleAPI

object BrokenExtension : MenuExtension() {
    override val identifier = "example"
    override val author = "Xalitoria"
    override val version = "1.0.0"
    override val requiredPlugins = listOf("ExamplePlugin")

    private var cachedApi: ExampleAPI? = null // Fails when Java loads this class, before requiredPlugins is checked

    override fun register(context: ExtensionContext) {
        context.registerAction("ping") { Action { ctx -> cachedApi?.ping(ctx.player) } }
    }
}
```

**Fix** — keep all target-plugin imports inside a separate bridge/support class touched only inside `register(context)`:

```kotlin
object SafeExtension : MenuExtension() {
    override val identifier = "example"
    override val author = "Xalitoria"
    override val version = "1.0.0"
    override val requiredPlugins = listOf("ExamplePlugin")

    override fun register(context: ExtensionContext) {
        ExampleSupport.register(context) // Target-plugin imports live only in ExampleSupport/ExampleBridge
    }
}
```

[`EssentialsExtensionsTest.kt`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/test/mc/xalitoria/menuext/essentials/EssentialsExtensionsTest.kt) verifies this with a filtering `URLClassLoader` that hides every `com.earth2me.*` and `net.ess3.*` class, proving instantiation, `identifier`, `requiredPlugins`, and `canRegister()` succeed without EssentialsX on the classpath.

## Bundling Default Menus

Put default `.conf` files in `resources/menus/<namespace>/<name>.conf` and register them inside `register(context)`:

1. Resolve `val folder = context.dataFolder.toPath().resolve("menus")` (`plugins/XaliMenu/extensions/<identifier>/menus/`).
2. Extract only missing files; never overwrite admin-edited files.
3. Call `context.registerMenuFolder(folder.toFile())`. XaliMenu loads every `.conf` file under `<identifier>:` and unregisters the folder on unload.
4. Link sibling menus using full namespaced IDs (`menu = "kits:kitpreview"`, `menu = "kits:kits"`).
5. Optionally log a notice if older manual copies exist in `plugins/XaliMenu/menus/` (`context.dataFolder.toPath().parent?.parent?.resolve("menus")`) without changing them.

See [`ShippedMenus.kt`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/kotlin/mc/xalitoria/menuext/essentials/ShippedMenus.kt) for the reference implementation with atomic staging and `.conf.bak` backups.

## Running Tests

### Unit Tests

Run the JUnit 5 test suite without a server:

```bash
./gradlew test
```

`EssentialsExtensionsTest` verifies:

- `EssentialsExtension` and `EssentialsKitsExtension` instantiate and report `identifier`, `requiredPlugins = ["Essentials"]`, and `canRegister() == true` with EssentialsX classes blocked.
- Identifiers (`essentials`, `kits`) are valid and unique.
- Every action, condition, catalog, item property, item source, tab completer, and menu folder used by the shipped `.conf` files is registered.
- `ShippedMenus` extracts missing files, preserves admin edits, creates `.conf.bak` backups on replace, and detects leftover copies in `plugins/XaliMenu/menus/`.

### Live Bot Tests — For Maintainers (Shared Workspace)

> [!NOTE]
> This section is for **maintainers using the shared parent workspace** (`menu/`, `menu-ext/`, and `run/folia/`). If you cloned `xali-menu-ext` on its own, build with `./gradlew build` and copy `build/libs/xali-menu-ext-essentials-*.jar` into your own test server's `plugins/XaliMenu/extensions/` folder instead.

End-to-end tests run against a Folia server using Mineflayer bots in [`essentials/live/bot/`](https://github.com/Xalitoria/xali-menu-ext/tree/main/essentials/live/bot).

Prerequisites: Node.js/npm, JDK 25 (`JAVA_HOME`), a Folia-compatible EssentialsX jar, and the shared parent workspace containing `menu/` (from [xali-menu](https://github.com/Xalitoria/xali-menu)), `menu-ext/`, and a dev server under `run/folia/`.

1. From the shared workspace root, build the extension jar (outputs to `build/libs/menu-ext/xali-menu-ext-essentials-*.jar`):

   ```bash
   ./gradlew :menu-ext:essentials:jar
   ```

2. Prepare and start the live test server (defaults to `XM_DIR=/tmp/xm-live`):

   ```bash
   XM_ESSENTIALS=/path/to/EssentialsX.jar menu/live/setup.sh
   menu/live/server.sh start
   ```

   `setup.sh` copies your `run/folia/` server and EssentialsX into `$XM_DIR/server/`, installs the newest `build/libs/menu-ext/xali-menu-ext-essentials-*.jar` into `$XM_DIR/server/plugins/XaliMenu/extensions/essentials.jar`, and copies `essentials.js` and `kits.js` into `$XM_DIR/bot/`.

3. Run the admin and non-op bot tests, then stop the server:

   ```bash
   menu/live/server.sh cmd op Tester
   node /tmp/xm-live/bot/essentials.js
   node /tmp/xm-live/bot/kits.js
   menu/live/server.sh cmd deop Tester
   node /tmp/xm-live/bot/kits.js nonop
   menu/live/server.sh stop
   ```

> [!TIP]
> Do not pipe bot output into `head` (closing stdout stops the bot early), and always stop the test server with `server.sh stop`.
