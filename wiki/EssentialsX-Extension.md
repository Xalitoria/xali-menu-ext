# EssentialsX Extension

The `essentials` module produces one jar (`xali-menu-ext-essentials-<version>.jar`) containing two independent XaliMenu extensions. Both require the `Essentials` plugin:

| Extension ID | Class | Language | Scope |
|---|---|---|---|
| `essentials` | `EssentialsExtension` | Java | Warps, homes, kits, `/back`, `/afk`, player states, and text-lore kit previews. |
| `kits` | `EssentialsKitsExtension` | Kotlin `object` | Kit selector, exact-item kit preview using EssentialsX's item parser, in-game kit editor, and permission-aware tab completers. |

Splitting the jar into two extensions scopes all identifiers cleanly (`essentials:*` vs. `kits:*`) and allows servers to keep or edit only the menus they need.

> [!TIP]
> All actions enforce EssentialsX's own rules—permissions, cooldowns, economy fees, home limits, jail state, and `KitClaimEvent`—and reply using EssentialsX's localized messages. Catalogs and conditions read state directly without printing to chat, so opening or refreshing a menu does not spam players.

---

## Custom Menu Examples

Copy these snippets into `.conf` files under `plugins/XaliMenu/menus/` and run `/xmenu reload`.

### Custom Warp Button

Add a clickable warp button inside any menu's `items { ... }` block:

**File:** `plugins/XaliMenu/menus/hub.conf`
```hocon
items {
  spawn {
    material = compass
    slot = 11
    name = "&aSpawn"
    lore = [
      "&7Return to the main hub."
      ""
      "&eClick &7to warp"
    ]
    click.any.actions = [
      { type = "essentials:warp", name = "spawn" }
      { type = close }
    ]
  }
}
```

### Homes Button and Paged Homes Menu

A hub button that opens the built-in homes list (`essentials:esh`) only when the player has at least one home:

**File:** `plugins/XaliMenu/menus/hub.conf`
```hocon
items {
  homes {
    material = red_bed
    slot = 13
    name = "&bYour Homes"
    lore = ["&7Click to view and manage your homes."]
    view.require = [
      { condition { type = "essentials:home" } }
    ]
    click.any.actions = [
      { type = "open", menu = "essentials:esh" }
    ]
  }
}
```

A standalone paged homes menu with left-click teleport and right-click delete:

**File:** `plugins/XaliMenu/menus/my-homes.conf`
```hocon
title = "&8Homes &7({page}/{pages})"
size = 27
commands = ["myhomes"]
pages {
  catalog { type = "essentials:homes" }
  slots = [10, 11, 12, 13, 14, 15, 16]
  sort = "name"
  item {
    material = red_bed
    name = "&e{name}"
    lore = [
      "&7World: &f{world}"
      "&7Coords: &f{x}, {y}, {z}"
      ""
      "&aLeft-click &7to teleport"
      "&cRight-click &7to delete"
    ]
    click {
      left.actions = [
        { type = "essentials:home", name = "{name}" }
        { type = close }
      ]
      right.actions = [
        { type = "essentials:delhome", name = "{name}" }
        { type = refresh }
      ]
    }
  }
  empty {
    material = barrier
    name = "&cNo homes set"
    lore = ["&7Run &f/sethome <name> &7to create one."]
  }
}
```

### Custom Kit Claim and Preview Button

Display a specific kit (here `tools`) using its first real item as the icon, prepend cooldown and item count with `kits:kit-info`, list items with `kits:kit-preview`, claim on left-click, and open `kits:kitpreview` on right-click:

**File:** `plugins/XaliMenu/menus/hub.conf`
```hocon
items {
  starter-kit {
    material = "kits:tools/0"
    slot = 15
    update = true
    name = "&6Tools Kit"
    lore = [
      ""
      "&aLeft-click &7to claim"
      "&eRight-click &7to preview items"
    ]
    "kits:kit-info" { kit = "tools" }
    "kits:kit-preview" { kit = "tools", prefix = "&8- &7" }
    click {
      left.actions = [
        { type = "kits:claim", kit = "tools" }
        { type = refresh }
      ]
      right.actions = [
        { type = "open", menu = "kits:kitpreview", args = ["tools"] }
      ]
    }
  }
}
```

---

## The `essentials` Extension

### Catalogs (`essentials:*`)

Use inside `pages { catalog { ... } }`. Entries are sorted alphabetically by `name`.

| Catalog | Settings | Placeholders | Behavior |
|---|---|---|---|
| `essentials:warps` | `usable` (boolean, default `true`) | `{name}`, `{world}`, `{x}`, `{y}`, `{z}` | When `usable = true` and `per-warp-permission` is enabled, hides warps lacking `essentials.warps.<name>`. Skips warps in unloaded worlds. |
| `essentials:homes` | None | `{name}`, `{world}`, `{x}`, `{y}`, `{z}` | Lists all homes of the viewing player. Skips homes in unloaded worlds. |
| `essentials:kits` | `usable` (boolean, default `true`) | `{name}`, `{ready}`, `{wait}` | Empty if the viewer lacks `essentials.kit`. When `usable = true`, filters by `essentials.kits.<name>`. `{ready}` is `"true"` or `"false"`; `{wait}` is remaining cooldown in seconds (`0` when ready or never usable). |

### Conditions (`essentials:*`)

Use inside `open.require`, `view.require`, or `click.<button>.require.require`.

| Condition | Settings | Behavior |
|---|---|---|
| `essentials:state` | `is` (required): `afk`, `god`, `vanished`, `muted`, or `jailed` | Passes when that state is active on the viewer. Other values fail validation with `IllegalArgumentException`. |
| `essentials:home` | `name` (optional, parsed) | Without `name`: passes if the viewer has at least one home. With `name`: passes if the viewer has a matching home (case-insensitive). |
| `essentials:kit` | `name` (required, parsed) | Passes when the kit exists, the viewer has `essentials.kit` and `essentials.kits.<name>`, and `nextUse == 0`. |

### Actions (`essentials:*`)

All `essentials:*` actions abort the remaining action chain if the player is offline or dead, EssentialsX is unavailable, the player is jailed (except `essentials:afk`), the player lacks permission, or EssentialsX rejects the operation.

| Action | Settings | Permission | Behavior |
|---|---|---|---|
| `essentials:warp` | `name` (required, parsed) | `essentials.warp` (+ `essentials.warps.<name>` if `per-warp-permission` is enabled) | Async teleport to the warp with EssentialsX's fee and warmup rules. |
| `essentials:home` | `name` (optional, default `"home"`, parsed) | `essentials.home` | Async teleport to the named home with EssentialsX's fee rules and `teleportHome` message. |
| `essentials:sethome` | `name` (optional, default `"home"`, parsed) | `essentials.sethome` (+ `.multiple` / `.unlimited` for limits) | Validates `[A-Za-z0-9_-]+`, enforces home limits, charges any `sethome` fee, and saves the home. |
| `essentials:delhome` | `name` (optional, default `"home"`, parsed) | `essentials.delhome` | Deletes the named home and sends `deleteHome`. |
| `essentials:kit` | `name` (required, parsed) | `essentials.kit` + `essentials.kits.<name>` | Checks permissions, delay, and cost; fires `KitClaimEvent` (aborts if canceled); charges before setting cooldown; gives items; sends `kitReceive` (and `kitInvFull` on overflow). |
| `essentials:back` | None | `essentials.back` | Async teleport to `/back` with EssentialsX's fee rules. |
| `essentials:afk` | None | `essentials.afk` | Toggles AFK status (`AfkStatusChangeEvent.Cause.COMMAND`). Allowed while jailed. |

### Item Properties (`essentials:*`)

| Property | Settings | Validated | Behavior |
|---|---|---|---|
| `essentials:kit-preview` | `kit` (required, parsed), `prefix` (optional, default `"&7- "`) | Yes (`ValidatedItemProperty`) | Appends one non-italic line (`<prefix><material> x<amount>`) per item. Skips `/command` and currency lines (`$...` or the server currency symbol), handles `slot:<n>` and `@<base64>` items via `SerializationProvider`, and caches parsed entries. Static kit names (without `{` or `%`) are checked by `/xmenu validate`. |

---

## The `kits` Extension

Provides a GUI kit selector, exact-item preview, and in-game kit editor.

### Catalogs (`kits:*`)

#### `kits:kits`

Lists configured kits alphabetically. Empty if the viewer lacks `essentials.kit`.

- **Settings**: `usable` (boolean, default `false`). Set `true` to hide kits lacking `essentials.kits.<name>`; leave `false` to show them with `Status: Locked`.
- **Placeholders**:

| Placeholder | Example | Description |
|---|---|---|
| `{name}` | `tools` | Canonical kit name. |
| `{delay}` | `600` | Cooldown in seconds (`-1` one-time, `0` none). |
| `{delay_text}` | `10m` | Formatted cooldown: `One-time`, `None`, or `Xd Xh Xm Xs`. |
| `{items}` | `4` | Item line count (excludes `/command` and currency lines). |
| `{permitted}` | `true` | Whether the viewer has `essentials.kits.<name>`. |
| `{ready}` | `true` | Whether the viewer is permitted and can claim now. |
| `{wait}` | `0` | Remaining cooldown in seconds (`0` when ready or used one-time). |
| `{wait_text}` | `Ready` | `Ready`, `Claimed`, or remaining formatted duration. |
| `{status}` | `Ready` | `Locked`, `Ready`, `Claimed`, or `Cooldown (<duration>)`. |
| `{icon}` | `kits:tools/0` | `kits:<name>/0`, or `chest` if the kit has zero items. |

#### `kits:items`

Lists every parsed item inside one kit.

- **Settings**:
  - `kit` (required, parsed) — Kit name (typically `"{kit}"` from menu `args`).
  - `mode` (optional, default `"preview"`) — `"preview"` checks `essentials.showkit`; `"editor"` checks `essentials.createkit`. Other values throw `IllegalArgumentException`.
- **Placeholders**: `{kit}` (canonical kit name), `{slot}` (0-based parsed item index), `{amount}` (stack size, minimum `1`), `{material}` (lowercase Bukkit material key, e.g. `stone_sword`).

### Item Source (`kits:<kit>/<slot>`)

Use `material = "kits:<kit>/<slot>"` (or `material = "{icon}"` from `kits:kits`) to render the exact `ItemStack` EssentialsX gives for that entry—including enchantments (honoring `allow-unsafe-enchantments`), custom names, lore, dyed armor, fireworks, and `@<base64>` items.

> [!NOTE]
> `kits:<kit>/<slot>` recursively strips custom `PersistentDataContainer` (PDC) keys from preview stacks—including items inside shulker boxes, containers, and bundles—so preview items never carry live plugin data.

### Conditions (`kits:*`)

| Condition | Settings | Behavior |
|---|---|---|
| `kits:authorized` | `node` (required, parsed) | Passes when `ess.getUser(player).isAuthorized(node)` is true. |
| `kits:exists` | `name` (required, parsed), `permitted` (optional boolean, default `false`) | Passes when a matching kit exists. If `permitted = true`, also requires `essentials.kits.<name>`. |
| `kits:ready` | `name` (required, parsed) | Passes when the kit exists, the viewer has `essentials.kit` and `essentials.kits.<name>`, and `nextUse == 0`. |

### Actions (`kits:*`)

| Action | Settings | Permissions | Behavior |
|---|---|---|---|
| `kits:claim` | `kit` (required, parsed) | `essentials.kit` + `essentials.kits.<kit>` | Claims the kit using EssentialsX's full checks (`checkPerms`, `checkDelay`, `checkAffordable`, `KitClaimEvent`, charge before `setTime`, `expandItems`). Aborts on failure or if jailed/dead. |
| `kits:create` | `kit` (required, parsed), `delay` (optional long, default `0`, `>= -1`) | `essentials.createkit` | Validates lowercase `[a-z0-9_-]+`, rejects duplicates, and creates an empty kit. |
| `kits:add-held` | `kit` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Serializes a copy of the main-hand item (`@<base64>` via `SerializationProvider` or `itemDb.serialize`), appends it to the kit, clears cache, and refreshes the menu. |
| `kits:import-inventory` | `kit` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Replaces kit items with non-air inventory stacks (keeping `slot:<n>`). Preserves existing `/command` and currency lines. Refreshes the menu. |
| `kits:remove-item` | `kit` (required, parsed), `slot` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Removes the item at parsed index `slot` (mapped to its raw line so command/currency lines are untouched) and refreshes. |
| `kits:give-item` | `kit` (required, parsed), `slot` (required, parsed) | `essentials.createkit` + `essentials.kits.<kit>` | Gives the editor a clone of the item at `slot` (drops overflow if inventory is full). |
| `kits:set-delay` | `kit` (required, parsed), `delay` (required, parsed whole number `>= -1`) | `essentials.createkit` + `essentials.kits.<kit>` | Updates cooldown in seconds (`-1` one-time, `0` none) without modifying items, commands, or currency lines. |
| `kits:delete` | `kit` (required, parsed) | `essentials.delkit` + `essentials.kits.<kit>` | Permanently deletes the kit via `ess.kits.removeKit`, matching `/delkit`. |

> [!NOTE]
> All modifying actions (`add-held`, `import-inventory`, `remove-item`, `set-delay`) verify that the kit's existing `items` list can be read before writing. Unreadable kits are left untouched and the action aborts cleanly.

### Item Properties (`kits:*`)

| Property | Settings | Validated | Behavior |
|---|---|---|---|
| `kits:kit-info` | `kit` (required, parsed) | Yes (`ValidatedItemProperty`) | Prepends two non-italic lines to lore: `&7Delay: &f<delay_text> &8(<delay>s)` and `&7Items: &f<count>`. |
| `kits:kit-preview` | `kit` (required, parsed), `prefix` (optional, default `"&7- "`) | Yes (`ValidatedItemProperty`) | Appends `<prefix><material> x<amount>` lines using exact parsed entries. |
| `kits:append-lore` | `lines` (list of strings) | No | Appends non-italic lines below existing lore. Keeps the real item's lore intact when paired with `material = "kits:{kit}/{slot}"`. |

### Tab Completers (`@kits:*`)

Reference in a menu's `complete` block:

| Completer | Suggested Kits |
|---|---|
| `@kits:kits` | Sorted kits the sender can claim (`essentials.kit` + `essentials.kits.<name>`). |
| `@kits:preview` | All sorted kits if the sender has `essentials.showkit`. |
| `@kits:preview-usable` | Sorted kits where the sender has both `essentials.showkit` and `essentials.kits.<name>`. |
| `@kits:editor` | All sorted kits if the sender has `essentials.createkit`. |

---

## Activators

Neither extension registers custom `open-with` activators. Their menus can be opened with XaliMenu's built-in `open-with` triggers (`npc`, `block`, `entity`, `item`, `chat`, `region-enter`) or `{ type = "open", menu = "kits:kits" }`.

---

## Permissions

Both extensions delegate permission checks directly to EssentialsX:

| Permission | Purpose |
|---|---|
| `essentials.kit` | Opening `/kit` or `/kits`, viewing `kits:kits` / `essentials:kits`, and claiming kits. Not granted to default players by EssentialsX. |
| `essentials.kits.<name>` | Claiming kit `<name>`, seeing it when `usable = true`, editing its contents, or deleting it. |
| `essentials.showkit` | Opening `/kitpreview` (`/showkit`, `/kitshow`, `/preview`) and viewing `kits:items` in `preview` mode. |
| `essentials.createkit` | Creating kits, opening `/kiteditor` (`/editkit`, `/kitedit`), shift-clicking a kit in `/kits`, modifying items, and setting delays. |
| `essentials.delkit` | Deleting kits in `/kiteditor` (also requires `essentials.kits.<name>`). |
| `essentials.warp`, `essentials.warps.<name>` | Using `essentials:warp` and viewing entries in `essentials:warps`. |
| `essentials.home`, `essentials.sethome`, `essentials.sethome.multiple`, `essentials.sethome.multiple.unlimited`, `essentials.delhome` | Home teleporting, creating, limits, and deletion. |
| `essentials.back`, `essentials.afk` | Using `essentials:back` and `essentials:afk`. |

### EssentialsX Fallback Commands

Shipped menus never override EssentialsX's `e`-prefixed commands. `/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit`, and `/edelkit` remain available as EssentialsX's native chat commands.

---

## Shipped Menus

Extracted on first load to `plugins/XaliMenu/extensions/kits/menus/` and `plugins/XaliMenu/extensions/essentials/menus/`:

| Menu ID | File | Commands | Description |
|---|---|---|---|
| `kits:kits` | `kits.conf` | `/kit`, `/kits` | 45-slot kit selector. Left-click claims + refreshes; right-click opens `kits:kitpreview`; shift-left opens `kits:kiteditor` (`essentials.createkit`); emerald creates a kit and opens the editor. |
| `kits:kitpreview` | `kitpreview.conf` | `/kitpreview`, `/showkit`, `/kitshow`, `/preview` | 45-slot exact-item preview for `<kit>` with `@kits:preview` completion, dynamic Claim Kit (`kits:ready`), Back, and Edit Kit (`essentials.createkit`). |
| `kits:kiteditor` | `kiteditor.conf` | `/kiteditor`, `/editkit`, `/kitedit` | 45-slot kit editor for `<kit>` with `@kits:editor` completion. Left-click copies item; right-click removes item. Footer: Back, Add Held Item, Import Inventory, Kit Delay (`kits:kit-info`), Preview Kit, Delete Kit, Close. |
| `essentials:es` | `es.conf` | `/xes` | 9-slot hub demonstrating `sethome`, `home`, `back`, `afk`, `kit`, and `state`/`home`/`kit` conditions. |
| `essentials:esw` | `esw.conf` | `/xesw` | 27-slot paged warp list (`essentials:warps`); left-click warps and closes. |
| `essentials:esh` | `esh.conf` | `/xesh` | 27-slot paged home list (`essentials:homes`); left-click teleports and closes, right-click deletes. |
| `essentials:esk` | `esk.conf` | `/xesk` | 27-slot paged kit list (`essentials:kits`) using `essentials:kit-preview` text lore. |

### Excerpts from Shipped Menus

Source: [essentials/resources/menus/kits/kits.conf](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/kits/kits.conf)

**File:** `essentials/resources/menus/kits/kits.conf`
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

Source: [essentials/resources/menus/kits/kitpreview.conf](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/kits/kitpreview.conf)

**File:** `essentials/resources/menus/kits/kitpreview.conf`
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

Source: [essentials/resources/menus/kits/kiteditor.conf](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/kits/kiteditor.conf)

**File:** `essentials/resources/menus/kits/kiteditor.conf`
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

Source: [essentials/resources/menus/essentials/esh.conf](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/essentials/esh.conf)

**File:** `essentials/resources/menus/essentials/esh.conf`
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

Source: [essentials/resources/menus/essentials/esk.conf](https://github.com/Xalitoria/xali-menu-ext/blob/main/essentials/resources/menus/essentials/esk.conf)

**File:** `essentials/resources/menus/essentials/esk.conf`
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

## See Also

- [Installation](Installation) — Installing, reloading, and customizing shipped menus.
- [Troubleshooting](Troubleshooting) — Permission, command, and loading issues.
