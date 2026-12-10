# Development

This page describes the `xali-menu-ext` project layout, how to add an extension submodule, dependency and classloading rules, default menu packaging, and how to run unit and live tests.

## Repository Layout

Submodules use a compact layout (`kotlin/`, `java/`, `resources/`, `test/` directly inside the module directory rather than `src/main/...`):

```text
xali-menu-ext/
├── build.gradle.kts                     # Sets subproject group ("mc.xalitoria.menuext") and version
├── settings.gradle.kts                  # Resolves conventions plugin and version catalog
├── gradle.properties                    # Kotlin version and Gradle flags
└── essentials/
    ├── build.gradle.kts                 # compileOnly deps and JUnit 5 config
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

Each submodule builds a single jar for `plugins/XaliMenu/extensions/`. No submodule uses `plugin.yml`, `paper-plugin.yml`, or the Shadow plugin.

## Adding a Submodule

1. Create a directory named after the target plugin (for example, `towny/`).
2. Add a `build.gradle.kts` declaring `compileOnly` for runtime APIs and `testImplementation` for unit tests.
3. Add `include("towny")` to [`settings.gradle.kts`](https://github.com/Xalitoria/xali-menu-ext/blob/main/settings.gradle.kts).
4. Add one or more `MenuExtension` classes under `kotlin/` or `java/`. XaliMenu discovers every `MenuExtension` class in the jar automatically.
5. Add unit tests verifying classloading without the target plugin present, registered names, and default menu extraction.

## Dependency Rules (`compileOnly`)

Extension jars must contain only the extension's own classes and bundled `.conf` files. Never shade:

- `libs.xali.menu.api` (provided by XaliMenu)
- `libs.folia.api` / Paper API (provided by the server)
- The Kotlin runtime (shared from XaliMenu's classloader)
- The target plugin (loaded by the server)

Source: [essentials/build.gradle.kts](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/build.gradle.kts)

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
> If an extension bundles a small third-party library not present on the server, list each `MenuExtension` class in `resources/META-INF/services/net.xalitoria.menu.MenuExtension` (one fully qualified name per line). When that file is present, XaliMenu loads only the listed classes instead of scanning every `.class` entry in the jar.

## Implementing `MenuExtension`

Extend `net.xalitoria.menu.MenuExtension` as a Kotlin `object` or a public Java class with a public no-arg constructor:

**File:** `example/kotlin/mc/xalitoria/menuext/example/ExampleExtension.kt`
```kotlin
package mc.xalitoria.menuext.example

import net.xalitoria.menu.Action
import net.xalitoria.menu.Condition
import net.xalitoria.menu.ExtensionContext
import net.xalitoria.menu.MenuExtension

object ExampleExtension : MenuExtension() {
    override val identifier = "example"          // Lowercase [a-z0-9_.-], unique
    override val author = "xalitoria"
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

API rules (see [XaliMenu — Extensions](https://wiki.xalitoria.com/xali-menu/extensions/) for full reference):

- **Call `ctx.parse(...)` on dynamic settings** — `Settings` returns raw `.conf` text. Catalog placeholders (`{name}`, `{slot}`), menu `args`, and PlaceholderAPI values expand only when parsed at runtime.
- **Abort instead of throwing on expected denials** — Call `ctx.abort()` when an action fails (missing permission, insufficient balance, invalid target) so later actions in the click list do not run.
- **Stay Folia-safe and non-blocking** — Actions run on the player's region thread; conditions, catalogs, and item properties run on every refresh and must remain fast.
- **Provide editor metadata** — Pass example placeholder/setting maps to `registerCatalog` and `registerItemProperty` so XaliMenu's web editor renders typed fields and suggestions.
- **Validate static values** — Implement `ValidatedItemProperty` when static config values (without `{` or `%`) can be checked by `/xmenu validate`.
- **Register through `ExtensionContext`** — Names passed to `context.registerAction("claim", ...)` are prefixed with `<identifier>:` automatically. Listeners (`context.registerListener`) and menu folders (`context.registerMenuFolder`) are cleaned up on unload.

## Classloading Isolation

XaliMenu instantiates every `MenuExtension` class to read `identifier` and `requiredPlugins` before checking whether the target plugin is installed. If the `MenuExtension` class references any target-plugin type directly, loading fails with `NoClassDefFoundError` instead of entering `waiting for [<Plugin>]`.

**Problem** — target-plugin type referenced inside `MenuExtension`:

```kotlin
import com.example.plugin.ExampleAPI

object BrokenExtension : MenuExtension() {
    override val identifier = "example"
    override val author = "xalitoria"
    override val version = "1.0.0"
    override val requiredPlugins = listOf("ExamplePlugin")

    private fun api(): ExampleAPI? = ... // Fails before requiredPlugins is checked

    override fun register(context: ExtensionContext) {
        context.registerAction("ping") { Action { ctx -> api()?.ping(ctx.player) } }
    }
}
```

**Fix** — keep all target-plugin imports in a separate helper touched only inside `register(context)`:

```kotlin
object SafeExtension : MenuExtension() {
    override val identifier = "example"
    override val author = "xalitoria"
    override val version = "1.0.0"
    override val requiredPlugins = listOf("ExamplePlugin")

    override fun register(context: ExtensionContext) {
        ExampleSupport.register(context) // Target-plugin imports live only in ExampleSupport
    }
}
```

[`EssentialsExtensionsTest.kt`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/test/mc/xalitoria/menuext/essentials/EssentialsExtensionsTest.kt) tests this with a filtering `URLClassLoader` that throws `ClassNotFoundException` for every `com.earth2me.*` and `net.ess3.*` class, confirming that instantiation, `identifier`, `requiredPlugins`, and `canRegister()` succeed with no EssentialsX jar on the classpath.

## Bundling Default Menus

Store default `.conf` files in `resources/menus/<namespace>/<name>.conf` and register them inside `register(context)`:

1. Resolve `val folder = context.dataFolder.toPath().resolve("menus")` (`plugins/XaliMenu/extensions/<identifier>/menus/`).
2. Extract only missing files; never overwrite admin-edited files.
3. Call `context.registerMenuFolder(folder.toFile())`. XaliMenu registers every `.conf` file under `<identifier>:` and unregisters the folder on unload.
4. Link sibling menus using full namespaced IDs (`menu = "kits:kitpreview"`, `menu = "kits:kits"`).
5. Optionally log a notice if older manual copies exist in `plugins/XaliMenu/menus/` (`context.dataFolder.toPath().parent?.parent?.resolve("menus")`) without modifying them.

See [`ShippedMenus.kt`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/kotlin/mc/xalitoria/menuext/essentials/ShippedMenus.kt) for the reference implementation with atomic staging and `.conf.bak` backups.

## Running Tests

### Unit Tests

Run the JUnit 5 suite without a server:

```console
user $ ./gradlew test
```

`EssentialsExtensionsTest` verifies:

- `EssentialsExtension` and `EssentialsKitsExtension` instantiate and report `identifier`, `requiredPlugins = ["Essentials"]`, and `canRegister() == true` with EssentialsX classes blocked.
- Identifiers (`essentials`, `kits`) are valid and distinct.
- Every action, condition, catalog, item property, item source, tab completer, and menu folder used by the shipped `.conf` files is registered.
- `ShippedMenus` extracts missing files, preserves edits, creates `.conf.bak` backups on explicit replace, and detects leftover copies in `plugins/XaliMenu/menus/`.

### Live Bot Tests (`XM_ESSENTIALS`)

End-to-end tests run against a Folia server using Mineflayer bots in [`essentials/live/bot/`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/live/bot/kits.js).

Prerequisites: Node.js/npm, JDK 25 (`JAVA_HOME`), a checkout of [xali-menu](https://github.com/Xalitoria/xali-menu) (for its `live/` scripts), and a Folia-compatible EssentialsX jar.

1. Build the extension jar:

   ```console
   user $ ./gradlew build
   ```

2. Prepare and start the live test server:

   ```console
   user $ XM_ESSENTIALS=/path/to/EssentialsX.jar ../xali-menu/live/setup.sh
   user $ ../xali-menu/live/server.sh start
   ```

   `setup.sh` copies EssentialsX into `$XM_DIR/server/plugins/`, installs the built jar into `$XM_DIR/server/plugins/XaliMenu/extensions/essentials.jar`, and copies `essentials.js` and `kits.js` into `$XM_DIR/bot/`.

3. Run the admin and non-op bot tests, then stop the server:

   ```console
   user $ ../xali-menu/live/server.sh cmd op Tester
   user $ node /tmp/xm-live/bot/essentials.js
   user $ node /tmp/xm-live/bot/kits.js
   user $ ../xali-menu/live/server.sh cmd deop Tester
   user $ node /tmp/xm-live/bot/kits.js nonop
   user $ ../xali-menu/live/server.sh stop
   ```

> [!TIP]
> Do not pipe bot output into `head` (closing stdout stops the bot early), and always stop the test server with `server.sh stop`.
