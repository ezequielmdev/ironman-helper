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
	private String titleDe;
	private String titleFr;
	private String titleNl;
	private String titleJa;
	private String description;
	private String descriptionPt;
	private String descriptionEs;
	private String descriptionDe;
	private String descriptionFr;
	private String descriptionNl;
	private String descriptionJa;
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
		if (language == null)
		{
			return title;
		}
		switch (language)
		{
			case PT_BR:
				return nonEmpty(titlePt, title);
			case ES:
				return nonEmpty(titleEs, title);
			case DE:
				return nonEmpty(titleDe, title);
			case FR:
				return nonEmpty(titleFr, title);
			case NL:
				return nonEmpty(titleNl, title);
			case JA:
				return nonEmpty(titleJa, title);
			default:
				return title;
		}
	}

	public String getLocalizedDescription(GuideLanguage language)
	{
		if (language == null)
		{
			return description;
		}
		switch (language)
		{
			case PT_BR:
				return nonEmpty(descriptionPt, description);
			case ES:
				return nonEmpty(descriptionEs, description);
			case DE:
				return nonEmpty(descriptionDe, description);
			case FR:
				return nonEmpty(descriptionFr, description);
			case NL:
				return nonEmpty(descriptionNl, description);
			case JA:
				return nonEmpty(descriptionJa, description);
			default:
				return description;
		}
	}

	private static String nonEmpty(String value, String fallback)
	{
		return value != null && !value.isEmpty() ? value : fallback;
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
