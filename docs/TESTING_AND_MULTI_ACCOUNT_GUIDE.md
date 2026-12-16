# Testing, Multi-Account (`CK8` & `Iron GyomeiH`) & Compatibility Report

## 1. Jagex Launcher & Multi-Account Compatibility (`CK8` and `Iron GyomeiH`)

### How RuneLite & the Official Jagex Launcher Handle Local Dev Plugins
- **Official Jagex Launcher Limitation**: The production Jagex Launcher launches the signed release RuneLite client without `--developer-mode` and does not officially load arbitrary unsigned local Gradle plugin builds directly from a workspace. Modifying the Jagex Launcher, intercepting auth tokens, or injecting code into processes is unsafe and strictly prohibited.
- **Official RuneLite-Supported Development Environment**: Per RuneLite's official [**Using Jagex Accounts**](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) documentation, local plugins in development are tested using RuneLite launched via Gradle (`./gradlew run` with `--developer-mode`), and authenticated **manually by the account owner** using RuneLite's built-in **Jagex Auth** sidebar panel.
- **Why Both `CK8` and `Iron GyomeiH` Work Safely & Simultaneously**:
  - `AccountProfileManager` isolates each character's progress by RuneLite's official `RSProfileKey` (unique per Jagex character) and character display name.
  - Dedicated launcher tasks and scripts are provided for both accounts without touching the Jagex Launcher or storing any credentials:
    - **CK8**: `scripts\launch-ck8.bat` (`.\gradlew.bat runCk8`)
    - **Iron GyomeiH**: `scripts\launch-iron-gyomeih.bat` (`.\gradlew.bat runIronGyomeiH`)
    - **Both Simultaneously**: `scripts\launch-both-accounts.bat` (opens two independent RuneLite dev windows; authenticate CK8 in one window and Iron GyomeiH in the other via the official Jagex Auth panel).
  - You can also switch between `CK8` and `Iron GyomeiH` inside a single RuneLite window — `onRuneScapeProfileChanged` automatically saves the previous character's progress, invalidates session bank cache, and loads the newly logged-in character's exact checkpoint and Quest Helper handoff state.

---

## 2. Test Verification Matrix (Real vs. Simulated vs. Pending)

We explicitly separate tests that were **actually executed** from tests that require **live manual gameplay** by the account owner:

### A. Real Automated Tests Executed (`.\gradlew.bat test` — 19/19 PASSED)
| Test Class | What Was Actually Verified | Status |
|---|---|---|
| `GuideDataValidationTest` | Loads `mootrius_guide.json` via JAR-safe stream; validates all 15 chapters, 249 steps, unique IDs, sequential `nextStepId` links, CC BY-NC-SA attribution, all 104 `net.runelite.api.Quest` enum mappings, all `net.runelite.api.Skill` mappings (including `SAILING`), and search | **PASSED (Real)** |
| `StepAndRequirementEvaluationTest` | Skill level auto-completion, Achievement Diary varbit thresholds (including Karamja `>= 2` vs standard `>= 1`), `BankService` freshness & logout invalidation, and rejection of false-positive completion on manual steps | **PASSED (Real)** |
| `ProgressSyncAndMultiAccountTest` | Completely isolated persistence for `CK8` and `Iron GyomeiH` (save, reload, zero cross-contamination), `.bak` corruption recovery, JSON export/import, `DataMigrationService` orphaned-step repair, `GuideSyncService` verified vs. unverified step separation, and `PreparationManager` lookahead | **PASSED (Real)** |
| `PerformanceAndMemoryTest` | Guide JSON load latency (< 1500ms) and 1,000 consecutive step/requirement/preparation evaluation cycles (< 2000ms total) | **PASSED (Real)** |

### B. Simulated Inter-Plugin Integration Tests Executed (Real RuneLite `EventBus`, Mocked `Client`/`PluginManager` — 5/5 PASSED)
| Test Case (`QuestIntegrationServiceTest`) | What Was Verified | Status |
|---|---|---|
| `testFullPr2756AndPr2846HandoffLifecycleWithRealEventBus` | Real `EventBus` delivery of `PluginMessage("questhelper", "start", {"quest": "Waterfall Quest", "source": "Mootrius Ironman Helper"})`, PR #2846 `selected` confirmation, overlay suspension, `QuestState.FINISHED` detection, overlay restoration, panel reopen callback, and step advancement | **PASSED (Simulated QH Receiver)** |
| `testAssistedFallbackWhenQuestHelperDoesNotAcknowledgePr2756` | Clean fallback to `ASSISTED_FALLBACK` when no PR #2756 listener responds (matching current official Plugin Hub Quest Helper), with automatic completion detection & guide resumption still working | **PASSED (Simulated)** |
| `testAlreadyCompletedQuestDoesNotLaunchQuestHelper` | Skips Quest Helper launch and advances guide when quest is already `FINISHED` | **PASSED (Simulated)** |
| `testRecoveryAfterClientRestartDuringActiveQuest` | Persists active Quest Helper handoff to disk, reloads fresh progress, reconciles `FINISHED` state after restart, and advances | **PASSED (Simulated)** |
| `testQuestHelperNotInstalledAndDisabledStates` | Graceful error messaging when Quest Helper is uninstalled or disabled | **PASSED (Simulated)** |

### C. Pending Live Manual Gameplay Tests (`CK8` & `Iron GyomeiH`)
> **Honest Disclosure**: Live tests inside the official Old School RuneScape game world on accounts **CK8** and **Iron GyomeiH** were **NOT** executed by the agent (as authentication must be performed manually by the account owner). Follow the step-by-step checklist below to complete live verification safely.

---

## 3. Live Manual Test Procedure for `CK8` and `Iron GyomeiH`

### Prerequisites
1. Install **Quest Helper** from the RuneLite Plugin Hub inside your RuneLite dev instance (Settings -> Plugin Hub -> Quest Helper).
2. In Quest Helper settings, enable **Auto start quests** (recommended so starting any quest in-game also auto-opens Quest Helper natively even before PR #2756 merges).

### Step-by-Step Live Checklist (Run for `CK8`, then repeat/verify alongside `Iron GyomeiH`)
1. Run `scripts\launch-ck8.bat` (or `scripts\launch-both-accounts.bat` to test both `CK8` and `Iron GyomeiH` simultaneously).
2. Authenticate manually via RuneLite's official **Jagex Auth** panel and log into **CK8**.
3. Open the **Mootrius Ironman Helper** sidebar panel (Ironman helmet icon) and verify the header displays `Account: CK8`.
4. Open the **Sync** tab -> click **Analyze Logged-In Account** -> review Verified Completed Steps vs. Unverified Earlier Steps -> click **Apply Sync Recommendation**.
5. Navigate to (or let sync land on) an incomplete quest step (e.g., *Waterfall Quest*, *The Feud*, *Priest in Peril*, etc.).
6. Verify prerequisites & items display with color-coded met/unmet indicators (open bank once to verify `[Bank]` detection updates live).
7. Click **Start QH: `<Quest Name>`**.
8. Verify:
   - Checkpoint is saved to `~/.runelite/mootrius-ironman-helper/profiles/`.
   - Ironman Helper overlays & World Map marker immediately suspend.
   - On official Plugin Hub Quest Helper (`b7cd9948`): Assisted Handoff banner displays and exact quest name is copied to clipboard (or if testing a PR #2756 Quest Helper build, Quest Helper starts automatically and announces in chat).
9. Complete the quest manually in-game using Quest Helper.
10. Verify that upon quest completion:
    - Ironman Helper detects `QuestState.FINISHED` automatically.
    - Ironman Helper overlays & World Map marker restore.
    - The Mootrius Ironman Helper sidebar panel reopens automatically.
    - The quest step is marked `[✓]` and the guide advances to the exact next step.
11. Close RuneLite completely and relaunch `scripts\launch-ck8.bat`; confirm progress persisted identically.
12. Repeat login with **Iron GyomeiH** via `scripts\launch-iron-gyomeih.bat` (or switch accounts in the same client) and verify **CK8** and **Iron GyomeiH** maintain completely separate progress files and checkpoints.

---

## 4. Known Limitations

1. **Quest Helper PR #2756 Upstream Status**: Until `Zoinkwiz/quest-helper#2756` (and `#2846`) are merged into the official Plugin Hub release, automatic remote launching of Quest Helper cannot occur on stock Plugin Hub Quest Helper without Assisted Handoff. Our plugin already implements the exact PR #2756 contract and upgrades automatically with zero code changes once merged.
2. **No Upstream `stop` PluginMessage**: Neither PR #2756 nor PR #2846 defines an inbound `"stop"` message to programmatically close Quest Helper when cancelling from another plugin (Quest Helper itself automatically closes completed helpers when configured).
3. **Sideloading in Jagex Launcher**: Production Jagex Launcher launches standard RuneLite without dev-plugin classpath injection; use the official RuneLite developer launcher scripts (`scripts\launch-ck8.bat`, `scripts\launch-iron-gyomeih.bat`) until published on the official Plugin Hub.
4. **Partial Quests & Purely Historical Steps**: Steps such as *Fairytale II (partial up to Fairy Rings)* or early manual checklist actions (e.g., *Bank Tutorial Island items*) cannot be unambiguously proven via RuneLite APIs and intentionally require manual confirmation rather than risking false positives.
