package com.mootrius.ironmanhelper.progress;

import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.CompletionCondition;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.SyncRecommendation;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import com.mootrius.ironmanhelper.state.StepEvaluator;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Analyzes an existing Ironman account (such as CK8 or Iron GyomeiH) using verifiable
 * RuneLite API data (completed quests, completed diaries, real skill levels) to suggest
 * a safe starting checkpoint without falsely marking unverified historical steps as complete.
 */
@Singleton
public class GuideSyncService
{
	private final GuideManager guideManager;
	private final RequirementEvaluator requirementEvaluator;
	private final StepEvaluator stepEvaluator;

	@Inject
	public GuideSyncService(
		GuideManager guideManager,
		RequirementEvaluator requirementEvaluator,
		StepEvaluator stepEvaluator)
	{
		this.guideManager = guideManager;
		this.requirementEvaluator = requirementEvaluator;
		this.stepEvaluator = stepEvaluator;
	}

	/**
	 * Performs a read-only analysis of the logged-in account and returns a SyncRecommendation.
	 * Must be called on the RuneLite client thread.
	 */
	public SyncRecommendation analyzeAccount(String accountName, AccountProgress currentProgress)
	{
		SyncRecommendation rec = new SyncRecommendation();
		rec.setAccountName(accountName != null ? accountName : "Unknown");

		List<GuideStep> allSteps = guideManager.getAllSteps();
		rec.setTotalStepsAnalyzed(allSteps.size());

		int highestVerifiedIndex = -1;

		for (int i = 0; i < allSteps.size(); i++)
		{
			GuideStep step = allSteps.get(i);
			CompletionCondition cond = step.getCompletionCondition();
			if (cond == null || cond.getType() == null)
			{
				continue;
			}

			String type = cond.getType();
			// Strictly verifiable historical state: quests, diaries, and real skill levels
			if ("QUEST_COMPLETE".equals(type))
			{
				if (cond.getQuest() != null && requirementEvaluator.isQuestCompleted(cond.getQuest()))
				{
					rec.getVerifiedCompletedStepIds().add(step.getId());
					rec.getVerifiedCompletedQuests().add(step.getQuestHelperName() != null
						? step.getQuestHelperName() : step.getTitle());
					highestVerifiedIndex = Math.max(highestVerifiedIndex, i);
				}
			}
			else if ("DIARY_COMPLETE".equals(type))
			{
				if (cond.getDiaryVarbit() != null && requirementEvaluator.isDiaryCompleted(cond.getDiaryVarbit()))
				{
					rec.getVerifiedCompletedStepIds().add(step.getId());
					highestVerifiedIndex = Math.max(highestVerifiedIndex, i);
				}
			}
			else if ("VARBIT_MIN".equals(type))
			{
				if (requirementEvaluator.meetsVarbitMin(cond.getVarbitId(), cond.getMinValue()))
				{
					rec.getVerifiedCompletedStepIds().add(step.getId());
					highestVerifiedIndex = Math.max(highestVerifiedIndex, i);
				}
			}
			else if ("SKILL_LEVEL".equals(type))
			{
				if (stepEvaluator.isStepProvablyComplete(step, currentProgress))
				{
					rec.getVerifiedCompletedStepIds().add(step.getId());
					highestVerifiedIndex = Math.max(highestVerifiedIndex, i);
				}
			}
			else if ("ITEM_OWNED".equals(type) || "COMPOSITE_ALL".equals(type))
			{
				// Only mark verified if provably owned right now; never guess from missing bank data
				if (stepEvaluator.isStepProvablyComplete(step, currentProgress))
				{
					rec.getVerifiedCompletedStepIds().add(step.getId());
					highestVerifiedIndex = Math.max(highestVerifiedIndex, i);
				}
			}
		}

		// Steps before highestVerifiedIndex that are NOT directly verifiable (e.g. "Bank everything",
		// "Buy staff of air") are marked as POTENTIALLY completed — never auto-checked without player consent!
		for (int i = 0; i < highestVerifiedIndex; i++)
		{
			GuideStep step = allSteps.get(i);
			if (!rec.getVerifiedCompletedStepIds().contains(step.getId()))
			{
				rec.getPotentiallyCompletedStepIds().add(step.getId());
			}
		}

		// Recommend the first step that is neither verified-complete nor strictly superseded by a later verified chapter
		GuideStep recommended = findRecommendedStartStep(allSteps, rec);
		rec.setRecommendedStartStepId(recommended.getId());
		rec.setRecommendedStartStepTitle(recommended.getTitle());
		rec.setRecommendedChapterTitle(recommended.getChapterTitle());
		return rec;
	}

	/**
	 * Applies the verified sync results to AccountProgress.
	 * Only marks potentially completed earlier steps if the user explicitly opted in.
	 */
	public void applySync(AccountProgress progress, SyncRecommendation recommendation, boolean markEarlierPotentialAsSkipped)
	{
		if (progress == null || recommendation == null)
		{
			return;
		}
		progress.getCompletedStepIdsSafe().addAll(recommendation.getVerifiedCompletedStepIds());
		if (markEarlierPotentialAsSkipped)
		{
			progress.getSkippedStepIdsSafe().addAll(recommendation.getPotentiallyCompletedStepIds());
		}

		if (recommendation.getRecommendedStartStepId() != null)
		{
			guideManager.getStepById(recommendation.getRecommendedStartStepId()).ifPresent(step -> {
				progress.setCurrentStepId(step.getId());
				progress.setCurrentChapterId(step.getChapterId());
			});
		}
		progress.setSyncedInitially(true);
		progress.setLastUpdatedEpochMs(System.currentTimeMillis());
	}

	private GuideStep findRecommendedStartStep(List<GuideStep> allSteps, SyncRecommendation rec)
	{
		// Find first step whose verifiable completion is false AND is not purely an early manual step
		// when a player has already progressed significantly past Chapter 1
		for (GuideStep step : allSteps)
		{
			if (rec.getVerifiedCompletedStepIds().contains(step.getId()))
			{
				continue;
			}
			CompletionCondition cond = step.getCompletionCondition();
			boolean isVerifiable = cond != null && !"MANUAL".equals(cond.getType());
			if (isVerifiable)
			{
				return step;
			}
			// If no verifiable steps are completed yet, start from the very first step
			if (rec.getVerifiedCompletedStepIds().isEmpty())
			{
				return step;
			}
		}
		return allSteps.get(allSteps.size() - 1);
	}
}
