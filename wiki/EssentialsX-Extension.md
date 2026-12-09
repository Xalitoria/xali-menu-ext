# EssentialsX Extension

The `menu-ext/essentials` module builds a single jar (`xali-menu-ext-essentials-<version>.jar`) that provides **two** independent XaliMenu extensions, both requiring the `Essentials` plugin:

| Extension ID | Class | Language | Purpose |
|---|---|---|---|
| `essentials` | `EssentialsExtension` | Java | General EssentialsX integration: warps, homes, kits, `back`, `afk`, player states, and text-lore kit preview. |
| `kits` | `EssentialsKitsExtension` | Kotlin `object` | Dedicated kit management suite: rich kit selector, exact-item kit preview using EssentialsX's own item parser, full in-game kit editor, and permission-aware tab completers. |

Splitting the module into two extensions lets servers disable or remove the menus they do not want while keeping every identifier cleanly scoped (`essentials:*` vs. `kits:*`).

> [!TIP]
> All actions enforce EssentialsX's own rules—permissions, cooldowns, economy fees, home limits, jail state, and `KitClaimEvent`—and reply using EssentialsX's own localized messages. Catalogs and conditions read EssentialsX state directly without calling chat-printing checks, so opening or refreshing a menu never spams chat.

---

## The `essentials` Extension

### Catalogs (`essentials:*`)

Use these inside a menu's `pages { catalog { ... } }` block. All entries are returned in alphabetical order by `name`.

| Catalog | Settings | Placeholders | Notes |
|---|---|---|---|
| `essentials:warps` | `usable` (boolean, default `true`) | `{name}`, `{world}`, `{x}`, `{y}`, `{z}` | When `usable = true` and EssentialsX's `per-warp-permission` is enabled, hides warps the viewer lacks `essentials.warps.<name>` for. Skips warps in unloaded worlds. |
| `essentials:homes` | None | `{name}`, `{world}`, `{x}`, `{y}`, `{z}` | Lists all homes belonging to the viewing player. Skips homes in unloaded worlds. |
| `essentials:kits` | `usable` (boolean, default `true`) | `{name}`, `{ready}`, `{wait}` | Returns an empty list if the viewer lacks `essentials.kit`. When `usable = true`, filters by `essentials.kits.<name>`. `{ready}` is `"true"` or `"false"`; `{wait}` is remaining cooldown in seconds (`0` when ready or never usable). |

### Conditions (`essentials:*`)

Use these inside `open.require`, `view.require`, or `click.<button>.require.require`.

| Condition | Settings | Behavior |
|---|---|---|
| `essentials:state` | `is` (required): `afk`, `god`, `vanished`, `muted`, or `jailed` | Passes when the viewer currently has that EssentialsX state active. Any other value for `is` fails menu validation with an `IllegalArgumentException`. |
| `essentials:home` | `name` (optional, supports placeholders) | If `name` is omitted, passes when the viewer has at least one home. If `name` is provided, passes when the viewer has a home matching that name (case-insensitive). |
| `essentials:kit` | `name` (required, supports placeholders) | Passes when the kit exists, the viewer has `essentials.kit` and `essentials.kits.<name>`, and the kit's next use is `0` (ready now). |

### Actions (`essentials:*`)

All `essentials:*` actions abort the remaining action chain if the player is offline/dead, EssentialsX is unavailable, the player is jailed (except `essentials:afk`), the player lacks the required `essentials.<permission>` node, or EssentialsX rejects the operation.

| Action | Settings | Permission Checked | Behavior |
|---|---|---|---|
| `essentials:warp` | `name` (required, parsed) | `essentials.warp` (+ `essentials.warps.<name>` if `per-warp-permission` is enabled) | Performs an async teleport to the named warp with EssentialsX's `warp` trade/fee and warmup rules. |
| `essentials:home` | `name` (optional, default `"home"`, parsed) | `essentials.home` | Performs an async teleport to the viewer's named home with EssentialsX's `home` trade/fee rules and `teleportHome` message. |
| `essentials:sethome` | `name` (optional, default `"home"`, parsed) | `essentials.sethome` (+ `essentials.sethome.multiple` / `.unlimited` for limits) | Validates the home name (`[A-Za-z0-9_-]+`), enforces EssentialsX's home limit, charges any `sethome` fee, and sets the home at the player's location. |
| `essentials:delhome` | `name` (optional, default `"home"`, parsed) | `essentials.delhome` | Deletes the viewer's named home and sends EssentialsX's `deleteHome` message. |
| `essentials:kit` | `name` (required, parsed) | `essentials.kit` + `essentials.kits.<name>` | Checks permissions, delay, and affordability, fires `KitClaimEvent` (aborts if cancelled), charges before setting cooldown, expands items, and sends `kitReceive` (plus `kitInvFull` if items overflow). |
| `essentials:back` | None | `essentials.back` | Performs an async teleport to the player's `/back` location with EssentialsX's `back` trade/fee rules. |
| `essentials:afk` | None | `essentials.afk` | Toggles the player's AFK status (`AfkStatusChangeEvent.Cause.COMMAND`). Allowed while jailed. |

### Item Properties (`essentials:*`)

| Property | Settings | Validated | Behavior |
|---|---|---|---|
| `essentials:kit-preview` | `kit` (required, parsed), `prefix` (optional, default `"&7- "`) | Yes (`ValidatedItemProperty`) | Appends one non-italic lore line (`<prefix><material> x<amount>`) for each item in the kit. Skips command lines (`/...`) and currency lines (`$...` or the server's currency symbol), handles `slot:<n>` prefixes and `@<base64>` serialized items via `SerializationProvider`, and caches parsed entries. Static kit names (without `{` or `%`) are checked by `/xmenu validate`. |

---

## The `kits` Extension

The `kits` extension builds a complete GUI replacement for kit browsing, exact-item previewing, and in-game kit editing.

### Catalogs (`kits:*`)

#### `kits:kits`

Lists configured EssentialsX kits in alphabetical order. Returns an empty list if the viewer does not have `essentials.kit`.

- **Settings**: `usable` (boolean, default `false`). Set `usable = true` to show only kits the viewer has `essentials.kits.<name>` for; leave `false` to show all kits with a `Locked` status for unpermitted ones.
- **Placeholders**:

| Placeholder | Example | Description |
|---|---|---|
| `{name}` | `tools` | Canonical kit name. |
| `{delay}` | `600` | Raw cooldown in seconds (`-1` for one-time, `0` for none). |
| `{delay_text}` | `10m` | Human-readable cooldown: `One-time`, `None`, or `Xd Xh Xm Xs`. |
| `{items}` | `4` | Count of item lines in the kit (excludes `/command` and currency lines). |
| `{permitted}` | `true` | Whether the viewer has `essentials.kits.<name>`. |
| `{ready}` | `true` | Whether the viewer is permitted and can claim the kit immediately. |
| `{wait}` | `0` | Remaining cooldown in seconds (`0` when ready or already claimed on a one-time kit). |
| `{wait_text}` | `Ready` | `Ready`, `Claimed` (for used one-time kits), or remaining formatted duration. |
| `{status}` | `Ready` | One of `Locked`, `Ready`, `Claimed`, or `Cooldown (<duration>)`. |
| `{icon}` | `kits:tools/0` | `kits:<name>/0` (renders the kit's real first item via the `kits:` item source), or `chest` if the kit has zero items. |

#### `kits:items`

Lists every real parsed item inside a single kit.

- **Settings**:
  - `kit` (required, parsed) — Kit name (usually `"{kit}"` from menu `args`).
  - `mode` (optional, default `"preview"`) — `"preview"` checks `essentials.showkit`; `"editor"` checks `essentials.createkit`. Any other value throws an `IllegalArgumentException`.
- **Placeholders**: `{kit}` (canonical matched kit name), `{slot}` (0-based parsed item index), `{amount}` (stack size, minimum `1`), `{material}` (lowercase Bukkit material key, e.g. `stone_sword`).

### Item Source (`kits:<kit>/<slot>`)

Use `material = "kits:<kit>/<slot>"` (or `material = "{icon}"` from `kits:kits`) to render the **exact `ItemStack`** that EssentialsX gives for that kit entry—including enchantments (honoring `allow-unsafe-enchantments`), custom names, lore, dyed leather armor, fireworks, and `@<base64>` serialized items.

> [!NOTE]
> For safety, `kits:<kit>/<slot>` recursively strips custom `PersistentDataContainer` (PDC) keys from preview stacks—including items inside shulker boxes/containers and bundles—so displayed items cannot carry live plugin tags.

### Conditions (`kits:*`)

| Condition | Settings | Behavior |
|---|---|---|
| `kits:authorized` | `node` (required, parsed) | Passes when `ess.getUser(player).isAuthorized(node)` is true. |
| `kits:exists` | `name` (required, parsed), `permitted` (optional boolean, default `false`) | Passes when EssentialsX has a kit matching `name`. If `permitted = true`, also requires `essentials.kits.<name>`. |
| `kits:ready` | `name` (required, parsed) | Passes when the kit exists, the viewer has `essentials.kit` and `essentials.kits.<name>`, and the kit has no active cooldown (`nextUse == 0`). |

### Actions (`kits:*`)

| Action | Settings | Permissions Checked | Behavior |
|---|---|---|---|
| `kits:claim` | `kit` (required, parsed) | `essentials.kit` + `essentials.kits.<kit>` | Claims the kit using EssentialsX's full checks (`checkPerms`, `checkDelay`, `checkAffordable`, `KitClaimEvent`, charge before `setTime`, `expandItems`). Aborts the action chain on failure or if jailed/dead. |
| `kits:create` | `kit` (required, parsed), `delay` (optional long, default `0`, must be `>= -1`) | `essentials.createkit` | Validates lowercase kit name `[a-z0-9_-]+`, rejects duplicates, and creates a new empty kit with the specified delay. |
| `kits:add-held` | `kit` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Serializes a copy of the item in the player's main hand (`@<base64>` via `SerializationProvider` or `itemDb.serialize` fallback), appends it to the kit, invalidates the cache, and calls `ctx.refresh()`. |
| `kits:import-inventory` | `kit` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Replaces the kit's items with every non-air stack from the player's inventory (preserving slot indices via `slot:<n>`). **Existing `/command` and currency lines are preserved automatically.** Calls `ctx.refresh()`. |
| `kits:remove-item` | `kit` (required, parsed), `slot` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Removes the item at parsed index `slot` (mapped back to its original raw line index so command/currency lines are never disturbed) and calls `ctx.refresh()`. |
| `kits:give-item` | `kit` (required, parsed), `slot` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Gives the editor a clone of the kit item at `slot` (dropping overflow at the player's feet if inventory is full). |
| `kits:set-delay` | `kit` (required, parsed), `delay` (required, parsed whole number `>= -1`) | `essentials.createkit` + `essentials.kits.<kit>` | Updates the kit's delay in seconds (`-1` for one-time, `0` for no cooldown) while keeping all existing items, commands, and currency lines. |
| `kits:delete` | `kit` (required, parsed) | `essentials.delkit` + `essentials.kits.<kit>` | Permanently deletes the kit via `ess.kits.removeKit`, matching EssentialsX's `/delkit` permission rules. |

> [!NOTE]
> Every modifying action (`add-held`, `import-inventory`, `remove-item`, `set-delay`) verifies that the kit's existing `items` list can be read before writing. If a kit configuration cannot be read, the action refuses to overwrite it and aborts cleanly.

### Item Properties (`kits:*`)

| Property | Settings | Validated | Behavior |
|---|---|---|---|
| `kits:kit-info` | `kit` (required, parsed) | Yes (`ValidatedItemProperty`) | Prepends two non-italic lore lines at the top of the item's lore: `&7Delay: &f<delay_text> &8(<delay>s)` and `&7Items: &f<count>`. |
| `kits:kit-preview` | `kit` (required, parsed), `prefix` (optional, default `"&7- "`) | Yes (`ValidatedItemProperty`) | Appends `<prefix><material> x<amount>` lines to the item's lore using the exact parsed entries. |
| `kits:append-lore` | `lines` (list of strings) | No | Appends formatted, non-italic lines to the item's existing lore. Useful with `material = "kits:{kit}/{slot}"` so click instructions appear below the real item's own lore without replacing it. |

### Tab Completers (`@kits:*`)

Reference these in a menu's `complete` block for command argument tab completion:

| Completer | Visible Kits |
|---|---|
| `@kits:kits` | Sorted kits the sender can claim (`essentials.kit` and `essentials.kits.<name>`). |
| `@kits:preview` | All sorted kits if the sender has `essentials.showkit`. |
| `@kits:preview-usable` | Sorted kits where the sender has both `essentials.showkit` and `essentials.kits.<name>`. |
| `@kits:editor` | All sorted kits if the sender has `essentials.createkit`. |

---

## Activators

Neither `essentials` nor `kits` registers custom `open-with` activators. Any of their menus can still be opened using XaliMenu's built-in `open-with` triggers (such as `npc`, `block`, `entity`, `item`, `chat`, or `region-enter`) or via `{ type = "open", menu = "kits:kits" }` from another menu.

---

## Permissions

Both extensions delegate permission checks directly to EssentialsX—there are no custom extension permission nodes:

| Permission | Needed For |
|---|---|
| `essentials.kit` | Opening `/kit` or `/kits`, viewing `kits:kits` / `essentials:kits` catalogs, and claiming kits. **EssentialsX does not grant this to default players**—assign it to your default group if players should use `/kit`. |
| `essentials.kits.<name>` | Claiming kit `<name>`, seeing it when `usable = true`, editing its contents, or deleting it. |
| `essentials.showkit` | Opening `/kitpreview` (`/showkit`, `/kitshow`, `/preview`) and viewing the `kits:items` catalog in `preview` mode. |
| `essentials.createkit` | Creating kits, opening `/kiteditor` (`/editkit`, `/kitedit`), shift-clicking a kit in `/kits` to edit, adding/importing/removing/copying items, and changing kit delays. |
| `essentials.delkit` | Deleting a kit in the kit editor (requires `essentials.kits.<name>` as well, matching EssentialsX's `/delkit`). |
| `essentials.warp`, `essentials.warps.<name>` | Using `essentials:warp` and viewing per-warp entries in `essentials:warps`. |
| `essentials.home`, `essentials.sethome`, `essentials.sethome.multiple`, `essentials.sethome.multiple.unlimited`, `essentials.delhome` | Home teleportation, creation, home limits, and deletion actions. |
| `essentials.back`, `essentials.afk` | Using `essentials:back` and `essentials:afk`. |

### EssentialsX Fallback Commands

None of the shipped menus claims EssentialsX's `e`-prefixed fallback commands. `/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit`, and `/edelkit` always remain available as EssentialsX's native chat commands.

---

## Shipped Menus

Both extensions extract and register their default menus on first load into:

- `plugins/XaliMenu/extensions/kits/menus/` (`kits:*`)
- `plugins/XaliMenu/extensions/essentials/menus/` (`essentials:*`)

| Menu ID | File | Commands | Description |
|---|---|---|---|
| `kits:kits` | `kits.conf` | `/kit`, `/kits` | Paged 45-slot kit selector showing each kit's first item as its icon, item count, cooldown, and live status. Left-click claims + refreshes; right-click opens `kits:kitpreview`; shift-left opens `kits:kiteditor` (`essentials.createkit`); emerald button prompts for a new kit name, creates it, and opens the editor. |
| `kits:kitpreview` | `kitpreview.conf` | `/kitpreview`, `/showkit`, `/kitshow`, `/preview` | Paged 45-slot exact-item preview for `<kit>` with `@kits:preview` tab completion. Shows a dynamic Claim Kit button (only when `kits:ready`), Back to Kits, and Edit Kit (`essentials.createkit`). |
| `kits:kiteditor` | `kiteditor.conf` | `/kiteditor`, `/editkit`, `/kitedit` | Paged 45-slot in-game kit editor for `<kit>` with `@kits:editor` tab completion. Left-click an item to copy it to your inventory; right-click to remove it. Footer buttons: Back to Kits, Add Held Item, Import Inventory, Kit Delay (with `kits:kit-info` lore + text input prompt), Preview Kit, Delete Kit, and Close. |
| `essentials:es` | `es.conf` | `/xes` | Compact 9-slot hub example demonstrating `sethome`, `home`, `back`, `afk`, `kit`, and `state`/`home`/`kit` conditions. |
| `essentials:esw` | `esw.conf` | `/xesw` | Paged 27-slot warp list (`essentials:warps`) sorted by name; left-click warps and closes. |
| `essentials:esh` | `esh.conf` | `/xesh` | Paged 27-slot home list (`essentials:homes`) sorted by name; left-click teleports and closes, right-click deletes the home. |
| `essentials:esk` | `esk.conf` | `/xesk` | Paged 27-slot kit list (`essentials:kits`) showcasing `essentials:kit-preview` text lore. |

### HOCON Examples from Shipped Menus

#### Kit Selector (`kits:kits`)

Excerpt from [`kits.conf`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/kits/kits.conf):

```hocon
title = "&8Kits &7({page}/{pages})"
size = 45
commands = ["kit", "kits"]
open {
  require = [{
    condition { type = "kits:authorized", node = "essentials.kit" }
    deny = [{ type = message, text = "&cYou do not have permission to view kits." }]
  }]
}
pages {
  catalog { type = "kits:kits", usable = false }
  slots = [
    10, 11, 12, 13, 14, 15, 16,
    19, 20, 21, 22, 23, 24, 25,
    28, 29, 30, 31, 32, 33, 34
  ]
  item {
    material = "{icon}"
    name = "&e{name}"
    lore = [
      "&7Items: &f{items}"
      "&7Cooldown: &f{delay_text}"
      "&7Status: &f{status}"
      ""
      "&aLeft-click &7to claim"
      "&eRight-click &7to preview"
    ]
    click {
      left.actions = [
        { type = "kits:claim", kit = "{name}" }
        { type = "refresh" }
      ]
      right.actions = [
        { type = "open", menu = "kits:kitpreview", args = ["{name}"] }
      ]
      shift-left {
        require.require = [{ condition { type = "kits:authorized", node = "essentials.createkit" } }]
        actions = [{ type = "open", menu = "kits:kiteditor", args = ["{name}"] }]
      }
    }
  }
}
```

#### Exact-Item Kit Preview (`kits:kitpreview`)

Excerpt from [`kitpreview.conf`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/kits/kitpreview.conf):

```hocon
title = "&8Kit Preview: &e{kit}"
size = 45
commands = ["kitpreview", "showkit", "kitshow", "preview"]
args = ["kit"]
complete {
  kit = ["@kits:preview"]
}
open {
  require = [
    {
      condition { type = "kits:authorized", node = "essentials.showkit" }
      deny = [{ type = message, text = "&cYou do not have permission to preview kits." }]
    }
    {
      condition { type = "kits:exists", name = "{kit}" }
      deny = [{ type = message, text = "&cKit '{kit}' does not exist." }]
    }
  ]
}
pages {
  catalog { type = "kits:items", kit = "{kit}", mode = "preview" }
  slots = [10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34]
  item {
    material = "kits:{kit}/{slot}"
    amount = "{amount}"
  }
}
```

#### In-Game Kit Editor (`kits:kiteditor`)

Excerpt from [`kiteditor.conf`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/kits/kiteditor.conf) showing `"kits:append-lore"` on parsed items and `"kits:kit-info"` on the Delay clock button:

```hocon
pages {
  catalog { type = "kits:items", kit = "{kit}", mode = "editor" }
  slots = [10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34]
  item {
    material = "kits:{kit}/{slot}"
    amount = "{amount}"
    "kits:append-lore" {
      lines = [
        ""
        "&eLeft-click &7to copy to inventory"
        "&cRight-click &7to remove from kit"
      ]
    }
    click {
      left.actions = [{ type = "kits:give-item", kit = "{kit}", slot = "{slot}" }]
      right.actions = [{ type = "kits:remove-item", kit = "{kit}", slot = "{slot}" }]
    }
  }
}
items {
  delay {
    material = clock
    slot = 40
    priority = -1
    update = true
    name = "&6Kit Delay"
    lore = ["", "&eClick &7to change cooldown (seconds)", "&8Use -1 for one-time, 0 for none"]
    "kits:kit-info" { kit = "{kit}" }
    click.any.actions = [{
      type = input
      prompt = "&eEnter delay in seconds (-1 for one-time, 0 for none):"
      title = "Kit Delay"
      submit = "Save"
      match = "-?[0-9]+"
      invalid = "&cEnter a whole number of seconds (-1 or above)."
      then = [
        { type = "kits:set-delay", kit = "{kit}", delay = "{input}" }
        { type = "open", menu = "kits:kiteditor", args = ["{kit}"] }
      ]
      on-cancel = [{ type = "open", menu = "kits:kiteditor", args = ["{kit}"] }]
    }]
  }
}
```

#### Homes and Text-Lore Kits (`essentials:esh`, `essentials:esk`)

From [`esh.conf`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/essentials/esh.conf):

```hocon
title = "Homes"
size = 27
commands = ["xesh"]
pages {
  catalog { type = "essentials:homes" }
  slots = [0, 1, 2, 3, 4, 5, 6, 7, 8]
  sort = "name"
  item {
    material = stone
    name = "{name}"
    lore = ["{world} {x} {y} {z}"]
    click.left.actions = [ { type = "essentials:home", name = "{name}" }, { type = close } ]
    click.right.actions = [ { type = "essentials:delhome", name = "{name}" } ]
  }
  empty { material = barrier, name = "no homes" }
}
```

From [`esk.conf`](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/essentials/esk.conf):

```hocon
title = "Kits"
size = 27
commands = ["xesk"]
pages {
  catalog { type = "essentials:kits", usable = false }
  slots = [0, 1, 2, 3, 4, 5, 6, 7, 8]
  sort = "name"
  item {
    material = stone
    name = "{name} ready={ready}"
    lore = ["wait {wait}s"]
    "essentials:kit-preview" { kit = "{name}" }
    click.left.actions = [ { type = "essentials:kit", name = "{name}" } ]
  }
  empty { material = barrier, name = "no kits" }
}
```
