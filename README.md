<img src="docs/images/icon.png" width="128" alt="">

# Even More Enchanting

Enchanting without the luck. Put an item on the table, see every enchantment it can have in a rune circle, and choose what to buy and how far to upgrade it.

![The four enchanting tables and the Cleansing Altar](docs/images/tables.png)

## What it adds

- **You choose the enchantment.** Every one shows its effect, its price and what it needs before you pay.
- **Upgrade level by level.** Prices are in experience points, so saving up levels costs you nothing extra.
- **Remove an enchantment** and get half of the experience you paid for it back.
- **Move an enchantment** to another item of the same kind for a quarter of what it cost.
- **Remove curses,** even from armour you are wearing and cannot take off.
- **Ten new enchantments,** from Auto Smelter to Wings.

![The rune circle of a sword](docs/images/rune-circle.png)

## The four tables

Each better table is crafted from the one before. Up to 15 bookshelves around it unlock the higher levels.

| Table | Offers | Price | Special |
|---|---|---|---|
| Basic | Tier 1, level I only | 150% | |
| Advanced | Up to tier 2 | 100% | |
| Master | Up to tier 3 | 85% | Removes and moves enchantments |
| Forbidden | Up to tier 4 | 70% | Also combines enchantments that normally exclude each other, such as Sharpness and Smite |

A few pairs can never be combined, not even at the Forbidden table, such as Silk Touch and Fortune.

## New enchantments

| Enchantment | Goes on | What it does |
|---|---|---|
| Ricochet | Shields | Blocked projectiles fly back at the shooter. Blocked melee attacks return part of their damage |
| Handling I–II | Swords, axes | You are ready for the next strike sooner |
| Vampirism I–III | Weapons, bows, crossbows, tridents | Heals you for part of the health your attacks take |
| Blade Knowledge I–III | Swords | Creatures you kill drop more experience |
| Auto Smelter | Pickaxes | Mined blocks drop what a furnace would make of them |
| Night Vision | Helmets | You can see in the dark while wearing it |
| Dolphinism I–II | Boots | You swim faster |
| Aqua Infinity | Helmets | You never run out of air underwater |
| Indestructible | Anything with durability | The item never loses durability |
| Wings | Chestplates | You can fly as in Creative mode |

They only come from these tables. The vanilla enchanting table, anvil, villagers and loot keep working as before.

## Cleansing Altar

Right-click it to see every cursed item you carry or wear. Removing a curse costs 2000 experience points and a Totem of Undying. The other enchantments stay.

![The Cleansing Altar](docs/images/cleansing-altar.png)

## Recipes

| Block | Top row | Middle row | Bottom row |
|---|---|---|---|
| Basic | Book in the middle | Lapis, planks, lapis | 3 planks |
| Advanced | Obsidian, book, obsidian | Diamond, **Basic table**, diamond | Obsidian, empty, obsidian |
| Master | Crying obsidian, diamond block, crying obsidian | Netherite ingot, **Advanced table**, netherite ingot | Crying obsidian, empty, crying obsidian |
| Forbidden | Echo shard, sculk catalyst, echo shard | Netherite ingot, **Master table**, netherite ingot | Echo shard, empty, echo shard |
| Cleansing Altar | Crying obsidian, empty, crying obsidian | Gold block, golden apple, gold block | Crying obsidian, empty, crying obsidian |

## Requirements

Minecraft 26.4.1, NeoForge 26.4.1.7-beta or newer. On a server, the server and every player need the mod.

**This is a beta.** Keep a backup of your world. Prices may still change, and feedback on them is welcome.

## Changing prices and rules

Table settings, refunds and transfer rules are in the mod list under **Config**. Prices, tiers and requirements are data files, so a datapack can change them. [The balancing guide](docs/balancing.md) explains all of them, and how enchantments of other mods get a price.

[Compatibility](docs/compatibility.md) lists the mods it was tested with.

## Building

Install a Java 25 JDK, then run `gradlew build` (`./gradlew build` on Linux and macOS). The JAR is written to `build/libs`.
`gradlew runClient` starts the game with the mod, `gradlew runServer` starts a dedicated server, and `gradlew runGameTestServer` runs the in-game tests.

More for developers: [architecture](docs/architecture.md), [decisions](docs/decisions.md), [progress](docs/progress.md), [changelog](CHANGELOG.md).

## Licence

[MIT](LICENSE)
