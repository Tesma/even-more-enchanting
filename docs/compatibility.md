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

None tested yet.
