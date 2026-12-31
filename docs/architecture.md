# Architecture

Status: **accepted**. See [progress.md](progress.md) for what exists already. Decisions referenced as D1, D2… are in [decisions.md](decisions.md).

## The main idea

Each piece of information about an enchantment lives in the place Minecraft or NeoForge already provides for it.

| Information | Where it lives | Reloads with |
|---|---|---|
| Name, max level, applicable items, incompatibilities, vanilla-style effects | Vanilla enchantment JSON: `data/<ns>/enchantment/*.json` | World restart |
| Our tier, XP cost curve, item costs, prerequisites, hard conflicts, enabled flag | NeoForge **data map** attached to the enchantment registry | `/reload` |
| Table capabilities (max tier, max level, price, conflicts, bookshelves, transfer, recovery) | NeoForge **synced config**, section `tables` (D17) | File save |
| Global rules (recovery %, transfer restriction mode) | NeoForge **synced config** (TOML, decided by the server and sent to clients) | File save |
| When items show descriptions | NeoForge **client config** | File save |
| What was actually paid for the enchantments on an item | **Data component** on the item stack (the ledger) | Saved with the item |
| Description text | Language files: `enchantment.<ns>.<path>.desc` | Resource reload (F3+T) |

Consequences:

- An enchantment from another mod can join the tree through a JSON file, without code from either side.
- An enchantment with no data map entry gets a fallback computed from its own definition, so unknown enchantments still work.
- Changing an enchantment's max level or applicable items is a **datapack** override, not a TOML option. Enchantments are loaded from datapacks, so TOML cannot change them cleanly.

## Packages

One Gradle module for now (D2). `<root>` is `io.github.tesma.evenmoreenchanting` (D9).

```text
<root>
├── core/            No NeoForge imports. Checked by a test.
│   ├── progression/ Data about each enchantment: tier, price, prerequisites
│   ├── upgrade/     "Can this be upgraded, at what price, and if not, why?"
│   ├── tree/        Arranges enchantments as a tree and places them on rings
│   ├── ledger/      What was paid, per enchantment and level; recovery calculation
│   ├── transfer/    Rules for recovery and transfer
│   ├── cleansing/   Price and rules for removing curses
│   ├── table/       The four tables, what a table can do, bookshelf rule
│   └── xp/          Conversion between XP points and XP levels
├── neoforge/        Mod entry point, registration, data maps, commands, applying upgrades
│   ├── config/      Config files
│   ├── effect/      Behaviour of our enchantments (Ricochet, life steal, auto smelting)
│   ├── table/       Table block and menu; calls core, holds no rules
│   ├── cleansing/   The Cleansing Altar: block, menu, removing curses
│   └── client/      Screens, tooltips. Never loaded on a dedicated server
├── compat/          One class per optional integration
└── datagen/         Generates JSON: enchantments, tags, recipes, lang
```

Tests: `src/test` holds unit tests, which run on every build. `src/gametest` holds tests that need a running game (`gradlew runGameTestServer`); it is never packed into the JAR.

Dependencies point one way: `neoforge` → `core`. `core` depends on none of them.

`core` **may** use vanilla classes such as `Holder<Enchantment>`, because they are the same on Fabric. It may not use `net.neoforged.*`. Pure arithmetic (costs, ledger, XP) should avoid vanilla classes too, so it can be unit tested without starting the game.

## How an upgrade works

```mermaid
sequenceDiagram
    participant C as Client screen
    participant S as Server menu
    participant P as core/progression
    participant I as Item stack
    C->>S: "Upgrade Sharpness" (vanilla menu button click, enchantment number only)
    S->>P: item, table tier, player XP, inventory
    P-->>S: allowed + cost, or a reason for refusal
    S->>I: set enchantment level, append to ledger
    S->>S: take XP and items
    S-->>C: normal menu sync
```

The client never sends a cost or a level. It sends an intention, and the server recalculates everything.

## Adding things later

- **An enchantment using existing effects:** enchantment JSON + data map entry + `.desc` line. No Java.
- **An enchantment with new behaviour:** the same, plus one effect component and its listener in `neoforge/effect/`.
- **A fifth table:** one line in `TableTier`, plus recipe, loot table, model, textures and name. Block, item, menu and config section follow automatically.

## Hard problems

1. **XP is not linear.** Going from level 29 to 30 takes far more points than from 1 to 2. All costs and refunds are stored in **points**; levels are display only.
2. **Duplicated XP.** Every route that removes enchantments must also settle the ledger. The grindstone is the clearest case: its result is a copy of the item, so our ledger **does** stay on it. Remove Sharpness there, add it back with a cheap book, and the old payment would count again. `GrindstoneLedgerCleanup` therefore clears it from the result. Grindstone, anvil, smithing and crafting repair each have a game test. An anvil keeps the payments of the left item only.
3. **Items changed outside our mod.** Commands and other mods can change enchantments without touching the ledger. Rule: recover only what is recorded **and** still present on the item.
4. **Definitions that disappear.** A mod may be removed or a tier renamed while items still refer to it. Unknown entries must be ignored and logged, never crash.
5. **Two sources of truth in multiplayer.** The client needs costs for display; the server decides. The data map is synced, and the server always recalculates.
6. **Conflict bypass (table tier 4).** An item may hold incompatible enchantments, but anvils and other mods may still refuse to work with it.
7. **Auto Smelter.** It runs last on the finished drops, so Fortune and other mods' loot changes come first. A mod that adds drops outside this event is not smelted.
8. **Ricochet loops.** Returned projectiles are marked with an entity tag, and returned melee damage counts as thorns damage. Neither is returned again.

## Extension points checked in the NeoForge 26.4.x source

| Need | API | Note |
|---|---|---|
| Vampirism | `LivingDamageEvent.Post#getHealthDamage()` | After armour, but it **includes overkill**. The health before the hit is noted in `LivingDamageEvent.Pre` to limit it |
| Ricochet | `LivingShieldBlockEvent` | Gives blocked damage and source; also fires when the player is *not* blocking, so check `getBlocked()` |
| Auto Smelter | `BlockDropsEvent` | Sees the final drops and can change the experience, which a loot modifier cannot |
| Indestructible | Vanilla effect `minecraft:item_damage` with `minecraft:set` | No Java needed |
| Blade Knowledge | Vanilla effect `minecraft:mob_experience` | No Java needed |
| Handling, Dolphinism, Wings | Vanilla effect `minecraft:attributes` with `minecraft:attack_speed`, `neoforge:swim_speed`, `neoforge:creative_flight` | No Java needed |
| Aqua Infinity | `LivingBreatheEvent` | |
| Night Vision | `PlayerTickEvent.Post`, `LivingEquipmentChangeEvent` | Renewed regularly instead of endless, so removing the mod leaves nothing behind |
| Ledger on grindstone | `GrindstoneEvent.OnPlaceItem` / `OnTakeItem` | |
| Bookshelf power | `getEnchantPowerBonus` on the block | Respects modded bookshelves |
| Tool categories | `Tags.Items` tool tags and `ItemAbility` | No checks against Java classes |

Everything in this table is in use and covered by tests, except that tool categories use only the item tags, not `ItemAbility`.
