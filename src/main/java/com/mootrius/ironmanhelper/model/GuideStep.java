package com.mootrius.ironmanhelper.model;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GuideStep
{
	private String id;
	private int orderIndex;
	private String chapterId;
	private int chapterNumber;
	private String chapterTitle;
	private String subsectionTitle;
	private String title;
	private String titlePt;
	private String titleEs;
	private String description;
	private String descriptionPt;
	private String descriptionEs;
	private String objective;
	private StepType stepType;
	private String location;
	private StepCoordinate coordinates;
	private List<String> npcs;
	private List<String> objects;
	private List<ItemRequirementSpec> requiredItems;
	private List<ItemRequirementSpec> targetItems;
	private Map<String, Integer> skillRequirements;
	private Map<String, Integer> targetSkills;
	private List<String> questRequirements;
	private String questName;
	private String questHelperName;
	private List<String> dependencies;
	private List<SubObjective> subObjectives;
	private CompletionCondition completionCondition;
	private String nextStepId;
	private String wikiUrl;
	private String notes;

	public String getLocalizedTitle(GuideLanguage language)
	{
		if (language == GuideLanguage.PT_BR && titlePt != null && !titlePt.isEmpty())
		{
			return titlePt;
		}
		if (language == GuideLanguage.ES && titleEs != null && !titleEs.isEmpty())
		{
			return titleEs;
		}
		return title;
	}

	public String getLocalizedDescription(GuideLanguage language)
	{
		if (language == GuideLanguage.PT_BR && descriptionPt != null && !descriptionPt.isEmpty())
		{
			return descriptionPt;
		}
		if (language == GuideLanguage.ES && descriptionEs != null && !descriptionEs.isEmpty())
		{
			return descriptionEs;
		}
		return description;
	}

	public boolean isQuestOrDiaryHelperStep()
	{
		return (questHelperName != null && !questHelperName.isEmpty())
			|| (questName != null && !questName.isEmpty())
			|| stepType == StepType.QUEST
			|| stepType == StepType.DIARY;
	}

	public List<String> getNpcsOrEmpty()
	{
		return npcs != null ? npcs : Collections.emptyList();
	}

	public List<String> getObjectsOrEmpty()
	{
		return objects != null ? objects : Collections.emptyList();
	}

	public List<ItemRequirementSpec> getRequiredItemsOrEmpty()
	{
		return requiredItems != null ? requiredItems : Collections.emptyList();
	}

	public List<ItemRequirementSpec> getTargetItemsOrEmpty()
	{
		return targetItems != null ? targetItems : Collections.emptyList();
	}

	public Map<String, Integer> getSkillRequirementsOrEmpty()
	{
		return skillRequirements != null ? skillRequirements : Collections.emptyMap();
	}

	public Map<String, Integer> getTargetSkillsOrEmpty()
	{
		return targetSkills != null ? targetSkills : Collections.emptyMap();
	}

	public List<String> getQuestRequirementsOrEmpty()
	{
		return questRequirements != null ? questRequirements : Collections.emptyList();
	}

	public List<SubObjective> getSubObjectivesOrEmpty()
	{
		return subObjectives != null ? subObjectives : Collections.emptyList();
	}
}
