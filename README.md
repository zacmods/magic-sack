# Magic Sack

A Fabric mod for **Minecraft 26.4** that turns a bundle into a doorway to your own personal stash.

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

Stashes from early test builds, which were saved inside the player data, are moved into the new file
automatically the first time each player opens their sack.

## Building the mod with GitHub (free, nothing to install)

GitHub can compile the mod for you on its own computers.

1. Make a free account at <https://github.com> if you don't have one.
2. Click **+** (top right) → **New repository**. Name it `magic-sack`, leave the other options alone,
   and click **Create repository**.
3. On the new repository page, click **uploading an existing file**. Unzip `magic-sack.zip`, open the
   `magic-sack` folder, select **everything inside it**, and drag it onto the page. Click **Commit changes**.
4. **Check the hidden folder came along.** The `.github` folder starts with a dot, so Mac and Windows
   often hide it and leave it out. If you don't see a `.github` folder in the repository's file list:
   - Click **Add file** → **Create new file**.
   - Type the name `.github/workflows/build.yml` (the slashes make the folders).
   - Paste in the contents of `.github/workflows/build.yml` from the zip (open it with any text editor).
   - Click **Commit changes**.
5. Open the **Actions** tab. A run called **Build Magic Sack** starts on its own (or click it, then
   **Run workflow**). It takes about 3–5 minutes.
6. When it has a green tick, click the run. Under **Artifacts**, download **magic-sack-mod**. It's a zip
   containing `magic-sack-1.0.0+26.4.jar`.

If the run fails (red X), click into it, open the **Build the mod** step, and copy the error lines.
Paste them to Claude and it will fix the code.

## Installing

The easiest way is from CurseForge: install **Magic Sack** into a Minecraft 26.4 Fabric profile in the
CurseForge app, and it brings Fabric API along. To install the jar by hand in any launcher:

1. Make (or open) a profile for **Minecraft 26.4** with the **Fabric** loader.
2. Install **Fabric API** in that profile. The mod needs it.
3. Put `magic-sack-1.0.0+26.4.jar` in the profile's `mods` folder.
4. Launch. Look for the Magic Sack in the **Tools & Utilities** creative tab, or craft one.

For multiplayer, the server needs the mod and Fabric API too.

## Changing things

- **Starting capacity:** `BASE_CAPACITY` in `src/main/java/com/zacmods/magicsack/SackStorage.java`.
- **Recipe:** `src/main/resources/data/magicsack/recipe/magic_sack.json`.
- **Where Bottomless books appear:** the files in `src/main/resources/data/minecraft/tags/enchantment/`.
  Add `"magicsack:bottomless"` to `in_enchanting_table.json` to make it appear on enchanting tables too.
- **Name/author shown in the mod list:** `src/main/resources/fabric.mod.json`.

## Minecraft versions

Each jar works with one Minecraft version (and that version's hotfixes, like 26.4.1). The jar name ends in the version it's for.

| Minecraft | Branch | Jar name ends in |
|---|---|---|
| 26.4 | `main` | `+26.4.jar` |
| 26.3 | `26.3` | `+26.3.jar` |
| 26.2 | `26.2` | `+26.2.jar` |
| 26.1, 26.1.1, 26.1.2 | `26.1` | `+26.1.jar` |

To build an older version, run the build on its branch (Actions tab → pick the branch), or check the branch out and run `./gradlew build`.

When the next Minecraft version comes out, first copy `main` to a branch named after the current version (for example `26.4`), then update `main` to the new version. Players on older versions can keep using the older files on CurseForge.
