<p>
  <img src="docs/images/logo.png" alt="Ironman Helper Logo" width="72" align="left" style="margin-right: 14px;" />
</p>

# RuneLite Ironman Helper plugin

This plugin is designed to guide your **Old School RuneScape** Ironman account step by step — from **Tutorial Island** all the way through **Mage Training Arena (Master wand & Infinity boots), Song of the Elves, Corrupted Gauntlet, God Wars Dungeon, Araxxor (Rancour & Noxious halberd), Alchemical Hydra (DHL), Yama (Oathplate), Fortis Colosseum (Quiver), The Inferno (Infernal cape), Phantom Muspah (Venator bow), DT2 Bosses (Rings & Soulreaper axe), Nex (Torva & ZCB), and Raids (ToA, CoX, ToB & TFA)**.

Developed by **CK8**.

<br clear="left" />

---

## Using Ironman Helper

Firstly, install **Ironman Helper** from the RuneLite Plugin Hub (or run it in Developer Mode).

You will see the **Ironman Helper** icon appear in the RuneLite sidebar. Click it to open your 19-chapter, 298-step progression checklist, switch between **7 languages** (`EN` / `ES` / `PT-BR` / `DE` / `FR` / `NL` / `JA`), or jump directly to any chapter.

<img src="docs/images/sidebar.png" alt="Ironman Helper Sidebar" width="240" />

Once you select a chapter or step, both the sidebar card and the movable **in-game HUD** (`Alt + Drag`) update immediately to show your active goal, location, distance, and live requirements — **green** when met/owned (including your bank) and **red** when still missing. The world map, minimap, and in-game overlays highlight your next destination as seen below.

![Ironman Helper In-Game HUD and Sidebar](docs/images/ingame_hud.jpg)

At this stage, simply follow the steps — verifiable goals check themselves off and advance automatically!

---

## Preparation & Existing Account Sync

Use the **Prep** tab to plan ahead across the next 1–25 steps, seeing upcoming **skill goals**, **items needed**, **items to keep**, and **upcoming quests & diaries** in one place so you save bank trips.

<img src="docs/images/prep_tab.png" alt="Ironman Helper Preparation Tab" width="240" />

Already started your Ironman? Open the **Sync** tab and click **Analyze Logged-In Account (Sync)** to scan your real skill levels, completed quests, and Achievement Diaries and jump straight to the right checkpoint.

---

## Gear Progression Map

Open the **Gear** tab (`Guide | Prep | Sync | Gear | About`) to track every equipment milestone in the guide from Early Game through End Game Raids in a single interactive serpentine roadmap:

- **Live Per-Account Gear Tracking**: Uses your live inventory, worn equipment, scanned bank, skill levels, quests, and locally persisted acquisition history per character — distinguishing **Currently Owned**, **Previously Obtained**, **Not Obtained**, and **Unknown** (when the bank has not been opened yet).
- **Interactive Full Map Window**: Click **Open Full Gear Map** (or click the sidebar preview) to explore the entire roadmap with cursor-centered zoom, drag pan, Fit All, stage/chapter jump, search, category/status filters, clickable upgrade chains, **Go to Guide Step** (without mutating your progress), and **View on OSRS Wiki**.
- **High-Resolution PNG Export**: Click **Export Gear Map (PNG)** to export the entire roadmap as a single high-resolution PNG (`1x`–`4x`) in either **Generic** or **Personal** mode (character name is opt-in only) via RuneLite's `Filepath.Chooser`.

---

## Other plugins

Ironman Helper works together with other plugins to give a unified progression experience.

### Quest Helper

All **112 Quests** and **34 Achievement Diaries** in the guide are linked to [**Quest Helper**](https://github.com/Zoinkwiz/quest-helper).

- Clicking a quest or diary step suspends Ironman Helper overlays to avoid visual clutter, sends the Quest Helper start message (PR #2756) or activates **Assisted Mode** (copying the exact quest/diary name to your clipboard and showing guidance in game chat).
- Tip: enable **Auto start quests** in Quest Helper's config so talking to the starting NPC launches the quest automatically.
- As soon as you finish the quest or diary, Ironman Helper detects completion through RuneLite's official API, restores your overlays and panel, and advances to the next step automatically.

---

## Multi-language support

Click any of the **7 country flags** in the plugin header (**English**, **Español**, **Português BR**, **Deutsch**, **Français**, **Nederlands**, **日本語**) to switch the interface and instructions on the fly — while keeping all OSRS item, quest, skill, NPC, and location names in official English.

---

## Help and discussion

If you've experienced an issue with Ironman Helper, or have a suggestion on how to improve it, please [create an issue](https://github.com/ezequielmdev/ironman-helper/issues/new) with the relevant details.

In addition, there's a [Discord](https://discord.gg/Y7AAmYTDJY) you can use for support, discussion, and bug reports.

---

## Attribution & License

- **Plugin Code**: Developed by **CK8** and licensed under the [BSD 2-Clause License](LICENSE).
- **Guide Foundation**: Early/mid-game routing adapted from the community *Mootrius Ironman Guide* (OSRS Wiki, CC BY-NC-SA 3.0), expanded through endgame PvM, Quest Point Cape, and Raids.
