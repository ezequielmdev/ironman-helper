package com.mootrius.ironmanhelper.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
public class PreparationSummary
{
	private final int stepsLookedAhead;
	private final List<ConsolidatedItem> requiredItems = new ArrayList<>();
	private final List<ConsolidatedItem> missingItems = new ArrayList<>();
	private final List<ConsolidatedItem> preserveItems = new ArrayList<>();
	private final Map<String, Integer> upcomingSkillGoals = new LinkedHashMap<>();
	private final List<SkillGoalStatus> upcomingSkillStatuses = new ArrayList<>();
	private final List<String> upcomingQuests = new ArrayList<>();
	private final List<QuestGoalStatus> upcomingQuestStatuses = new ArrayList<>();
	private String nextQuestTitle;
	private boolean nextQuestCompleted;
	private final List<String> nextQuestPrerequisites = new ArrayList<>();
	private final List<PrerequisiteStatus> nextQuestPrerequisiteStatuses = new ArrayList<>();

	@Data
	public static class ConsolidatedItem
	{
		private final String name;
		private final int itemId;
		private int totalQuantity;
		private int onPlayerQuantity;
		private int bankQuantity;
		private int availableQuantity;
		private boolean bankFresh;
		private boolean preserveForLater;
		private final List<String> usedInSteps = new ArrayList<>();

		public int getMissingQuantity()
		{
			return Math.max(0, totalQuantity - availableQuantity);
		}

		public boolean isSatisfied()
		{
			return availableQuantity >= totalQuantity;
		}

		public boolean isSatisfiedFromBank()
		{
			return !isSatisfiedOnPlayer() && bankFresh && (onPlayerQuantity + bankQuantity) >= totalQuantity;
		}

		public boolean isSatisfiedOnPlayer()
		{
			return onPlayerQuantity >= totalQuantity;
		}
	}

	@Data
	@AllArgsConstructor
	public static class SkillGoalStatus
	{
		private final String skillName;
		private final int targetLevel;
		private final int currentLevel;

		public boolean isMet()
		{
			return currentLevel >= targetLevel;
		}
	}

	@Data
	@AllArgsConstructor
	public static class QuestGoalStatus
	{
		private final String name;
		private final boolean completed;
	}

	@Data
	@AllArgsConstructor
	public static class PrerequisiteStatus
	{
		private final String label;
		private final boolean met;
		private final boolean fromBank;
	}
}
