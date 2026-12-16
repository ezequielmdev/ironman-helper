package com.mootrius.ironmanhelper.quest;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.QuestHandoffState;
import com.mootrius.ironmanhelper.model.RequirementCheckResult;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;

/**
 * Isolated integration layer between Mootrius Ironman Helper and Quest Helper.
 *
 * Uses ONLY Plugin-Hub-compliant RuneLite EventBus {@link PluginMessage} communication:
 * - Outbound start request matching Zoinkwiz/quest-helper PR #2756:
 *   namespace="questhelper", name="start", data={"quest": "<helper name>", "source": "Mootrius Ironman Helper"}
 * - Inbound selection tracking matching Zoinkwiz/quest-helper PR #2846:
 *   namespace="questhelper", name="selected", data={"quest": "<helper name>"} (or empty when cleared)
 * - Runtime chat confirmation detection for PR #2756:
 *   "Quest Helper for <quest> started, requested by Mootrius Ironman Helper."
 *
 * When running against the current official Plugin Hub Quest Helper release (which does not yet
 * include PR #2756), automatically operates in Assisted Handoff Mode: saves checkpoint, suspends
 * Ironman overlays, copies the quest name to clipboard (if enabled), and automatically resumes
 * the Ironman guide as soon as RuneLite's official Quest/Varbit API confirms completion.
 */
@Slf4j
@Singleton
public class QuestIntegrationService
{
	private static final long CONFIRMATION_TIMEOUT_MS = 2500L;

	private final EventBus eventBus;
	private final ChatMessageManager chatMessageManager;
	private final QuestCompatibilityService compatibilityService;
	private final QuestStateManager questStateManager;
	private final QuestCompletionListener completionListener;
	private final RequirementEvaluator requirementEvaluator;
	private final GuideManager guideManager;
	private final StepManager stepManager;
	private final ProgressManager progressManager;
	private final IronmanHelperConfig config;

	private Runnable onStateChangedCallback;
	private Runnable onRestorePanelCallback;

	@Inject
	public QuestIntegrationService(
		EventBus eventBus,
		ChatMessageManager chatMessageManager,
		QuestCompatibilityService compatibilityService,
		QuestStateManager questStateManager,
		QuestCompletionListener completionListener,
		RequirementEvaluator requirementEvaluator,
		GuideManager guideManager,
		StepManager stepManager,
		ProgressManager progressManager,
		IronmanHelperConfig config)
	{
		this.eventBus = eventBus;
		this.chatMessageManager = chatMessageManager;
		this.compatibilityService = compatibilityService;
		this.questStateManager = questStateManager;
		this.completionListener = completionListener;
		this.requirementEvaluator = requirementEvaluator;
		this.guideManager = guideManager;
		this.stepManager = stepManager;
		this.progressManager = progressManager;
		this.config = config;
	}

	public QuestIntegrationService(
		EventBus eventBus,
		QuestCompatibilityService compatibilityService,
		QuestStateManager questStateManager,
		QuestCompletionListener completionListener,
		RequirementEvaluator requirementEvaluator,
		GuideManager guideManager,
		StepManager stepManager,
		ProgressManager progressManager,
		IronmanHelperConfig config)
	{
		this(eventBus, null, compatibilityService, questStateManager, completionListener,
			requirementEvaluator, guideManager, stepManager, progressManager, config);
	}

	public void setCallbacks(Runnable onStateChangedCallback, Runnable onRestorePanelCallback)
	{
		this.onStateChangedCallback = onStateChangedCallback;
		this.onRestorePanelCallback = onRestorePanelCallback;
	}

	public QuestHandoffState getCurrentHandoffState()
	{
		return questStateManager.getState();
	}

	public boolean shouldSuspendIronmanOverlays()
	{
		return questStateManager.areOverlaysSuspended();
	}

	public QuestCompatibilityService getCompatibilityService()
	{
		return compatibilityService;
	}

	/**
	 * Attempts to hand off a quest/diary step to Quest Helper following the full 17-step workflow.
	 */
	public HandoffResult startQuestStep(GuideStep step, boolean userInitiated)
	{
		if (step == null || !step.isQuestOrDiaryHelperStep())
		{
			return HandoffResult.ignored("Current step is not a Quest Helper step.");
		}

		// Step 2 & 3: Never launch Quest Helper unnecessarily if already finished
		if (step.getQuestName() != null && requirementEvaluator.isQuestCompleted(step.getQuestName()))
		{
			AccountProgress progress = progressManager.getActiveProgress();
			stepManager.markStepCompletedAndAdvance(progress, step.getId());
			progressManager.saveActiveProgress();
			notifyStateChanged();
			return HandoffResult.alreadyCompleted(step.getTitle() + " is already completed! Advanced to next step.");
		}
		if (step.getCompletionCondition() != null
			&& "DIARY_COMPLETE".equals(step.getCompletionCondition().getType())
			&& requirementEvaluator.isDiaryCompleted(step.getCompletionCondition().getDiaryVarbit()))
		{
			AccountProgress progress = progressManager.getActiveProgress();
			stepManager.markStepCompletedAndAdvance(progress, step.getId());
			progressManager.saveActiveProgress();
			notifyStateChanged();
			return HandoffResult.alreadyCompleted(step.getTitle() + " is already completed! Advanced to next step.");
		}

		// Step 4: Verify helper mapping
		String helperName = step.getQuestHelperName();
		if (helperName == null || helperName.trim().isEmpty())
		{
			return HandoffResult.unavailable(QuestIntegrationMode.UNSUPPORTED_QUEST,
				"No Quest Helper entry mapped for: " + step.getTitle());
		}

		// Step 6: Check prerequisites (warn clearly if missing, but allow user-initiated start)
		RequirementCheckResult reqs = requirementEvaluator.evaluateStepRequirements(step);
		String prereqWarning = "";
		if (!reqs.areAllSkillAndQuestRequirementsMet())
		{
			prereqWarning = " Note: some skill or quest prerequisites appear unmet.";
			if (!userInitiated)
			{
				return HandoffResult.blockedPrerequisites(
					"Prerequisites pending for " + helperName + ". Review requirements before launching Quest Helper.");
			}
		}

		QuestIntegrationMode mode = compatibilityService.determineModeForStep(step);
		if (mode == QuestIntegrationMode.QUEST_HELPER_NOT_INSTALLED)
		{
			return HandoffResult.unavailable(mode,
				"Quest Helper is not installed. Install 'Quest Helper' from the RuneLite Plugin Hub, or complete the quest manually — Ironman Helper will still auto-detect completion.");
		}
		if (mode == QuestIntegrationMode.QUEST_HELPER_DISABLED)
		{
			return HandoffResult.unavailable(mode,
				"Quest Helper is installed but disabled. Enable 'Quest Helper' in RuneLite Plugin settings to use integration.");
		}

		// Step 5 & 9: Save exact progression checkpoint and suspend overlays
		boolean suspendOverlays = config == null || config.suspendOverlaysDuringQuest();
		GuideLanguage lang = config != null && config.language() != null ? config.language() : GuideLanguage.PT_BR;
		String initialMsg = buildAssistedGuidanceMessage(lang, helperName, prereqWarning);
		questStateManager.beginHandoff(step, mode, suspendOverlays, initialMsg);

		// Step 7: Emit official PR #2756 PluginMessage over EventBus
		boolean posted = postPr2756StartMessage(helperName);
		if (!posted)
		{
			questStateManager.updateStatus(QuestIntegrationMode.ASSISTED_FALLBACK, initialMsg);
		}

		// Assisted fallback convenience: copy exact helper name immediately & notify clearly in game chat!
		if (config != null && config.copyQuestNameOnFallback() && !compatibilityService.isConfirmedInboundPluginMessageSupport())
		{
			copyToClipboardSafely(helperName);
		}
		if (!compatibilityService.isConfirmedInboundPluginMessageSupport())
		{
			sendInGameGuidanceChat(lang, helperName);
		}

		notifyStateChanged();
		return HandoffResult.started(mode, helperName, initialMsg);
	}

	private String buildAssistedGuidanceMessage(GuideLanguage lang, String helperName, String prereqWarning)
	{
		if (lang == GuideLanguage.ES)
		{
			return "Modo Asistido: '" + helperName + "' copiado (Ctrl+V). Abre Quest Helper (ícono azul) y pégalo en el buscador, o inicia la misión con Auto-Start. Al completarla, la guía volverá sola." + prereqWarning;
		}
		if (lang == GuideLanguage.DE)
		{
			return "Assistierter Modus: '" + helperName + "' kopiert (Strg+V). Öffne Quest Helper und füge es in die Suche ein, oder sprich den Start-NPC mit Auto-Start an. Danach geht der Guide automatisch weiter." + prereqWarning;
		}
		if (lang == GuideLanguage.FR)
		{
			return "Mode Assisté : '" + helperName + "' copié (Ctrl+V). Ouvre Quest Helper et colle-le dans la recherche, ou parle au PNJ avec Auto-Start. Le guide reprendra automatiquement à la fin." + prereqWarning;
		}
		if (lang == GuideLanguage.NL)
		{
			return "Assistentiemodus: '" + helperName + "' gekopieerd (Ctrl+V). Open Quest Helper en plak het in de zoekbalk, of start via Auto-Start. De gids gaat daarna automatisch verder." + prereqWarning;
		}
		if (lang == GuideLanguage.JA)
		{
			return "アシストモード: '" + helperName + "' をコピーしました (Ctrl+V)。Quest Helper を開いて検索欄に貼り付けるか、Auto-Start で開始してください。完了すると自動で戻ります。" + prereqWarning;
		}
		if (lang == GuideLanguage.EN)
		{
			return "Assisted Mode: '" + helperName + "' copied (Ctrl+V). Open Quest Helper (blue globe) and paste in search, or talk to the start NPC with Auto-Start enabled. Guide auto-resumes on completion." + prereqWarning;
		}
		return "Modo Assistido: '" + helperName + "' copiado (Ctrl+V)! Abra o Quest Helper (ícone azul) e cole na busca, ou fale com o NPC inicial com Auto-Start ligado. Ao concluir, o guia volta sozinho!" + prereqWarning;
	}

	private void sendInGameGuidanceChat(GuideLanguage lang, String helperName)
	{
		if (chatMessageManager == null)
		{
			return;
		}
		String msg;
		if (lang == GuideLanguage.ES)
		{
			msg = "<col=00b8cc>[Ironman Helper]</col> <col=ffdc64>" + helperName
				+ "</col> copiado (Ctrl+V). Abre Quest Helper y pégalo en el buscador — al completarla, la guía volverá automáticamente.";
		}
		else if (lang == GuideLanguage.DE)
		{
			msg = "<col=00b8cc>[Ironman Helper]</col> <col=ffdc64>" + helperName
				+ "</col> kopiert (Strg+V). Öffne Quest Helper und füge es ein — der Guide kehrt nach Abschluss automatisch zurück.";
		}
		else if (lang == GuideLanguage.FR)
		{
			msg = "<col=00b8cc>[Ironman Helper]</col> <col=ffdc64>" + helperName
				+ "</col> copié (Ctrl+V). Ouvre Quest Helper et colle-le dans la recherche — le guide reprendra automatiquement.";
		}
		else if (lang == GuideLanguage.NL)
		{
			msg = "<col=00b8cc>[Ironman Helper]</col> <col=ffdc64>" + helperName
				+ "</col> gekopieerd (Ctrl+V). Open Quest Helper en plak het in de zoekbalk — de gids keert automatisch terug.";
		}
		else if (lang == GuideLanguage.EN || lang == GuideLanguage.JA)
		{
			// Note: OSRS in-game chat box uses RuneScape's Latin bitmap font, so English keeps chat 100% readable for JA too
			msg = "<col=00b8cc>[Ironman Helper]</col> Copied <col=ffdc64>" + helperName
				+ "</col> (Ctrl+V). Open Quest Helper and paste in search — the guide will auto-resume upon completion.";
		}
		else
		{
			msg = "<col=00b8cc>[Ironman Helper]</col> <col=ffdc64>" + helperName
				+ "</col> copiado (Ctrl+V)! Abra o Quest Helper (globo azul) e cole na busca — ao concluir, o guia volta sozinho.";
		}
		try
		{
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.GAMEMESSAGE)
				.runeLiteFormattedMessage(msg)
				.build());
		}
		catch (Exception ex)
		{
			log.debug("Could not queue chat guidance message: {}", ex.getMessage());
		}
	}

	/**
	 * Posts the exact Zoinkwiz/quest-helper PR #2756 PluginMessage payload onto RuneLite's EventBus.
	 */
	public boolean postPr2756StartMessage(String helperDisplayName)
	{
		if (eventBus == null || helperDisplayName == null || helperDisplayName.trim().isEmpty())
		{
			return false;
		}
		try
		{
			Map<String, Object> data = new HashMap<>();
			data.put("quest", helperDisplayName);
			data.put("source", QuestCompatibilityService.SOURCE_PLUGIN_NAME);
			eventBus.post(new PluginMessage(
				QuestCompatibilityService.QUEST_HELPER_NAMESPACE,
				QuestCompatibilityService.START_MESSAGE_NAME,
				data
			));
			log.info("Posted Quest Helper PluginMessage start request for '{}'", helperDisplayName);
			return true;
		}
		catch (Exception ex)
		{
			log.warn("Failed posting PluginMessage for '{}': {}", helperDisplayName, ex.getMessage());
			return false;
		}
	}

	/**
	 * Handles inbound PR #2846 Quest Helper selection broadcasts ("questhelper" / "selected").
	 */
	public void handleIncomingPluginMessage(PluginMessage event)
	{
		if (event == null
			|| !QuestCompatibilityService.QUEST_HELPER_NAMESPACE.equals(event.getNamespace())
			|| !QuestCompatibilityService.SELECTED_MESSAGE_NAME.equals(event.getName()))
		{
			return;
		}

		compatibilityService.markOutboundSelectedConfirmed();
		Map<String, Object> data = event.getData();
		Object selectedObj = data != null ? data.get("quest") : null;
		String selectedQuest = selectedObj instanceof String ? (String) selectedObj : null;

		QuestHandoffState state = questStateManager.getState();
		if (!state.isActive())
		{
			return;
		}

		if (selectedQuest == null || selectedQuest.isEmpty())
		{
			// Player manually closed/cancelled Quest Helper while handoff was active
			log.info("Quest Helper broadcast cleared selection; resuming Ironman Helper overlays.");
			cancelHandoff("Quest Helper was closed manually. Resumed Ironman Helper.");
		}
		else if (selectedQuest.equalsIgnoreCase(state.getQuestHelperDisplayName()))
		{
			compatibilityService.markInboundPluginMessageConfirmed();
			questStateManager.updateConfirmed("Quest Helper active for: " + selectedQuest);
			notifyStateChanged();
		}
	}

	/**
	 * Detects PR #2756's official chat confirmation line:
	 * "Quest Helper for <quest> started, requested by Mootrius Ironman Helper."
	 */
	public void handleGameChatMessage(String cleanMessage)
	{
		if (cleanMessage == null || cleanMessage.isEmpty())
		{
			return;
		}
		QuestHandoffState state = questStateManager.getState();
		if (!state.isActive())
		{
			return;
		}
		String expectedPrefix = "Quest Helper for " + state.getQuestHelperDisplayName() + " started, requested by "
			+ QuestCompatibilityService.SOURCE_PLUGIN_NAME;
		if (cleanMessage.contains(expectedPrefix))
		{
			compatibilityService.markInboundPluginMessageConfirmed();
			questStateManager.updateConfirmed("Automatic handoff confirmed by Quest Helper (PR #2756): "
				+ state.getQuestHelperDisplayName());
			notifyStateChanged();
		}
	}

	/**
	 * Periodic tick check (called on RuneLite client thread) that:
	 * 1. Detects official quest/diary completion and automatically returns to the Ironman guide.
	 * 2. Transitions unconfirmed PluginMessage requests after 2.5s cleanly into Assisted Handoff status
	 *    so the player immediately knows if their Quest Helper build lacks PR #2756.
	 */
	public boolean pollActiveHandoffOnClientThread()
	{
		QuestHandoffState state = questStateManager.getState();
		if (!state.isActive())
		{
			return false;
		}

		// Check completion via official RuneLite Quest / Varbit API
		if (completionListener.isTrackedObjectiveCompleted(state))
		{
			completeActiveHandoffAndResumeGuide(state);
			return true;
		}

		// Transition unacknowledged PR #2756 request to clear Assisted Handoff guidance after timeout
		if (!state.isConfirmedByQuestHelper()
			&& QuestIntegrationMode.PLUGIN_MESSAGE_PR2756.name().equals(state.getIntegrationMode())
				|| (!state.isConfirmedByQuestHelper()
					&& state.getStatusMessage() != null
					&& state.getStatusMessage().startsWith("Requesting Quest Helper")
					&& (System.currentTimeMillis() - state.getStartedAtEpochMs()) >= CONFIRMATION_TIMEOUT_MS))
		{
			questStateManager.updateStatus(
				QuestIntegrationMode.ASSISTED_FALLBACK,
				"Assisted Handoff: Select '" + state.getQuestHelperDisplayName()
					+ "' in Quest Helper (or start the quest in-game with Quest Helper Auto-Start). "
					+ "Ironman overlays are paused and progress will resume automatically upon completion."
			);
			notifyStateChanged();
		}

		return false;
	}

	/**
	 * Called after login, reconnect, or client restart to reconcile a persisted handoff state
	 * against live account quest progress.
	 */
	public void reconcileAfterLoginOnClientThread()
	{
		QuestHandoffState state = questStateManager.getState();
		if (!state.isActive())
		{
			return;
		}

		if (completionListener.isTrackedObjectiveCompleted(state))
		{
			log.info("Detected that handed-off quest '{}' finished while offline/reconnecting; advancing guide.",
				state.getQuestHelperDisplayName());
			completeActiveHandoffAndResumeGuide(state);
			return;
		}

		// Still in progress: re-issue PR #2756 message if Quest Helper is enabled so user resumes seamlessly
		if (compatibilityService.isQuestHelperEnabled() && state.getQuestHelperDisplayName() != null)
		{
			postPr2756StartMessage(state.getQuestHelperDisplayName());
			questStateManager.updateStatus(
				compatibilityService.isConfirmedInboundPluginMessageSupport()
					? QuestIntegrationMode.PLUGIN_MESSAGE_PR2756
					: QuestIntegrationMode.ASSISTED_FALLBACK,
				"Recovered active quest handoff after restart/relog: " + state.getQuestHelperDisplayName()
			);
			notifyStateChanged();
		}
	}

	/**
	 * Manually cancels an active handoff and restores Ironman Helper overlays & panel.
	 */
	public void cancelHandoff(String reason)
	{
		QuestHandoffState prev = questStateManager.clearHandoff();
		if (prev.isActive())
		{
			log.info("Cancelled Quest Helper handoff for '{}': {}", prev.getQuestHelperDisplayName(), reason);
			notifyStateChanged();
		}
	}

	private void completeActiveHandoffAndResumeGuide(QuestHandoffState completedState)
	{
		log.info("Quest/Diary '{}' completed! Restoring Ironman Helper and advancing guide.",
			completedState.getQuestHelperDisplayName());

		String stepId = completedState.getStepId();
		questStateManager.clearHandoff();

		AccountProgress progress = progressManager.getActiveProgress();
		if (stepId != null)
		{
			stepManager.markStepCompletedAndAdvance(progress, stepId);
			progressManager.saveActiveProgress();
		}

		notifyStateChanged();
		if (onRestorePanelCallback != null && (config == null || config.autoReopenPanelAfterQuest()))
		{
			onRestorePanelCallback.run();
		}

		// Handle consecutive quests cleanly if auto-handoff is enabled
		if (config != null && config.autoLaunchQuestHelper())
		{
			GuideStep nextStep = stepManager.getCurrentStep(progress);
			if (nextStep != null && nextStep.isQuestOrDiaryHelperStep() && !nextStep.getId().equals(stepId))
			{
				startQuestStep(nextStep, false);
			}
		}
	}

	public Optional<GuideStep> getHandoffStep()
	{
		QuestHandoffState state = questStateManager.getState();
		if (!state.isActive() || state.getStepId() == null)
		{
			return Optional.empty();
		}
		return guideManager.getStepById(state.getStepId());
	}

	private void copyToClipboardSafely(String text)
	{
		try
		{
			if (!java.awt.GraphicsEnvironment.isHeadless())
			{
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
			}
		}
		catch (Exception ex)
		{
			log.debug("Clipboard copy skipped: {}", ex.getMessage());
		}
	}

	private void notifyStateChanged()
	{
		if (onStateChangedCallback != null)
		{
			onStateChangedCallback.run();
		}
	}

	public static class HandoffResult
	{
		public enum Status
		{
			STARTED,
			ALREADY_COMPLETED,
			BLOCKED_PREREQUISITES,
			UNAVAILABLE,
			IGNORED
		}

		private final Status status;
		private final QuestIntegrationMode mode;
		private final String helperName;
		private final String message;

		private HandoffResult(Status status, QuestIntegrationMode mode, String helperName, String message)
		{
			this.status = status;
			this.mode = mode;
			this.helperName = helperName;
			this.message = message;
		}

		public static HandoffResult started(QuestIntegrationMode mode, String helperName, String msg)
		{
			return new HandoffResult(Status.STARTED, mode, helperName, msg);
		}

		public static HandoffResult alreadyCompleted(String msg)
		{
			return new HandoffResult(Status.ALREADY_COMPLETED, null, null, msg);
		}

		public static HandoffResult blockedPrerequisites(String msg)
		{
			return new HandoffResult(Status.BLOCKED_PREREQUISITES, null, null, msg);
		}

		public static HandoffResult unavailable(QuestIntegrationMode mode, String msg)
		{
			return new HandoffResult(Status.UNAVAILABLE, mode, null, msg);
		}

		public static HandoffResult ignored(String msg)
		{
			return new HandoffResult(Status.IGNORED, null, null, msg);
		}

		public Status getStatus()
		{
			return status;
		}

		public QuestIntegrationMode getMode()
		{
			return mode;
		}

		public String getHelperName()
		{
			return helperName;
		}

		public String getMessage()
		{
			return message;
		}
	}
}
