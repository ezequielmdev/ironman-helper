# Quest Helper Integration & PR #2756 Technical Report

## 1. Executive Summary

We directly inspected the live GitHub repositories for **Quest Helper** (`Zoinkwiz/quest-helper`), **RuneLite Plugin Hub** (`runelite/plugin-hub`), and **RuneLite** (`runelite/runelite`) prior to writing any integration code.

| Item | Verified Status (December 2026) |
|---|---|
| Repository | `https://github.com/Zoinkwiz/quest-helper` (note: `QuestHelper/quest-helper` returns HTTP 404) |
| PR #2756 (`feat: allow other plugins to start any helper via PluginMessage`) | **OPEN — NOT MERGED** (created `2026-07-02`, updated `2026-10-12`, author `ajkatz`) |
| Companion PR #2846 (`feat: emit outbound selected PluginMessage on helper changes`) | **OPEN — NOT MERGED** (created `2026-09-28`, author `VinnyVanGogh`) |
| Duplicate PR #2965 (`feat: let other plugins start or show a helper via PluginMessage`) | **CLOSED (Not Merged)** on `2026-12-14` by maintainer `@pajlada` |
| Current Official Plugin Hub Release | Commit `b7cd9948b4c8ecadaa6856e5b9df5c089f75bc33` — contains **no** inbound `PluginMessage` listener |
| `master` Branch of `Zoinkwiz/quest-helper` | Contains **no** inbound `PluginMessage` listener |

> **Maintainer Context (PR #2965, 2026-12-14)**: Maintainer `@pajlada` noted that Quest Helper maintainers are not yet certain whether end-users want cross-plugin helper launching since mostly plugin authors have requested it, recommending community discussion in Quest Helper's Discord `#development` channel.

---

## 2. Exact Protocol of PR #2756 & PR #2846

### Outbound Start Request (PR #2756)
In PR #2756, `QuestHelperPlugin` subscribes to `net.runelite.client.events.PluginMessage`:

- **Namespace**: `"questhelper"`
- **Name**: `"start"`
- **Data Map**:
  - `"quest"` (`String`, required): Exact display name from `QuestHelperQuest` (supports quests, miniquests, RFD subquests like `"RFD - Mountain Dwarf"`, Achievement Diaries like `"Morytania Hard Diary"`, skill helpers, and generic helpers like `"Stronghold of Security"`).
  - `"source"` (`String`, required): Display name of the requesting plugin (`"Mootrius Ironman Helper"`).
- **Behavior when merged**:
  1. Executes on `clientThread.invokeLater(...)`.
  2. Prints visible game chat message: `Quest Helper for <quest> started, requested by Mootrius Ironman Helper.`
  3. Invokes `questMenuHandler.startUpQuest(quest)`, which resolves the helper via `QuestHelperQuest.getByName` and opens Quest Helper's sidebar panel (if Quest Helper's auto-open sidebar setting is enabled).

### Outbound Selection Broadcast (PR #2846)
In PR #2846, `QuestManager` broadcasts helper selection changes:

- **Namespace**: `"questhelper"`
- **Name**: `"selected"`
- **Data Map**:
  - `"quest"` (`String`): Active helper display name, or omitted/empty when the helper is shut down/cancelled.

### Official Plugin Hub Constraints
1. **Isolated ClassLoaders**: External Plugin Hub plugins run in separate `ClassLoader` instances and cannot declare compile/runtime dependencies on another external plugin (`com.questhelper.*`).
2. **No Reflection**: Using Java reflection to access Quest Helper's internal `QuestManager` or `QuestMenuHandler` is an explicit **Plugin Hub rejection reason**.
3. **Only Sanctioned Channel**: RuneLite's official `EventBus` + `PluginMessage` is the **only** Plugin-Hub-compliant inter-plugin communication channel.

---

## 3. Chosen Integration Architecture (`QuestIntegrationService`)

Because PR #2756 is not yet merged into the official Plugin Hub build, **Mootrius Ironman Helper** implements a clean, isolated, **dual-mode** `QuestIntegrationService` that requires zero invasive reflection and automatically upgrades itself the moment PR #2756 ships upstream:

1. **Detection (`QuestCompatibilityService`)**:
   - Safely inspects `PluginManager.getPlugins()` and `pluginManager.isPluginEnabled(plugin)` to distinguish `QUEST_HELPER_NOT_INSTALLED`, `QUEST_HELPER_DISABLED`, and enabled Quest Helper.
2. **Protocol-Ready Automatic Mode (`PLUGIN_MESSAGE_PR2756`)**:
   - Always posts the exact PR #2756 `PluginMessage("questhelper", "start", Map.of("quest", helperName, "source", "Mootrius Ironman Helper"))`.
   - Subscribes to both PR #2846 `PluginMessage("questhelper", "selected", ...)` and PR #2756's official `GAMEMESSAGE` confirmation line to confirm active automatic control at runtime.
3. **Assisted Handoff Fallback (`ASSISTED_FALLBACK`)**:
   - When running against the current official Plugin Hub release (`b7cd9948`) where no acknowledgement arrives within 2.5 seconds:
     - Persists exact guide checkpoint and active quest handoff state (`QuestStateManager`).
     - Suspends all Ironman Helper overlays (`IronmanOverlayCoordinator`) to prevent visual clutter with Quest Helper.
     - Copies the exact Quest Helper display name to the system clipboard (configurable) and displays a clear handoff banner in the sidebar.
     - Note: If the player enables Quest Helper's existing built-in **Auto start quests** option, starting the quest in-game also auto-opens Quest Helper natively!
4. **Automatic Completion Detection & Guide Resumption (Works in BOTH Modes)**:
   - `QuestCompletionListener` monitors official RuneLite `Quest.getState(client) == QuestState.FINISHED` (104 mapped quests) and official RuneLite `Varbits.DIARY_*` (all 34 mapped Achievement Diaries).
   - Immediately upon completion: clears handoff state, restores all Ironman Helper overlays & World Map marker, re-opens the Mootrius Ironman Helper sidebar panel (`clientToolbar.openPanel`), marks the step complete, saves progress atomically, and advances to the exact next step!

---

## 4. What Works Today vs. What Depends on Upstream Changes

| Capability | Official Plugin Hub Quest Helper (`b7cd9948`) | Quest Helper with PR #2756 (+ #2846) |
|---|---|---|
| Detect Quest Helper installed/enabled | **Works today** | **Works** |
| Save checkpoint & suspend Ironman overlays | **Works today** | **Works** |
| Auto-start Quest Helper via `PluginMessage` | **Depends on PR #2756 merge** (Assisted fallback copies quest name + works with QH native Auto-Start) | **Automatic** |
| Auto-open Quest Helper sidebar panel | **Depends on PR #2756 merge** | **Automatic** (via QH `startUpQuest`) |
| Detect manual Quest Helper close/cancel | Manual "Resume Guide" button works today | **Automatic** (via PR #2846 empty `selected` broadcast) |
| Auto-detect quest & diary completion | **Works today** (official RuneLite API) | **Works** |
| Auto-restore Ironman overlays & sidebar panel | **Works today** (`clientToolbar.openPanel`) | **Works** |
| Auto-advance to exact next guide step | **Works today** | **Works** |
| Recover active quest handoff after disconnect/restart | **Works today** | **Works** |
| Auto-stop Quest Helper on cancel/switch | **Depends on future upstream `stop` message** (PR #2756 only adds `start`) | **Depends on future upstream `stop` message** |

---

## 5. Verification Results (Simulated EventBus vs. Live Client)

- **Automated Real-`EventBus` Integration Tests (`QuestIntegrationServiceTest`)**:
  - Verified exact PR #2756 payload serialization (`namespace="questhelper"`, `name="start"`, `quest`, `source`) against a simulated PR #2756 + PR #2846 Quest Helper subscriber on RuneLite's actual `EventBus`.
  - Verified overlay suspension, completion detection via `QuestState.FINISHED`, panel restoration callback, checkpoint persistence across simulated client restart, already-completed quest skip, not-installed/disabled handling, and Assisted Fallback mode when no PR #2756 listener is present.
- **Live Client Verification**: Pending manual run by the account owner on `CK8` and `Iron GyomeiH` (see [docs/TESTING_AND_MULTI_ACCOUNT_GUIDE.md](TESTING_AND_MULTI_ACCOUNT_GUIDE.md)).
