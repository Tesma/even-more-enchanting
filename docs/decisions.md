# Decisions

D1 to D9 were accepted on 2026-12-30. An accepted decision is changed by adding a new entry, not by quietly editing the old one.

## Technical

### D1. Target Minecraft 26.4.1 with NeoForge 26.4.1.x-beta: Accepted
26.4.1 is the hotfix for 26.4 and the version NeoForge currently builds against. Every 26.4 NeoForge build so far is a beta, so its API may still change.
*Alternative:* 26.3, which has non-beta builds. Safer today, but means porting later.
*Rule:* pin one exact NeoForge version, update it on purpose, and do not publish a stable release on a beta loader.

### D2. One Gradle module now, split when Fabric work starts: Accepted
`core` stays free of NeoForge imports, enforced by a test.
*Alternatives:* common/neoforge/fabric modules from day one (more build complexity while learning); Architectury (adds a runtime dependency for every player).
*Why it is safe to wait:* Minecraft now ships with Mojang's official names, so vanilla code reads the same on both loaders. Splitting is mostly moving folders.

### D3. Progression data in a NeoForge data map: Accepted
Reloadable, synced, accepts tags, and attaches to other mods' enchantments.
*Cost:* data maps are NeoForge-only. The data format lives in `core`; only the loading lives in `neoforge`, so Fabric would need its own loader for the same data.

### D4. Descriptions use `enchantment.<ns>.<path>.desc`: Accepted
This is the key format used by the Enchantment Descriptions mod, so mods that already support it work with ours. Our tooltip turns itself off if that mod is installed, to avoid showing text twice.
*Caution:* the `description` field in enchantment JSON is actually the enchantment's **name**.

### D5. The ledger stores points actually paid, per enchantment and level: Accepted
Changing costs or table multipliers later never changes what an existing item can refund.
Transfer moves the entries. Enchantments with no entry (loot, villagers, other mods) refund 0 by default, with a config option for a flat value.

## Gameplay and naming

### D6. Does progress belong to the item or the player?: Accepted: the item
The recovery and transfer features describe XP invested in a tool, so the tree is a view of that item. No separate player unlocks at first.
*Alternative:* players permanently unlock enchantments, then apply them. A different game, with extra per-player data.

### D7. What happens to the vanilla enchanting table, books, villagers and anvil?: Accepted: leave them working
Best for modpack compatibility, but players can skip our progression. A config option could disable the vanilla table later.

### D8. How far does Indestructible go?: Accepted: durability only
The item never loses durability, but can still burn in lava or fall into the void. Offered only on items that have durability.

### D9. Names and licence: Accepted
Mod id `evenmoreenchanting`, base package `io.github.tesma.evenmoreenchanting`, licence MIT. Mod id and package are painful to change after release.

### D10. What does Ricochet reflect?: Accepted by the author
Every successful block works, without a chance or timing. Arrows and other projectiles that survive the hit fly back at the shooter. Blocked melee hits return 25% of the blocked damage.
Something that was returned once is never returned again, so two shields cannot pass it back and forth forever. Projectiles that break on impact, such as fireballs, cannot be returned.
A returned projectile belongs to the blocker, who gets the credit for a kill. It stays uncollectable if it was before, so a shield cannot collect tridents from Drowned. A trident thrown by a player can then be collected by the blocker, not by its thrower.

### D11. Prices of enchantments nobody configured: Provisional
Level 1 costs 50 points times the enchantment's anvil cost (1, 2, 4 or 8 in vanilla), and each level costs that much more than the last. Sharpness V costs 750 points in total, about level 23 from zero. Treasure enchantments are tier 2, curses are not for sale.
The 50 is a config option. Balance is reviewed once tables are playable in Phase 5.

### D12. Paying for a level again replaces the old payment: Accepted
If an item loses a level and it is bought again, only the newest payment can be refunded. It may refund too little in rare cases, but never too much.

### D13. Starting prerequisites: Provisional
Mending needs Unbreaking III. Fortune and Silk Touch need Efficiency III. Flame and Punch need Power I, Infinity needs Power III. Multishot and Piercing need Quick Charge I. Channeling needs Loyalty I.
They are in `data_maps/enchantment/progression.json`. A prerequisite that does not fit the item, or belongs to a removed mod, is skipped so it can never block an enchantment for good.

### D14. Creative mode upgrades are free and refund nothing: Accepted
Otherwise creative mode could produce items that turn into experience in survival.

### D15. Enchanted books cannot be upgraded directly: Provisional
Books accept every enchantment, so they would bypass each enchantment's list of items.

### D16. Paying experience does not fire NeoForge's experience events: Accepted
Those events let other mods cancel or change the amount, which could make an upgrade free. The exact price is always taken.

### D17. Table settings are in the config, not in datapacks: Accepted, changes the original plan
The architecture first planned a datapack registry named `table_tier`. The four tables are fixed blocks, so a registry would add complexity without allowing new tables. A config file is easier for server owners and applies without restarting the world.
The cost: a datapack cannot change the tables. This can be revisited if modpack authors ask for it.

### D18. The four tables: Accepted by the author, balance provisional
Each table is crafted from the one before it. Defaults: Basic sells tier 1 at level I for 150% of the price. Advanced sells tiers 1-2 at 100%. Master sells tiers 1-3 at 85%. Forbidden sells tiers 1-4 at 70% and ignores conflicts.

### D19. Bookshelves: Accepted by the author
Level I needs none and the highest level needs 15. Levels in between need a proportional share, rounded up.

### D20. Recovery returns 50%, transfer costs 25%: Accepted by the author
Both are percentages of what was actually paid for that enchantment. The transfer fee is not recorded, so it is never refunded. The original item is kept.

### D21. Levels that were not bought: Provisional
Enchantments from loot, villagers or books refund nothing (D5). Moving them costs 25% of the normal price, because 25% of nothing would make it free.

### D22. Enchantments move between the same kind of item only: Accepted (original brief)
Sword to sword, helmet to helmet. Kinds come from item tags, so tools from other mods count. The config can allow any item that accepts the enchantment.

### D23. Limits that protect the tree: Provisional
An enchantment cannot be recovered while another one on the item requires it. Otherwise players could buy Unbreaking to unlock Mending and then sell it back. Transferring it away is allowed, because that costs experience instead of returning it.
Tables cannot remove or move curses. The enchantment tag `evenmoreenchanting:not_removable` controls this. Only the Cleansing Altar removes them (D30).

### D24. Hard conflicts: Accepted by the author
A normal conflict comes from the enchantment itself and the Forbidden table ignores it. A hard conflict is our own rule and applies at every table. Silk Touch has one with Fortune and with Auto Smelter; Fortune and Auto Smelter work together.
They are in the `hard_conflicts` list next to the prices. Listing a pair on one side is enough. The setting `ignores_hard_conflicts`, off for every table, lets a table combine them anyway.
This only concerns our tables. Commands and other mods can still put both on an item.

### D25. Items as part of a price: Accepted by the author
Any enchantment can cost items as well as experience, charged for every level. Indestructible costs 1 Nether Star. Items must be in the player's inventory, are not affected by the table's price percentage, and are never recorded, so recovery cannot return them.
A transfer can cost an item too, but by default it does not.

### D26. The four new enchantments: Accepted by the author, balance provisional
Ricochet (tier 1, 300 XP), Vampirism I-III (tier 3, 600/1200/1800 XP, heals 5/10/15%), Auto Smelter (tier 3, 1200 XP) and Indestructible (tier 4, 3000 XP and 1 Nether Star).
- Vampirism heals from health the target really lost, so killing a weak mob with a strong weapon heals little.
- Auto Smelter works after Fortune and uses the furnace recipes of the world, including those from other mods. It also gives the furnace's experience.
- Indestructible conflicts with Unbreaking and Mending, which would do nothing on such an item.
- They only come from our tables: not from the vanilla enchanting table, villagers or loot.

### D27. The tree is a rune circle that can be dragged: Provisional
Replaces the indented list, at the author's request (2026-12-30). The item is in the middle, and what an enchantment requires is one ring further in. Dragging moves the view, the scroll wheel zooms, and with the keyboard the arrows select and Enter confirms.
- **Lines and frames:** green is at its maximum level, gold has some levels, flowing blue is within reach (also when only XP or items are missing), broken red needs something first (an enchantment, a better table or bookshelves), broken grey is ruled out by another enchantment. Grey wins over red, because no upgrade can fix it. A glow means it can be bought now, in the colour of its tier.
- **Tier colours** are the same everywhere, including the table's own glow: 1 iron grey, 2 gold, 3 diamond blue, 4 purple. They are set in `TierText`.
- **The second slot** only accepts an item while the first one is filled. An item left there can always be taken out.
- **Tooltips** have sections with an empty line between them: level, cost, items, requirements, problem, conflicts. Cost and items are shown even if the player cannot pay, so they know what to collect.
- The lines come from `requires` in the progression data, so datapacks change the tree too. An enchantment that requires several others hangs from the first of them; its tooltip lists all.
- Icons are normal items, set by `icon` in the progression data. Without one, a rune is shown, so enchantments of other mods work without extra files.
- Positions are calculated by `core/tree`, without any client code. A test checks for every item in the game that nothing overlaps.
- Removing and transferring use the same circle with only the enchantments the item has.

### D28. Descriptions on items need Shift: Provisional
The tables always explain enchantments. On items, holding Shift shows the descriptions, because long tooltips get in the way. Each player can choose always, with Shift, or never in the client config.
If the mod Enchantment Descriptions (`enchdesc`) is installed, our text on items turns itself off (D4). Tested with version 26.4.1.1.

### D29. Six more enchantments: Accepted by the author, balance provisional
| Enchantment | Items | Levels | Tier | XP | Also needs |
|---|---|---|---|---|---|
| Blade Knowledge | Swords | 3 | 3 | 500/1000/1500 | |
| Handling | Swords, axes | 2 | 2 | 300/600 | |
| Night Vision | Helmets | 1 | 3 | 800 | |
| Aqua Infinity | Helmets | 1 | 4 | 2000 | Respiration III, Aqua Affinity |
| Wings | Chestplates | 1 | 4 | 4000 | 1 Elytra, used up |
| Dolphinism | Boots | 2 | 3 | 400/800 | |

- **How the request was read, accepted by the author:** Handling shortens the wait between attacks ("reduces the attack speed" would otherwise be a drawback). The Elytra for Wings is a price, like the Nether Star. Respiration is needed at level III.
- Night Vision renews a hidden effect, so it survives milk, does not flicker, and disappears with the helmet. Potions are left alone.
- Wings also prevent fall damage while worn, as NeoForge's flight attribute does.
- Wings and Dolphinism use attributes of NeoForge in their files. A Fabric version would need a replacement.

### D30. The Cleansing Altar removes curses: Accepted by the author, balance provisional
A block of its own. Each curse costs 2000 XP and 1 Totem of Undying, and nothing is refunded. Crafted from 4 Crying Obsidian, 2 Blocks of Gold and 1 Golden Apple.
- **No item slot:** armour with Curse of Binding cannot be taken off, so it could never be put into one. The altar works on everything the player carries and wears.
- Removing takes two clicks, as in the tables. Other enchantments and their recorded payments stay.
- Enchanted books cannot be cleansed, and curses can still not be bought or moved.
- Prices are in the data map `curse_removal`. The entry for the tag `#minecraft:curse` is the price of curses from other mods.
- Curses are red in every rune circle. They used to be green like any enchantment at its maximum level.

### D31. The first release is 0.1.0-beta: Accepted
NeoForge for 26.4.1 is itself a beta, and D1 rules out a stable release on it. Prices have not been tried in a long game either.
- The file name says which loader and Minecraft version it is for: `evenmoreenchanting-neoforge-26.4.1-0.1.0-beta.jar`.
- The author uploads it. Text for the download page: [download-page.md](download-page.md).
