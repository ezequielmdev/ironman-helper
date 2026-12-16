# Technical Architecture — Mootrius Ironman Helper

## 1. Package & Module Overview

```
com.mootrius.ironmanhelper
├── IronmanHelperPlugin          // Main @PluginDescriptor lifecycle, EventBus subscriptions, threading bridge
├── IronmanHelperConfig          // @ConfigGroup("mootriusironmanhelper") settings
├── model/                       // Pure immutable/POJO domain & JSON models
│   ├── GuideDocument            // Versioned root JSON (schemaVersion, guideVersion, wikiRevisionId, license)
│   ├── GuideChapter             // Chapter metadata & ordered step IDs
│   ├── GuideStep                // Full step spec (coords, NPCs, objects, items, skills, quests, condition, wikiUrl)
│   ├── StepCoordinate           // (x, y, plane) -> WorldPoint
│   ├── ItemRequirementSpec      // Item ID, quantity, preserveForLater flag
│   ├── SubObjective             // Individual checklist item with optional auto-check skill/item condition
│   ├── CompletionCondition      // QUEST_COMPLETE, DIARY_COMPLETE, SKILL_LEVEL, ITEM_OWNED, COMPOSITE_ALL, SUB_OBJECTIVES, MANUAL
│   ├── AccountProgress          // Per-character saved state (dataVersion, guideVersion, currentStep, completed, skipped, handoff)
│   ├── QuestHandoffState        // Persisted active Quest Helper handoff checkpoint
│   ├── RequirementCheckResult   // Evaluated skills, quests, and player/bank items
│   ├── SyncRecommendation       // Existing-account sync report (verified vs potentially completed)
│   └── PreparationSummary       // Lookahead consolidated items, missing items, keep items, skills, quests
├── guide/
│   ├── GuideLoader              // JAR-safe classpath JSON loader (getResourceAsStream)
│   ├── GuideManager             // Indexed O(1) lookup by stepId/chapterId, search, lookahead slices
│   └── StepManager              // Step transitions, skip/complete/sub-objective mutations, percentages
├── state/
│   ├── InventoryService         // Live InventoryID.INVENTORY & InventoryID.EQUIPMENT snapshot
│   ├── BankService              // Explicitly session-scoped, freshness-checked bank observation
│   ├── LocationService          // Player WorldPoint & tile distance
│   ├── RequirementEvaluator     // Official RuneLite Skill, Quest, Varbits (all 34 diaries), and item checks
│   └── StepEvaluator            // Strict provable completion checker (never false-positives historical manual steps)
├── progress/
│   ├── AccountProfileManager    // Per-character profile key (RSProfileKey / character name) for CK8, Iron GyomeiH, etc.
│   ├── DataMigrationService     // Schema & guide-version migration with orphaned step pruning & repair
│   ├── ProgressManager          // Atomic JSON persistence (.tmp -> target), rolling .bak corruption recovery, export/import
│   ├── GuideSyncService         // Existing-account analyzer (never silently completes unverified steps)
│   └── PreparationManager       // Configurable 1–25 step lookahead planner
├── quest/                       // Isolated Quest Helper integration layer
│   ├── QuestIntegrationMode     // PLUGIN_MESSAGE_PR2756, ASSISTED_FALLBACK, DISABLED, NOT_INSTALLED, UNSUPPORTED
│   ├── QuestCompatibilityService// Safe PluginManager detection (zero invasive reflection)
│   ├── QuestStateManager        // Persisted handoff checkpoint across disconnects/restarts
│   ├── QuestCompletionListener  // Official Quest.getState(client) & diary Varbits completion monitor
│   └── QuestIntegrationService  // Full 17-step handoff orchestrator (PR #2756 + PR #2846 + Assisted Fallback)
├── overlay/
│   ├── IronmanOverlayCoordinator// Registers overlays & WorldMapPoint; suspends/restores cleanly during Quest Helper
│   ├── IronmanSceneOverlay      // Destination tile, matching NPCs, nearby objects/stalls/doors
│   ├── IronmanMinimapOverlay    // Minimap dot & directional edge arrow when off-minimap
│   └── IronmanHudOverlay        // Compact HUD panel (step, location, distance, progress %)
└── ui/
    └── IronmanHelperPanel       // Native Swing PluginPanel (Quest-Helper-style dark UI, 3 tabs, compact mode)
```

---

## 2. RuneLite Threading & Performance Discipline

- **Client Thread Only**: All `Client`, `Quest.getState(client)`, `client.getRealSkillLevel(...)`, `client.getVarbitValue(...)`, `ItemContainer`, and `WorldPoint` reads execute strictly on the RuneLite `ClientThread` (inside `@Subscribe` client events or `clientThread.invokeLater(...)`).
- **Swing EDT Only**: All `IronmanHelperPanel` mutations run strictly via `SwingUtilities.invokeLater(...)` consuming immutable snapshot DTOs (`RequirementCheckResult`, `PreparationSummary`, `QuestHandoffState`).
- **Low FPS Overhead**:
  - Full step/requirement evaluation is dirty-flagged (`StatChanged`, `VarbitChanged`, `ItemContainerChanged`) and throttled to every 2 game ticks (~1.2s) rather than per frame.
  - `IronmanSceneOverlay` scans tiles only within an 18-tile radius of the player and ONLY when the current step lists relevant target objects.
  - All overlays short-circuit immediately (`return null`) when suspended during Quest Helper handoff.

---

## 3. Data Integrity, Bank Safety & Security Compliance

- **Atomic Persistence & Recovery**: Progress files are stored at `~/.runelite/mootrius-ironman-helper/profiles/<sanitizedProfileKey>.json`. Saves copy the previous valid file to `.json.bak`, write to `.json.tmp`, and atomically move into place. On corrupted primary JSON, `.json.bak` is automatically loaded.
- **No Stale Bank Assumptions**: `BankService` is strictly in-memory per login session, expires after 15 minutes, and is immediately invalidated on logout, world hop, or account switch.
- **No False Historical Completion**: Manual steps (e.g., banking Tutorial Island items or buying a specific item earlier) never auto-complete merely because a player happens to hold coins or items later.
- **Zero Credentials / Zero Automation**: No Jagex tokens, passwords, session IDs, packet hooks, mouse/keyboard simulation, or external process modifications exist anywhere in the codebase.
