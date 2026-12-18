package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.progress.AccountProfileManager;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;

/**
 * Evaluates live per-character Gear Progression states by reusing Ironman Helper's
 * existing InventoryService, BankService, RequirementEvaluator, AccountProfileManager,
 * and ProgressManager. Never treats an unscanned bank as empty, never assumes step completion
 * proves an item is currently banked, and persists observed acquisitions per character.
 */
@Singleton
public class GearProgressionSyncService
{
	private static final int MAX_NEXT_RECOMMENDED = 6;

	private final Client client;
	private final GearProgressionDataProvider dataProvider;
	private final InventoryService inventoryService;
	private final BankService bankService;
	private final RequirementEvaluator requirementEvaluator;
	private final ProgressManager progressManager;
	private final AccountProfileManager profileManager;
	private final StepManager stepManager;

	@Inject
	public GearProgressionSyncService(
		Client client,
		GearProgressionDataProvider dataProvider,
		InventoryService inventoryService,
		BankService bankService,
		RequirementEvaluator requirementEvaluator,
		ProgressManager progressManager,
		AccountProfileManager profileManager,
		StepManager stepManager)
	{
		this.client = client;
		this.dataProvider = dataProvider;
		this.inventoryService = inventoryService;
		this.bankService = bankService;
		this.requirementEvaluator = requirementEvaluator;
		this.progressManager = progressManager;
		this.profileManager = profileManager;
		this.stepManager = stepManager;
	}

	/**
	 * Evaluates all gear nodes for the currently active account profile.
	 * Safe to call both logged in (client thread / cached snapshot) and logged out (generic/offline view).
	 */
	public GearProgressionState evaluate()
	{
		dataProvider.ensureLoaded();
		List<GearProgressionNode> allNodes = dataProvider.getNodes();
		AccountProgress progress = progressManager.getActiveProgress();
		Set<String> previouslyObtained = progress.getPreviouslyObtainedGearIdsSafe();
		Map<String, Long> obtainedTimestamps = progress.getGearObtainedEpochMsSafe();

		boolean loggedIn = client != null && client.getGameState() == GameState.LOGGED_IN;
		boolean bankFresh = bankService != null && bankService.isBankFresh();
		boolean progressDirty = false;

		// Pass 1: Determine acquisition state & requirement status for every node
		Map<String, GearAcquisitionState> acqMap = new HashMap<>();
		Map<String, Boolean> reqMap = new HashMap<>();
		Map<String, Boolean> altGroupSatisfied = new HashMap<>();

		for (GearProgressionNode node : allNodes)
		{
			boolean currentlyOwned = checkCurrentlyOwned(node, loggedIn, bankFresh);
			boolean prevOwned = previouslyObtained.contains(node.getId());

			GearAcquisitionState acq;
			if (currentlyOwned)
			{
				acq = GearAcquisitionState.CURRENTLY_OWNED;
				if (previouslyObtained.add(node.getId()))
				{
					obtainedTimestamps.put(node.getId(), System.currentTimeMillis());
					progressDirty = true;
				}
			}
			else if (prevOwned)
			{
				acq = GearAcquisitionState.PREVIOUSLY_OBTAINED;
			}
			else if (!loggedIn)
			{
				acq = GearAcquisitionState.UNKNOWN;
			}
			else if (node.getVarbitId() != null)
			{
				// Varbit unlocks (prayers like Rigour/Augury/Deadeye/Mystic Vigour/Zeal) are authoritative while logged in
				acq = GearAcquisitionState.NOT_OBTAINED;
			}
			else if (!bankFresh)
			{
				// Bank hasn't been opened yet this session — cannot claim item is definitely missing!
				acq = GearAcquisitionState.UNKNOWN;
			}
			else
			{
				acq = GearAcquisitionState.NOT_OBTAINED;
			}

			acqMap.put(node.getId(), acq);
			reqMap.put(node.getId(), !loggedIn || checkRequirementsMet(node));

			if (node.isAlternative() && acq.isObtained())
			{
				altGroupSatisfied.put(node.getAlternativeGroup(), Boolean.TRUE);
			}
		}

		// Pass 1b: Transitive upgrade inheritance — if a player owns a direct evolution/successor
		// (e.g. Divine rune pouch -> Rune pouch, Amulet of rancour -> Amulet of torture, Avernic -> Dragon defender,
		// Infernal cape -> Fire cape, Dizana's quiver -> Ava's assembler, ZCB -> ACB, Torva -> Bandos, Ultor -> Berserker ring,
		// Imbued god cape -> God cape, Slayer helmet -> Black mask, DHL -> Zammy hasta), mark predecessors obtained!
		Map<String, GearProgressionNode> byId = new HashMap<>();
		for (GearProgressionNode node : allNodes)
		{
			byId.put(node.getId(), node);
		}
		boolean propagated = true;
		while (propagated)
		{
			propagated = false;
			for (GearProgressionNode node : allNodes)
			{
				GearAcquisitionState curAcq = acqMap.get(node.getId());
				if (curAcq != null && curAcq.isObtained())
				{
					for (String predId : node.getPredecessorIds())
					{
						GearAcquisitionState predAcq = acqMap.get(predId);
						if (predAcq != null && !predAcq.isObtained())
						{
							acqMap.put(predId, GearAcquisitionState.PREVIOUSLY_OBTAINED);
							if (previouslyObtained.add(predId))
							{
								obtainedTimestamps.put(predId, System.currentTimeMillis());
								progressDirty = true;
							}
							GearProgressionNode predNode = byId.get(predId);
							if (predNode != null && predNode.isAlternative())
							{
								altGroupSatisfied.put(predNode.getAlternativeGroup(), Boolean.TRUE);
							}
							propagated = true;
						}
					}
				}
			}
		}

		if (progressDirty)
		{
			progressManager.saveActiveProgress();
		}

		// Determine current guide step order index for smart recommendation ordering
		GuideStep currentStep = stepManager.getCurrentStep(progress);
		int currentOrder = currentStep != null ? currentStep.getOrderIndex() : 1;

		// Pass 2: Pick next recommended upgrades (unobtained, non-optional, requirements met, not already satisfied via alt group)
		GearProgressionState state = new GearProgressionState();
		state.setLoggedIn(loggedIn);
		state.setBankScanned(bankFresh);
		state.setCharacterName(profileManager != null ? profileManager.getActiveCharacterName() : progress.getCharacterName());

		// First pass for next recommended: items at or after currentOrder (and any earlier still-unobtained main gear)
		for (GearProgressionNode node : allNodes)
		{
			if (state.getNextRecommendedNodes().size() >= MAX_NEXT_RECOMMENDED)
			{
				break;
			}
			GearAcquisitionState acq = acqMap.get(node.getId());
			boolean altDone = node.isAlternative() && Boolean.TRUE.equals(altGroupSatisfied.get(node.getAlternativeGroup()));
			boolean reqsOk = Boolean.TRUE.equals(reqMap.get(node.getId()));
			if (!acq.isObtained() && !altDone && !node.isOptional() && reqsOk)
			{
				// Prioritize gear around or ahead of current guide step, or any unobtained earlier core upgrade
				if (node.getStepOrderIndex() >= Math.max(1, currentOrder - 25))
				{
					state.getNextRecommendedNodes().add(node);
				}
			}
		}
		// Fallback if player is near endgame and earlier main items remain unobtained
		if (state.getNextRecommendedNodes().isEmpty())
		{
			for (GearProgressionNode node : allNodes)
			{
				if (state.getNextRecommendedNodes().size() >= MAX_NEXT_RECOMMENDED)
				{
					break;
				}
				GearAcquisitionState acq = acqMap.get(node.getId());
				boolean altDone = node.isAlternative() && Boolean.TRUE.equals(altGroupSatisfied.get(node.getAlternativeGroup()));
				boolean reqsOk = Boolean.TRUE.equals(reqMap.get(node.getId()));
				if (!acq.isObtained() && !altDone && !node.isOptional() && reqsOk)
				{
					state.getNextRecommendedNodes().add(node);
				}
			}
		}

		// Pass 3: Assemble NodeEvaluation & summary counters
		int total = 0;
		int obtained = 0;
		int pending = 0;
		int optionalCount = 0;
		int unknown = 0;

		for (GearProgressionNode node : allNodes)
		{
			GearAcquisitionState acq = acqMap.get(node.getId());
			boolean reqsOk = Boolean.TRUE.equals(reqMap.get(node.getId()));
			boolean altDone = node.isAlternative() && Boolean.TRUE.equals(altGroupSatisfied.get(node.getAlternativeGroup()));
			boolean isNext = state.getNextRecommendedNodes().contains(node);

			GearVisualStatus visual = resolvePrimaryVisualStatus(node, acq, reqsOk, isNext, altDone);

			GearProgressionState.NodeEvaluation eval = GearProgressionState.NodeEvaluation.builder()
				.nodeId(node.getId())
				.acquisitionState(acq)
				.requirementsMet(reqsOk)
				.nextRecommended(isNext)
				.optional(node.isOptional())
				.alternative(node.isAlternative())
				.alternativeGroupSatisfied(altDone)
				.primaryVisualStatus(visual)
				.build();
			state.getEvaluations().put(node.getId(), eval);

			total++;
			if (node.isOptional())
			{
				optionalCount++;
			}
			if (acq.isObtained() || altDone)
			{
				obtained++;
			}
			else if (acq == GearAcquisitionState.UNKNOWN)
			{
				unknown++;
			}
			else
			{
				pending++;
			}
		}

		state.setTotalGearCount(total);
		state.setObtainedCount(obtained);
		state.setPendingCount(pending);
		state.setOptionalCount(optionalCount);
		state.setUnknownCount(unknown);
		state.setCompletionPercent(total > 0 ? (int) Math.round((obtained * 100.0) / total) : 0);
		return state;
	}

	private boolean checkCurrentlyOwned(GearProgressionNode node, boolean loggedIn, boolean bankFresh)
	{
		if (loggedIn && node.getVarbitId() != null)
		{
			int minVal = node.getVarbitMinValue() != null ? node.getVarbitMinValue() : 1;
			if (requirementEvaluator != null && requirementEvaluator.meetsVarbitMin(node.getVarbitId(), minVal))
			{
				return true;
			}
		}

		java.util.Set<Integer> allIds = new java.util.LinkedHashSet<>();
		for (int id : node.getAllRecognizedItemIds())
		{
			allIds.addAll(GearVariantRegistry.getEquivalentItemIds(id));
		}
		for (int id : allIds)
		{
			if (inventoryService != null && inventoryService.getOnPlayerCount(id) > 0)
			{
				return true;
			}
			if (bankFresh && bankService != null && bankService.getObservedCount(id) > 0)
			{
				return true;
			}
		}
		return false;
	}

	private boolean checkRequirementsMet(GearProgressionNode node)
	{
		if (requirementEvaluator == null)
		{
			return true;
		}
		for (Map.Entry<String, Integer> entry : node.getSkillRequirements().entrySet())
		{
			if (!requirementEvaluator.meetsSkillLevel(entry.getKey(), entry.getValue()))
			{
				return false;
			}
		}
		for (String quest : node.getQuestRequirements())
		{
			if (quest != null && !quest.isEmpty() && !requirementEvaluator.isQuestCompleted(quest))
			{
				return false;
			}
		}
		return true;
	}

	private static GearVisualStatus resolvePrimaryVisualStatus(
		GearProgressionNode node,
		GearAcquisitionState acq,
		boolean reqsOk,
		boolean isNext,
		boolean altDone)
	{
		if (acq.isObtained() || altDone)
		{
			return GearVisualStatus.OBTAINED;
		}
		if (isNext)
		{
			return GearVisualStatus.NEXT_RECOMMENDED;
		}
		if (!reqsOk)
		{
			return GearVisualStatus.REQUIREMENTS_UNMET;
		}
		if (acq == GearAcquisitionState.UNKNOWN)
		{
			return GearVisualStatus.UNKNOWN;
		}
		if (node.isOptional())
		{
			return GearVisualStatus.OPTIONAL;
		}
		if (node.isAlternative())
		{
			return GearVisualStatus.ALTERNATIVE;
		}
		return GearVisualStatus.PENDING;
	}
}
