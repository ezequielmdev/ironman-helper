package com.mootrius.ironmanhelper.state;

import com.mootrius.ironmanhelper.gear.GearVariantRegistry;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.CompletionCondition;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.ItemRequirementSpec;
import com.mootrius.ironmanhelper.model.SubObjective;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Evaluates whether a step's completion can be strictly proven from official RuneLite state.
 * Never treats stale bank data or ambiguous item possession as proof of a historical action.
 */
@Singleton
public class StepEvaluator
{
	private static final int BANK_LOCATION_RADIUS_TILES = 12;

	private final RequirementEvaluator requirementEvaluator;
	private final InventoryService inventoryService;
	private final BankService bankService;
	private final LocationService locationService;

	public StepEvaluator(
		RequirementEvaluator requirementEvaluator,
		InventoryService inventoryService,
		BankService bankService)
	{
		this(requirementEvaluator, inventoryService, bankService, null);
	}

	@Inject
	public StepEvaluator(
		RequirementEvaluator requirementEvaluator,
		InventoryService inventoryService,
		BankService bankService,
		LocationService locationService)
	{
		this.requirementEvaluator = requirementEvaluator;
		this.inventoryService = inventoryService;
		this.bankService = bankService;
		this.locationService = locationService;
	}

	/**
	 * Returns true ONLY when the step's CompletionCondition is provably satisfied right now.
	 */
	public boolean isStepProvablyComplete(GuideStep step, AccountProgress progress)
	{
		if (step == null)
		{
			return false;
		}
		CompletionCondition cond = step.getCompletionCondition();
		if (cond == null || cond.getType() == null)
		{
			return false;
		}

		switch (cond.getType())
		{
			case "QUEST_COMPLETE":
				return cond.getQuest() != null && requirementEvaluator.isQuestCompleted(cond.getQuest());

			case "DIARY_COMPLETE":
				return cond.getDiaryVarbit() != null && requirementEvaluator.isDiaryCompleted(cond.getDiaryVarbit());

			case "VARBIT_MIN":
				return requirementEvaluator.meetsVarbitMin(cond.getVarbitId(), cond.getMinValue());

			case "SKILL_LEVEL":
				return meetsAllSkills(cond.getSkillsOrEmpty());

			case "ITEM_OWNED":
				return ownsAllTargetItemsNow(cond.getItemsOrEmpty());

			case "COMPOSITE_ALL":
				boolean skillsOk = cond.getSkillsOrEmpty().isEmpty() || meetsAllSkills(cond.getSkillsOrEmpty());
				boolean itemsOk = cond.getItemsOrEmpty().isEmpty() || ownsAllTargetItemsNow(cond.getItemsOrEmpty());
				boolean questOk = cond.getQuest() == null || requirementEvaluator.isQuestCompleted(cond.getQuest());
				return skillsOk && itemsOk && questOk;

			case "SUB_OBJECTIVES":
				return areAllSubObjectivesCompleted(step, progress);

			case "EMPTY_AT_BANK":
				return isEmptyAtTargetBank(step);

			case "MANUAL":
			default:
				return false;
		}
	}

	/**
	 * Returns true if this step has a machine-verifiable completion condition
	 * (quest, diary, varbit, skill level, owned items, or all-verifiable sub-objectives).
	 * Such steps cannot be manually force-checked until genuinely earned in-game.
	 */
	public boolean isStepAutoVerifiable(GuideStep step)
	{
		if (step == null || step.getCompletionCondition() == null || step.getCompletionCondition().getType() == null)
		{
			return false;
		}
		String type = step.getCompletionCondition().getType();
		switch (type)
		{
			case "QUEST_COMPLETE":
			case "DIARY_COMPLETE":
			case "VARBIT_MIN":
			case "SKILL_LEVEL":
			case "ITEM_OWNED":
			case "COMPOSITE_ALL":
				return true;
			case "SUB_OBJECTIVES":
				if (step.getSubObjectivesOrEmpty().isEmpty())
				{
					return false;
				}
				for (SubObjective sub : step.getSubObjectivesOrEmpty())
				{
					if (!sub.isAutoVerifiable())
					{
						return false;
					}
				}
				return true;
			default:
				return false;
		}
	}

	public boolean isSubObjectiveAutoVerifiable(SubObjective sub)
	{
		return sub != null && sub.isAutoVerifiable();
	}

	/**
	 * Evaluates individual sub-objectives and returns whether a sub-objective is provably done.
	 */
	public boolean isSubObjectiveProvablyComplete(SubObjective sub)
	{
		if (sub == null)
		{
			return false;
		}
		if (sub.getQuest() != null && !sub.getQuest().isEmpty())
		{
			return requirementEvaluator.isQuestCompleted(sub.getQuest());
		}
		if (sub.getVarbitId() != null && sub.getMinValue() != null)
		{
			return requirementEvaluator.meetsVarbitMin(sub.getVarbitId(), sub.getMinValue());
		}
		if (sub.getSkill() != null && sub.getLevel() != null)
		{
			return requirementEvaluator.meetsSkillLevel(sub.getSkill(), sub.getLevel());
		}
		int qty = sub.getQuantity() != null ? Math.max(1, sub.getQuantity()) : 1;
		if ((sub.getItemId() != null && sub.getItemId() > 0) || !sub.getAltItemIdsOrEmpty().isEmpty())
		{
			java.util.Set<Integer> ids = new java.util.LinkedHashSet<>();
			if (sub.getItemId() != null && sub.getItemId() > 0)
			{
				ids.addAll(GearVariantRegistry.getEquivalentItemIds(sub.getItemId()));
			}
			for (Integer altId : sub.getAltItemIdsOrEmpty())
			{
				if (altId != null && altId > 0)
				{
					ids.addAll(GearVariantRegistry.getEquivalentItemIds(altId));
				}
			}
			int total = 0;
			for (Integer id : ids)
			{
				total += getFreshItemCount(id);
			}
			return total >= qty;
		}
		return false;
	}

	private boolean meetsAllSkills(Map<String, Integer> skills)
	{
		if (skills.isEmpty())
		{
			return false;
		}
		for (Map.Entry<String, Integer> entry : skills.entrySet())
		{
			if (!requirementEvaluator.meetsSkillLevel(entry.getKey(), entry.getValue()))
			{
				return false;
			}
		}
		return true;
	}

	/**
	 * Only counts live inventory + worn equipment, plus bank ONLY when freshly observed in this session.
	 */
	private boolean ownsAllTargetItemsNow(java.util.List<ItemRequirementSpec> items)
	{
		if (items.isEmpty())
		{
			return false;
		}
		for (ItemRequirementSpec item : items)
		{
			if (item.getItemId() <= 0)
			{
				return false;
			}
			int qty = Math.max(1, item.getQuantity());
			int total = 0;
			for (Integer eqId : GearVariantRegistry.getEquivalentItemIds(item.getItemId()))
			{
				total += getFreshItemCount(eqId);
			}
			if (total < qty)
			{
				return false;
			}
		}
		return true;
	}

	private int getFreshItemCount(int itemId)
	{
		int count = inventoryService.getOnPlayerCount(itemId);
		if (bankService.isBankFresh())
		{
			count += bankService.getObservedCount(itemId);
		}
		return count;
	}

	private boolean isEmptyAtTargetBank(GuideStep step)
	{
		if (locationService == null || step.getCoordinates() == null)
		{
			return false;
		}
		return bankService.hasObservedItems()
			&& inventoryService.isInventoryAndEquipmentEmpty()
			&& locationService.isAtPlaneWithinTiles(step.getCoordinates(), BANK_LOCATION_RADIUS_TILES);
	}

	private boolean areAllSubObjectivesCompleted(GuideStep step, AccountProgress progress)
	{
		if (step.getSubObjectivesOrEmpty().isEmpty())
		{
			return false;
		}
		Set<String> manualDone = progress != null
			? progress.getCompletedSubObjectivesSafe().get(step.getId())
			: null;
		for (SubObjective sub : step.getSubObjectivesOrEmpty())
		{
			boolean done = (manualDone != null && manualDone.contains(sub.getId()))
				|| isSubObjectiveProvablyComplete(sub);
			if (!done)
			{
				return false;
			}
		}
		return true;
	}
}
