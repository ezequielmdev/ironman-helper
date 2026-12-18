package com.mootrius.ironmanhelper;

import com.google.inject.Provides;
import com.mootrius.ironmanhelper.gear.GearProgressionService;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.PreparationSummary;
import com.mootrius.ironmanhelper.model.RequirementCheckResult;
import com.mootrius.ironmanhelper.model.SubObjective;
import com.mootrius.ironmanhelper.model.SyncRecommendation;
import com.mootrius.ironmanhelper.overlay.IronmanOverlayCoordinator;
import com.mootrius.ironmanhelper.progress.AccountProfileManager;
import com.mootrius.ironmanhelper.progress.GuideSyncService;
import com.mootrius.ironmanhelper.progress.PreparationManager;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestCompatibilityService;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.LocationService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import com.mootrius.ironmanhelper.state.StepEvaluator;
import com.mootrius.ironmanhelper.ui.IronmanHelperPanel;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.MenuAction;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Ironman Helper",
	internalName = "ironman-helper",
	description = "An interactive OSRS Ironman progression helper from start to endgame.",
	tags = {"ironman", "guide", "progression", "gear", "quest", "helper", "skilling", "ck8"}
)
public class IronmanHelperPlugin extends Plugin
{
	private static final int EVALUATION_TICK_INTERVAL = 2;

	@Inject private Client client;
	@Inject private ClientThread clientThread;
	@Inject private ClientToolbar clientToolbar;
	@Inject private ConfigManager configManager;
	@Inject private EventBus eventBus;
	@Inject private IronmanHelperConfig config;

	@Inject private GuideManager guideManager;
	@Inject private StepManager stepManager;
	@Inject private ProgressManager progressManager;
	@Inject private AccountProfileManager profileManager;
	@Inject private GuideSyncService guideSyncService;
	@Inject private PreparationManager preparationManager;
	@Inject private InventoryService inventoryService;
	@Inject private BankService bankService;
	@Inject private LocationService locationService;
	@Inject private RequirementEvaluator requirementEvaluator;
	@Inject private StepEvaluator stepEvaluator;
	@Inject private QuestCompatibilityService questCompatibilityService;
	@Inject private QuestIntegrationService questIntegrationService;
	@Inject private IronmanOverlayCoordinator overlayCoordinator;
	@Inject private GearProgressionService gearProgressionService;

	private IronmanHelperPanel panel;
	private NavigationButton navButton;

	private int tickCounter = 0;
	private int lastReportedDistance = Integer.MIN_VALUE;
	private volatile boolean evaluationDirty = true;
	private volatile boolean pendingLoginReconcile = false;

	@Provides
	IronmanHelperConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(IronmanHelperConfig.class);
	}

	@Override
	protected void startUp() throws IOException
	{
		guideManager.load();
		profileManager.refreshActiveProfile();
		progressManager.setStorageDir(getPluginDirectory().joinSegment("profiles"));
		progressManager.loadProfile(profileManager.getActiveProfileKey(), profileManager.getActiveCharacterName());
		gearProgressionService.getDataProvider().rebuildFromGuide();
		gearProgressionService.refreshState();

		panel = new IronmanHelperPanel(
			guideManager,
			stepManager,
			progressManager,
			profileManager,
			questCompatibilityService,
			config,
			gearProgressionService
		);
		gearProgressionService.setCallbacks(
			stepId -> {
				openPluginPanel();
				if (panel != null)
				{
					panel.inspectGuideStep(stepId);
				}
			},
			msg -> {
				if (panel != null)
				{
					panel.showStatusMessage(msg);
				}
			}
		);
		bindPanelActions();

		questIntegrationService.setCallbacks(
			() -> {
				overlayCoordinator.refreshWorldMapMarker();
				requestEvaluationRefresh();
			},
			this::openPluginPanel
		);

		BufferedImage icon = ImageUtil.loadImageResource(
			IronmanHelperPlugin.class, "/com/mootrius/ironmanhelper/panel_icon.png");

		navButton = NavigationButton.builder()
			.tooltip("Ironman Helper")
			.icon(icon)
			.priority(6)
			.panel(panel)
			.build();

		clientToolbar.addNavigation(navButton);
		overlayCoordinator.startUp();

		if (client.getGameState() == GameState.LOGGED_IN)
		{
			pendingLoginReconcile = true;
		}
		requestEvaluationRefresh();
		log.info("Ironman Helper started (profile: {})", profileManager.getActiveProfileKey());
	}

	@Override
	protected void shutDown()
	{
		progressManager.saveActiveProgress();
		gearProgressionService.shutDown();
		overlayCoordinator.shutDown();
		if (navButton != null)
		{
			clientToolbar.removeNavigation(navButton);
			navButton = null;
		}
		bankService.invalidate();
		inventoryService.clear();
		locationService.clear();
		log.info("Ironman Helper stopped.");
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState state = event.getGameState();
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			progressManager.saveActiveProgress();
			bankService.invalidate();
			inventoryService.clear();
			locationService.clear();
		}
		else if (state == GameState.LOGGED_IN)
		{
			pendingLoginReconcile = true;
			evaluationDirty = true;
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		clientThread.invokeLater(this::handleProfileSwitchOnClientThread);
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INVENTORY.getId())
		{
			inventoryService.updateInventoryContainer(event.getItemContainer());
			evaluationDirty = true;
		}
		else if (event.getContainerId() == InventoryID.EQUIPMENT.getId())
		{
			inventoryService.updateEquipmentContainer(event.getItemContainer());
			evaluationDirty = true;
		}
		else if (event.getContainerId() == InventoryID.BANK.getId())
		{
			bankService.updateFromBankContainer(event.getItemContainer());
			evaluationDirty = true;
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		evaluationDirty = true;
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		evaluationDirty = true;
	}

	@Subscribe
	public void onPluginMessage(PluginMessage event)
	{
		questIntegrationService.handleIncomingPluginMessage(event);
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() == ChatMessageType.GAMEMESSAGE)
		{
			String clean = Text.removeTags(event.getMessage());
			questIntegrationService.handleGameChatMessage(clean);
			String lower = clean.toLowerCase();
			if (lower.contains("quest complete") || lower.contains("completed") || lower.contains("congratulations") || lower.contains("diary"))
			{
				evaluationDirty = true;
			}
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!"mootriusironmanhelper".equals(event.getGroup()))
		{
			return;
		}
		if ("compactMode".equals(event.getKey()) && panel != null)
		{
			panel.setCompactMode(config.compactMode());
		}
		if ("language".equals(event.getKey()) && panel != null)
		{
			panel.setLanguage(config.language());
		}
		if ("hudScalePercent".equals(event.getKey()))
		{
			overlayCoordinator.getHudOverlay().clearLocalScaleOverride();
		}
		if (event.getKey() != null && (event.getKey().startsWith("gear") || "language".equals(event.getKey())))
		{
			gearProgressionService.onLanguageOrConfigChanged(config.language());
			if (panel != null)
			{
				panel.refreshGearView();
			}
		}
		overlayCoordinator.refreshWorldMapMarker();
		requestEvaluationRefresh();
	}

	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		progressManager.saveActiveProgress();
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		if (pendingLoginReconcile)
		{
			pendingLoginReconcile = false;
			handleProfileSwitchOnClientThread();
			inventoryService.refreshFromClient();
			locationService.refreshLocation();
			questIntegrationService.reconcileAfterLoginOnClientThread();
			evaluationDirty = true;
		}

		// Update player location & live display name cheaply each tick
		locationService.refreshLocation();
		profileManager.refreshCharacterDisplayName();

		tickCounter++;
		if (tickCounter % EVALUATION_TICK_INTERVAL != 0 && !evaluationDirty)
		{
			return;
		}

		// Poll active Quest Helper handoff for completion or fallback transition
		questIntegrationService.pollActiveHandoffOnClientThread();

		// Only trigger UI snapshot evaluation when state actually changed or player moved >= 3 tiles
		AccountProgress prog = progressManager.getActiveProgress();
		GuideStep cur = stepManager.getCurrentStep(prog);
		int dist = cur != null ? locationService.distanceTo(cur.getCoordinates()) : -1;
		boolean distanceChangedMeaningfully = (dist >= 0 && Math.abs(dist - lastReportedDistance) >= 3)
			|| (dist < 0 && lastReportedDistance >= 0);

		if (evaluationDirty || (tickCounter % 5 == 0 && distanceChangedMeaningfully))
		{
			evaluationDirty = false;
			lastReportedDistance = dist;
			evaluateAndRefreshUiOnClientThread();
		}
	}

	private void handleProfileSwitchOnClientThread()
	{
		boolean changed = profileManager.refreshActiveProfile();
		if (changed)
		{
			progressManager.saveActiveProgress();
			bankService.invalidate();
			progressManager.loadProfile(profileManager.getActiveProfileKey(), profileManager.getActiveCharacterName());
			gearProgressionService.refreshState();
			overlayCoordinator.refreshWorldMapMarker();
			log.info("Switched Ironman Helper profile to '{}' ({})",
				profileManager.getActiveProfileKey(), profileManager.getActiveCharacterName());
			if (panel != null)
			{
				panel.showStatusMessage("Loaded profile: " + profileManager.getActiveCharacterName());
			}
			questIntegrationService.reconcileAfterLoginOnClientThread();
			evaluationDirty = true;
		}
	}

	private void evaluateAndRefreshUiOnClientThread()
	{
		AccountProgress progress = progressManager.getActiveProgress();
		GuideStep current = stepManager.getCurrentStep(progress);
		boolean progressMutated = false;

		// 1. Auto-verify ALL provably completed sub-objectives & steps across the entire guide!
		if (config.autoAdvanceCompletedSteps())
		{
			int newlyAutoCompleted = 0;
			String lastAutoTitle = null;
			for (GuideStep step : guideManager.getAllSteps())
			{
				// Auto-check individual verifiable sub-objectives on every step (ToA, GWD, Zulrah, Bowfa, etc.)
				for (SubObjective sub : step.getSubObjectivesOrEmpty())
				{
					if (!stepManager.isSubObjectiveCompleted(progress, step.getId(), sub.getId())
						&& stepEvaluator.isSubObjectiveProvablyComplete(sub))
					{
						stepManager.toggleSubObjective(progress, step.getId(), sub.getId(), true);
						progressMutated = true;
					}
				}

				if (!progress.getCompletedStepIdsSafe().contains(step.getId())
					&& stepEvaluator.isStepProvablyComplete(step, progress))
				{
					stepManager.setStepCompleted(progress, step.getId(), true);
					progressMutated = true;
					newlyAutoCompleted++;
					lastAutoTitle = step.getTitle();
				}
			}

			// If the active step itself is now completed (and not waiting on a handoff for another step), advance automatically
			if (current != null && progress.getCompletedStepIdsSafe().contains(current.getId())
				&& !questIntegrationService.getCurrentHandoffState().isActive())
			{
				GuideStep next = stepManager.advanceToNextIncomplete(progress);
				progressMutated = true;
				overlayCoordinator.refreshWorldMapMarker();
				if (panel != null)
				{
					panel.showStatusMessage(newlyAutoCompleted > 1
						? newlyAutoCompleted + " etapas concluídas automaticamente!"
						: "Concluído: " + current.getTitle());
				}
				current = next;

				// Auto-trigger Quest Helper handoff if configured and next step is an incomplete quest/diary
				if (config.autoLaunchQuestHelper() && current != null && current.isQuestOrDiaryHelperStep())
				{
					QuestIntegrationService.HandoffResult res = questIntegrationService.startQuestStep(current, false);
					if (panel != null && res.getMessage() != null)
					{
						panel.showStatusMessage(res.getMessage());
					}
				}
			}
			else if (newlyAutoCompleted > 0 && panel != null)
			{
				panel.showStatusMessage(newlyAutoCompleted == 1
					? "Concluído automaticamente: " + lastAutoTitle
					: newlyAutoCompleted + " etapas marcadas como concluídas!");
			}
		}

		// 2. Auto-check verifiable sub-objectives on current step
		if (current != null)
		{
			for (SubObjective sub : current.getSubObjectivesOrEmpty())
			{
				if (!stepManager.isSubObjectiveCompleted(progress, current.getId(), sub.getId())
					&& stepEvaluator.isSubObjectiveProvablyComplete(sub))
				{
					stepManager.toggleSubObjective(progress, current.getId(), sub.getId(), true);
					progressMutated = true;
				}
			}
		}

		if (progressMutated)
		{
			progressManager.saveActiveProgress();
		}

		RequirementCheckResult reqs = requirementEvaluator.evaluateStepRequirements(current);
		PreparationSummary prep = preparationManager.buildPreparationSummary(progress, config.preparationLookaheadSteps());
		int dist = current != null ? locationService.distanceTo(current.getCoordinates()) : -1;

		if (config.gearAutoRefresh())
		{
			gearProgressionService.refreshState();
		}

		if (panel != null)
		{
			panel.updateState(reqs, prep, questIntegrationService.getCurrentHandoffState(), dist);
		}
	}

	private void requestEvaluationRefresh()
	{
		evaluationDirty = true;
		if (client != null && client.getGameState() == GameState.LOGGED_IN)
		{
			clientThread.invokeLater(this::evaluateAndRefreshUiOnClientThread);
		}
		else if (panel != null)
		{
			AccountProgress progress = progressManager.getActiveProgress();
			PreparationSummary prep = preparationManager.buildPreparationSummary(progress, config.preparationLookaheadSteps());
			panel.updateState(null, prep, questIntegrationService.getCurrentHandoffState(), -1);
		}
	}

	private void openPluginPanel()
	{
		if (navButton != null && clientToolbar != null)
		{
			SwingUtilities.invokeLater(() -> clientToolbar.openPanel(navButton));
		}
	}

	private void openPluginConfig()
	{
		if (eventBus == null)
		{
			return;
		}
		Overlay configAnchor = new Overlay(this)
		{
			@Override
			public Dimension render(Graphics2D graphics)
			{
				return null;
			}
		};
		eventBus.post(new OverlayMenuClicked(
			new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, "Configure", "Ironman Helper"),
			configAnchor
		));
	}

	private void bindPanelActions()
	{
		Runnable actionNext = () -> {
			AccountProgress p = progressManager.getActiveProgress();
			stepManager.goNext(p);
			progressManager.saveActiveProgress();
			overlayCoordinator.refreshWorldMapMarker();
			requestEvaluationRefresh();
		};
		Runnable actionPrev = () -> {
			AccountProgress p = progressManager.getActiveProgress();
			stepManager.goPrevious(p);
			progressManager.saveActiveProgress();
			overlayCoordinator.refreshWorldMapMarker();
			requestEvaluationRefresh();
		};
		Runnable actionSkip = () -> {
			AccountProgress p = progressManager.getActiveProgress();
			GuideStep skipped = stepManager.getCurrentStep(p);
			stepManager.skipCurrentStep(p);
			progressManager.saveActiveProgress();
			overlayCoordinator.refreshWorldMapMarker();
			panel.showStatusMessage("Pulado: " + skipped.getTitle());
			requestEvaluationRefresh();
		};
		Runnable actionComplete = () -> {
			AccountProgress p = progressManager.getActiveProgress();
			GuideStep done = stepManager.getCurrentStep(p);
			if (stepEvaluator.isStepAutoVerifiable(done) && !stepEvaluator.isStepProvablyComplete(done, p))
			{
				panel.showStatusMessage(com.mootrius.ironmanhelper.i18n.LanguageService.t(config.language(), "lock.blocked"));
				return;
			}
			stepManager.markStepCompletedAndAdvance(p, done.getId());
			progressManager.saveActiveProgress();
			overlayCoordinator.refreshWorldMapMarker();
			panel.showStatusMessage("Concluído: " + done.getTitle());
			requestEvaluationRefresh();
		};
		Runnable actionStartQh = () -> clientThread.invokeLater(() -> {
			AccountProgress p = progressManager.getActiveProgress();
			GuideStep cur = stepManager.getCurrentStep(p);
			QuestIntegrationService.HandoffResult res = questIntegrationService.startQuestStep(cur, true);
			panel.showStatusMessage(res.getMessage());
			overlayCoordinator.refreshWorldMapMarker();
			evaluateAndRefreshUiOnClientThread();
		});

		// Bind identical actions + HUD resize persistence to the in-game HUD overlay buttons too!
		overlayCoordinator.getHudOverlay().bindActions(
			actionPrev,
			actionComplete,
			actionSkip,
			actionNext,
			actionStartQh,
			newScalePct -> {
				if (configManager != null)
				{
					configManager.setConfiguration("mootriusironmanhelper", "hudScalePercent", newScalePct);
				}
				if (panel != null)
				{
					panel.showStatusMessage("HUD: " + newScalePct + "%");
				}
			}
		);

		panel.bindActions(
			actionNext,
			actionPrev,
			actionSkip,
			actionComplete,
			// Jump to step (1-click auto-handoff for ANY incomplete Quest or Achievement Diary!)
			stepId -> {
				AccountProgress p = progressManager.getActiveProgress();
				GuideStep target = stepManager.moveToStep(p, stepId);
				progressManager.saveActiveProgress();

				boolean alreadyDone = p.getCompletedStepIdsSafe().contains(target.getId());
				if (config.autoLaunchQuestHelper()
					&& !alreadyDone
					&& target.isQuestOrDiaryHelperStep()
					&& target.getQuestHelperName() != null
					&& client.getGameState() == GameState.LOGGED_IN)
				{
					clientThread.invokeLater(() -> {
						QuestIntegrationService.HandoffResult res = questIntegrationService.startQuestStep(target, true);
						if (res.getMessage() != null)
						{
							panel.showStatusMessage(res.getMessage());
						}
						overlayCoordinator.refreshWorldMapMarker();
						evaluateAndRefreshUiOnClientThread();
					});
				}
				else
				{
					if (questIntegrationService.getCurrentHandoffState().isActive()
						&& !target.getId().equals(questIntegrationService.getCurrentHandoffState().getStepId()))
					{
						questIntegrationService.cancelHandoff("Switched to step: " + target.getTitle());
					}
					overlayCoordinator.refreshWorldMapMarker();
					panel.showStatusMessage("Etapa selecionada: " + target.getLocalizedTitle(config.language()));
					requestEvaluationRefresh();
				}
			},
			// Toggle step completed checkbox directly from guide checklist (blocked on auto-verifiable steps!)
			(stepId, checked) -> {
				AccountProgress p = progressManager.getActiveProgress();
				GuideStep step = guideManager.getStepById(stepId).orElse(null);
				if (step != null && stepEvaluator.isStepAutoVerifiable(step))
				{
					panel.showStatusMessage(com.mootrius.ironmanhelper.i18n.LanguageService.t(config.language(), "lock.blocked"));
					requestEvaluationRefresh();
					return;
				}
				if (checked && stepId.equals(p.getCurrentStepId()))
				{
					stepManager.markStepCompletedAndAdvance(p, stepId);
				}
				else
				{
					stepManager.setStepCompleted(p, stepId, checked);
				}
				progressManager.saveActiveProgress();
				overlayCoordinator.refreshWorldMapMarker();
				requestEvaluationRefresh();
			},
			// Toggle sub-objective (blocked on auto-verifiable sub-objectives!)
			(subId, checked) -> {
				AccountProgress p = progressManager.getActiveProgress();
				GuideStep cur = stepManager.getCurrentStep(p);
				for (SubObjective sub : cur.getSubObjectivesOrEmpty())
				{
					if (sub.getId().equals(subId) && stepEvaluator.isSubObjectiveAutoVerifiable(sub))
					{
						panel.showStatusMessage(com.mootrius.ironmanhelper.i18n.LanguageService.t(config.language(), "lock.blocked"));
						requestEvaluationRefresh();
						return;
					}
				}
				stepManager.toggleSubObjective(p, cur.getId(), subId, checked);
				progressManager.saveActiveProgress();
				requestEvaluationRefresh();
			},
			// Start Quest Helper
			actionStartQh,
			// Cancel Quest Helper handoff
			() -> {
				questIntegrationService.cancelHandoff("Resumed by user");
				overlayCoordinator.refreshWorldMapMarker();
				panel.showStatusMessage("Resumed Ironman Helper overlays.");
				requestEvaluationRefresh();
			},
			// Run existing-account sync analysis
			() -> {
				if (client.getGameState() != GameState.LOGGED_IN)
				{
					panel.showStatusMessage("Log into your account (e.g. CK8 or Iron GyomeiH) first to sync.");
					return;
				}
				clientThread.invokeLater(() -> {
					AccountProgress p = progressManager.getActiveProgress();
					SyncRecommendation rec = guideSyncService.analyzeAccount(profileManager.getActiveCharacterName(), p);
					gearProgressionService.refreshState();
					panel.setSyncRecommendation(rec);
					panel.refreshGearView();
					panel.showStatusMessage("Sync analyzed " + rec.getTotalStepsAnalyzed()
						+ " steps (" + rec.getVerifiedCompletedStepIds().size() + " verified).");
				});
			},
			// Apply sync recommendation
			(rec, skipPotential) -> {
				AccountProgress p = progressManager.getActiveProgress();
				guideSyncService.applySync(p, rec, skipPotential);
				progressManager.saveActiveProgress();
				gearProgressionService.refreshState();
				overlayCoordinator.refreshWorldMapMarker();
				panel.showStatusMessage("Sync applied! Resuming at: " + rec.getRecommendedStartStepTitle());
				requestEvaluationRefresh();
			},
			// Export progress
			path -> {
				try
				{
					progressManager.exportToFile(progressManager.getActiveProgress(), path);
					panel.showStatusMessage("Exported progress to " + path.getFileName());
				}
				catch (IOException ex)
				{
					panel.showStatusMessage("Export failed: " + ex.getMessage());
				}
			},
			// Import progress
			path -> {
				try
				{
					progressManager.importFromFile(path,
						profileManager.getActiveProfileKey(),
						profileManager.getActiveCharacterName());
					gearProgressionService.refreshState();
					overlayCoordinator.refreshWorldMapMarker();
					panel.showStatusMessage("Imported progress from " + path.getFileName());
					requestEvaluationRefresh();
				}
				catch (IOException ex)
				{
					panel.showStatusMessage("Import failed: " + ex.getMessage());
				}
			},
			// Reset progress
			() -> {
				progressManager.resetActiveProgress();
				gearProgressionService.refreshState();
				questIntegrationService.cancelHandoff("Progress reset");
				overlayCoordinator.refreshWorldMapMarker();
				panel.showStatusMessage("Progress reset for " + profileManager.getActiveCharacterName());
				requestEvaluationRefresh();
			},
			// Language flag selected
			lang -> {
				if (configManager != null && lang != null)
				{
					configManager.setConfiguration("mootriusironmanhelper", "language", lang.name());
				}
				gearProgressionService.onLanguageOrConfigChanged(lang);
				panel.setLanguage(lang);
				panel.showStatusMessage("Language: " + (lang != null ? lang.getDisplayName() : ""));
			},
			// Open RuneLite plugin configuration ("Configure")
			this::openPluginConfig,
			// Chapter clicked: jump active step immediately to this chapter in BOTH side-panel HUD and in-game HUD
			stepId -> {
				AccountProgress p = progressManager.getActiveProgress();
				GuideStep target = stepManager.moveToStep(p, stepId);
				if (target == null)
				{
					return;
				}
				progressManager.saveActiveProgress();
				if (questIntegrationService.getCurrentHandoffState().isActive()
					&& !target.getId().equals(questIntegrationService.getCurrentHandoffState().getStepId()))
				{
					questIntegrationService.cancelHandoff("Switched to chapter: " + target.getChapterTitle());
				}
				overlayCoordinator.refreshWorldMapMarker();
				panel.showStatusMessage(target.getChapterNumber() + ". " + target.getLocalizedTitle(config.language()));
				requestEvaluationRefresh();
			}
		);
	}
}
