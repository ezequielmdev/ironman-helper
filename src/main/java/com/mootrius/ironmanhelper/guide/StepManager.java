package com.mootrius.ironmanhelper.guide;

import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideChapter;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.StepStatus;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Manages active step navigation, completion/skip state mutations, and progress metrics
 * on top of the active AccountProgress object.
 */
@Singleton
public class StepManager
{
	private final GuideManager guideManager;

	@Inject
	public StepManager(GuideManager guideManager)
	{
		this.guideManager = guideManager;
	}

	public GuideStep getCurrentStep(AccountProgress progress)
	{
		if (progress != null && progress.getCurrentStepId() != null)
		{
			Optional<GuideStep> found = guideManager.getStepById(progress.getCurrentStepId());
			if (found.isPresent())
			{
				return found.get();
			}
		}
		GuideStep first = guideManager.getFirstStep();
		if (progress != null)
		{
			progress.setCurrentStepId(first.getId());
			progress.setCurrentChapterId(first.getChapterId());
		}
		return first;
	}

	public Optional<GuideStep> getNextStep(AccountProgress progress)
	{
		GuideStep current = getCurrentStep(progress);
		return guideManager.getNextStep(current.getId());
	}

	public GuideStep moveToStep(AccountProgress progress, String stepId)
	{
		GuideStep target = guideManager.getStepById(stepId)
			.orElseGet(guideManager::getFirstStep);
		progress.setCurrentStepId(target.getId());
		progress.setCurrentChapterId(target.getChapterId());
		progress.setLastUpdatedEpochMs(System.currentTimeMillis());
		return target;
	}

	public GuideStep advanceToNextIncomplete(AccountProgress progress)
	{
		GuideStep current = getCurrentStep(progress);
		List<GuideStep> all = guideManager.getAllSteps();
		int startIdx = guideManager.getStepIndex(current.getId());

		for (int i = startIdx + 1; i < all.size(); i++)
		{
			GuideStep candidate = all.get(i);
			if (!progress.getCompletedStepIdsSafe().contains(candidate.getId())
				&& !progress.getSkippedStepIdsSafe().contains(candidate.getId()))
			{
				return moveToStep(progress, candidate.getId());
			}
		}
		Optional<GuideStep> next = guideManager.getNextStep(current.getId());
		return next.map(step -> moveToStep(progress, step.getId())).orElse(current);
	}

	public GuideStep goNext(AccountProgress progress)
	{
		GuideStep current = getCurrentStep(progress);
		return guideManager.getNextStep(current.getId())
			.map(step -> moveToStep(progress, step.getId()))
			.orElse(current);
	}

	public GuideStep goPrevious(AccountProgress progress)
	{
		GuideStep current = getCurrentStep(progress);
		return guideManager.getPreviousStep(current.getId())
			.map(step -> moveToStep(progress, step.getId()))
			.orElse(current);
	}

	public GuideStep markStepCompletedAndAdvance(AccountProgress progress, String stepId)
	{
		progress.getCompletedStepIdsSafe().add(stepId);
		progress.getSkippedStepIdsSafe().remove(stepId);
		progress.setLastUpdatedEpochMs(System.currentTimeMillis());
		if (stepId.equals(progress.getCurrentStepId()))
		{
			return advanceToNextIncomplete(progress);
		}
		return getCurrentStep(progress);
	}

	public void setStepCompleted(AccountProgress progress, String stepId, boolean completed)
	{
		if (completed)
		{
			progress.getCompletedStepIdsSafe().add(stepId);
			progress.getSkippedStepIdsSafe().remove(stepId);
		}
		else
		{
			progress.getCompletedStepIdsSafe().remove(stepId);
		}
		progress.setLastUpdatedEpochMs(System.currentTimeMillis());
	}

	public GuideStep skipCurrentStep(AccountProgress progress)
	{
		GuideStep current = getCurrentStep(progress);
		progress.getSkippedStepIdsSafe().add(current.getId());
		progress.setLastUpdatedEpochMs(System.currentTimeMillis());
		return advanceToNextIncomplete(progress);
	}

	public void toggleSubObjective(AccountProgress progress, String stepId, String subObjectiveId, boolean completed)
	{
		Set<String> set = progress.getCompletedSubObjectivesSafe()
			.computeIfAbsent(stepId, k -> new LinkedHashSet<>());
		if (completed)
		{
			set.add(subObjectiveId);
		}
		else
		{
			set.remove(subObjectiveId);
		}
		progress.setLastUpdatedEpochMs(System.currentTimeMillis());
	}

	public boolean isSubObjectiveCompleted(AccountProgress progress, String stepId, String subObjectiveId)
	{
		Set<String> set = progress.getCompletedSubObjectivesSafe().get(stepId);
		return set != null && set.contains(subObjectiveId);
	}

	public StepStatus getStepStatus(AccountProgress progress, GuideStep step)
	{
		if (progress.getCompletedStepIdsSafe().contains(step.getId()))
		{
			return StepStatus.COMPLETED;
		}
		if (progress.getSkippedStepIdsSafe().contains(step.getId()))
		{
			return StepStatus.SKIPPED;
		}
		if (step.getId().equals(progress.getCurrentStepId()))
		{
			return StepStatus.IN_PROGRESS;
		}
		return StepStatus.AVAILABLE;
	}

	public double getOverallCompletionPercent(AccountProgress progress)
	{
		int total = guideManager.getAllSteps().size();
		if (total == 0)
		{
			return 0.0;
		}
		int done = 0;
		for (GuideStep step : guideManager.getAllSteps())
		{
			if (progress.getCompletedStepIdsSafe().contains(step.getId()))
			{
				done++;
			}
		}
		return (done * 100.0) / total;
	}

	public int getCompletedCount(AccountProgress progress)
	{
		int done = 0;
		for (GuideStep step : guideManager.getAllSteps())
		{
			if (progress.getCompletedStepIdsSafe().contains(step.getId()))
			{
				done++;
			}
		}
		return done;
	}

	public double getChapterCompletionPercent(AccountProgress progress, GuideChapter chapter)
	{
		List<String> stepIds = chapter.getStepIdsOrEmpty();
		if (stepIds.isEmpty())
		{
			return 0.0;
		}
		int done = 0;
		for (String id : stepIds)
		{
			if (progress.getCompletedStepIdsSafe().contains(id))
			{
				done++;
			}
		}
		return (done * 100.0) / stepIds.size();
	}
}
