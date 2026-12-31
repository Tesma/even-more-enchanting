# Compatibility

Only what was really tried is listed here. Anything else is untested, which does not mean that it fails.

Tested with Minecraft 26.4.1 and NeoForge 26.4.1.7-beta.

## Dedicated server with a separate client

Tested on 2026-12-30 with both on one computer. The server had other prices than the client, and a datapack with an enchantment that the client did not have.

| Checked | Result |
|---|---|
| Prices and table settings | The client shows and pays those of the server |
| Changed progression data and new enchantments from a server datapack | Shown with the right price, no files needed on the client |
| Buying in the table | Item, XP and recorded payment are the same on both sides |
| Invalid or forbidden enchantments sent by the client | Refused, nothing changed |
| Wings with `allow-flight=false` | Flies without being kicked, and stops when taken off |
| Night Vision | Starts and ends with the helmet |
| Cleansing Altar | Removes a curse from worn armour and takes the price once |

Not tested: several people at once, and a slow connection.

## Performance

Measured on 2026-12-30 on a development computer with 6 threads. One tick is 50,000 microseconds.

| What | Time |
|---|---|
| Check for worn effects | 0.14 microseconds per player and tick |
| Check for breathing, per mob outside water | 0.08 microseconds per tick |
| Working out all offers for an item | 11 to 20 microseconds, in every frame while the table is open |

None of this needs optimizing.

## Other mods

Tested on 2026-12-30 in single player, all installed at the same time. No problem found, and nothing had to be changed.

| Mod | Version | What was checked |
|---|---|---|
| Enchantment Descriptions (with Prickle 26.4.1.1) | 26.4.1.1 | Each description appears once on items, because ours turn off |
| JEI (with MezzConfig 0.7.6) | 32.5.0.18 | Its item list stays beside our table screen |
| Sodium | 0.9.4 | Our tables and their screen are drawn correctly |
| Mouse Tweaks | 2.32 | Scrolling moves items in and out of both slots, and unsuitable items are refused |
| Curios | 18.0.0-beta.2 | Buying in the table, Wings and Night Vision work |
| Easy Magic (with Puzzles Lib 26.4.6) | 26.4.1 | The vanilla enchanting table and ours both open and work |
| Easy Anvils (with Puzzles Lib 26.4.6) | 26.4.1 | An anvil combines our enchantments |
| Jade | 26.4.3 | Loads and shows its overlay. Not checked while looking at our tables |

The in-game tests also pass with all of them except Curios. With Curios, 7 tests stop because it sends data to the simulated players of the tests, who have no real connection. The same features work with a real player.

With Enchantment Descriptions installed, vanilla enchantments still show our wording, because both mods use the same names for these texts.

Checked again with the finished file of 0.1.0-beta: buying, moving an enchantment and the Cleansing Altar work with all of them installed.

Not tested: these mods on a dedicated server, and long play sessions.

Without a version for Minecraft 26.4 on that day: EMI, Farmer's Delight, Apothic Enchanting, Supplementaries, Tetra, Simply Swords.
