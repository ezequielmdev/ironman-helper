# Mootrius Ironman Helper — RuneLite Plugin

An interactive, Quest-Helper-style progression assistant for **Old School RuneScape** inside **RuneLite**, built directly on the complete [**Mootrius Ironman Guide**](https://oldschool.runescape.wiki/w/Guide:Mootrius_Ironman_Guide) (15 chapters, 249 structured steps, from Tutorial Island through *Song of the Elves*).

> **Safety & Compliance Notice**: This plugin is **100% informational and guidance-only**. It performs zero automated in-game actions, clicks, movement, combat, packet manipulation, reflection into external plugins, or credential handling. It has not yet been submitted to or approved by the official RuneLite Plugin Hub.

---

## Key Features

- **Complete Mootrius Ironman Guide in RuneLite**: All 15 chapters and 249 interactive steps packaged in a versioned, JAR-safe JSON dataset (`src/main/resources/guide/mootrius_guide.json`), preserving exact guide order, strategy, tips, coordinates, NPCs, objects, items, skill targets, quests, and wiki anchor links.
- **Quest Helper Integration (`QuestIntegrationService`)**:
  - Implements the exact **`Zoinkwiz/quest-helper` PR #2756** (`PluginMessage("questhelper", "start", ...)`) and **PR #2846** (`PluginMessage("questhelper", "selected", ...)`) protocol over RuneLite's official `EventBus`.
  - Automatically detects at runtime whether the installed Quest Helper build accepts PR #2756, and seamlessly operates in **Assisted Handoff Mode** on the current official Plugin Hub Quest Helper release (`b7cd9948`).
  - Saves exact guide checkpoint, suspends Ironman overlays during quests to prevent visual conflicts, detects completion via official RuneLite `Quest.getState(client)` and Achievement Diary `Varbits`, restores overlays & sidebar panel, and advances automatically to the next step.
  - See [docs/QUEST_HELPER_PR_2756_REPORT.md](docs/QUEST_HELPER_PR_2756_REPORT.md) for the full technical analysis.
- **Quest-Helper-Style Native Sidebar UI**:
  - Account badge, Quest Helper integration status pill, compact mode toggle, overall & chapter progress bars.
  - Current step card with color-coded met/unmet skill & quest requirements, available/bank/missing items, interactive sub-objective checklists, next-step preview, and Wiki link.
  - **Chapters & Search** tab, **Preparation** lookahead tab (configurable 1–25 steps), and **Sync & Profiles** tab.
- **Smart Suspendable Overlays**:
  - World highlights (destination tile polygon, relevant NPCs, objects/stalls/doors), minimap destination marker & directional edge arrow, World Map marker, and compact in-game HUD — all customizable in color/alpha and automatically paused during Quest Helper handoff.
- **Intelligent Progress Detection & Existing Account Sync**:
  - Auto-detects completed quests (104 mapped RuneLite `Quest` enums), completed Achievement Diaries (all 34 Easy/Medium/Hard diaries via official `Varbits`, including Karamja's threshold `2`), real skill levels (including `SAILING`), live inventory/equipment, and explicitly fresh-only bank snapshots.
  - Existing-account sync analyzes verifiable progress and suggests a safe resume point without falsely checking off unverified historical steps.
- **Per-Character Persistence & Dual-Account Launchers (`CK8` + `Iron GyomeiH`)**:
  - Isolated local JSON profiles under `~/.runelite/mootrius-ironman-helper/profiles/` with atomic writes, rolling `.bak` corruption recovery, JSON export/import, schema/guide migration, and confirmation-gated reset.
  - Supports running **CK8** and **Iron GyomeiH** (and any other character) independently or simultaneously in separate RuneLite Developer Mode windows with zero credential storage.

---

## Requirements

- **Java**: JDK 11+ (tested with OpenJDK 24.0.1 compiling to `--release 11` bytecode for RuneLite & Plugin Hub compatibility).
- **Gradle**: Included via Gradle Wrapper (`gradlew.bat` / `gradlew`, Gradle 8.14.2).
- **RuneLite API**: `net.runelite:client:latest.release` (verified against `1.13.10`).

---

## Building & Testing

```powershell
# Compile and run all automated unit & integration tests
.\gradlew.bat test

# Build standard plugin JAR (Plugin Hub compatible)
.\gradlew.bat jar

# Build standalone runnable shadow JAR
.\gradlew.bat shadowJar
```

---

## Running with Multiple Accounts (`CK8` & `Iron GyomeiH`)

Per official RuneLite developer guidelines (`Using-Jagex-Accounts`), external plugins in development are launched in RuneLite Developer Mode and authenticated manually by the account owner via RuneLite's official **Jagex Auth** sidebar panel — never by modifying the Jagex Launcher or storing credentials.

### Option 1: Convenience Batch Launchers (`scripts/`)
- **Launch for CK8**: Double-click [`scripts/launch-ck8.bat`](scripts/launch-ck8.bat) (or run `.\gradlew.bat runCk8`).
- **Launch for Iron GyomeiH**: Double-click [`scripts/launch-iron-gyomeih.bat`](scripts/launch-iron-gyomeih.bat) (or run `.\gradlew.bat runIronGyomeiH`).
- **Launch BOTH simultaneously**: Double-click [`scripts/launch-both-accounts.bat`](scripts/launch-both-accounts.bat).

### Option 2: Generic Developer Launch
```powershell
.\gradlew.bat run
```
In each RuneLite window:
1. Open the official **Jagex Auth** panel on the RuneLite sidebar and sign in manually.
2. Select **CK8** in one window and/or **Iron GyomeiH** in the other.
3. Each account automatically loads and saves its own isolated progress file based on RuneLite's official `RSProfileKey` / character name.
4. Click **Sync -> Analyze Logged-In Account** to jump straight to each character's real progression point.

See [docs/TESTING_AND_MULTI_ACCOUNT_GUIDE.md](docs/TESTING_AND_MULTI_ACCOUNT_GUIDE.md) for the full test checklist and Jagex Launcher compatibility details.

---

## Plugin Hub Submission Readiness

- `runelite-plugin.properties` configured with `build=standard` (zero external third-party dependencies beyond `net.runelite:client` transitive deps).
- 48×48 `icon.png` included at repository root.
- All plugin resources loaded exclusively via `Class.getResourceAsStream(...)` (JAR-safe).
- Zero invasive reflection, zero automation, zero credential storage, zero Jagex rule violations.
- Technical architecture documented in [docs/TECHNICAL_ARCHITECTURE.md](docs/TECHNICAL_ARCHITECTURE.md).

---

## Attribution & License

- **Plugin Code**: Licensed under the BSD 2-Clause License.
- **Guide Data**: Adapted from [**Guide:Mootrius Ironman Guide**](https://oldschool.runescape.wiki/w/Guide:Mootrius_Ironman_Guide) (Wiki revision `15433886`), originally created by **Mootrius** and contributors on the Old School RuneScape Wiki, used under the **CC BY-NC-SA 3.0** license.
