package com.mootrius.ironmanhelper.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
public class RequirementCheckResult
{
	private final Map<String, SkillCheck> skills = new LinkedHashMap<>();
	private final Map<String, Boolean> quests = new LinkedHashMap<>();
	private final List<ItemCheck> items = new ArrayList<>();

	public boolean areAllSkillAndQuestRequirementsMet()
	{
		for (SkillCheck check : skills.values())
		{
			if (!check.isMet())
			{
				return false;
			}
		}
		for (Boolean met : quests.values())
		{
			if (!Boolean.TRUE.equals(met))
			{
				return false;
			}
		}
		return true;
	}

	public boolean areAllItemsAvailableOnPlayer()
	{
		for (ItemCheck ic : items)
		{
			if (ic.getOnPlayerCount() < ic.getRequiredQuantity())
			{
				return false;
			}
		}
		return true;
	}

	@Data
	public static class SkillCheck
	{
		private final String skillName;
		private final int requiredLevel;
		private final int currentLevel;

		public boolean isMet()
		{
			return currentLevel >= requiredLevel;
		}
	}

	@Data
	public static class ItemCheck
	{
		private final String itemName;
		private final int itemId;
		private final int requiredQuantity;
		private final int onPlayerCount;
		private final int bankObservedCount;
		private final boolean bankFresh;
		private final boolean preserveForLater;

		public boolean isMetOnPlayer()
		{
			return onPlayerCount >= requiredQuantity;
		}

		public boolean isMetIncludingBank()
		{
			return bankFresh && (onPlayerCount + bankObservedCount) >= requiredQuantity;
		}
	}
}
