package com.mootrius.ironmanhelper.progress;

import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.ItemRequirementSpec;
import com.mootrius.ironmanhelper.model.PreparationSummary;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Lookahead preparation planner that consolidates required items, missing materials,
 * items to preserve for later, future skill targets, and upcoming quest prerequisites,
 * evaluating each against live player skills, quests, inventory, equipment, and bank.
 */
@Singleton
public class PreparationManager
{
	private final GuideManager guideManager;
	private final InventoryService inventoryService;
	private final BankService bankService;
	private final RequirementEvaluator requirementEvaluator;

	@Inject
	public PreparationManager(
		GuideManager guideManager,
		InventoryService inventoryService,
		BankService bankService,
		RequirementEvaluator requirementEvaluator)
	{
		this.guideManager = guideManager;
		this.inventoryService = inventoryService;
		this.bankService = bankService;
		this.requirementEvaluator = requirementEvaluator;
	}

	public PreparationSummary buildPreparationSummary(AccountProgress progress, int lookaheadCount)
	{
		int count = Math.max(1, Math.min(25, lookaheadCount));
		PreparationSummary summary = new PreparationSummary(count);

		String startStepId = progress != null ? progress.getCurrentStepId() : guideManager.getFirstStep().getId();
		List<GuideStep> window = guideManager.getUpcomingSteps(startStepId, count);

		Map<String, PreparationSummary.ConsolidatedItem> itemsByKey = new LinkedHashMap<>();
		Map<String, Boolean> questCompletedMap = new LinkedHashMap<>();
		boolean bankFresh = bankService.isBankFresh();

		for (GuideStep step : window)
		{
			if (progress != null && progress.getCompletedStepIdsSafe().contains(step.getId()))
			{
				continue;
			}

			// Aggregate required items
			for (ItemRequirementSpec spec : step.getRequiredItemsOrEmpty())
			{
				String key = spec.getItemId() > 0 ? ("id:" + spec.getItemId()) : ("name:" + spec.getName().toLowerCase());
				PreparationSummary.ConsolidatedItem agg = itemsByKey.computeIfAbsent(key, k -> {
					PreparationSummary.ConsolidatedItem ci = new PreparationSummary.ConsolidatedItem(spec.getName(), spec.getItemId());
					int onPlayer = inventoryService.getOnPlayerCount(spec.getItemId());
					int inBank = bankFresh ? bankService.getObservedCount(spec.getItemId()) : 0;
					ci.setOnPlayerQuantity(onPlayer);
					ci.setBankQuantity(inBank);
					ci.setAvailableQuantity(onPlayer + inBank);
					ci.setBankFresh(bankFresh);
					return ci;
				});
				agg.setTotalQuantity(agg.getTotalQuantity() + Math.max(1, spec.getQuantity()));
				if (spec.isPreserveForLater())
				{
					agg.setPreserveForLater(true);
				}
				if (!agg.getUsedInSteps().contains(step.getTitle()))
				{
					agg.getUsedInSteps().add(step.getTitle());
				}
			}

			// Aggregate skill requirements & targets
			for (Map.Entry<String, Integer> sk : step.getSkillRequirementsOrEmpty().entrySet())
			{
				summary.getUpcomingSkillGoals().merge(sk.getKey(), sk.getValue(), Math::max);
			}
			for (Map.Entry<String, Integer> sk : step.getTargetSkillsOrEmpty().entrySet())
			{
				summary.getUpcomingSkillGoals().merge(sk.getKey(), sk.getValue(), Math::max);
			}

			// Upcoming quests / diaries
			if (step.isQuestOrDiaryHelperStep())
			{
				String qLabel = step.getQuestHelperName() != null ? step.getQuestHelperName() : step.getTitle();
				boolean stepQuestDone = isStepQuestOrDiaryCompleted(step);
				if (!questCompletedMap.containsKey(qLabel))
				{
					questCompletedMap.put(qLabel, stepQuestDone);
					summary.getUpcomingQuests().add(qLabel);
				}

				if (summary.getNextQuestTitle() == null)
				{
					summary.setNextQuestTitle(qLabel);
					summary.setNextQuestCompleted(stepQuestDone);

					for (Map.Entry<String, Integer> reqSk : step.getSkillRequirementsOrEmpty().entrySet())
					{
						int curLvl = requirementEvaluator != null ? requirementEvaluator.getSkillLevel(reqSk.getKey()) : 0;
						boolean met = curLvl >= reqSk.getValue();
						String label = "Skill: " + reqSk.getValue() + " " + reqSk.getKey()
							+ (curLvl > 0 ? " (seu: " + curLvl + ")" : "");
						summary.getNextQuestPrerequisites().add(label);
						summary.getNextQuestPrerequisiteStatuses().add(
							new PreparationSummary.PrerequisiteStatus(label, met, false));
					}
					for (String reqQ : step.getQuestRequirementsOrEmpty())
					{
						boolean met = requirementEvaluator != null && requirementEvaluator.isQuestCompleted(reqQ);
						String label = "Quest: " + reqQ;
						summary.getNextQuestPrerequisites().add(label);
						summary.getNextQuestPrerequisiteStatuses().add(
							new PreparationSummary.PrerequisiteStatus(label, met, false));
					}
					for (ItemRequirementSpec reqI : step.getRequiredItemsOrEmpty())
					{
						int qty = Math.max(1, reqI.getQuantity());
						int onPlayer = inventoryService.getOnPlayerCount(reqI.getItemId());
						int inBank = bankFresh ? bankService.getObservedCount(reqI.getItemId()) : 0;
						boolean metOnPlayer = onPlayer >= qty;
						boolean metInBank = !metOnPlayer && bankFresh && (onPlayer + inBank) >= qty;
						String label = "Item: " + qty + "x " + reqI.getName() + (metInBank ? " [Banco]" : "");
						summary.getNextQuestPrerequisites().add(label);
						summary.getNextQuestPrerequisiteStatuses().add(
							new PreparationSummary.PrerequisiteStatus(label, metOnPlayer || metInBank, metInBank));
					}
				}
			}
		}

		for (PreparationSummary.ConsolidatedItem item : itemsByKey.values())
		{
			summary.getRequiredItems().add(item);
			if (item.getMissingQuantity() > 0)
			{
				summary.getMissingItems().add(item);
			}
			if (item.isPreserveForLater())
			{
				summary.getPreserveItems().add(item);
			}
		}

		for (Map.Entry<String, Integer> sk : summary.getUpcomingSkillGoals().entrySet())
		{
			int cur = requirementEvaluator != null ? requirementEvaluator.getSkillLevel(sk.getKey()) : 0;
			summary.getUpcomingSkillStatuses().add(
				new PreparationSummary.SkillGoalStatus(sk.getKey(), sk.getValue(), cur));
		}

		for (Map.Entry<String, Boolean> q : questCompletedMap.entrySet())
		{
			summary.getUpcomingQuestStatuses().add(
				new PreparationSummary.QuestGoalStatus(q.getKey(), Boolean.TRUE.equals(q.getValue())));
		}

		return summary;
	}

	private boolean isStepQuestOrDiaryCompleted(GuideStep step)
	{
		if (requirementEvaluator == null || step == null)
		{
			return false;
		}
		if (step.getQuestName() != null && !step.getQuestName().isEmpty())
		{
			return requirementEvaluator.isQuestCompleted(step.getQuestName());
		}
		if (step.getCompletionCondition() != null
			&& "DIARY_COMPLETE".equals(step.getCompletionCondition().getType())
			&& step.getCompletionCondition().getDiaryVarbit() != null)
		{
			return requirementEvaluator.isDiaryCompleted(step.getCompletionCondition().getDiaryVarbit());
		}
		return false;
	}
}
