# Ironman Helper — RuneLite Plugin

**Developed by CK8**

A step-by-step progression guide for **Old School RuneScape** Ironman accounts inside **RuneLite**, guiding your account seamlessly from **Tutorial Island** all the way through **Song of the Elves, Corrupted Gauntlet, God Wars Dungeon, Quest Point Cape, and Raids (ToA, CoX & ToB)**.

- **Support & Bug Reports (Discord):** https://discord.gg/Y7AAmYTDJY
- **Repository:** https://github.com/ezequielmdev/ironman-helper

> **Safety & Compliance Notice:** This plugin is **100% informational and guidance-only**. It performs zero automated in-game actions, clicks, movement, combat, packet manipulation, reflection into external plugins, or credential handling.

---

## Key Features

- **Complete 19-Chapter / 282-Step Progression Guide**:
  - Covers Early Game, Combat Quests, Mid-Game Prep (*Graceful*, *Fighter torso*, *Dragon defender*, *Iban's Staff*, *Barrows Gloves*), *Morytania Hard*, *Kingdom of Miscellania*, *Void Knight*, *Royal Titans*, *Slayer Helmet (i)*, *83 Construction POH*, *Song of the Elves*, *Corrupted Gauntlet (Bowfa)*, *Slayer Bosses & Demonbane*, *Vorkath, Zulrah, God Wars Dungeon (including ACB) & Quest Point Cape*, and *Raids Entry (ToA, CoX, ToB)*.
  - Packaged in a versioned, JAR-safe JSON dataset (`src/main/resources/guide/mootrius_guide.json`).
- **Multilingual UI (`EN` / `ES` / `PT-BR`)**:
  - Instant header flag selector (`US`, `ES`, `BR`) translates instructions, chapter titles, and UI labels while keeping all OSRS game terms (items, quests, skills, NPCs, locations) in official English.
- **Quest Helper Integration (`QuestIntegrationService`)**:
  - Maps all **112 Quests** and **34 Achievement Diaries** (146 total steps) for 1-click handoff.
  - Emits the official `Zoinkwiz/quest-helper` **PR #2756** (`PluginMessage("questhelper", "start", ...)`) and listens for **PR #2846** (`selected`), with automatic **Assisted Handoff Mode** (copies exact helper name to clipboard, posts colored in-game chat guidance, suspends Ironman overlays, auto-detects completion via official RuneLite `Quest` / `Varbits` APIs, restores overlays & panel, and advances).
  - See [docs/QUEST_HELPER_PR_2756_REPORT.md](docs/QUEST_HELPER_PR_2756_REPORT.md) for the technical report.
- **Quest-Helper-Style Native Sidebar & In-Game HUD**:
  - **Guide**, **Prep**, **Sync**, and **About** tabs + quick header icon buttons for **Configure** and **Discord Support**.
  - Clicking any chapter immediately synchronizes both the side-panel Active Step Card and the movable in-game HUD overlay (`Alt+Drag`), with clickable Prev / Complete / Skip / Next / Quest Helper controls.
  - Color-coded live status: **green** for completed/owned/banked items, skills, quests, and diaries; **red** for missing/unmet requirements, with automatic completion locking on verifiable goals.
- **Smart Suspendable Overlays**:
  - World highlights (destination tile, NPCs, objects/stalls/doors), minimap destination marker & directional arrow, World Map marker, and compact in-game HUD — customizable in color/alpha and automatically paused during Quest Helper handoff.
- **Existing Account Sync & Per-Character Profiles**:
  - Analyzes real skill levels, completed quests, diaries, and items to jump existing accounts to the right checkpoint without falsely marking unverified manual steps.
  - Saves isolated local profiles per character under `~/.runelite/mootrius-ironman-helper/profiles/` with atomic writes, `.bak` corruption recovery, JSON export/import, and confirmation-gated reset.

---

## Requirements

- **Java**: JDK 11+ (compiles to `--release 11` bytecode for RuneLite & Plugin Hub compatibility).
- **Gradle**: Included via Gradle Wrapper (`gradlew.bat` / `gradlew`, Gradle 8.14.2).
- **RuneLite API**: `net.runelite:client:latest.release` (verified against `1.13.10`).

---

## Building & Testing

```powershell
# Compile and run all 25 automated unit & integration tests
.\gradlew.bat test

# Build standard plugin JAR (Plugin Hub compatible)
.\gradlew.bat jar

# Launch RuneLite in Developer Mode
.\gradlew.bat run
```

---

## Multi-Account Developer Launchers (`CK8` & `Iron GyomeiH`)

Per official RuneLite developer guidelines, local builds run in RuneLite Developer Mode and authenticate manually through RuneLite's official **Jagex Auth** sidebar panel:

- `.\gradlew.bat runCk8` (or [`scripts/launch-ck8.bat`](scripts/launch-ck8.bat))
- `.\gradlew.bat runIronGyomeiH` (or [`scripts/launch-iron-gyomeih.bat`](scripts/launch-iron-gyomeih.bat))
- [`scripts/launch-both-accounts.bat`](scripts/launch-both-accounts.bat) to launch both windows simultaneously.

See [docs/TESTING_AND_MULTI_ACCOUNT_GUIDE.md](docs/TESTING_AND_MULTI_ACCOUNT_GUIDE.md) and [docs/TECHNICAL_ARCHITECTURE.md](docs/TECHNICAL_ARCHITECTURE.md) for full documentation.

---

## Attribution & License

- **Plugin Code**: Developed by **CK8**, licensed under the **BSD 2-Clause License** (see [LICENSE](LICENSE)).
- **Guide Foundation**: Early/mid-game routing adapted from the community **Mootrius Ironman Guide** (Old School RuneScape Wiki, revision `15433886`), used under **CC BY-NC-SA 3.0**, expanded with additional Ironman gear, PvM, Quest Cape, and Raids progression chapters.
