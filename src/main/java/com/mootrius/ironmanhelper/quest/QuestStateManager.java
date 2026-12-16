package com.mootrius.ironmanhelper.quest;

import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.QuestHandoffState;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Manages persistence and lifecycle transitions of active Quest Helper handoff state,
 * ensuring exact recovery across disconnects, relogs, client restarts, and account switches.
 */
@Singleton
public class QuestStateManager
{
	private final ProgressManager progressManager;

	@Inject
	public QuestStateManager(ProgressManager progressManager)
	{
		this.progressManager = progressManager;
	}

	public QuestHandoffState getState()
	{
		AccountProgress progress = progressManager.getActiveProgress();
		return progress.getQuestHandoffStateSafe();
	}

	public boolean isHandoffActive()
	{
		return getState().isActive();
	}

	public boolean areOverlaysSuspended()
	{
		QuestHandoffState state = getState();
		return state.isActive() && state.isOverlaysSuspended();
	}

	public QuestHandoffState beginHandoff(
		GuideStep step,
		QuestIntegrationMode mode,
		boolean suspendOverlays,
		String statusMessage)
	{
		AccountProgress progress = progressManager.getActiveProgress();
		String diaryVarbit = step.getCompletionCondition() != null
			? step.getCompletionCondition().getDiaryVarbit()
			: null;

		QuestHandoffState state = QuestHandoffState.builder()
			.active(true)
			.integrationMode(mode.name())
			.stepId(step.getId())
			.returnStepId(step.getId())
			.questEnumName(step.getQuestName())
			.diaryVarbitName(diaryVarbit)
			.questHelperDisplayName(step.getQuestHelperName())
			.startedAtEpochMs(System.currentTimeMillis())
			.confirmedByQuestHelper(mode == QuestIntegrationMode.PLUGIN_MESSAGE_PR2756)
			.overlaysSuspended(suspendOverlays)
			.statusMessage(statusMessage)
			.build();

		progress.setQuestHandoffState(state);
		progressManager.saveActiveProgress();
		return state;
	}

	public void updateConfirmed(String statusMessage)
	{
		AccountProgress progress = progressManager.getActiveProgress();
		QuestHandoffState state = progress.getQuestHandoffStateSafe();
		if (state.isActive())
		{
			state.setConfirmedByQuestHelper(true);
			state.setIntegrationMode(QuestIntegrationMode.PLUGIN_MESSAGE_PR2756.name());
			state.setStatusMessage(statusMessage);
			progressManager.saveActiveProgress();
		}
	}

	public void updateStatus(QuestIntegrationMode mode, String statusMessage)
	{
		AccountProgress progress = progressManager.getActiveProgress();
		QuestHandoffState state = progress.getQuestHandoffStateSafe();
		if (state.isActive())
		{
			state.setIntegrationMode(mode.name());
			state.setStatusMessage(statusMessage);
			progressManager.saveActiveProgress();
		}
	}

	public QuestHandoffState clearHandoff()
	{
		AccountProgress progress = progressManager.getActiveProgress();
		QuestHandoffState previous = progress.getQuestHandoffStateSafe();
		progress.setQuestHandoffState(QuestHandoffState.inactive());
		progressManager.saveActiveProgress();
		return previous;
	}
}
