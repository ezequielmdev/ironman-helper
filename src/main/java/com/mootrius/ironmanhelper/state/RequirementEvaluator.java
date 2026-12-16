package com.mootrius.ironmanhelper.state;

import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.ItemRequirementSpec;
import com.mootrius.ironmanhelper.model.RequirementCheckResult;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.Varbits;

/**
 * Evaluates verifiable account skills, quests, achievement diaries, and item availability
 * using exclusively official RuneLite APIs.
 */
@Slf4j
@Singleton
public class RequirementEvaluator
{
	private static final Map<String, Integer> DIARY_VARBIT_IDS = new HashMap<>();
	private static final Map<String, Integer> DIARY_COMPLETED_THRESHOLDS = new HashMap<>();

	static
	{
		registerDiary("DIARY_ARDOUGNE_EASY", Varbits.DIARY_ARDOUGNE_EASY, 1);
		registerDiary("DIARY_ARDOUGNE_MEDIUM", Varbits.DIARY_ARDOUGNE_MEDIUM, 1);
		registerDiary("DIARY_ARDOUGNE_HARD", Varbits.DIARY_ARDOUGNE_HARD, 1);
		registerDiary("DIARY_DESERT_EASY", Varbits.DIARY_DESERT_EASY, 1);
		registerDiary("DIARY_DESERT_MEDIUM", Varbits.DIARY_DESERT_MEDIUM, 1);
		registerDiary("DIARY_DESERT_HARD", Varbits.DIARY_DESERT_HARD, 1);
		registerDiary("DIARY_FALADOR_EASY", Varbits.DIARY_FALADOR_EASY, 1);
		registerDiary("DIARY_FALADOR_MEDIUM", Varbits.DIARY_FALADOR_MEDIUM, 1);
		registerDiary("DIARY_FALADOR_HARD", Varbits.DIARY_FALADOR_HARD, 1);
		registerDiary("DIARY_FREMENNIK_EASY", Varbits.DIARY_FREMENNIK_EASY, 1);
		registerDiary("DIARY_FREMENNIK_MEDIUM", Varbits.DIARY_FREMENNIK_MEDIUM, 1);
		registerDiary("DIARY_FREMENNIK_HARD", Varbits.DIARY_FREMENNIK_HARD, 1);
		registerDiary("DIARY_KANDARIN_EASY", Varbits.DIARY_KANDARIN_EASY, 1);
		registerDiary("DIARY_KANDARIN_MEDIUM", Varbits.DIARY_KANDARIN_MEDIUM, 1);
		registerDiary("DIARY_KANDARIN_HARD", Varbits.DIARY_KANDARIN_HARD, 1);
		// Karamja Easy/Medium/Hard use 2 for complete in OSRS
		registerDiary("DIARY_KARAMJA_EASY", Varbits.DIARY_KARAMJA_EASY, 2);
		registerDiary("DIARY_KARAMJA_MEDIUM", Varbits.DIARY_KARAMJA_MEDIUM, 2);
		registerDiary("DIARY_KARAMJA_HARD", Varbits.DIARY_KARAMJA_HARD, 2);
		registerDiary("DIARY_KOUREND_EASY", Varbits.DIARY_KOUREND_EASY, 1);
		registerDiary("DIARY_KOUREND_MEDIUM", Varbits.DIARY_KOUREND_MEDIUM, 1);
		registerDiary("DIARY_KOUREND_HARD", Varbits.DIARY_KOUREND_HARD, 1);
		registerDiary("DIARY_LUMBRIDGE_EASY", Varbits.DIARY_LUMBRIDGE_EASY, 1);
		registerDiary("DIARY_LUMBRIDGE_MEDIUM", Varbits.DIARY_LUMBRIDGE_MEDIUM, 1);
		registerDiary("DIARY_LUMBRIDGE_HARD", Varbits.DIARY_LUMBRIDGE_HARD, 1);
		registerDiary("DIARY_MORYTANIA_HARD", Varbits.DIARY_MORYTANIA_HARD, 1);
		registerDiary("DIARY_VARROCK_EASY", Varbits.DIARY_VARROCK_EASY, 1);
		registerDiary("DIARY_VARROCK_MEDIUM", Varbits.DIARY_VARROCK_MEDIUM, 1);
		registerDiary("DIARY_VARROCK_HARD", Varbits.DIARY_VARROCK_HARD, 1);
		registerDiary("DIARY_WESTERN_EASY", Varbits.DIARY_WESTERN_EASY, 1);
		registerDiary("DIARY_WESTERN_MEDIUM", Varbits.DIARY_WESTERN_MEDIUM, 1);
		registerDiary("DIARY_WESTERN_HARD", Varbits.DIARY_WESTERN_HARD, 1);
		registerDiary("DIARY_WILDERNESS_EASY", Varbits.DIARY_WILDERNESS_EASY, 1);
		registerDiary("DIARY_WILDERNESS_MEDIUM", Varbits.DIARY_WILDERNESS_MEDIUM, 1);
		registerDiary("DIARY_WILDERNESS_HARD", Varbits.DIARY_WILDERNESS_HARD, 1);
	}

	private static void registerDiary(String key, int varbitId, int completeThreshold)
	{
		DIARY_VARBIT_IDS.put(key, varbitId);
		DIARY_COMPLETED_THRESHOLDS.put(key, completeThreshold);
	}

	private final Client client;
	private final InventoryService inventoryService;
	private final BankService bankService;

	private final Map<String, Quest> questsByNormalizedName = new HashMap<>();

	@Inject
	public RequirementEvaluator(Client client, InventoryService inventoryService, BankService bankService)
	{
		this.client = client;
		this.inventoryService = inventoryService;
		this.bankService = bankService;
		for (Quest quest : Quest.values())
		{
			questsByNormalizedName.put(quest.name().toLowerCase(Locale.ROOT), quest);
			if (quest.getName() != null)
			{
				questsByNormalizedName.put(quest.getName().toLowerCase(Locale.ROOT), quest);
			}
		}
	}

	public Skill resolveSkill(String skillName)
	{
		if (skillName == null || skillName.isEmpty())
		{
			return null;
		}
		try
		{
			return Skill.valueOf(skillName.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException ex)
		{
			return null;
		}
	}

	public Quest resolveQuest(String questNameOrEnum)
	{
		if (questNameOrEnum == null || questNameOrEnum.trim().isEmpty())
		{
			return null;
		}
		String key = questNameOrEnum.trim().toLowerCase(Locale.ROOT);
		Quest direct = questsByNormalizedName.get(key);
		if (direct != null)
		{
			return direct;
		}
		// Normalize punctuation differences
		String stripped = key.replace("'", "").replace("-", " ").replaceAll("\\s+", " ").trim();
		for (Quest q : Quest.values())
		{
			if (q.getName() != null)
			{
				String qNorm = q.getName().toLowerCase(Locale.ROOT)
					.replace("'", "").replace("-", " ").replaceAll("\\s+", " ").trim();
				if (qNorm.equals(stripped))
				{
					return q;
				}
			}
		}
		return null;
	}

	public int getSkillLevel(String skillName)
	{
		Skill skill = resolveSkill(skillName);
		if (skill == null || client == null)
		{
			return 0;
		}
		return client.getRealSkillLevel(skill);
	}

	public boolean meetsSkillLevel(String skillName, int requiredLevel)
	{
		return getSkillLevel(skillName) >= requiredLevel;
	}

	public QuestState getQuestState(String questNameOrEnum)
	{
		Quest quest = resolveQuest(questNameOrEnum);
		if (quest == null || client == null)
		{
			return null;
		}
		try
		{
			return quest.getState(client);
		}
		catch (Exception ex)
		{
			log.debug("Failed reading quest state for {}: {}", questNameOrEnum, ex.getMessage());
			return null;
		}
	}

	public boolean isQuestCompleted(String questNameOrEnum)
	{
		return getQuestState(questNameOrEnum) == QuestState.FINISHED;
	}

	public boolean isQuestInProgress(String questNameOrEnum)
	{
		return getQuestState(questNameOrEnum) == QuestState.IN_PROGRESS;
	}

	public boolean isDiaryCompleted(String diaryVarbitKey)
	{
		if (diaryVarbitKey == null || client == null)
		{
			return false;
		}
		Integer varbitId = DIARY_VARBIT_IDS.get(diaryVarbitKey);
		Integer threshold = DIARY_COMPLETED_THRESHOLDS.get(diaryVarbitKey);
		if (varbitId == null || threshold == null)
		{
			return false;
		}
		try
		{
			return client.getVarbitValue(varbitId) >= threshold;
		}
		catch (Exception ex)
		{
			log.debug("Failed reading diary varbit {}: {}", diaryVarbitKey, ex.getMessage());
			return false;
		}
	}

	public boolean meetsVarbitMin(Integer varbitId, Integer minValue)
	{
		if (varbitId == null || minValue == null || client == null)
		{
			return false;
		}
		try
		{
			return client.getVarbitValue(varbitId) >= minValue;
		}
		catch (Exception ex)
		{
			log.debug("Failed reading varbit {}: {}", varbitId, ex.getMessage());
			return false;
		}
	}

	public RequirementCheckResult evaluateStepRequirements(GuideStep step)
	{
		RequirementCheckResult result = new RequirementCheckResult();
		if (step == null)
		{
			return result;
		}

		for (Map.Entry<String, Integer> entry : step.getSkillRequirementsOrEmpty().entrySet())
		{
			int current = getSkillLevel(entry.getKey());
			result.getSkills().put(entry.getKey(),
				new RequirementCheckResult.SkillCheck(entry.getKey(), entry.getValue(), current));
		}

		for (String questReq : step.getQuestRequirementsOrEmpty())
		{
			result.getQuests().put(questReq, isQuestCompleted(questReq));
		}

		boolean bankFresh = bankService.isBankFresh();
		for (ItemRequirementSpec spec : step.getRequiredItemsOrEmpty())
		{
			int onPlayer = inventoryService.getOnPlayerCount(spec.getItemId());
			int inBank = bankFresh ? bankService.getObservedCount(spec.getItemId()) : 0;
			result.getItems().add(new RequirementCheckResult.ItemCheck(
				spec.getName(),
				spec.getItemId(),
				Math.max(1, spec.getQuantity()),
				onPlayer,
				inBank,
				bankFresh,
				spec.isPreserveForLater()
			));
		}

		return result;
	}
}
