# Development

This page explains how `xali-menu-ext` is structured, how to add a new extension submodule, how classloading and `compileOnly` dependencies work, how to ship default menus, and how to run both unit tests and live Mineflayer bot tests.

## Repository Layout

`xali-menu-ext` uses Xali's compact source layout (`kotlin/`, `java/`, `resources/`, `test/` directly inside each submodule rather than `src/main/...`):

```text
menu-ext/
├── build.gradle.kts                     # Sets subproject group ("mc.xalitoria.menuext") & version
├── settings.gradle.kts                  # Standalone Gradle build settings (ignored inside workspace)
├── gradle.properties                    # Kotlin version & Gradle flags (synced from workspace template)
└── essentials/
    ├── build.gradle.kts                 # compileOnly deps + JUnit 5 test config
    ├── java/mc/xalitoria/menuext/essentials/
    │   └── EssentialsExtension.java     # Java MenuExtension ("essentials")
    ├── kotlin/mc/xalitoria/menuext/essentials/
    │   ├── EssentialsKitsExtension.kt   # Kotlin object MenuExtension ("kits")
    │   └── ShippedMenus.kt              # Bundled menu extraction & backup helper
    ├── resources/menus/
    │   ├── essentials/                  # es.conf, esw.conf, esh.conf, esk.conf
    │   └── kits/                        # kits.conf, kitpreview.conf, kiteditor.conf
    ├── test/mc/xalitoria/menuext/essentials/
    │   └── EssentialsExtensionsTest.kt  # Classloading isolation, registration & shipped menu tests
    └── live/bot/
        ├── essentials.js                # Mineflayer bot test for essentials:*
        └── kits.js                      # Mineflayer bot test for kits:* (admin & nonop modes)
```

Every submodule builds one jar targeting `plugins/XaliMenu/extensions/`. Nothing in `menu-ext` has a `plugin.yml`, `paper-plugin.yml`, or Shadow plugin configuration.

## Adding a New Extension Submodule

1. Create a new directory named after the target plugin (for example, `towny/`).
2. Add a `build.gradle.kts` declaring only `compileOnly` dependencies for runtime APIs and `testImplementation` for unit tests.
3. Register the submodule in both [`menu-ext/settings.gradle.kts`](https://github.com/Xalitoria/xali-menu-ext/blob/main/settings.gradle.kts) (`include("towny")`) and the workspace root's `settings.gradle.kts` (`include(":menu-ext:towny")`).
4. Add one or more `MenuExtension` classes under `kotlin/` or `java/`. A single jar may hold multiple `MenuExtension` subclasses—XaliMenu discovers each one automatically.
5. Add unit tests verifying classloading without the target plugin present and verifying every registered name and shipped menu.

## `compileOnly` Rules (Never Shade Runtime Dependencies)

Extension jars must contain **only** the extension's own classes and bundled menu resources. Never shade:

- `libs.xali.menu.api` (provided by XaliMenu at runtime)
- `libs.folia.api` / Paper API (provided by the server)
- The Kotlin standard library or runtime (shared from XaliMenu's classloader)
- The target plugin (loaded from the server's enabled plugins)

Look at [`essentials/build.gradle.kts`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/build.gradle.kts) as a template:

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
> If an extension truly needs a small third-party utility library that is not on the server, you must list the extension class names explicitly in `resources/META-INF/services/net.xalitoria.menu.MenuExtension` (one fully qualified class name per line). When that file exists, XaliMenu loads only the listed classes instead of scanning every `.class` entry in the jar.

## Implementing `MenuExtension`

An extension can be a Kotlin `object` or a public Java class with a public no-arg constructor extending `net.xalitoria.menu.MenuExtension`:

```kotlin
package mc.xalitoria.menuext.example

import net.xalitoria.menu.Action
import net.xalitoria.menu.Condition
import net.xalitoria.menu.ExtensionContext
import net.xalitoria.menu.MenuExtension

object ExampleExtension : MenuExtension() {
    override val identifier = "example"          // Lowercase [a-z0-9_.-], unique across all extensions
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

Key API rules to follow (see also [XaliMenu Wiki — Extensions](https://github.com/Xalitoria/xali-menu/wiki/Extensions)):

- **Always call `ctx.parse(...)` on dynamic settings** — `Settings` returns raw text from the `.conf` file. Catalog placeholders (`{name}`, `{slot}`), menu `args`, and PlaceholderAPI placeholders are not expanded until you call `ctx.parse(...)` at execution time.
- **Abort instead of throwing on expected denials** — Call `ctx.abort()` when an action fails (missing permission, insufficient balance, invalid target) so subsequent actions in the same click list (such as `{ type = "refresh" }` or item payouts) do not run.
- **Respect Folia threading** — Actions run on the player's region thread; conditions, catalogs, and item properties run on every refresh and must be fast and non-blocking.
- **Provide editor metadata** — Pass example value/setting maps to `registerCatalog(name, values, settings, type)` and `registerItemProperty(name, settings, type)` so XaliMenu's web editor renders typed form fields and placeholder suggestions.
- **Use `ValidatedItemProperty` for load-time checks** — Implement `ValidatedItemProperty` instead of `ItemProperty` when static config values (without `{` or `%`) can be validated during `/xmenu validate`.
- **Use `ExtensionContext` for everything** — Names passed to `context.registerAction("claim", ...)` are automatically prefixed with `<identifier>:` (`kits:claim`). Everything registered through `context` (including Bukkit listeners via `context.registerListener(...)` and menu folders via `context.registerMenuFolder(...)`) is cleaned up automatically on unload or dependency disable.

## Classloading Isolation Pattern

XaliMenu instantiates every `MenuExtension` subclass and reads `identifier` and `requiredPlugins` **before** checking whether the required plugins are installed or enabled. If the JVM verifies or resolves a missing third-party class while loading your `MenuExtension` class, instantiation fails with `NoClassDefFoundError` instead of entering the clean `waiting for [<Plugin>]` state.

To guarantee clean loading:

1. **Keep all target-plugin classes out of the `MenuExtension` class** — Never reference target-plugin types in fields, method parameters, return types, constructors, or lambdas inside the `MenuExtension` class itself.
2. **Delegate inside `register(context)`** — Put all code that imports target-plugin classes into a separate private/nested class or Kotlin `object` (for example, `EssentialsExtension.Ess` or `KitsSupport`), touched only after `register(context)` is invoked.
3. **Test isolation with a filtering `URLClassLoader`** — [`EssentialsExtensionsTest.kt`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/test/mc/xalitoria/menuext/essentials/EssentialsExtensionsTest.kt) loads both `MenuExtension` classes through a custom `WithoutEssentials` classloader that throws `ClassNotFoundException` for any `com.earth2me.*` or `net.ess3.*` class, proving that `identifier`, `requiredPlugins`, and `canRegister()` succeed even with no EssentialsX jar on the classpath.

## Bundling Default Menus with `ExtensionContext.registerMenuFolder`

Extensions ship their default `.conf` files under `resources/menus/<namespace>/<name>.conf` and register an extracted copy on disk using `context.registerMenuFolder(folder)`:

1. Resolve `val folder = context.dataFolder.toPath().resolve("menus")` (which maps to `plugins/XaliMenu/extensions/<identifier>/menus/`).
2. Extract only files that do not exist yet—never overwrite existing admin-edited files automatically.
3. Call `context.registerMenuFolder(folder.toFile())`. XaliMenu assigns the `<identifier>` namespace, loads every `.conf` file in that folder, and unregisters the folder automatically if the extension unloads.
4. Reference sibling menus by full namespaced ID (`menu = "kits:kitpreview"`, `menu = "kits:kits"`) so cross-menu links never collide with root menus.
5. Optionally log an informational notice if earlier manual copies exist in `plugins/XaliMenu/menus/` (`context.dataFolder.toPath().parent?.parent?.resolve("menus")`) without modifying them.

See [`ShippedMenus.kt`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/kotlin/mc/xalitoria/menuext/essentials/ShippedMenus.kt) for the reference implementation with atomic staging and `.conf.bak` backup support.

## Running Tests

### Unit Tests

Run the JUnit 5 suite without starting a server:

```console
user $ scripts/xali test menu-ext
```

Or with Gradle from the workspace root (or inside a standalone checkout):

```console
user $ ./gradlew :menu-ext:test
```

`EssentialsExtensionsTest` verifies:

- Both `EssentialsExtension` and `EssentialsKitsExtension` instantiate and report `identifier`, `requiredPlugins = ["Essentials"]`, and `canRegister() == true` with all EssentialsX classes blocked from loading.
- Their identifiers (`essentials` and `kits`) are distinct and valid.
- Every action, condition, catalog, item property, item source, tab completer, and menu folder expected by the shipped `.conf` files is registered.
- `ShippedMenus` extracts missing files, preserves admin edits, backs up edited files to `.conf.bak` on explicit replacement, and detects leftover copies in `plugins/XaliMenu/menus/`.

### Live Bot Tests (`XM_ESSENTIALS`)

End-to-end tests run against a real Folia server driven by Mineflayer bots in [`essentials/live/bot/`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/live/bot/kits.js).

Prerequisites: Node.js/npm, a working `JAVA_HOME` (JDK 25), a dev server in `run/folia`, and a Folia-compatible EssentialsX jar.

1. Build the extension jar first:

   ```console
   user $ scripts/xali build menu-ext --jar
   ```

2. Set up the live test server with `XM_ESSENTIALS`:

   ```console
   user $ XM_ESSENTIALS=/path/to/EssentialsX.jar menu/live/setup.sh
   user $ menu/live/server.sh start
   ```

   `setup.sh` copies EssentialsX into `$XM_DIR/server/plugins/`, installs the newest `xali-menu-ext-essentials-*.jar` into `$XM_DIR/server/plugins/XaliMenu/extensions/essentials.jar`, and copies `bot/essentials.js` and `bot/kits.js` into `$XM_DIR/bot/`.

3. Run the bots (grant `op Tester` via `menu/live/server.sh cmd op Tester` for admin tests, and `deop Tester` for the non-op permission check):

   ```console
   user $ menu/live/server.sh cmd op Tester
   user $ node /tmp/xm-live/bot/essentials.js
   user $ node /tmp/xm-live/bot/kits.js
   user $ menu/live/server.sh cmd deop Tester
   user $ node /tmp/xm-live/bot/kits.js nonop
   user $ menu/live/server.sh stop
   ```

> [!TIP]
> Do not pipe bot output into `head` (closing stdout ends the bot early), and always stop the test server with `menu/live/server.sh stop`.
