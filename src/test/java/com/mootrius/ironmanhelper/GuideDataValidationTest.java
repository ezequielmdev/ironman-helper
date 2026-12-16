package com.mootrius.ironmanhelper;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.guide.GuideLoader;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.model.GuideChapter;
import com.mootrius.ironmanhelper.model.GuideDocument;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

import static org.junit.Assert.*;

public class GuideDataValidationTest
{
	private GuideManager guideManager;
	private RequirementEvaluator requirementEvaluator;

	@Before
	public void setUp()
	{
		GuideLoader loader = new GuideLoader(new Gson());
		guideManager = new GuideManager(loader);
		guideManager.load();

		Client mockClient = Mockito.mock(Client.class);
		requirementEvaluator = new RequirementEvaluator(
			mockClient,
			new InventoryService(mockClient),
			new BankService()
		);
	}

	@Test
	public void testGuideLoadsAll15ChaptersAndValidMetadata()
	{
		GuideDocument doc = guideManager.getDocument();
		assertNotNull(doc);
		assertEquals("Mootrius Ironman Guide", doc.getTitle());
		assertEquals("Mootrius", doc.getAuthor());
		assertTrue(doc.getSourceUrl().contains("Guide:Mootrius_Ironman_Guide"));
		assertTrue(doc.getLicense().contains("CC BY-NC-SA 3.0"));
		assertEquals(19, doc.getChaptersOrEmpty().size());
		assertTrue("Expected 270+ structured steps", doc.getStepsOrEmpty().size() >= 270);
		assertEquals(doc.getTotalSteps(), doc.getStepsOrEmpty().size());
	}

	@Test
	public void testUniqueStepIdsAndSequentialNextLinks()
	{
		List<GuideStep> steps = guideManager.getAllSteps();
		Set<String> seenIds = new HashSet<>();

		for (int i = 0; i < steps.size(); i++)
		{
			GuideStep step = steps.get(i);
			assertNotNull("Step ID missing at index " + i, step.getId());
			assertTrue("Duplicate step ID: " + step.getId(), seenIds.add(step.getId()));
			assertNotNull("Title missing on " + step.getId(), step.getTitle());
			assertFalse("Empty title on " + step.getId(), step.getTitle().trim().isEmpty());
			assertNotNull("Wiki URL missing on " + step.getId(), step.getWikiUrl());

			if (i < steps.size() - 1)
			{
				assertEquals("Broken nextStepId link at " + step.getId(),
					steps.get(i + 1).getId(), step.getNextStepId());
			}
			else
			{
				assertNull("Last step should have null nextStepId", step.getNextStepId());
			}
		}
	}

	@Test
	public void testAllMappedRuneLiteQuestsAndSkillsAreValidEnums()
	{
		int questCount = 0;
		for (GuideStep step : guideManager.getAllSteps())
		{
			if (step.getQuestName() != null && !step.getQuestName().isEmpty())
			{
				Quest resolved = requirementEvaluator.resolveQuest(step.getQuestName());
				assertNotNull("Unresolvable RuneLite Quest enum '" + step.getQuestName()
					+ "' on step " + step.getId() + " (" + step.getTitle() + ")", resolved);
				questCount++;
			}
			for (String skill : step.getSkillRequirementsOrEmpty().keySet())
			{
				Skill resolved = requirementEvaluator.resolveSkill(skill);
				assertNotNull("Unresolvable skillRequirement '" + skill + "' on " + step.getId(), resolved);
			}
			for (String skill : step.getTargetSkillsOrEmpty().keySet())
			{
				Skill resolved = requirementEvaluator.resolveSkill(skill);
				assertNotNull("Unresolvable targetSkill '" + skill + "' on " + step.getId(), resolved);
			}
		}
		assertTrue("Expected at least 100 mapped RuneLite quests", questCount >= 100);
	}

	@Test
	public void testChapterStepReferencesAndSearch()
	{
		int referencedSteps = 0;
		for (GuideChapter chapter : guideManager.getChapters())
		{
			List<GuideStep> chSteps = guideManager.getStepsForChapter(chapter.getId());
			assertFalse("Chapter has no steps: " + chapter.getTitle(), chSteps.isEmpty());
			assertFalse("Missing EN title on chapter " + chapter.getNumber(), chapter.getLocalizedTitle(GuideLanguage.EN).isEmpty());
			assertFalse("Missing ES title on chapter " + chapter.getNumber(), chapter.getLocalizedTitle(GuideLanguage.ES).isEmpty());
			assertFalse("Missing PT-BR title on chapter " + chapter.getNumber(), chapter.getLocalizedTitle(GuideLanguage.PT_BR).isEmpty());
			referencedSteps += chSteps.size();
		}
		assertEquals(guideManager.getAllSteps().size(), referencedSteps);

		List<GuideStep> soteMatches = guideManager.searchSteps("Song of the Elves");
		assertFalse(soteMatches.isEmpty());

		List<GuideStep> sailingMatches = guideManager.searchSteps("Pandemonium");
		assertFalse(sailingMatches.isEmpty());
	}
}
