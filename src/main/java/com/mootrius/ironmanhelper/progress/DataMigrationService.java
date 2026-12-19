package com.mootrius.ironmanhelper.progress;

import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import java.util.Iterator;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

/**
 * Handles schema and guide-version migrations cleanly without losing player progress.
 */
@Slf4j
@Singleton
public class DataMigrationService
{
	private final GuideManager guideManager;

	@Inject
	public DataMigrationService(GuideManager guideManager)
	{
		this.guideManager = guideManager;
	}

	/**
	 * Migrates an AccountProgress instance to the current dataVersion and active guideVersion.
	 * Returns true if any migration modifications were applied.
	 */
	public boolean migrateIfNeeded(AccountProgress progress)
	{
		if (progress == null)
		{
			return false;
		}
		boolean modified = false;
		String targetGuideVersion = guideManager.getGuideVersion();

		if (progress.getDataVersion() < AccountProgress.CURRENT_DATA_VERSION)
		{
			log.info("Migrating AccountProgress dataVersion {} -> {}",
				progress.getDataVersion(), AccountProgress.CURRENT_DATA_VERSION);
			progress.setDataVersion(AccountProgress.CURRENT_DATA_VERSION);
			modified = true;
		}

		// Ensure collections and handoff state are never null after deserializing older saves
		progress.getCompletedStepIdsSafe();
		progress.getSkippedStepIdsSafe();
		progress.getCompletedSubObjectivesSafe();
		progress.getQuestHandoffStateSafe();

		// Remap relocated step IDs seamlessly without losing user progress
		if (progress.getCompletedStepIdsSafe().remove("ch18_quest_cape"))
		{
			progress.getCompletedStepIdsSafe().add("ch17_quest_cape");
			modified = true;
		}
		if ("ch18_quest_cape".equals(progress.getCurrentStepId()))
		{
			progress.setCurrentStepId("ch17_quest_cape");
			progress.setCurrentChapterId("ch17");
			modified = true;
		}
		if ("ch11_s208".equals(progress.getCurrentStepId()))
		{
			progress.setCurrentStepId("ch11_s209");
			progress.setCurrentChapterId("ch11");
			modified = true;
		}

		if (progress.getGuideVersion() == null || !progress.getGuideVersion().equals(targetGuideVersion))
		{
			log.info("Migrating profile '{}' from guide version '{}' to '{}'",
				progress.getProfileKey(), progress.getGuideVersion(), targetGuideVersion);

			// Prune any orphaned step IDs that no longer exist in the new guide version
			Iterator<String> compIt = progress.getCompletedStepIdsSafe().iterator();
			while (compIt.hasNext())
			{
				if (guideManager.getStepById(compIt.next()).isEmpty())
				{
					compIt.remove();
				}
			}
			Iterator<String> skipIt = progress.getSkippedStepIdsSafe().iterator();
			while (skipIt.hasNext())
			{
				if (guideManager.getStepById(skipIt.next()).isEmpty())
				{
					skipIt.remove();
				}
			}

			// Repair current step pointer if it was removed or renamed
			if (progress.getCurrentStepId() == null || guideManager.getStepById(progress.getCurrentStepId()).isEmpty())
			{
				GuideStep fallback = findFirstUncompletedStep(progress);
				progress.setCurrentStepId(fallback.getId());
				progress.setCurrentChapterId(fallback.getChapterId());
			}
			else
			{
				GuideStep cur = guideManager.getStepById(progress.getCurrentStepId()).get();
				progress.setCurrentChapterId(cur.getChapterId());
			}

			progress.setGuideVersion(targetGuideVersion);
			modified = true;
		}

		return modified;
	}

	private GuideStep findFirstUncompletedStep(AccountProgress progress)
	{
		for (GuideStep step : guideManager.getAllSteps())
		{
			if (!progress.getCompletedStepIdsSafe().contains(step.getId())
				&& !progress.getSkippedStepIdsSafe().contains(step.getId()))
			{
				return step;
			}
		}
		return guideManager.getFirstStep();
	}
}
