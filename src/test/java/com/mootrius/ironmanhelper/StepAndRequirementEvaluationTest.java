package com.mootrius.ironmanhelper;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.guide.GuideLoader;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.CompletionCondition;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.ItemRequirementSpec;
import com.mootrius.ironmanhelper.model.RequirementCheckResult;
import com.mootrius.ironmanhelper.model.StepType;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.LocationService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import com.mootrius.ironmanhelper.state.StepEvaluator;
import java.util.Collections;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.Varbits;
import net.runelite.api.coords.WorldPoint;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class StepAndRequirementEvaluationTest
{
	private Client client;
	private InventoryService inventoryService;
	private BankService bankService;
	private LocationService locationService;
	private RequirementEvaluator requirementEvaluator;
	private StepEvaluator stepEvaluator;

	@Before
	public void setUp()
	{
		client = Mockito.mock(Client.class);
		inventoryService = new InventoryService(client);
		bankService = new BankService();
		locationService = new LocationService(client);
		requirementEvaluator = new RequirementEvaluator(client, inventoryService, bankService);
		stepEvaluator = new StepEvaluator(requirementEvaluator, inventoryService, bankService, locationService);
	}

	@Test
	public void testSkillLevelAutoCompletion()
	{
		when(client.getRealSkillLevel(Skill.THIEVING)).thenReturn(49);

		GuideStep step = new GuideStep();
		step.setId("s_thief");
		step.setStepType(StepType.SKILL_TRAINING);
		step.setCompletionCondition(new CompletionCondition("SKILL_LEVEL", null, null, Map.of("THIEVING", 50), null));

		assertFalse(stepEvaluator.isStepProvablyComplete(step, new AccountProgress()));

		when(client.getRealSkillLevel(Skill.THIEVING)).thenReturn(50);
		assertTrue(stepEvaluator.isStepProvablyComplete(step, new AccountProgress()));
	}

	@Test
	public void testDiaryCompletionRespectsKaramjaThreshold()
	{
		GuideStep karamja = new GuideStep();
		karamja.setId("s_karamja");
		karamja.setStepType(StepType.DIARY);
		karamja.setCompletionCondition(new CompletionCondition("DIARY_COMPLETE", null, "DIARY_KARAMJA_EASY", null, null));

		// In OSRS, Karamja Easy varbit=1 means started, 2 means completed
		when(client.getVarbitValue(Varbits.DIARY_KARAMJA_EASY)).thenReturn(1);
		assertFalse(stepEvaluator.isStepProvablyComplete(karamja, new AccountProgress()));

		when(client.getVarbitValue(Varbits.DIARY_KARAMJA_EASY)).thenReturn(2);
		assertTrue(stepEvaluator.isStepProvablyComplete(karamja, new AccountProgress()));

		// Standard diary (Morytania Hard) completes at 1
		GuideStep mory = new GuideStep();
		mory.setId("s_mory");
		mory.setStepType(StepType.DIARY);
		mory.setCompletionCondition(new CompletionCondition("DIARY_COMPLETE", null, "DIARY_MORYTANIA_HARD", null, null));

		when(client.getVarbitValue(Varbits.DIARY_MORYTANIA_HARD)).thenReturn(0);
		assertFalse(stepEvaluator.isStepProvablyComplete(mory, new AccountProgress()));

		when(client.getVarbitValue(Varbits.DIARY_MORYTANIA_HARD)).thenReturn(1);
		assertTrue(stepEvaluator.isStepProvablyComplete(mory, new AccountProgress()));
	}

	@Test
	public void testBankFreshnessAndInvalidationSafety()
	{
		ItemContainer inv = mock(ItemContainer.class);
		when(inv.getItems()).thenReturn(new Item[]{new Item(1381, 1)}); // Staff of air
		inventoryService.updateInventoryContainer(inv);

		ItemContainer bank = mock(ItemContainer.class);
		when(bank.getItems()).thenReturn(new Item[]{new Item(562, 6500)}); // Chaos runes

		// Before bank is opened: bank must NOT be treated as fresh
		assertFalse(bankService.isBankFresh());
		assertEquals(0, bankService.getObservedCount(562));

		// After bank is opened: counts reflect fresh bank observation
		bankService.updateFromBankContainer(bank);
		assertTrue(bankService.isBankFresh());
		assertEquals(6500, bankService.getObservedCount(562));

		GuideStep step = new GuideStep();
		step.setId("s_req");
		step.setRequiredItems(Collections.singletonList(new ItemRequirementSpec("Chaos rune", 562, 6500, false)));
		RequirementCheckResult check = requirementEvaluator.evaluateStepRequirements(step);
		assertEquals(1, check.getItems().size());
		assertFalse(check.getItems().get(0).isMetOnPlayer());
		assertTrue(check.getItems().get(0).isMetIncludingBank());

		// After logout/account switch invalidation: stale bank data is wiped!
		bankService.invalidate();
		assertFalse(bankService.isBankFresh());
		assertEquals(0, bankService.getObservedCount(562));
	}

	@Test
	public void testManualStepNeverFalsePositivesFromItemOwnership()
	{
		ItemContainer inv = mock(ItemContainer.class);
		when(inv.getItems()).thenReturn(new Item[]{new Item(995, 10000)});
		inventoryService.updateInventoryContainer(inv);

		GuideStep manualStep = new GuideStep();
		manualStep.setId("s_manual");
		manualStep.setStepType(StepType.GENERAL);
		manualStep.setCompletionCondition(new CompletionCondition("MANUAL", null, null, null, null));

		assertFalse(stepEvaluator.isStepProvablyComplete(manualStep, new AccountProgress()));
	}

	@Test
	public void testAllLowerSkillStepsAutoCompleteWhenHigherLevelReached()
	{
		GuideManager gm = new GuideManager(new GuideLoader(new Gson()));
		gm.load();
		// Account has 43 Thieving: steps for 5, 25, and 43 Thieving must ALL evaluate as provably complete
		when(client.getRealSkillLevel(Skill.THIEVING)).thenReturn(43);

		AccountProgress progress = new AccountProgress();
		GuideStep s5 = gm.getStepById("ch01_s002").orElseThrow();
		GuideStep s25 = gm.getStepById("ch01_s003").orElseThrow();
		GuideStep s43 = gm.getStepById("ch01_s004").orElseThrow();
		GuideStep s50 = gm.getStepById("ch01_s010").orElseThrow();

		assertTrue("5 Thieving step must auto-complete when player has 43 Thieving",
			stepEvaluator.isStepProvablyComplete(s5, progress));
		assertTrue("25 Thieving step must auto-complete when player has 43 Thieving",
			stepEvaluator.isStepProvablyComplete(s25, progress));
		assertTrue("42.5/43 Thieving step must auto-complete when player has 43 Thieving",
			stepEvaluator.isStepProvablyComplete(s43, progress));
		assertFalse("50 Thieving step must NOT auto-complete at 43 Thieving",
			stepEvaluator.isStepProvablyComplete(s50, progress));
	}

	@Test
	public void testAuburyRunesStrongholdFairytaleAutoCompleteAndLocalization()
	{
		GuideManager gm = new GuideManager(new GuideLoader(new Gson()));
		gm.load();
		AccountProgress progress = new AccountProgress();

		// 1. Aubury runes step (ch01_s007): auto-completes once Mind, Water, Earth, Fire runes are owned
		GuideStep auburyStep = gm.getStepById("ch01_s007").orElseThrow();
		assertFalse(stepEvaluator.isStepProvablyComplete(auburyStep, progress));

		ItemContainer inv = mock(ItemContainer.class);
		when(inv.getItems()).thenReturn(new Item[]{
			new Item(558, 100), // Mind rune
			new Item(555, 100), // Water rune
			new Item(557, 100), // Earth rune
			new Item(554, 100)  // Fire rune
		});
		inventoryService.updateInventoryContainer(inv);
		assertTrue("Aubury runes step must auto-complete once all 4 runes are bought",
			stepEvaluator.isStepProvablyComplete(auburyStep, progress));

		// 2. Stronghold of Security (ch01_s005) via VarbitID 2312
		GuideStep sosStep = gm.getStepById("ch01_s005").orElseThrow();
		when(client.getVarbitValue(2312)).thenReturn(0);
		assertFalse(stepEvaluator.isStepProvablyComplete(sosStep, progress));
		when(client.getVarbitValue(2312)).thenReturn(1);
		assertTrue(stepEvaluator.isStepProvablyComplete(sosStep, progress));

		// 3. Fairytale II Fairy Rings (ch01_s034) via VarbitID 2326 >= 40
		GuideStep ft2Step = gm.getStepById("ch01_s034").orElseThrow();
		when(client.getVarbitValue(2326)).thenReturn(20);
		assertFalse(stepEvaluator.isStepProvablyComplete(ft2Step, progress));
		when(client.getVarbitValue(2326)).thenReturn(40);
		assertTrue(stepEvaluator.isStepProvablyComplete(ft2Step, progress));

		// 4. Localization keeps English OSRS terms intact while translating action verbs
		assertTrue(auburyStep.getLocalizedTitle(GuideLanguage.PT_BR).startsWith("Compre"));
		assertTrue(auburyStep.getLocalizedTitle(GuideLanguage.PT_BR).contains("Aubury"));
		assertTrue(auburyStep.getLocalizedTitle(GuideLanguage.ES).startsWith("Compra"));
		assertTrue(auburyStep.getLocalizedTitle(GuideLanguage.EN).startsWith("Buy"));
	}

	@Test
	public void testToaRequiresAllThreeItemsAndLocksManualOverride()
	{
		GuideManager gm = new GuideManager(new GuideLoader(new Gson()));
		gm.load();
		AccountProgress progress = new AccountProgress();

		GuideStep toaStep = gm.getStepById("ch19_toa").orElseThrow();
		GuideStep manualStep = gm.getStepById("ch01_s001").orElseThrow();

		// ToA step must be strictly auto-verifiable (checkbox locked!) while manual tutorial step is not
		assertTrue("ToA step must be locked to automatic verification", stepEvaluator.isStepAutoVerifiable(toaStep));
		assertFalse("Manual step must remain manually checkable", stepEvaluator.isStepAutoVerifiable(manualStep));

		// Having only 2 of 3 ToA items (Osmumten's fang + Lightbearer) must NOT complete the step!
		ItemContainer partialInv = mock(ItemContainer.class);
		when(partialInv.getItems()).thenReturn(new Item[]{
			new Item(26219, 1), // Osmumten's fang
			new Item(25975, 1)  // Lightbearer
		});
		inventoryService.updateInventoryContainer(partialInv);
		assertFalse("ToA must NOT complete with only 2/3 items", stepEvaluator.isStepProvablyComplete(toaStep, progress));

		// Obtaining the remaining ToA entry items (Divine rune pouch 27281 + Keris partisan of the sun 27291) completes the step!
		ItemContainer fullBank = mock(ItemContainer.class);
		when(fullBank.getItems()).thenReturn(new Item[]{
			new Item(27281, 1), // Divine rune pouch in bank
			new Item(27291, 1)  // Keris partisan of the sun (satisfies Jewel of the sun 27289)
		});
		bankService.updateFromBankContainer(fullBank);
		assertTrue("ToA must complete once ALL entry items (inv + bank) are owned",
			stepEvaluator.isStepProvablyComplete(toaStep, progress));
	}

	@Test
	public void testLumbridgeBankStepAutoCompletesWhenEmptiedUpstairs()
	{
		GuideManager gm = new GuideManager(new GuideLoader(new Gson()));
		gm.load();
		GuideStep bankStep = gm.getStepById("ch01_s001").orElseThrow();
		AccountProgress progress = new AccountProgress();

		Player player = mock(Player.class);
		when(client.getLocalPlayer()).thenReturn(player);

		ItemContainer emptyInv = mock(ItemContainer.class);
		when(emptyInv.getItems()).thenReturn(new Item[0]);
		ItemContainer nonEmptyInv = mock(ItemContainer.class);
		when(nonEmptyInv.getItems()).thenReturn(new Item[]{ new Item(1265, 1) }); // Bronze pickaxe
		ItemContainer bankWithItems = mock(ItemContainer.class);
		when(bankWithItems.getItems()).thenReturn(new Item[]{ new Item(1265, 1), new Item(995, 25) });

		// 1. Not complete on ground floor (plane 0) even if empty + bank observed
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3208, 3220, 0));
		locationService.refreshLocation();
		inventoryService.updateInventoryContainer(emptyInv);
		bankService.updateFromBankContainer(bankWithItems);
		assertFalse("Must NOT complete on ground floor of Lumbridge Castle",
			stepEvaluator.isStepProvablyComplete(bankStep, progress));

		// 2. Upstairs on plane 2, but still carrying Tutorial Island item
		when(player.getWorldLocation()).thenReturn(new WorldPoint(3208, 3220, 2));
		locationService.refreshLocation();
		inventoryService.updateInventoryContainer(nonEmptyInv);
		assertFalse("Must NOT complete while still holding items in inventory",
			stepEvaluator.isStepProvablyComplete(bankStep, progress));

		// 3. Upstairs on plane 2, empty inventory & equipment, but bank not yet observed
		bankService.invalidate();
		inventoryService.updateInventoryContainer(emptyInv);
		assertFalse("Must NOT complete before opening/observing the bank",
			stepEvaluator.isStepProvablyComplete(bankStep, progress));

		// 4. Upstairs on plane 2, bank observed with items, inventory & equipment empty -> auto-completes!
		bankService.updateFromBankContainer(bankWithItems);
		assertTrue("Must auto-complete when inventory & equipment are emptied at Lumbridge Castle 2nd floor bank",
			stepEvaluator.isStepProvablyComplete(bankStep, progress));
	}
}
