package com.mootrius.ironmanhelper.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CompletionCondition
{
	private String type; // QUEST_COMPLETE, DIARY_COMPLETE, VARBIT_MIN, SKILL_LEVEL, ITEM_OWNED, SUB_OBJECTIVES, COMPOSITE_ALL, MANUAL
	private String quest;
	private String diaryVarbit;
	private Integer varbitId;
	private Integer minValue;
	private Map<String, Integer> skills;
	private List<ItemRequirementSpec> items;

	public CompletionCondition(
		String type,
		String quest,
		String diaryVarbit,
		Map<String, Integer> skills,
		List<ItemRequirementSpec> items)
	{
		this.type = type;
		this.quest = quest;
		this.diaryVarbit = diaryVarbit;
		this.skills = skills;
		this.items = items;
	}

	public Map<String, Integer> getSkillsOrEmpty()
	{
		return skills != null ? skills : Collections.emptyMap();
	}

	public List<ItemRequirementSpec> getItemsOrEmpty()
	{
		return items != null ? items : Collections.emptyList();
	}
}
