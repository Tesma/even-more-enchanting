# Progress

**Current phase:** 8, the interface. Built, waiting for the author to try it.

- [x] Upgrades are shown as a rune circle that can be dragged and zoomed, with lines for owned, within reach and locked
- [x] Stone and rune artwork, square buttons, tablets for XP and bookshelves
- [x] Empty slots show what belongs in them
- [x] Tooltips in the table, in sections: description, level, price, requirements and conflicts
- [x] Every vanilla enchantment and all of ours have a description
- [x] Descriptions on items, with Shift by default
- [x] Screen checked in the real client with screenshots
- [x] Tried in the game by the author

Not tested yet: the mod together with Enchantment Descriptions, real fights between two players with Ricochet, and a separate client receiving the config and data map from a dedicated server.

## Known issues

- **GitHub build never starts:** every run so far stayed queued without getting a runner. On 2026-12-30 GitHub reported problems with Actions, the likely cause. Until it works, `gradlew build` and `gradlew runGameTestServer` must pass locally before merging into `main`. Fix before accepting outside contributions or releasing.
- **Do not use `Player#totalExperience` to check what a player can afford:** spending levels does not lower it. Calculate from the current level and progress instead.
- **NeoForge renamed its config types:** `SERVER` is now `SYNCED` and `COMMON` is now `LOCAL`. The documentation site still uses the old names.

## Verified environment (2026-12-30)

| Component | Version | Source |
|---|---|---|
| Minecraft | 26.4.1 (released 2026-12-17) | Mojang version manifest |
| Java | 25 | Mojang 26.4.1 metadata |
| NeoForge | 26.4.1.7-beta | NeoForge Maven |
| ModDevGradle | 2.0.152 | Official MDK for 26.4.1 |
| Gradle | 9.2.1, through the wrapper | Official MDK for 26.4.1 |
| Names (mappings) | Mojang's official names; the game is no longer obfuscated | 26.1 primer |

NeoForge's documentation site is labelled **26.1**. For 26.2 to 26.4.1 changes, check the [primers](https://github.com/neoforged/.github/tree/main/primers) and the decompiled source in the IDE.

If Gradle reports "No defined toolchain download url", it did not find your Java 25. Add its folder to `~/.gradle/gradle.properties`:
`org.gradle.java.installations.paths=C:/path/to/jdk-25`

## Roadmap

| Phase | Builds | Needs | Done when |
|---|---|---|---|
| 1. Planning | These documents | – | Decisions approved |
| 2. Environment | IDE, MDK project, Git, GitHub, CI build | 1 | Client and dedicated server start with our empty mod |
| 3. Core | Registration, config, data map, ledger component, tests | 2 | JUnit and one game test run in CI |
| 4. Progression | Tiers, costs, prerequisites, upgrade operation | 3 | Upgrading works through a debug command |
| 5. Tables | Table settings, one block/menu, then the other three | 4 | All four tables work with a plain screen |
| 6. Transfer and recovery | Transfer rules, refunds, exploit tests | 4, 5 | Every duplication route has a test |
| 7. New enchantments | Indestructible, Vampirism, Auto Smelter, Ricochet | 3 (tier rules: 4) | Each has game tests |
| 8. Interface | Tree screen, tooltips, localization | 4, 5, 6 | Usable without commands |
| 9. Compatibility | Named mods, profiling | 5–8 | A written list of what was tested |
| 10. Release | JAR, README, publishing | All | Stable NeoForge available for the target version |

Two adjustments to the original brief:
- The upgrade logic gets a debug command in Phase 4, so it can be tested before any block or screen exists.
- New enchantments start with Indestructible, which may need only JSON, and end with Ricochet, which has the most open design.

## Planned for later

- **Curse removal** (requested by the author, 2026-12-30): a dedicated place to remove curses. Expensive, and it needs items as well as experience. Build it after item costs exist (Phase 7). Still to decide: a new block or part of an existing table, which items, and the price. Until then curses stay unremovable (D23).

## Log

- **2026-12-30:** Researched the toolchain, wrote the architecture proposal. No code yet.
- **2026-12-30:** Decisions D1 to D9 accepted. Created the project from the official template. The empty mod loads on client and dedicated server.
- **2026-12-30:** Mod confirmed in the client by the author; code published on GitHub. Phase 3 started with tests and XP conversion.
- **2026-12-30:** Added the ledger, progression data map, config and in-game tests.
- **2026-12-30:** Phase 3 merged. Phase 4: upgrade rules, payment, prerequisites and commands.
- **2026-12-30:** Phase 4 tried by the author and merged. Phase 5: the four enchanting tables.
- **2026-12-30:** Phase 5 tried by the author and merged. Phase 6: recovery, transfer and exploit tests.
- **2026-12-30:** Phase 6 tried by the author and merged. Phase 7: hard conflicts, item costs and four new enchantments.
- **2026-12-30:** Phase 7 tried by the author, trident problem fixed, merged. Phase 8: tree, tooltips and descriptions. The author wanted a real tree instead of an indented list, so the screen was rebuilt as a rune circle.
