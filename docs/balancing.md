# Balancing

## Enchantment prices, tiers and prerequisites

File: [`progression.json`](../src/main/resources/data/evenmoreenchanting/data_maps/enchantment/progression.json). It lists our own enchantments and every vanilla one. Curses are only listed for their icon.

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
| `icon` | The item that stands for it in the tree, for example `minecraft:diamond`. Optional; without it, a rune is shown |
| `items` | Items used up by **every** level, for example `[{ "item": "minecraft:nether_star", "count": 1 }]`. `count` is optional, default 1 |
| `hard_conflicts` | Enchantments that can never share the item, not even at the Forbidden table, for example `["minecraft:fortune"]`. Listing the pair on one side is enough |
| `enabled` | `false` takes it out of all tables. Optional, default `true` |

In the example, level I costs 200 points, II costs 400 and III costs 600.

Prices are in **points**, because levels are worth different amounts. Total points at a level: 5 = 55, 10 = 160, 15 = 315, 20 = 550, 25 = 910, 30 = 1395, 40 = 2920, 50 = 5345.

Restart the game to see a change. A datapack with the same path can override single enchantments and applies with `/reload`.

After changing prices, run:

```powershell
.\gradlew.bat runGameTestServer
```

The test `shipped_prices_beat_grindstone` fails if a price is so low that players could earn XP with a grindstone. `shipped_prerequisites_can_be_met` fails if a prerequisite is impossible.

Prerequisites also decide the tree in the table: an enchantment is one ring further out than the one it requires.

## Names and descriptions

File: [`en_us.json`](../src/main/resources/assets/evenmoreenchanting/lang/en_us.json). The text that explains an enchantment is `enchantment.<namespace>.<name>.desc`, for example `enchantment.minecraft.fortune.desc`.
When items show it is a setting of each player: `item_descriptions` in `config/evenmoreenchanting-client.toml` (`ALWAYS`, `WHILE_HOLDING_SHIFT` or `NEVER`).

## Strength of our own enchantments

Files: [`enchantment/`](../src/main/resources/data/evenmoreenchanting/enchantment/). Restart the world to see a change.

| Enchantment | Value |
|---|---|
| Vampirism | `life_steal`: `base` for level I and `per_level_above_first`. 0.05 means 5% of the damage |
| Ricochet | `returned_melee_damage`, 0.25 means 25%; `returns_projectiles` |
| Blade Knowledge | `factor`: 1.25 means 25% more experience at level I, plus 0.25 per further level |
| Handling | `amount`: 0.15 means 15% more attack speed per level |
| Dolphinism | `amount`: 0.4 means 40% more swim speed per level |
| Night Vision | `worn_effect`: the effect the wearer gets, for example `minecraft:night_vision` |
| All | `max_level`, and `supported_items` for which items accept it |

## Removing curses

File: [`curse_removal.json`](../src/main/resources/data/evenmoreenchanting/data_maps/enchantment/curse_removal.json). Each entry has `cost` in XP and `items`, as above. `#minecraft:curse` is the price for every curse without its own entry, such as those from other mods, and has to stay first.

## Tables, recovery and transfer

These are settings, so they change without touching code. In the game they are in the mod list under **Config**. In development the file is `run/config/evenmoreenchanting-synced.toml`; on a server it is in the `config` folder.

| Section | Settings |
|---|---|
| (top) | Price of enchantments from mods that have no entry above |
| `tables` | Bookshelves for the highest level, and per table: tiers, levels, price in percent, conflicts, hard conflicts (`ignores_hard_conflicts`), transfer, recovery |
| `transfer_and_recovery` | XP returned (50%), transfer price (25%), item for a transfer (none), refund for levels that were not bought (0), same kind of item only (true) |

An existing config file keeps its values when the defaults in the code change. Delete the file to get the new defaults.

## Recipes

One file per table in [`recipe/`](../src/main/resources/data/evenmoreenchanting/recipe/).
