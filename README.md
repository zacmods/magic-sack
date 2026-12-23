# Magic Sack

A Forge mod for **Minecraft 26.1, 26.1.1 or 26.1.2** that turns a bundle into a doorway to your own personal stash.

## How it works

1. **Craft a Magic Sack:** put a **Bundle** (any colour) and an **Eye of Ender** anywhere in a crafting grid.
2. **Right-click** the sack to open it. Your inventory is on the left. The sack is the purple panel on the right.
3. Without the enchantment, the sack holds **27 stacks' worth** (1,728 "slots" of weight), like an ender chest:
   a full stack of anything counts as 64, so 16-stack items like ender pearls count as 4 each, and
   unstackable items like tools count as 64 each.
   **Shulker boxes and bundles count as whatever is inside them** (never less than 64). A full shulker
   box of cobblestone counts as 1,728, the same as that cobblestone loose, so it fills a sack without
   Bottomless on its own. Packing things into boxes doesn't make them take less room.
4. Find a **Bottomless** enchanted book (rare: loot chests and librarian villagers, never the enchanting table)
   and combine it with your sack in an **anvil**. Now there's no limit.

The stash belongs to **you**, not to the sack, the same way an ender chest works:

- Every Magic Sack you craft opens the same stash.
- If you die or lose the sack, your items are safe. Craft another one.
- Each player on a server has their own stash.

A new sack starts without Bottomless, so if your stash is bigger than 1,728 the sack shows
**Over limit** in red. You can still take everything out, but nothing new goes in until the stash is
back under the limit or you put Bottomless on the new sack.

## Controls (inside the sack screen)

| Action | What it does |
| --- | --- |
| Shift-click an item in your inventory | Puts that stack in the sack |
| Left-click the sack panel while holding an item | Puts the held stack in |
| Right-click the sack panel while holding an item | Puts one in |
| **Put Inventory in Sack** button | Moves your whole main inventory in (the hotbar is left alone) |
| Left-click an item in the sack | Picks up a stack |
| Right-click an item in the sack | Picks up half a stack |
| Shift + left-click an item in the sack | Sends a stack straight to your inventory |
| Type in the search box | Filters by name or item ID (for example `diamond` or `minecraft:`) |
| Right-click the search box | Clears the search |
| `#` / `A` button | Sort by amount or by name |
| Mouse wheel over the sack | Scroll |

Counts above 999 are shortened on the slot (1.2k, 3.4M ...). Hover for the exact number. On a sack without
Bottomless, the tooltip also shows how much space each one takes.

## Limits

- Up to about **9.2 quintillion** of each kind of item.
- No cap on the number of different kinds.
- Items that differ (a damaged sword, a renamed item, an enchanted book) each get their own entry.
- Shulker boxes and bundles can go in full or empty. Each full one gets its own entry (no two have quite
  the same contents), and hovering over it shows what's inside, as usual.
- Magic Sacks can't go inside a Magic Sack.

## Where stashes are saved

Every player's stash is saved in the world's `data` folder, in its own Magic Sack file, not inside the
player data. If you remove the mod, Minecraft leaves that file alone, so your stash isn't lost: install
Magic Sack again and everything is back. (While the mod is removed, the stash can't be reached, and any
Magic Sack items in inventories disappear. Craft a new sack after reinstalling.)

The stash file is the same in the Fabric, NeoForge and Forge versions of the mod.

## Building the mod with GitHub

Every upload to this branch builds the mod. Open the **Actions** tab, click the newest
**Build Magic Sack** run for the `forge-26.1` branch, and download **magic-sack-forge-26.1** under
**Artifacts**. It's a zip containing `magic-sack-forge-1.0.0+26.1.jar`.

## Installing

1. Make (or open) a profile for **Minecraft 26.1, 26.1.1 or 26.1.2** with the **Forge** loader for that version
   (62.0.9 or newer for 26.1, 63.0.2 or newer for 26.1.1, 64.1.8 or newer for 26.1.2).
2. Put `magic-sack-forge-1.0.0+26.1.jar` in the profile's `mods` folder. No other mods are needed.
3. Launch. Look for the Magic Sack in the **Tools & Utilities** creative tab, or craft one.

For multiplayer, the server and every player need the mod.

The first time you open an existing world with the mod, Forge asks whether to back the world up first. That's
because Minecraft counts any mod-added data (here, the Bottomless enchantment) as "experimental". Either
choice is fine, and Forge only asks once per world.

## Changing things

- **Starting capacity:** `BASE_CAPACITY` in `src/main/java/com/zacmods/magicsack/SackStorage.java`.
- **Recipe:** `src/main/resources/data/magicsack/recipe/magic_sack.json`.
- **Where Bottomless books appear:** the files in `src/main/resources/data/minecraft/tags/enchantment/`.
  Add `"magicsack:bottomless"` to `in_enchanting_table.json` to make it appear on enchanting tables too.
- **Name/author shown in the mod list:** `src/main/resources/META-INF/mods.toml`.


## Minecraft versions

Each Forge version has its own branch: `forge-26.1`, `forge-26.2`, `forge-26.3` and `forge-26.4`.
The NeoForge versions are on `neoforge-26.1` to `neoforge-26.4`, and the Fabric versions on `26.1`, `26.2`, `26.3` and `main`.
