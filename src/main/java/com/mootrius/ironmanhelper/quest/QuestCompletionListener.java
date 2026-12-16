package com.mootrius.ironmanhelper.quest;

import com.mootrius.ironmanhelper.model.QuestHandoffState;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.QuestState;

/**
 * Monitors official RuneLite quest and achievement diary completion states during an active
 * Quest Helper handoff so the Ironman guide can resume automatically upon completion.
 */
@Singleton
public class QuestCompletionListener
{
	private final RequirementEvaluator requirementEvaluator;

	@Inject
	public QuestCompletionListener(RequirementEvaluator requirementEvaluator)
	{
		this.requirementEvaluator = requirementEvaluator;
	}

	/**
	 * Checks whether the currently tracked handoff target (quest or diary) is now completed.
	 * Must be called on the RuneLite client thread.
	 */
	public boolean isTrackedObjectiveCompleted(QuestHandoffState state)
	{
		if (state == null || !state.isActive())
		{
			return false;
		}
		if (state.getQuestEnumName() != null && !state.getQuestEnumName().isEmpty())
		{
			return requirementEvaluator.getQuestState(state.getQuestEnumName()) == QuestState.FINISHED;
		}
		if (state.getDiaryVarbitName() != null && !state.getDiaryVarbitName().isEmpty())
		{
			return requirementEvaluator.isDiaryCompleted(state.getDiaryVarbitName());
		}
		return false;
	}

	/**
	 * Returns current official QuestState for the tracked quest, or null if this handoff tracks a diary or non-enum helper.
	 */
	public QuestState getTrackedQuestState(QuestHandoffState state)
	{
		if (state == null || state.getQuestEnumName() == null || state.getQuestEnumName().isEmpty())
		{
			return null;
		}
		return requirementEvaluator.getQuestState(state.getQuestEnumName());
	}
}
