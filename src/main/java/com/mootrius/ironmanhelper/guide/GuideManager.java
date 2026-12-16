package com.mootrius.ironmanhelper.guide;

import com.mootrius.ironmanhelper.model.GuideChapter;
import com.mootrius.ironmanhelper.model.GuideDocument;
import com.mootrius.ironmanhelper.model.GuideStep;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Provides fast indexed access, chapter lookup, and full-text search across the Mootrius guide.
 */
@Singleton
public class GuideManager
{
	private final GuideLoader guideLoader;
	private GuideDocument document;
	private final Map<String, GuideChapter> chaptersById = new LinkedHashMap<>();
	private final Map<String, GuideStep> stepsById = new LinkedHashMap<>();
	private final List<GuideStep> orderedSteps = new ArrayList<>();
	private final Map<String, Integer> stepIndexById = new LinkedHashMap<>();

	@Inject
	public GuideManager(GuideLoader guideLoader)
	{
		this.guideLoader = guideLoader;
	}

	public synchronized void load()
	{
		if (document != null)
		{
			return;
		}
		setDocument(guideLoader.loadDefaultGuide());
	}

	public synchronized void setDocument(GuideDocument doc)
	{
		this.document = doc;
		chaptersById.clear();
		stepsById.clear();
		orderedSteps.clear();
		stepIndexById.clear();

		for (GuideChapter chapter : doc.getChaptersOrEmpty())
		{
			chaptersById.put(chapter.getId(), chapter);
		}
		int idx = 0;
		for (GuideStep step : doc.getStepsOrEmpty())
		{
			stepsById.put(step.getId(), step);
			orderedSteps.add(step);
			stepIndexById.put(step.getId(), idx++);
		}
	}

	public GuideDocument getDocument()
	{
		ensureLoaded();
		return document;
	}

	public String getGuideVersion()
	{
		return getDocument().getGuideVersion();
	}

	public List<GuideChapter> getChapters()
	{
		ensureLoaded();
		return Collections.unmodifiableList(new ArrayList<>(chaptersById.values()));
	}

	public Optional<GuideChapter> getChapterById(String chapterId)
	{
		ensureLoaded();
		return Optional.ofNullable(chaptersById.get(chapterId));
	}

	public List<GuideStep> getAllSteps()
	{
		ensureLoaded();
		return Collections.unmodifiableList(orderedSteps);
	}

	public Optional<GuideStep> getStepById(String stepId)
	{
		ensureLoaded();
		if (stepId == null)
		{
			return Optional.empty();
		}
		return Optional.ofNullable(stepsById.get(stepId));
	}

	public GuideStep getFirstStep()
	{
		ensureLoaded();
		return orderedSteps.get(0);
	}

	public Optional<GuideStep> getNextStep(String currentStepId)
	{
		ensureLoaded();
		Integer idx = stepIndexById.get(currentStepId);
		if (idx == null || idx + 1 >= orderedSteps.size())
		{
			return Optional.empty();
		}
		return Optional.of(orderedSteps.get(idx + 1));
	}

	public Optional<GuideStep> getPreviousStep(String currentStepId)
	{
		ensureLoaded();
		Integer idx = stepIndexById.get(currentStepId);
		if (idx == null || idx - 1 < 0)
		{
			return Optional.empty();
		}
		return Optional.of(orderedSteps.get(idx - 1));
	}

	public int getStepIndex(String stepId)
	{
		ensureLoaded();
		return stepIndexById.getOrDefault(stepId, -1);
	}

	public List<GuideStep> getStepsForChapter(String chapterId)
	{
		ensureLoaded();
		GuideChapter chapter = chaptersById.get(chapterId);
		if (chapter == null)
		{
			return Collections.emptyList();
		}
		List<GuideStep> result = new ArrayList<>();
		for (String id : chapter.getStepIdsOrEmpty())
		{
			GuideStep step = stepsById.get(id);
			if (step != null)
			{
				result.add(step);
			}
		}
		return result;
	}

	public List<GuideStep> getUpcomingSteps(String startStepId, int maxSteps)
	{
		ensureLoaded();
		int idx = getStepIndex(startStepId);
		if (idx < 0)
		{
			idx = 0;
		}
		int end = Math.min(orderedSteps.size(), idx + Math.max(1, maxSteps));
		return new ArrayList<>(orderedSteps.subList(idx, end));
	}

	public List<GuideStep> searchSteps(String query)
	{
		ensureLoaded();
		if (query == null || query.trim().isEmpty())
		{
			return getAllSteps();
		}
		String q = query.trim().toLowerCase(Locale.ROOT);
		List<GuideStep> matches = new ArrayList<>();
		for (GuideStep step : orderedSteps)
		{
			if (contains(step.getTitle(), q)
				|| contains(step.getDescription(), q)
				|| contains(step.getChapterTitle(), q)
				|| contains(step.getSubsectionTitle(), q)
				|| contains(step.getLocation(), q)
				|| contains(step.getQuestHelperName(), q))
			{
				matches.add(step);
			}
		}
		return matches;
	}

	private boolean contains(String haystack, String needle)
	{
		return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needle);
	}

	private void ensureLoaded()
	{
		if (document == null)
		{
			load();
		}
	}
}
