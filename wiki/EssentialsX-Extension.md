# EssentialsX Extension

Build custom warp, home, and kit GUIs — or use the ready-made menus right out of the box. The `essentials` jar (`xali-menu-ext-essentials-<version>.jar`) bundles two independent XaliMenu extensions (both extension version `1.1.0`), and both require **EssentialsX**:

| Extension ID | Scope |
|---|---|
| `essentials` | Warps, homes, kits, `/back`, `/afk`, player states, and text-lore kit previews. |
| `kits` | Kit selector, exact-item kit preview using EssentialsX's item parser, in-game kit editor, and permission-aware tab completers. |

Splitting the jar into two extensions keeps names clean (`essentials:*` vs. `kits:*`) and lets you keep or edit only the menus you want.

> [!TIP]
> Every action follows EssentialsX's own rules — permissions, cooldowns, economy fees, home limits, world teleport permissions, jail blocks, and EssentialsX's own messages. Catalogs and conditions check state quietly so opening or refreshing a menu never spams chat.

## Custom Menu Examples

Copy any of these examples into its own `.conf` file under `plugins/XaliMenu/menus/` (or merge their `spawn`, `homes`, and `starter-kit` entries into one `items { ... }` block) and run `/xmenu reload`.

### Custom Warp Button

Add a clickable warp button inside a menu's `items { ... }` block:

**File:** `plugins/XaliMenu/menus/warps-hub.conf`
```hocon
title = "&8Server Hub"
size = 27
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

A hub button that opens the built-in homes menu (`essentials:esh`) only when the player has at least one home:

**File:** `plugins/XaliMenu/menus/homes-hub.conf`
```hocon
title = "&8Server Hub"
size = 27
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

A standalone paged homes menu where left-click teleports and right-click deletes a home:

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

This example shows a kit (here `tools`) using its first real item as the icon. It adds cooldown and item counts with `kits:kit-info`, lists items with `kits:kit-preview`, claims on left-click, and opens `kits:kitpreview` on right-click:

**File:** `plugins/XaliMenu/menus/kits-hub.conf`
```hocon
title = "&8Server Hub"
size = 27
items {
  starter-kit {
    material = "kits:tools/0"                 # Exact first item of the "tools" kit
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

**What players see when hovering over `Tools Kit` (when they have `essentials.kits.tools`):**

```text
Tools Kit
Delay: 10m (600s)
Items: 4

Left-click to claim
Right-click to preview items
- stone_sword x1
- stone_pickaxe x1
- stone_axe x1
- bread x8
```

## The `essentials` Extension

### Catalogs (`essentials:*`)

A **catalog** is a dynamic list that fills menu pages inside `pages { catalog { ... } }`. Entries are sorted alphabetically by `name`.

| Catalog | Settings | Placeholders | Behavior |
|---|---|---|---|
| `essentials:warps` | `usable` (boolean, default `true`) | `{name}`, `{world}`, `{x}`, `{y}`, `{z}` | When `usable = true` and `per-warp-permission` is on in EssentialsX, hides warps without `essentials.warps.<name>`. Skips warps in unloaded worlds. |
| `essentials:homes` | None | `{name}`, `{world}`, `{x}`, `{y}`, `{z}` | Lists all homes owned by the player. Skips homes in unloaded worlds. |
| `essentials:kits` | `usable` (boolean, default `true`) | `{name}`, `{ready}`, `{wait}` | Empty if the player lacks `essentials.kit`. When `usable = true`, hides kits without `essentials.kits.<name>`. `{ready}` is `"true"` or `"false"`; `{wait}` is remaining cooldown seconds (`0` when ready or unusable). |

### Conditions (`essentials:*`)

A **condition** is a yes/no check. Use conditions in `open.require` (before opening a menu), `view.require` (whether a button shows up), or `click.<button>.require.require` (before a click runs). In click rules, the outer `require` is the rule block and the inner `require` holds the list of checks:

```hocon
click.left {
  require.require = [{ condition { type = "essentials:home" } }]
  actions = [{ type = "essentials:home" }]
}
```

| Condition | Settings | Behavior |
|---|---|---|
| `essentials:state` | `is` (required): `afk`, `god`, `vanished`, `muted`, or `jailed` | Passes when the player currently has that state. Bad values fail menu validation. |
| `essentials:home` | `name` (optional, placeholders supported) | Without `name`: passes if the player has at least one home. With `name`: passes if the player has a home with that name (capital letters don't matter). |
| `essentials:kit` | `name` (required, placeholders supported) | Passes when the kit exists, the player has `essentials.kit` and `essentials.kits.<name>`, and its cooldown is ready. |

### Actions (`essentials:*`)

An **action** runs when a player clicks a button. Every `essentials:*` action stops the rest of the click list if the player is offline or dead, or if EssentialsX is not loaded. It also stops if the player is jailed (except `essentials:afk`), lacks permission, or EssentialsX blocks the action.

| Action | Settings | Permission | Behavior |
|---|---|---|---|
| `essentials:warp` | `name` (required) | `essentials.warp` (+ `essentials.warps.<name>` if `per-warp-permission` is on, + `essentials.worlds.<world>` if world teleport permissions are on) | Teleports to the warp using EssentialsX's fees and warmup rules. |
| `essentials:home` | `name` (optional, default `"home"`) | `essentials.home` (+ `essentials.worlds.<world>` if world home permissions are on) | Teleports to the named home using EssentialsX's fees and home teleport message. |
| `essentials:sethome` | `name` (optional, default `"home"`) | `essentials.sethome` (+ `.multiple` / `.unlimited` for extra homes) | Allows only `[A-Za-z0-9_-]+` and **rejects `"bed"`**, checks home limits, charges any fee, and saves the home. |
| `essentials:delhome` | `name` (optional, default `"home"`) | `essentials.delhome` | Deletes the named home and replies with EssentialsX's delete message. |
| `essentials:kit` | `name` (required) | `essentials.kit` + `essentials.kits.<name>` | Checks permission, cooldown, and cost; lets other plugins cancel the claim; charges cost before starting the cooldown; gives items; sends EssentialsX's kit messages. |
| `essentials:back` | None | `essentials.back` (+ `essentials.back.into.<world>`, plus `essentials.worlds.<world>` if world teleport permissions are on) | Teleports to the player's `/back` location with EssentialsX's fee rules. |
| `essentials:afk` | None | `essentials.afk` | Toggles AFK status. Allowed even while jailed. |

### Item Properties (`essentials:*`)

| Property | Settings | Behavior |
|---|---|---|
| `essentials:kit-preview` | `kit` (required), `prefix` (optional, default `"&7- "`) | Requires **`essentials.kits.<kit>`** to show lines. Adds one clean `<prefix><material> x<amount>` line per item (skipping `/command` and money lines, and reading saved custom items automatically). Fixed kit names (without `{` or `%`) are checked by `/xmenu validate`. |

## The `kits` Extension

Adds a full kit selector GUI, exact-item kit previews, and an in-game kit editor.

### Catalogs (`kits:*`)

#### `kits:kits`

Lists configured kits alphabetically. Empty if the player lacks `essentials.kit`.

- **Settings**: `usable` (boolean, default `false`). Set `true` to hide kits without `essentials.kits.<name>`; keep `false` to show them with `Status: Locked`.
- **Placeholders**:

| Placeholder | Example | Description |
|---|---|---|
| `{name}` | `tools` | Kit name. |
| `{delay}` | `600` | Cooldown in seconds (`-1` one-time, `0` none). |
| `{delay_text}` | `10m` | Readable cooldown: `One-time`, `None`, or `Xd Xh Xm Xs`. |
| `{items}` | `4` | Item count (excluding `/command` and currency lines). |
| `{permitted}` | `true` | Whether the viewer has `essentials.kits.<name>`. |
| `{ready}` | `true` | Whether the viewer has permission and can claim now. |
| `{wait}` | `0` | Remaining cooldown seconds (`0` when ready or claimed one-time). |
| `{wait_text}` | `Ready` | `Ready`, `Claimed`, or remaining time. |
| `{status}` | `Ready` | `Locked`, `Ready`, `Claimed`, or `Cooldown (<duration>)`. |
| `{icon}` | `kits:tools/0` | `kits:<name>/0`, or `chest` if the kit has no items. |

#### `kits:items`

Lists every parsed item inside a kit.

- **Settings**:
  - `kit` (required) — Kit name (usually `"{kit}"` from menu `args`).
  - `mode` (optional, default `"preview"`) — `"preview"` checks `essentials.showkit` **and `essentials.kits.<kit>`**; `"editor"` checks `essentials.createkit` **and `essentials.kits.<kit>`**. Other values fail menu validation.
- **Placeholders**: `{kit}` (kit name), `{slot}` (0-based item index), `{amount}` (stack size, minimum `1`), `{material}` (lowercase vanilla material key, e.g. `stone_sword`).

### Item Source (`kits:<kit>/<slot>`)

Use `material = "kits:<kit>/<slot>"` (or `material = "{icon}"` from `kits:kits`) to show the exact item EssentialsX gives for that slot — including enchantments (respecting `allow-unsafe-enchantments`), custom names, lore, dyed armor, fireworks, and saved custom items.

> [!NOTE]
> `kits:<kit>/<slot>` strips custom plugin data tags from preview items — including items inside shulker boxes, containers, and bundles — so display icons never carry live plugin data.

### Conditions (`kits:*`)

| Condition | Settings | Behavior |
|---|---|---|
| `kits:authorized` | `node` (required) | Passes when the player has the given EssentialsX permission node. |
| `kits:exists` | `name` (required), `permitted` (optional boolean, default `false`) | Passes when a matching kit exists. When `permitted = true`, also requires `essentials.kits.<name>`. |
| `kits:ready` | `name` (required) | Passes when the kit exists, the player has `essentials.kit` and `essentials.kits.<name>`, and its cooldown is ready. |

### Actions (`kits:*`)

| Action | Settings | Permissions | Behavior |
|---|---|---|---|
| `kits:claim` | `kit` (required) | `essentials.kit` + `essentials.kits.<kit>` | Claims the kit using EssentialsX's full permission, cooldown, cost, and claim checks (charging cost before starting the cooldown). Stops on failure or if jailed or dead. |
| `kits:create` | `kit` (required), `delay` (optional, default `0`, `>= -1`) | `essentials.createkit` | Trims spaces and converts the name to lowercase, checks `[a-z0-9_-]+`, rejects duplicate names, and creates an empty kit. |
| `kits:add-held` | `kit` (required) | `essentials.createkit` + `essentials.kits.<kit>` | Saves a copy of your held item into the kit and refreshes the menu. |
| `kits:import-inventory` | `kit` (required) | `essentials.createkit` + `essentials.kits.<kit>` | Replaces kit items with everything in your inventory (keeping slot numbers) while keeping existing `/command` and currency lines intact. |
| `kits:remove-item` | `kit` (required), `slot` (required) | `essentials.createkit` + `essentials.kits.<kit>` | Removes the item at index `slot` without touching `/command` or currency lines, then refreshes. |
| `kits:give-item` | `kit` (required), `slot` (required) | `essentials.createkit` + `essentials.kits.<kit>` | Gives you a copy of the item at `slot` (drops at your feet if your inventory is full). |
| `kits:set-delay` | `kit` (required), `delay` (required whole number `>= -1`) | `essentials.createkit` + `essentials.kits.<kit>` | Updates cooldown in seconds (`-1` one-time, `0` none) without changing items, commands, or currency lines. |
| `kits:delete` | `kit` (required) | `essentials.delkit` + `essentials.kits.<kit>` | Permanently deletes the kit, matching `/delkit`. |

> [!NOTE]
> Editing actions (`add-held`, `import-inventory`, `remove-item`, `set-delay`) verify that the kit's existing items can be read before saving. If a kit has broken YAML, it is left untouched and the action stops safely.

### Item Properties (`kits:*`)

| Property | Settings | Behavior |
|---|---|---|
| `kits:kit-info` | `kit` (required) | Requires **`essentials.kits.<kit>`** to display lines. Adds two lines to the top of lore: `&7Delay: &f<delay_text> &8(<delay>s)` and `&7Items: &f<count>`. Fixed kit names are checked by `/xmenu validate`. |
| `kits:kit-preview` | `kit` (required), `prefix` (optional, default `"&7- "`) | Requires **`essentials.kits.<kit>`** to display lines. Appends `<prefix><material> x<amount>` lines using exact parsed items. Fixed kit names are checked by `/xmenu validate`. |
| `kits:append-lore` | `lines` (list of strings) | Appends clean non-italic lines under an item's existing lore so real item lore stays visible when using `material = "kits:{kit}/{slot}"`. |

### Tab Completers (`@kits:*`)

Use inside a menu's `complete` block:

| Completer | Suggested Kits |
|---|---|
| `@kits:kits` | Sorted kits the player can claim (`essentials.kit` + `essentials.kits.<name>`). |
| `@kits:preview` | All sorted kits when the player has `essentials.showkit`. |
| `@kits:preview-usable` | Sorted kits where the player has both `essentials.showkit` and `essentials.kits.<name>`. |
| `@kits:editor` | All sorted kits when the player has `essentials.createkit`. |

## Activators

Neither extension adds custom `open-with` triggers. You can still open any of their menus using XaliMenu's built-in `open-with` triggers (`npc`, `block`, `entity`, `item`, `chat`, `region-enter`) or `{ type = "open", menu = "kits:kits" }`.

## Permissions

Both extensions use EssentialsX's own permissions:

| Permission | Purpose |
|---|---|
| `essentials.kit` | Opening `/kit` or `/kits`, viewing `kits:kits` / `essentials:kits`, and claiming kits. Not granted to default players by EssentialsX. |
| `essentials.kits.<name>` | Claiming kit `<name>`, previewing it (`/kitpreview`, `kits:items`, `kits:kit-info`, `kits:kit-preview`, `essentials:kit-preview`), seeing it when `usable = true`, editing it, or deleting it. |
| `essentials.showkit` | Opening `/kitpreview` (`/showkit`, `/kitshow`, `/preview`) and viewing `kits:items` in `preview` mode (in addition to `essentials.kits.<name>`). |
| `essentials.createkit` | Creating kits, opening `/kiteditor` (`/editkit`, `/kitedit`), shift-clicking a kit in `/kits` (or clicking **Edit Kit** inside `/kitpreview`), editing items, and changing delays. |
| `essentials.delkit` | Deleting kits in `/kiteditor` (also requires `essentials.kits.<name>`). |
| `essentials.warp`, `essentials.warps.<name>` | Using `essentials:warp` and viewing entries in `essentials:warps`. |
| `essentials.home`, `essentials.sethome`, `essentials.sethome.multiple`, `essentials.sethome.multiple.unlimited`, `essentials.delhome` | Home teleporting, saving, limits, and deleting. |
| `essentials.worlds.<world>` | Cross-world warps, homes, and `/back` when EssentialsX's world teleport or world home permission settings are enabled. |
| `essentials.back`, `essentials.back.into.<world>`, `essentials.afk` | Using `essentials:back` (including returning into `<world>`) and `essentials:afk`. |

### EssentialsX Fallback Commands

Shipped menus never replace EssentialsX's own `e`-prefixed commands. `/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit`, and `/edelkit` always remain available.

## Shipped Menus

Extracted on first load to `plugins/XaliMenu/extensions/kits/menus/` and `plugins/XaliMenu/extensions/essentials/menus/`:

| Menu ID | File | Commands | Description |
|---|---|---|---|
| `kits:kits` | `kits.conf` | `/kit`, `/kits` | 45-slot kit selector. Left-click claims + refreshes; right-click opens `kits:kitpreview`; shift-left opens `kits:kiteditor` (`essentials.createkit`; players on Bedrock can also open the editor via the **Edit Kit** button inside `/kitpreview`); emerald creates a new kit and opens the editor. |
| `kits:kitpreview` | `kitpreview.conf` | `/kitpreview`, `/showkit`, `/kitshow`, `/preview` | 45-slot exact-item preview for `<kit>` with `@kits:preview-usable` tab completion, `kits:exists` (`permitted = true`), dynamic Claim Kit (`kits:ready`), Back, and **Edit Kit** (`essentials.createkit`). |
| `kits:kiteditor` | `kiteditor.conf` | `/kiteditor`, `/editkit`, `/kitedit` | 45-slot kit editor for `<kit>` with `@kits:editor` completion. Left-click copies item; right-click removes item. Footer: Back, Add Held Item, Import Inventory, Kit Delay (`kits:kit-info`), Preview Kit, Delete Kit, Close. |
| `essentials:es` | `es.conf` | `/xes` | Minimal 9-slot starter hub showing `sethome`, `home`, `back`, `afk`, `kit`, and `state`/`home`/`kit` conditions. |
| `essentials:esw` | `esw.conf` | `/xesw` | Minimal 27-slot starter warp list (`essentials:warps`); left-click warps and closes. |
| `essentials:esh` | `esh.conf` | `/xesh` | Minimal 27-slot starter home list (`essentials:homes`); left-click teleports and closes, right-click deletes. |
| `essentials:esk` | `esk.conf` | `/xesk` | Minimal 27-slot starter kit list (`essentials:kits`) using `essentials:kit-preview` text lore. |

### Excerpts From Shipped Menus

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
# ... matrix { ... } omitted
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
  # ... empty { ... } omitted
}
# ... items { ... } omitted
```

> [!TIP]
> Shift-left-clicking in `/kits` opens the kit editor on Java Edition. Players who cannot shift-click (especially on **Bedrock**) can open the kit editor using the **Edit Kit** button inside `/kitpreview` instead!

**File:** `essentials/resources/menus/kits/kitpreview.conf`
```hocon
title = "&8Kit Preview: &e{kit}"
size = 45
commands = ["kitpreview", "showkit", "kitshow", "preview"]
args = ["kit"]
complete {
  kit = ["@kits:preview-usable"]
}
open {
  require = [
    {
      condition { type = "kits:authorized", node = "essentials.showkit" }
      deny = [{ type = message, text = "&cYou do not have permission to preview kits." }]
    }
    {
      condition { type = "kits:exists", name = "{kit}", permitted = true }
      deny = [{ type = message, text = "&cKit '{kit}' does not exist." }]
    }
  ]
}
# ... matrix { ... } omitted
pages {
  catalog { type = "kits:items", kit = "{kit}", mode = "preview" }
  slots = [10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34]
  item {
    material = "kits:{kit}/{slot}"
    amount = "{amount}"
  }
  # ... empty { ... } omitted
}
# ... items { ... } omitted
```

**File:** `essentials/resources/menus/kits/kiteditor.conf`
```hocon
# ... title, commands, args, complete, open, and matrix omitted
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
      left {
        require.require = [{
          condition { type = "kits:authorized", node = "essentials.createkit" }
          deny = [{ type = message, text = "&cYou do not have permission to edit kits." }]
        }]
        actions = [{ type = "kits:give-item", kit = "{kit}", slot = "{slot}" }]
      }
      right {
        require.require = [{
          condition { type = "kits:authorized", node = "essentials.createkit" }
          deny = [{ type = message, text = "&cYou do not have permission to edit kits." }]
        }]
        actions = [{ type = "kits:remove-item", kit = "{kit}", slot = "{slot}" }]
      }
    }
  }
  # ... empty { ... } omitted
}
items {
  # ... border, back, add-held, prev, import-inv omitted
  delay {
    material = clock
    slot = 40
    priority = -1
    update = true
    name = "&6Kit Delay"
    lore = ["", "&eClick &7to change cooldown (seconds)", "&8Use -1 for one-time, 0 for none"]
    "kits:kit-info" { kit = "{kit}" }
    click.any {
      require.require = [{
        condition { type = "kits:authorized", node = "essentials.createkit" }
        deny = [{ type = message, text = "&cYou do not have permission to edit kits." }]
      }]
      actions = [{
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
  # ... preview, next, delete, close omitted
}
```

`esh.conf` and `esk.conf` are **minimal starter/reference menus** (using plain stone icons) meant to show how `essentials:homes` and `essentials:kits` work so you can style them however you like:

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
