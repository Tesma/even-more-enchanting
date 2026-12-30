# Balancing

## Enchantment prices, tiers and prerequisites

File: [`progression.json`](../src/main/resources/data/evenmoreenchanting/data_maps/enchantment/progression.json). It lists every vanilla enchantment except curses.

```json
"minecraft:fortune": {
  "tier": 2,
  "cost": { "base": 200, "per_level_above_first": 200 },
  "requires": [{ "enchantment": "minecraft:efficiency", "level": 3 }]
}
```

| Setting | Meaning |
|---|---|
| `tier` | Which table is needed: 1 Basic, 2 Advanced, 3 Master, 4 Forbidden |
| `base` | XP points for level I |
| `per_level_above_first` | How much more each further level costs than the one before. Optional, default 0 |
| `requires` | What the item must have first. Optional |
| `enabled` | `false` takes it out of all tables. Optional, default `true` |

In the example, level I costs 200 points, II costs 400 and III costs 600.

Prices are in **points**, because levels are worth different amounts. Total points at a level: 5 = 55, 10 = 160, 15 = 315, 20 = 550, 25 = 910, 30 = 1395, 40 = 2920, 50 = 5345.

Restart the game to see a change. A datapack with the same path can override single enchantments and applies with `/reload`.

After changing prices, run:

```powershell
.\gradlew.bat runGameTestServer
```

The test `shipped_prices_beat_grindstone` fails if a price is so low that players could earn XP with a grindstone. `shipped_prerequisites_can_be_met` fails if a prerequisite is impossible.

## Tables, recovery and transfer

These are settings, so they change without touching code. In development the file is `run/config/evenmoreenchanting-synced.toml`; on a server it is in the `config` folder.

| Section | Settings |
|---|---|
| (top) | Price of enchantments from mods that have no entry above |
| `tables` | Bookshelves for the highest level, and per table: tiers, levels, price in percent, conflicts, transfer, recovery |
| `transfer_and_recovery` | XP returned (50%), transfer price (25%), refund for levels that were not bought (0), same kind of item only (true) |

An existing config file keeps its values when the defaults in the code change. Delete the file to get the new defaults.

## Recipes

One file per table in [`recipe/`](../src/main/resources/data/evenmoreenchanting/recipe/).
