package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.model.CompletionCondition;
import com.mootrius.ironmanhelper.model.GuideChapter;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.ItemRequirementSpec;
import com.mootrius.ironmanhelper.model.SubObjective;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * Dynamically extracts the complete Gear Progression graph exclusively from the loaded
 * Ironman Helper guide (mootrius_guide.json), deduplicating variants, excluding consumables/materials
 * with explicit audit justifications, inferring upgrade chains, and organizing nodes into
 * chronological serpentine groups & optional/alternative branches.
 */
@Slf4j
@Singleton
public class GearProgressionDataProvider
{
	private static final int MAX_ITEMS_PER_MAIN_GROUP = 6;

	// Non-gear consumable/material/temporary item IDs with explicit exclusion reasons
	private static final Map<Integer, String> EXCLUDED_ITEM_REASONS = new HashMap<>();

	static
	{
		EXCLUDED_ITEM_REASONS.put(554, "Consumable magic rune (Fire rune)");
		EXCLUDED_ITEM_REASONS.put(555, "Consumable magic rune (Water rune)");
		EXCLUDED_ITEM_REASONS.put(557, "Consumable magic rune (Earth rune)");
		EXCLUDED_ITEM_REASONS.put(558, "Consumable magic rune (Mind rune)");
		EXCLUDED_ITEM_REASONS.put(563, "Consumable magic rune (Law rune)");
		EXCLUDED_ITEM_REASONS.put(564, "Consumable magic rune (Cosmic rune)");
		EXCLUDED_ITEM_REASONS.put(2357, "Crafting material (Gold bar)");
		EXCLUDED_ITEM_REASONS.put(1605, "Crafting material (Emerald)");
		EXCLUDED_ITEM_REASONS.put(2552, "Consumable teleport jewelry (Ring of dueling charges)");
		EXCLUDED_ITEM_REASONS.put(3036, "Consumable potion (Agility potion)");
		EXCLUDED_ITEM_REASONS.put(3150, "Fishing bait / consumable (Karambwanji)");
		EXCLUDED_ITEM_REASONS.put(3144, "Consumable food (Cooked karambwan)");
		EXCLUDED_ITEM_REASONS.put(8882, "Consumable ammunition (Bone bolts)");
		EXCLUDED_ITEM_REASONS.put(2351, "Quest/smithing material (Iron bar)");
		EXCLUDED_ITEM_REASONS.put(1949, "Temporary quest access item (Chef's hat for Cooking Guild)");
		EXCLUDED_ITEM_REASONS.put(2325, "Consumable quest item (Redberry pie)");
		EXCLUDED_ITEM_REASONS.put(6034, "Farming consumable (Supercompost)");
		EXCLUDED_ITEM_REASONS.put(1521, "Skilling resource (Oak logs)");
		EXCLUDED_ITEM_REASONS.put(1519, "Skilling resource (Willow logs)");
		EXCLUDED_ITEM_REASONS.put(1517, "Skilling resource (Maple logs)");
		EXCLUDED_ITEM_REASONS.put(21504, "Crafting resource (Giant seaweed)");
		EXCLUDED_ITEM_REASONS.put(28813, "Intermediate broken drop — superseded immediately by repaired Zombie axe");
		EXCLUDED_ITEM_REASONS.put(1381, "Starter shop staff (Staff of air) — excluded from Gear Progression Map");
	}

	// Natural OSRS upgrade paths linking ONLY items actually extracted from the guide
	// (Also drives UI upgrade links — keep sidegrades branched!)
	private static final List<List<Integer>> UPGRADE_CHAINS = Arrays.asList(
		Arrays.asList(12658, 28585, 30634, 11907, 12932, 34725),       // Magic weapons (Iban -> Warped -> Twinflame -> Trident -> Swamp -> Zorya's tome)
		Arrays.asList(12932, 22323),                                   // Trident of the swamp -> Sanguinesti staff
		Arrays.asList(6914, 21006),                                    // Master wand -> Kodai wand
		Arrays.asList(4587, 28810, 4151, 26219, 22325),                // Melee primary weapons (D scim -> Zombie axe -> Whip -> Fang -> Scythe)
		Arrays.asList(4151, 29796),                                    // Whip -> Noxious halberd (Araxxor)
		Arrays.asList(4151, 28338),                                    // Whip -> Soulreaper axe (DT2)
		Arrays.asList(11889, 22978),                                   // Zammy hasta -> Dragon hunter lance
		Arrays.asList(8880, 28869, 29000, 25867, 34681),               // Ranged weapons
		Arrays.asList(11785, 26374),                                   // Armadyl crossbow -> Zaryte crossbow (Nex)
		Arrays.asList(1127, 10551, 11832, 26384),                      // Melee body (Rune -> Torso -> Bandos -> Torva)
		Arrays.asList(1079, 4751, 11834, 26386),                       // Melee legs (Rune -> Verac/Tank -> Bandos -> Torva)
		Arrays.asList(10551, 30753),                                   // Fighter torso -> Oathplate chest
		Arrays.asList(4751, 30756),                                    // Tank legs -> Oathplate legs
		Arrays.asList(12954, 22322),                                   // Dragon defender -> Avernic defender
		Arrays.asList(6570, 21295),                                    // Fire cape -> Infernal cape
		Arrays.asList(22109, 28951),                                   // Ava's assembler -> Dizana's quiver
		Arrays.asList(11773, 28307),                                   // Berserker ring (i) -> Ultor ring
		Arrays.asList(1725, 1731, 6585, 19553, 29801),                 // Melee amulet chain (Str -> Power -> Fury -> Torture -> Rancour)
		Arrays.asList(6585, 19547),                                    // Fury -> Anguish
		Arrays.asList(19544, 31109),                                   // Tormented bracelet -> Mokhaiotl cloth (Confliction gauntlets)
		Arrays.asList(27684, 27690),                                   // Voidwaker blade -> Voidwaker
		Arrays.asList(27687, 27690),                                   // Voidwaker gem -> Voidwaker
		Arrays.asList(27681, 27690),                                   // Voidwaker hilt -> Voidwaker
		Arrays.asList(1065, 7462),                                     // Green d'hide vambs -> Barrows gloves
		Arrays.asList(2412, 21791),                                    // Saradomin cape -> Imbued
		Arrays.asList(2413, 21793),                                    // Guthix cape -> Imbued
		Arrays.asList(2414, 21795),                                    // Zamorak cape -> Imbued
		Arrays.asList(12791, 27279),                                   // Rune pouch -> Divine rune pouch
		Arrays.asList(8901, 11865),                                    // Black mask -> Slayer helmet (i)
		Arrays.asList(30626, 21034),                                   // Deadeye -> Rigour
		Arrays.asList(30627, 21079)                                    // Mystic Vigour -> Augury
	);

	private final GuideManager guideManager;

	@Getter
	private volatile List<GearProgressionNode> nodes = Collections.emptyList();
	@Getter
	private volatile List<GearGroup> groups = Collections.emptyList();
	@Getter
	private volatile List<GearProgressionEdge> edges = Collections.emptyList();
	@Getter
	private volatile GearCoverageReport coverageReport = new GearCoverageReport();
	private volatile String lastLoadedGuideVersion = "";
	private volatile int lastLoadedStepCount = -1;

	@Inject
	public GearProgressionDataProvider(GuideManager guideManager)
	{
		this.guideManager = guideManager;
	}

	public synchronized void ensureLoaded()
	{
		String ver = guideManager.getGuideVersion();
		int count = guideManager.getAllSteps().size();
		if (!nodes.isEmpty() && ver.equals(lastLoadedGuideVersion) && count == lastLoadedStepCount)
		{
			return;
		}
		rebuildFromGuide();
	}

	public synchronized void rebuildFromGuide()
	{
		GearCoverageReport report = new GearCoverageReport();
		Map<Integer, GearProgressionNode> byPrimaryItemId = new LinkedHashMap<>();
		Map<String, GearProgressionNode> byId = new LinkedHashMap<>();

		Map<String, GuideChapter> chapterMap = new HashMap<>();
		for (GuideChapter ch : guideManager.getChapters())
		{
			chapterMap.put(ch.getId(), ch);
		}

		for (GuideStep step : guideManager.getAllSteps())
		{
			GuideChapter ch = chapterMap.get(step.getChapterId());
			GearStage stage = GearStage.fromCodeOrChapter(ch != null ? ch.getStage() : null, step.getChapterNumber());

			// Track which item IDs were already extracted from subObjectives for this step so targetItems/condItems don't duplicate
			Set<Integer> seenInStep = new HashSet<>();

			// 1. Sub-objectives (carry rich altItemIds, varbit unlocks, and specific descriptions)
			for (SubObjective sub : step.getSubObjectivesOrEmpty())
			{
				Integer rawItemId = sub.getItemId();
				Integer displayItemId = sub.getDisplayItemId();
				int effectiveItemId = (rawItemId != null && rawItemId > 0)
					? rawItemId
					: (displayItemId != null && displayItemId > 0 ? displayItemId : -1);

				if (effectiveItemId <= 0)
				{
					continue;
				}
				report.setTotalCandidatesScanned(report.getTotalCandidatesScanned() + 1);
				String cleanName = cleanItemLabel(sub.getDescription());
				String excl = checkExclusionReason(effectiveItemId, cleanName, sub.getQuantity() != null ? sub.getQuantity() : 1);
				if (excl != null)
				{
					report.getExcludedItems().add(new GearCoverageReport.ExcludedEntry(step.getId(), effectiveItemId, cleanName, excl));
					continue;
				}
				seenInStep.add(effectiveItemId);
				registerOrMergeNode(
					byPrimaryItemId, byId, report,
					effectiveItemId, sub.getAltItemIdsOrEmpty(),
					sub.getVarbitId(), sub.getMinValue(),
					cleanName,
					sub.getGearCategory(),
					stage, ch, step,
					sub.isOptional() || isStepOptional(step),
					sub.getAlternativeGroup(),
					sub.getBadgeLabel()
				);
			}

			// 2. Target items
			for (ItemRequirementSpec spec : step.getTargetItemsOrEmpty())
			{
				if (spec.getItemId() <= 0)
				{
					report.getInvalidItemIdEntries().add(step.getId() + ": " + spec.getName());
					continue;
				}
				if (seenInStep.contains(spec.getItemId()))
				{
					continue;
				}
				report.setTotalCandidatesScanned(report.getTotalCandidatesScanned() + 1);
				seenInStep.add(spec.getItemId());
				String cleanName = cleanItemLabel(spec.getName());
				String excl = checkExclusionReason(spec.getItemId(), cleanName, spec.getQuantity());
				if (excl != null)
				{
					report.getExcludedItems().add(new GearCoverageReport.ExcludedEntry(step.getId(), spec.getItemId(), cleanName, excl));
					continue;
				}
				registerOrMergeNode(
					byPrimaryItemId, byId, report,
					spec.getItemId(), spec.getAltItemIdsOrEmpty(),
					null, null,
					cleanName,
					spec.getGearCategory(),
					stage, ch, step,
					spec.isOptional() || isStepOptional(step),
					spec.getAlternativeGroup(),
					spec.getBadgeLabel()
				);
			}

			// 3. CompletionCondition items (only if not already captured above)
			CompletionCondition cond = step.getCompletionCondition();
			if (cond != null)
			{
				for (ItemRequirementSpec spec : cond.getItemsOrEmpty())
				{
					if (spec.getItemId() <= 0 || seenInStep.contains(spec.getItemId()))
					{
						continue;
					}
					report.setTotalCandidatesScanned(report.getTotalCandidatesScanned() + 1);
					String cleanName = cleanItemLabel(spec.getName());
					String excl = checkExclusionReason(spec.getItemId(), cleanName, spec.getQuantity());
					if (excl != null)
					{
						report.getExcludedItems().add(new GearCoverageReport.ExcludedEntry(step.getId(), spec.getItemId(), cleanName, excl));
						continue;
					}
					seenInStep.add(spec.getItemId());
					registerOrMergeNode(
						byPrimaryItemId, byId, report,
						spec.getItemId(), spec.getAltItemIdsOrEmpty(),
						null, null,
						cleanName,
						spec.getGearCategory(),
						stage, ch, step,
						spec.isOptional() || isStepOptional(step),
						spec.getAlternativeGroup(),
						spec.getBadgeLabel()
					);
				}
			}
		}

		List<GearProgressionNode> extractedNodes = new ArrayList<>(byPrimaryItemId.values());
		wireUpgradeChains(byPrimaryItemId);

		// Audit missing acquisition methods
		for (GearProgressionNode node : extractedNodes)
		{
			if (node.getAcquisitionMethod() == null || node.getAcquisitionMethod().trim().isEmpty())
			{
				report.getMissingMethodEntries().add(node.getId() + " (" + node.getName() + ")");
			}
		}

		List<GearGroup> builtGroups = new ArrayList<>();
		List<GearProgressionEdge> builtEdges = new ArrayList<>();
		buildChronologicalGroupsAndEdges(extractedNodes, builtGroups, builtEdges);

		report.setRepresentedGearCount(extractedNodes.size());
		this.nodes = Collections.unmodifiableList(extractedNodes);
		this.groups = Collections.unmodifiableList(builtGroups);
		this.edges = Collections.unmodifiableList(builtEdges);
		this.coverageReport = report;
		this.lastLoadedGuideVersion = guideManager.getGuideVersion();
		this.lastLoadedStepCount = guideManager.getAllSteps().size();

		log.debug("Built Gear Progression Map from guide '{}': {} nodes, {} groups, {} excluded non-gear items",
			lastLoadedGuideVersion, extractedNodes.size(), builtGroups.size(), report.getExcludedItems().size());
	}

	private void registerOrMergeNode(
		Map<Integer, GearProgressionNode> byPrimaryItemId,
		Map<String, GearProgressionNode> byId,
		GearCoverageReport report,
		int itemId,
		List<Integer> altItemIds,
		Integer varbitId,
		Integer varbitMinValue,
		String name,
		String explicitCategory,
		GearStage stage,
		GuideChapter chapter,
		GuideStep step,
		boolean optional,
		String alternativeGroup,
		String badgeLabel)
	{
		GearProgressionNode existing = byPrimaryItemId.get(itemId);
		if (existing != null)
		{
			existing.getRelatedStepIds().add(step.getId());
			if (altItemIds != null)
			{
				for (Integer alt : altItemIds)
				{
					if (alt != null && alt > 0 && !existing.getAltItemIds().contains(alt))
					{
						existing.getAltItemIds().add(alt);
					}
				}
			}
			report.getDeduplicatedItems().add(new GearCoverageReport.DeduplicatedEntry(
				existing.getId(), existing.getName(), step.getId()));
			return;
		}

		String stableId = "gear_" + itemId;
		GearCategory category = GearCategory.fromStringOrNull(explicitCategory);
		if (category == null)
		{
			category = inferCategory(name, step);
		}

		Map<String, Integer> skills = new LinkedHashMap<>();
		skills.putAll(step.getSkillRequirementsOrEmpty());
		if (step.getCompletionCondition() != null)
		{
			skills.putAll(step.getCompletionCondition().getSkillsOrEmpty());
		}

		List<String> quests = new ArrayList<>(step.getQuestRequirementsOrEmpty());
		if (step.getQuestName() != null && !step.getQuestName().isEmpty() && !quests.contains(step.getQuestName()))
		{
			quests.add(step.getQuestName());
		}

		String method = buildAcquisitionMethod(step);
		String wikiUrl = buildItemWikiUrl(name, step.getWikiUrl());

		Set<String> related = new LinkedHashSet<>();
		related.add(step.getId());

		GearProgressionNode node = GearProgressionNode.builder()
			.id(stableId)
			.itemId(itemId)
			.altItemIds(new ArrayList<>(altItemIds != null ? altItemIds : Collections.emptyList()))
			.varbitId(varbitId)
			.varbitMinValue(varbitMinValue)
			.name(name)
			.category(category)
			.stage(stage)
			.chapterId(step.getChapterId())
			.chapterNumber(step.getChapterNumber())
			.chapterTitle(chapter != null ? chapter.getTitle() : step.getChapterTitle())
			.primaryStepId(step.getId())
			.stepOrderIndex(step.getOrderIndex())
			.relatedStepIds(related)
			.acquisitionMethod(method)
			.location(step.getLocation() != null && !step.getLocation().isEmpty() ? step.getLocation() : step.getChapterTitle())
			.wikiUrl(wikiUrl)
			.skillRequirements(skills)
			.questRequirements(quests)
			.optional(optional)
			.alternativeGroup(alternativeGroup)
			.badgeLabel(badgeLabel)
			.build();

		byPrimaryItemId.put(itemId, node);
		byId.put(stableId, node);
	}

	private void wireUpgradeChains(Map<Integer, GearProgressionNode> byItemId)
	{
		for (List<Integer> chain : UPGRADE_CHAINS)
		{
			GearProgressionNode prev = null;
			for (Integer id : chain)
			{
				GearProgressionNode cur = byItemId.get(id);
				if (cur != null)
				{
					if (prev != null)
					{
						if (!prev.getSuccessorIds().contains(cur.getId()))
						{
							prev.getSuccessorIds().add(cur.getId());
						}
						if (!cur.getPredecessorIds().contains(prev.getId()))
						{
							cur.getPredecessorIds().add(prev.getId());
						}
					}
					prev = cur;
				}
			}
		}
	}

	private void buildChronologicalGroupsAndEdges(
		List<GearProgressionNode> allNodes,
		List<GearGroup> outGroups,
		List<GearProgressionEdge> outEdges)
	{
		List<GearProgressionNode> mainBuffer = new ArrayList<>();
		GearGroup lastMainGroup = null;
		int groupIdx = 0;

		// Preserve chronological order of chapters & steps; peel off optional and alternative groups as clean branches
		// Precompute how many main-path items belong to each step so multi-item sets never split across boxes
		Map<String, Integer> mainStepItemCounts = new HashMap<>();
		for (GearProgressionNode n : allNodes)
		{
			if (!n.isAlternative() && !n.isOptional())
			{
				mainStepItemCounts.merge(n.getPrimaryStepId(), 1, Integer::sum);
			}
		}

		int i = 0;
		while (i < allNodes.size())
		{
			GearProgressionNode cur = allNodes.get(i);

			if (cur.isAlternative())
			{
				// Flush pending main items first so branch anchors cleanly to the preceding/current stage
				if (!mainBuffer.isEmpty())
				{
					GearGroup flushed = flushMainGroup(mainBuffer, ++groupIdx);
					if (lastMainGroup != null)
					{
						outEdges.add(new GearProgressionEdge(lastMainGroup.getId(), flushed.getId(),
							GearProgressionEdge.EdgeType.MAIN_PATH, null));
					}
					outGroups.add(flushed);
					lastMainGroup = flushed;
					mainBuffer.clear();
				}

				String altGroupKey = cur.getAlternativeGroup();
				List<GearProgressionNode> altNodes = new ArrayList<>();
				while (i < allNodes.size() && altGroupKey.equals(allNodes.get(i).getAlternativeGroup()))
				{
					altNodes.add(allNodes.get(i));
					i++;
				}

				String badge = cur.getBadgeLabel() != null ? cur.getBadgeLabel() : "Either / Or";
				GearGroup altGroup = GearGroup.builder()
					.id("grp_alt_" + (++groupIdx))
					.title(buildGroupTitle(altNodes))
					.stage(cur.getStage())
					.chapterId(cur.getChapterId())
					.chapterNumber(cur.getChapterNumber())
					.orderIndex(cur.getStepOrderIndex())
					.branchType(GearGroup.BranchType.ALTERNATIVE)
					.badgeLabel(badge)
					.anchorMainGroupId(lastMainGroup != null ? lastMainGroup.getId() : null)
					.nodes(altNodes)
					.build();
				outGroups.add(altGroup);
				if (lastMainGroup != null)
				{
					outEdges.add(new GearProgressionEdge(lastMainGroup.getId(), altGroup.getId(),
						GearProgressionEdge.EdgeType.ALTERNATIVE_BRANCH, badge));
				}
				continue;
			}

			if (cur.isOptional())
			{
				if (!mainBuffer.isEmpty())
				{
					GearGroup flushed = flushMainGroup(mainBuffer, ++groupIdx);
					if (lastMainGroup != null)
					{
						outEdges.add(new GearProgressionEdge(lastMainGroup.getId(), flushed.getId(),
							GearProgressionEdge.EdgeType.MAIN_PATH, null));
					}
					outGroups.add(flushed);
					lastMainGroup = flushed;
					mainBuffer.clear();
				}

				List<GearProgressionNode> optNodes = new ArrayList<>();
				int chNum = cur.getChapterNumber();
				while (i < allNodes.size() && allNodes.get(i).isOptional()
					&& !allNodes.get(i).isAlternative()
					&& allNodes.get(i).getChapterNumber() == chNum)
				{
					optNodes.add(allNodes.get(i));
					i++;
				}

				String badge = cur.getBadgeLabel() != null ? cur.getBadgeLabel() : "Optional";
				GearGroup optGroup = GearGroup.builder()
					.id("grp_opt_" + (++groupIdx))
					.title(buildGroupTitle(optNodes))
					.stage(cur.getStage())
					.chapterId(cur.getChapterId())
					.chapterNumber(cur.getChapterNumber())
					.orderIndex(cur.getStepOrderIndex())
					.branchType(GearGroup.BranchType.OPTIONAL)
					.badgeLabel(badge)
					.anchorMainGroupId(lastMainGroup != null ? lastMainGroup.getId() : null)
					.nodes(optNodes)
					.build();
				outGroups.add(optGroup);
				if (lastMainGroup != null)
				{
					outEdges.add(new GearProgressionEdge(lastMainGroup.getId(), optGroup.getId(),
						GearProgressionEdge.EdgeType.OPTIONAL_BRANCH, badge));
				}
				continue;
			}

			// Main path item — group by stage & coherent size (max 6 items per OSRS-style box, breaking on stage change or major boss step)
			boolean shouldFlush = false;
			if (!mainBuffer.isEmpty())
			{
				GearProgressionNode first = mainBuffer.get(0);
				boolean stageChanged = first.getStage() != cur.getStage();
				boolean chapterBigJump = cur.getChapterNumber() != first.getChapterNumber()
					&& (mainBuffer.size() >= 4 || cur.getStage() == GearStage.LATE_GAME || cur.getStage() == GearStage.END_GAME);
				boolean sizeFull = mainBuffer.size() >= MAX_ITEMS_PER_MAIN_GROUP;
				// Keep cohesive multi-piece sets together AND let adjacent single-item milestones (e.g. Oathplate + Quiver + Inferno, Venator bow + DT2 Rings) share a clean 6-slot box!
				boolean stepChanged = !cur.getPrimaryStepId().equals(mainBuffer.get(mainBuffer.size() - 1).getPrimaryStepId());
				int curStepCount = mainStepItemCounts.getOrDefault(cur.getPrimaryStepId(), 1);
				boolean wouldSplitStep = stepChanged && (mainBuffer.size() + curStepCount > MAX_ITEMS_PER_MAIN_GROUP);
				boolean twoLargeSteps = stepChanged && mainBuffer.size() >= 4 && curStepCount >= 2;
				// Keep every Chapter 19 Raid step in its own clean dedicated box (ToA Entry, ToA Purples, CoX Prayers, CoX Purples, CoX Mega-rares, ToB, TFA)
				boolean separateRaidStep = stepChanged && cur.getChapterNumber() == 19;
				boolean prevOnTask = "On Task".equalsIgnoreCase(mainBuffer.get(mainBuffer.size() - 1).getBadgeLabel());
				boolean curOnTask = "On Task".equalsIgnoreCase(cur.getBadgeLabel());
				boolean onTaskBoundary = stepChanged && (prevOnTask != curOnTask) && cur.getStage() == GearStage.END_GAME;
				if (stageChanged || chapterBigJump || sizeFull || wouldSplitStep || twoLargeSteps || separateRaidStep || onTaskBoundary)
				{
					shouldFlush = true;
				}
			}

			if (shouldFlush)
			{
				GearGroup flushed = flushMainGroup(mainBuffer, ++groupIdx);
				if (lastMainGroup != null)
				{
					outEdges.add(new GearProgressionEdge(lastMainGroup.getId(), flushed.getId(),
						GearProgressionEdge.EdgeType.MAIN_PATH, null));
				}
				outGroups.add(flushed);
				lastMainGroup = flushed;
				mainBuffer.clear();
			}

			mainBuffer.add(cur);
			i++;
		}

		if (!mainBuffer.isEmpty())
		{
			GearGroup flushed = flushMainGroup(mainBuffer, ++groupIdx);
			if (lastMainGroup != null)
			{
				outEdges.add(new GearProgressionEdge(lastMainGroup.getId(), flushed.getId(),
					GearProgressionEdge.EdgeType.MAIN_PATH, null));
			}
			outGroups.add(flushed);
		}
	}

	private GearGroup flushMainGroup(List<GearProgressionNode> buf, int idx)
	{
		List<GearProgressionNode> copy = new ArrayList<>(buf);
		GearProgressionNode first = copy.get(0);
		String badge = null;
		boolean allOnTask = true;
		for (GearProgressionNode n : copy)
		{
			if (!"On Task".equalsIgnoreCase(n.getBadgeLabel()))
			{
				allOnTask = false;
				break;
			}
		}
		if (allOnTask)
		{
			badge = "On Task";
		}

		return GearGroup.builder()
			.id("grp_main_" + idx)
			.title(buildGroupTitle(copy))
			.stage(first.getStage())
			.chapterId(first.getChapterId())
			.chapterNumber(first.getChapterNumber())
			.orderIndex(first.getStepOrderIndex())
			.branchType(GearGroup.BranchType.MAIN)
			.badgeLabel(badge)
			.nodes(copy)
			.build();
	}

	private String buildGroupTitle(List<GearProgressionNode> groupNodes)
	{
		GearProgressionNode first = groupNodes.get(0);
		int minCh = first.getChapterNumber();
		int maxCh = groupNodes.get(groupNodes.size() - 1).getChapterNumber();
		String chTag = (minCh == maxCh) ? ("Ch. " + minCh) : ("Ch. " + minCh + "-" + maxCh);

		// If all items belong to one step, use a concise step title (e.g., "ToA", "Yama", "Moons of Peril")
		boolean sameStep = true;
		for (GearProgressionNode n : groupNodes)
		{
			if (!n.getPrimaryStepId().equals(first.getPrimaryStepId()))
			{
				sameStep = false;
				break;
			}
		}
		if (sameStep && first.getLocation() != null && !first.getLocation().isEmpty())
		{
			String loc = first.getLocation();
			int parenOpen = loc.indexOf('(');
			int parenClose = loc.indexOf(')');
			if (parenOpen >= 0 && parenClose > parenOpen)
			{
				return chTag + " • " + loc.substring(parenOpen + 1, parenClose).trim();
			}
			return chTag + " • " + truncate(loc, 22);
		}
		return chTag + " • " + truncate(first.getChapterTitle() != null ? first.getChapterTitle() : "", 22);
	}

	private static String checkExclusionReason(int itemId, String name, int quantity)
	{
		if (EXCLUDED_ITEM_REASONS.containsKey(itemId))
		{
			return EXCLUDED_ITEM_REASONS.get(itemId);
		}
		if (quantity >= 25)
		{
			return "Bulk stackable resource/consumable (qty=" + quantity + ")";
		}
		String low = name != null ? name.toLowerCase(Locale.ROOT) : "";
		if (low.endsWith(" rune") || low.endsWith(" logs") || low.endsWith(" potion") || low.contains("potion(")
			|| low.endsWith(" bolts") || low.endsWith(" arrow") || low.endsWith(" arrows")
			|| low.contains("compost") || low.contains("seaweed") || low.endsWith(" pie"))
		{
			return "Consumable, ammunition, or skilling material (" + name + ")";
		}
		return null;
	}

	private static boolean isStepOptional(GuideStep step)
	{
		String title = step.getTitle() != null ? step.getTitle().toLowerCase(Locale.ROOT) : "";
		return title.startsWith("optional") || title.contains("optional qol");
	}

	private static GearCategory inferCategory(String name, GuideStep step)
	{
		String low = (name + " " + (step.getTitle() != null ? step.getTitle() : "")).toLowerCase(Locale.ROOT);
		if (low.contains("slayer") || low.contains("black mask"))
		{
			return GearCategory.SLAYER;
		}
		if (low.contains("graceful") || low.contains("rogue") || low.contains("fish barrel")
			|| low.contains("coal bag") || low.contains("gem bag") || low.contains("seed box")
			|| low.contains("herb sack") || low.contains("plank sack") || low.contains("rune axe"))
		{
			return GearCategory.SKILLING;
		}
		if (low.contains("rune pouch") || low.contains("thread of elidinis") || low.contains("quest point cape")
			|| low.contains("bonecrusher") || low.contains("ash sanctifier") || low.contains("soul bearer")
			|| low.contains("lightbearer") || low.contains("ring of suffering") || low.contains("soulflame horn")
			|| low.contains("jewel of the sun") || low.contains("keris partisan"))
		{
			return GearCategory.UTILITY;
		}
		if (low.contains("staff") || low.contains("wand") || low.contains("sceptre") || low.contains("trident") || low.contains("tome")
			|| low.contains("magic") || low.contains("mage") || low.contains("farseer") || low.contains("infinity")
			|| low.contains("tormented bracelet") || low.contains("chaos gauntlets") || low.contains("blue moon")
			|| low.contains("god cape") || low.contains("augury") || low.contains("arcane prayer")
			|| low.contains("mystic vigour") || low.contains("magus")
			|| low.contains("virtus") || low.contains("ancestral") || low.contains("kodai") || low.contains("sanguinesti")
			|| low.contains("tumeken") || low.contains("elidinis' ward")
			|| low.contains("eye of ayak") || low.contains("mokhaiotl") || low.contains("thammaron") || low.contains("accursed"))
		{
			return GearCategory.MAGIC;
		}
		if (low.contains("bow") || low.contains("crossbow") || low.contains("blowpipe") || low.contains("archer")
			|| low.contains("d'hide") || low.contains("assembler") || low.contains("anguish") || low.contains("crystal")
			|| low.contains("eclipse") || low.contains("atlatl") || low.contains("deadeye") || low.contains("rigour")
			|| low.contains("dexterous") || low.contains("void ranger") || low.contains("acb")
			|| low.contains("quiver") || low.contains("zaryte") || low.contains("venator") || low.contains("dhcb")
			|| low.contains("masori") || low.contains("buckler"))
		{
			return GearCategory.RANGED;
		}
		return GearCategory.MELEE;
	}

	private static String cleanItemLabel(String raw)
	{
		if (raw == null)
		{
			return "Unknown Gear";
		}
		String s = raw.trim();
		s = s.replaceFirst("(?i)^(Obtain and enchant |Obtain |Buy |Craft |Unlock )", "");
		// Strip trailing parenthetical point costs like "(35 Marks)" or "(250 pts)"
		s = s.replaceAll("\\s*\\(\\d+\\s*(Marks|pts|Golden nuggets)\\)$", "");
		// Strip trailing commentary after em-dash
		int dashIdx = s.indexOf(" — ");
		if (dashIdx > 0)
		{
			s = s.substring(0, dashIdx).trim();
		}
		return s;
	}

	private static String buildAcquisitionMethod(GuideStep step)
	{
		if (step.getTitle() != null && !step.getTitle().trim().isEmpty())
		{
			return step.getTitle().trim();
		}
		return step.getObjective() != null ? step.getObjective().trim() : "";
	}

	private static String buildItemWikiUrl(String itemName, String fallbackStepUrl)
	{
		if (itemName == null || itemName.trim().isEmpty())
		{
			return fallbackStepUrl != null ? fallbackStepUrl : "https://oldschool.runescape.wiki/";
		}
		String base = itemName.split("/")[0].trim();
		base = base.replaceAll("\\s*\\([^)]*\\)$", "").trim();
		if (base.isEmpty())
		{
			return fallbackStepUrl != null ? fallbackStepUrl : "https://oldschool.runescape.wiki/";
		}
		String encoded = base.replace(" ", "_");
		return "https://oldschool.runescape.wiki/w/" + encoded;
	}

	private static String truncate(String s, int max)
	{
		if (s == null || s.length() <= max)
		{
			return s != null ? s : "";
		}
		return s.substring(0, max - 1) + "…";
	}
}
