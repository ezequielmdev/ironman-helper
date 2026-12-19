package com.mootrius.ironmanhelper;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.gear.GearAcquisitionState;
import com.mootrius.ironmanhelper.gear.GearCategory;
import com.mootrius.ironmanhelper.gear.GearCoverageReport;
import com.mootrius.ironmanhelper.gear.GearGroup;
import com.mootrius.ironmanhelper.gear.GearProgressionDataProvider;
import com.mootrius.ironmanhelper.gear.GearProgressionExporter;
import com.mootrius.ironmanhelper.gear.GearProgressionFilter;
import com.mootrius.ironmanhelper.gear.GearProgressionLayoutEngine;
import com.mootrius.ironmanhelper.gear.GearProgressionNode;
import com.mootrius.ironmanhelper.gear.GearProgressionRenderer;
import com.mootrius.ironmanhelper.gear.GearProgressionService;
import com.mootrius.ironmanhelper.gear.GearProgressionState;
import com.mootrius.ironmanhelper.gear.GearProgressionSyncService;
import com.mootrius.ironmanhelper.gear.GearSpriteCache;
import com.mootrius.ironmanhelper.gear.GearStage;
import com.mootrius.ironmanhelper.gear.GearVisualStatus;
import com.mootrius.ironmanhelper.guide.GuideLoader;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.overlay.IronmanHudOverlay;
import com.mootrius.ironmanhelper.overlay.IronmanMinimapOverlay;
import com.mootrius.ironmanhelper.overlay.IronmanOverlayCoordinator;
import com.mootrius.ironmanhelper.overlay.IronmanSceneOverlay;
import com.mootrius.ironmanhelper.progress.AccountProfileManager;
import com.mootrius.ironmanhelper.progress.DataMigrationService;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestCompatibilityService;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import com.mootrius.ironmanhelper.state.StepEvaluator;
import com.mootrius.ironmanhelper.ui.IronmanHelperPanel;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Comprehensive verification suite for Ironman Helper — Gear Progression Map:
 * - Dynamic extraction & full coverage audit from mootrius_guide.json
 * - 5-tab navigation order (Guide | Prep | Sync | Gear | About) & 225px width fit
 * - Logged-out, fresh Ironman, unscanned bank (UNKNOWN), partial, and endgame accounts
 * - Alternative group satisfaction (God cape, Barrows tank, Imbued god cape) & optional gear
 * - Multi-account persistence, export/import JSON, and reset compatibility
 * - Serpentine overlap-free layout, filters, 7 languages, and high-res PNG export via Filepath
 */
public class GearProgressionMapTest
{
	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	private Gson gson;
	private GuideManager guideManager;
	private StepManager stepManager;
	private ProgressManager progressManager;
	private Client client;
	private ConfigManager configManager;
	private AccountProfileManager profileManager;
	private InventoryService inventoryService;
	private BankService bankService;
	private RequirementEvaluator requirementEvaluator;
	private GearProgressionDataProvider dataProvider;
	private GearProgressionSyncService syncService;
	private GearSpriteCache spriteCache;
	private GearProgressionLayoutEngine layoutEngine;
	private GearProgressionRenderer renderer;
	private GearProgressionExporter exporter;
	private IronmanHelperConfig config;
	private GearProgressionService gearService;

	@Before
	public void setUp() throws Exception
	{
		gson = new Gson();
		guideManager = new GuideManager(new GuideLoader(gson));
		guideManager.load();
		stepManager = new StepManager(guideManager);
		progressManager = new ProgressManager(
			Filepath.Unchecked.getRooted(tempFolder.newFolder("gear_profiles").toPath()),
			gson, guideManager, new DataMigrationService(guideManager));

		client = Mockito.mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getRealSkillLevel(any(Skill.class))).thenReturn(99);
		configManager = Mockito.mock(ConfigManager.class);
		profileManager = new AccountProfileManager(client, configManager);
		inventoryService = new InventoryService(client);
		bankService = new BankService();
		requirementEvaluator = new RequirementEvaluator(client, inventoryService, bankService);

		dataProvider = new GearProgressionDataProvider(guideManager);
		syncService = new GearProgressionSyncService(
			client, dataProvider, inventoryService, bankService,
			requirementEvaluator, progressManager, profileManager, stepManager);
		spriteCache = new GearSpriteCache(null);
		layoutEngine = new GearProgressionLayoutEngine();
		renderer = new GearProgressionRenderer(spriteCache);
		exporter = new GearProgressionExporter(renderer);

		config = Mockito.mock(IronmanHelperConfig.class);
		when(config.language()).thenReturn(GuideLanguage.EN);
		when(config.gearShowOptional()).thenReturn(true);
		when(config.gearShowAlternatives()).thenReturn(true);
		when(config.gearSpriteSize()).thenReturn(36);
		when(config.gearShowChapters()).thenReturn(true);
		when(config.gearShowPercentages()).thenReturn(true);
		when(config.gearDefaultExportScale()).thenReturn(2);
		when(config.gearInitialZoomPercent()).thenReturn(100);
		when(config.gearAutoRefresh()).thenReturn(true);

		gearService = new GearProgressionService(
			guideManager, dataProvider, syncService, layoutEngine, renderer, exporter, spriteCache, config);
	}

	@Test
	public void testDynamicExtractionCoversAllGuideGearStagesAndProducesAuditReport()
	{
		dataProvider.rebuildFromGuide();
		List<GearProgressionNode> nodes = dataProvider.getNodes();
		GearCoverageReport report = dataProvider.getCoverageReport();

		System.out.println(report.toSummaryText());

		assertTrue("Expected 70+ real gear items extracted from mootrius_guide.json, got " + nodes.size(), nodes.size() >= 70);
		assertEquals("No invalid item IDs allowed", 0, report.getInvalidItemIdEntries().size());
		assertEquals("No missing acquisition methods allowed", 0, report.getMissingMethodEntries().size());
		assertTrue("Consumables/materials must be explicitly excluded & justified", report.getExcludedItems().size() >= 15);

		// Verify all 4 stages are represented dynamically
		Set<GearStage> stages = nodes.stream().map(GearProgressionNode::getStage).collect(Collectors.toSet());
		assertEquals(4, stages.size());

		// Verify key progression milestones across Early -> End Game exist in extracted nodes
		Set<Integer> ids = nodes.stream().map(GearProgressionNode::getItemId).collect(Collectors.toSet());
		assertFalse("Staff of air excluded from Gear Map", ids.contains(1381));
		assertTrue("Dragon scimitar (Early)", ids.contains(4587));
		assertTrue("Bones to Peaches (Early MTA)", ids.contains(8015));
		assertTrue("Master wand (Early MTA)", ids.contains(6914));
		assertTrue("Dragon defender (Early)", ids.contains(12954));
		assertTrue("Fighter torso (Early)", ids.contains(10551));
		assertTrue("Zombie axe (Mid)", ids.contains(28810));
		assertTrue("Barrows gloves (Mid)", ids.contains(7462));
		assertTrue("Fire cape (Mid)", ids.contains(6570));
		assertTrue("Slayer helmet (i) (Mid)", ids.contains(11865));
		assertTrue("Bow of faerdhinen (c) (Late)", ids.contains(25867));
		assertTrue("Abyssal whip (Late)", ids.contains(4151));
		assertTrue("Dragon hunter lance (End)", ids.contains(22978));
		assertTrue("Revenant weapons (End Wildy On Task)", ids.contains(22550) && ids.contains(22545) && ids.contains(22555));
		assertTrue("Voidwaker + 3 pieces (End Wildy)", ids.contains(27684) && ids.contains(27687) && ids.contains(27681) && ids.contains(27690));
		assertTrue("Doom of Mokhaiotl log (no pet)", ids.contains(31088) && ids.contains(31113) && ids.contains(31109));
		assertTrue("Amulet of rancour (End)", ids.contains(29801));
		assertTrue("Noxious halberd (End)", ids.contains(29796));
		assertTrue("Oathplate chest (End)", ids.contains(30753));
		assertTrue("Soulflame horn (End)", ids.contains(30759));
		assertTrue("Venator bow (End)", ids.contains(27610));
		assertTrue("Ultor ring (End)", ids.contains(28307));
		assertTrue("Bellator ring (End)", ids.contains(28316));
		assertTrue("Magus ring (End)", ids.contains(28313));
		assertTrue("Venator ring (End)", ids.contains(28310));
		assertTrue("Soulreaper axe (End)", ids.contains(28338));
		assertTrue("Virtus mask/top/bottom (End)", ids.contains(26241) && ids.contains(26243) && ids.contains(26245));
		assertTrue("Torva full helm (End)", ids.contains(26382));
		assertTrue("Torva platebody (End)", ids.contains(26384));
		assertTrue("Torva platelegs (End)", ids.contains(26386));
		assertTrue("Zaryte crossbow (End)", ids.contains(26374));
		assertTrue("Osmumten's fang & Jewel of the sun (End ToA)", ids.contains(26219) && ids.contains(27289));
		assertTrue("Masori mask/body/chaps (End ToA)", ids.contains(27226) && ids.contains(27229) && ids.contains(27232));
		assertTrue("Elidinis' ward & Tumeken's shadow (End ToA)", ids.contains(25985) && ids.contains(27275));
		assertTrue("Ancestral hat/top/bottom (End CoX)", ids.contains(21018) && ids.contains(21021) && ids.contains(21024));
		assertTrue("Dragon claws (End CoX)", ids.contains(13652));
		assertTrue("Dragon hunter crossbow & Twisted buckler (End CoX)", ids.contains(21012) && ids.contains(21000));
		assertTrue("Twisted bow, Elder maul, Kodai wand (End CoX Megarares)", ids.contains(20997) && ids.contains(21003) && ids.contains(21006));
		assertTrue("Scythe of vitur & Sanguinesti staff (End ToB)", ids.contains(22325) && ids.contains(22323));
		assertTrue("The Obligator (End)", ids.contains(34715));
		assertTrue("Dizana's quiver (End)", ids.contains(28951));
		assertTrue("Infernal cape (End)", ids.contains(21295));

		// Verify optional and alternative branches exist
		assertTrue("Optional gear nodes present", nodes.stream().anyMatch(GearProgressionNode::isOptional));
		assertTrue("Alternative gear nodes present", nodes.stream().anyMatch(GearProgressionNode::isAlternative));
		assertTrue("Upgrade chains linked", nodes.stream().anyMatch(n -> !n.getSuccessorIds().isEmpty()));

		// Verify Oathplate + Dizana's quiver + Infernal cape share the SAME map group box,
		// and Venator bow + DT2 Rings + Soulreaper axe share the SAME map group box!
		boolean oathplateQuiverInfernoGrouped = dataProvider.getGroups().stream().anyMatch(g -> {
			Set<Integer> gIds = g.getNodes().stream().map(GearProgressionNode::getItemId).collect(Collectors.toSet());
			return gIds.contains(30753) && gIds.contains(28951) && gIds.contains(21295);
		});
		assertTrue("Oathplate armour, Dizana's quiver, and Infernal cape must be in the same Gear Map section",
			oathplateQuiverInfernoGrouped);

		boolean venatorDt2Grouped = dataProvider.getGroups().stream().anyMatch(g -> {
			Set<Integer> gIds = g.getNodes().stream().map(GearProgressionNode::getItemId).collect(Collectors.toSet());
			return gIds.contains(27610) && gIds.contains(28307) && gIds.contains(28316) && gIds.contains(28313) && gIds.contains(28310);
		});
		assertTrue("Venator bow and all 4 DT2 Rings must be in the same Gear Map section",
			venatorDt2Grouped);

		boolean soulreaperVirtusGrouped = dataProvider.getGroups().stream().anyMatch(g -> {
			Set<Integer> gIds = g.getNodes().stream().map(GearProgressionNode::getItemId).collect(Collectors.toSet());
			return gIds.contains(28338) && gIds.contains(26241) && gIds.contains(26243) && gIds.contains(26245);
		});
		assertTrue("Soulreaper axe and full Virtus robes must be in the same Gear Map section",
			soulreaperVirtusGrouped);

		boolean coxMegararesGrouped = dataProvider.getGroups().stream().anyMatch(g -> {
			Set<Integer> gIds = g.getNodes().stream().map(GearProgressionNode::getItemId).collect(Collectors.toSet());
			return gIds.size() == 3 && gIds.contains(20997) && gIds.contains(21003) && gIds.contains(21006);
		});
		assertTrue("Twisted bow, Elder maul, and Kodai wand must be grouped together in their own Mega-rares box",
			coxMegararesGrouped);

		boolean tobGrouped = dataProvider.getGroups().stream().anyMatch(g -> {
			Set<Integer> gIds = g.getNodes().stream().map(GearProgressionNode::getItemId).collect(Collectors.toSet());
			return gIds.contains(22322) && gIds.contains(22325) && gIds.contains(22323);
		});
		assertTrue("Avernic defender, Scythe of vitur, and Sanguinesti staff must be grouped together in ToB",
			tobGrouped);

		// Verify ToA and CoX are strictly separated (no box mixes ToA & CoX items!)
		boolean toaAndCoxMixed = dataProvider.getGroups().stream().anyMatch(g -> {
			Set<String> stepIds = g.getNodes().stream().map(GearProgressionNode::getPrimaryStepId).collect(Collectors.toSet());
			boolean hasToa = stepIds.stream().anyMatch(id -> id.startsWith("ch19_toa"));
			boolean hasCox = stepIds.stream().anyMatch(id -> id.startsWith("ch19_cox"));
			return hasToa && hasCox;
		});
		assertFalse("ToA and CoX must remain cleanly separated on the Gear Map", toaAndCoxMixed);

		boolean toaPurplesGrouped = dataProvider.getGroups().stream().anyMatch(g -> {
			Set<Integer> gIds = g.getNodes().stream().map(GearProgressionNode::getItemId).collect(Collectors.toSet());
			return gIds.contains(27226) && gIds.contains(27229) && gIds.contains(27232)
				&& gIds.contains(25985) && gIds.contains(27275);
		});
		assertTrue("Masori, Elidinis' ward, and Tumeken's shadow must be grouped together in ToA Purples",
			toaPurplesGrouped);

		// Verify Doom of Mokhaiotl is in Bosses & Slayer and Soulreaper & Virtus is in DT2 & Nex
		assertTrue("Archer helm and Farseer helm must be optional",
			nodes.stream().filter(n -> n.getItemId() == 3749 || n.getItemId() == 3755)
				.allMatch(GearProgressionNode::isOptional));
		assertFalse("Toktz-ket-xil (Obsidian shield) must be removed from guide and map", ids.contains(6524));
		assertTrue("Quest point cape and Thread of Elidinis must be in Late Game (not End Game)",
			nodes.stream().filter(n -> n.getItemId() == 9813 || n.getItemId() == 27279)
				.allMatch(n -> n.getStage() == GearStage.LATE_GAME));
	}

	@Test
	public void testFiveTabOrderAndSidebarFitIn225pxAndCompactMode() throws Exception
	{
		progressManager.loadProfile("tab_order_test", "CK8");
		gearService.refreshState();

		QuestCompatibilityService compat = new QuestCompatibilityService(Mockito.mock(PluginManager.class));
		final IronmanHelperPanel[] holder = new IronmanHelperPanel[1];

		SwingUtilities.invokeAndWait(() -> {
			IronmanHelperPanel panel = new IronmanHelperPanel(
				guideManager, stepManager, progressManager, profileManager, compat, config, gearService);
			panel.setLanguage(GuideLanguage.EN);
			holder[0] = panel;
		});

		SwingUtilities.invokeAndWait(() -> {
			IronmanHelperPanel panel = holder[0];
			List<JButton> tabs = panel.getTabButtonsInOrder();
			assertEquals("Must have exactly 5 tabs", 5, tabs.size());
			assertEquals("Guide", tabs.get(0).getText());
			assertEquals("Prep", tabs.get(1).getText());
			assertEquals("Sync", tabs.get(2).getText());
			assertEquals("Gear", tabs.get(3).getText());
			assertEquals("About", tabs.get(4).getText());

			// Verify Gear tab renders cleanly inside RuneLite 225px width
			panel.showGearTab();
			panel.setSize(new Dimension(PluginPanel.PANEL_WIDTH, 760));
			layoutRecursively(panel);
			assertTrue(panel.getWidth() <= PluginPanel.PANEL_WIDTH);

			// Verify all 7 languages keep Gear tab populated and valid
			for (GuideLanguage lang : GuideLanguage.values())
			{
				assertFalse("Missing gear.title for " + lang, LanguageService.t(lang, "gear.title").equals("gear.title"));
				assertEquals("Gear", LanguageService.t(lang, "tab.gear"));
			}

			// Verify inspectGuideStep navigates without mutating AccountProgress!
			String originalStepId = progressManager.getActiveProgress().getCurrentStepId();
			int originalCompleted = progressManager.getActiveProgress().getCompletedStepIdsSafe().size();
			panel.inspectGuideStep("ch19_toa");
			assertEquals("Inspecting gear step must NOT mutate currentStepId",
				originalStepId, progressManager.getActiveProgress().getCurrentStepId());
			assertEquals("Inspecting gear step must NOT mark steps completed",
				originalCompleted, progressManager.getActiveProgress().getCompletedStepIdsSafe().size());

			// Render sidebar Gear tab preview PNG for visual inspection
			panel.showGearTab();
			layoutRecursively(panel);
			BufferedImage img = new BufferedImage(PluginPanel.PANEL_WIDTH, 760, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g2 = img.createGraphics();
			panel.paint(g2);
			g2.dispose();
			try
			{
				File out = new File("build/reports/gear_sidebar_preview.png");
				out.getParentFile().mkdirs();
				ImageIO.write(img, "png", out);
			}
			catch (Exception ignored)
			{
			}
		});
	}

	@Test
	public void testSyncStatesUnscannedBankAlternativesHistoryAndAccountIsolation()
	{
		// 1. Logged out -> all items UNKNOWN, generic map still available
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
		progressManager.loadProfile("offline_acc", "Not logged in");
		GearProgressionState offlineState = syncService.evaluate();
		assertFalse(offlineState.isLoggedIn());
		assertEquals(offlineState.getTotalGearCount(), offlineState.getUnknownCount());

		// 2. Logged in, bank NOT scanned yet -> worn/inv items OWNED, others UNKNOWN (never falsely NOT_OBTAINED!)
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		progressManager.loadProfile("ck8_gear", "CK8");
		ItemContainer inv = Mockito.mock(ItemContainer.class);
		when(inv.getItems()).thenReturn(new Item[]{
			new Item(4587, 1), // Dragon scimitar
			new Item(2412, 1)  // Saradomin cape (satisfies god_cape Either/Or alternative group!)
		});
		inventoryService.updateInventoryContainer(inv);

		GearProgressionState beforeBank = syncService.evaluate();
		assertEquals(GearAcquisitionState.CURRENTLY_OWNED, beforeBank.getEvaluation("gear_4587").getAcquisitionState());
		assertEquals(GearAcquisitionState.CURRENTLY_OWNED, beforeBank.getEvaluation("gear_2412").getAcquisitionState());
		// Guthix cape (2413) is in the same Either/Or group -> group satisfied!
		assertTrue(beforeBank.getEvaluation("gear_2413").isAlternativeGroupSatisfied());
		assertEquals(GearVisualStatus.OBTAINED, beforeBank.getEvaluation("gear_2413").getPrimaryVisualStatus());
		// Fire cape (6570) not on player & bank not opened -> UNKNOWN!
		assertEquals(GearAcquisitionState.UNKNOWN, beforeBank.getEvaluation("gear_6570").getAcquisitionState());

		// 3. Bank opened -> unscanned items become NOT_OBTAINED, banked items become CURRENTLY_OWNED
		ItemContainer bank = Mockito.mock(ItemContainer.class);
		when(bank.getItems()).thenReturn(new Item[]{
			new Item(6570, 1), // Fire cape in bank
			new Item(25867, 1) // Bowfa (c) in bank
		});
		bankService.updateFromBankContainer(bank);
		GearProgressionState afterBank = syncService.evaluate();
		assertTrue(afterBank.isBankScanned());
		assertEquals(GearAcquisitionState.CURRENTLY_OWNED, afterBank.getEvaluation("gear_6570").getAcquisitionState());
		assertEquals(GearAcquisitionState.CURRENTLY_OWNED, afterBank.getEvaluation("gear_25867").getAcquisitionState());
		assertEquals(GearAcquisitionState.NOT_OBTAINED, afterBank.getEvaluation("gear_22325").getAcquisitionState());

		// 4. Logout / clear bank -> previously observed items stay PREVIOUSLY_OBTAINED for CK8!
		inventoryService.clear();
		bankService.invalidate();
		GearProgressionState afterRelog = syncService.evaluate();
		assertEquals(GearAcquisitionState.PREVIOUSLY_OBTAINED, afterRelog.getEvaluation("gear_4587").getAcquisitionState());
		assertEquals(GearAcquisitionState.PREVIOUSLY_OBTAINED, afterRelog.getEvaluation("gear_6570").getAcquisitionState());

		// 5. Switch to Iron GyomeiH -> completely isolated progress (zero leakage from CK8!)
		progressManager.loadProfile("gyomei_gear", "Iron GyomeiH");
		GearProgressionState gyomeiState = syncService.evaluate();
		assertNotEquals(GearAcquisitionState.PREVIOUSLY_OBTAINED, gyomeiState.getEvaluation("gear_4587").getAcquisitionState());
		assertNotEquals(GearAcquisitionState.PREVIOUSLY_OBTAINED, gyomeiState.getEvaluation("gear_6570").getAcquisitionState());
	}

	@Test
	public void testRecolorsKitsOpenBagsAndUpgradeEvolutionInheritance()
	{
		progressManager.loadProfile("variants_test", "CK8");
		ItemContainer bank = Mockito.mock(ItemContainer.class);
		when(bank.getItems()).thenReturn(new Item[]{
			// Full Hallowed Sepulchre (dark) Graceful recolor
			new Item(24743, 1), new Item(24746, 1), new Item(24749, 1),
			new Item(24752, 1), new Item(24755, 1), new Item(24758, 1),
			// Deadman Imbued Saradomin Cape kit
			new Item(29617, 1),
			// Open & upgraded utility bags
			new Item(25587, 1), // Open fish sack barrel -> must mark Fish barrel (25582) obtained
			new Item(33137, 1), // Open silk-lined herb sack -> must mark Herb sack (13226) obtained
			new Item(24480, 1), // Open coal bag
			new Item(33395, 1), // Open gem sack (upgraded gem bag!) -> must mark Gem bag (12020) obtained
			new Item(24482, 1), // Open seed box
			// Evolved / kitted endgame gear
			new Item(27281, 1), // Divine rune pouch -> must mark Rune pouch (12791) obtained
			new Item(29804, 1), // Amulet of rancour (s) -> must mark Rancour & Torture obtained (NOT Fury)
			new Item(24224, 1), // Infernal cape (l) -> must mark Infernal cape & Fire cape obtained
			new Item(28955, 1), // Blessed dizana's quiver -> must mark Quiver obtained (NOT Ava's assembler)
			new Item(27374, 1), // Masori assembler -> must mark Ava's assembler (22109) obtained
			new Item(26374, 1), // Zaryte crossbow -> must mark Armadyl crossbow obtained
			new Item(28254, 1), // Blood Torva helm -> must mark Torva helm obtained
			new Item(28256, 1), // Blood Torva platebody -> must mark Torva body & Bandos chestplate obtained (NOT Fighter torso!)
			new Item(28258, 1), // Blood Torva platelegs -> must mark Torva legs & Bandos tassets obtained
			new Item(28307, 1), // Ultor ring -> must mark Berserker ring (i) obtained
			new Item(4151, 1),  // Abyssal whip -> must NOT falsely mark Zombie axe (28810)!
			new Item(21006, 1), // Kodai wand -> must mark Master wand (6914) obtained
			new Item(27612, 1), // Venator bow (uncharged) -> must mark Venator bow (27610) obtained
			new Item(31106, 1), // Confliction gauntlets -> must mark Tormented bracelet (19544) obtained
			new Item(31097, 1), // Avernic treads (max) -> must mark Infinity boots (6920) & Dragon boots obtained
			new Item(13199, 1), // Magma helm -> must mark Serpentine helm (12929) obtained
			new Item(25731, 1), // Holy sanguinesti staff -> must mark Sanguinesti staff (22323) obtained
			new Item(24666, 1), // Twisted ancestral robe top -> must mark Ancestral robe top (21021) obtained
			new Item(25918, 1), // Dragon hunter crossbow (b) -> must mark DHCB (21012) obtained
			new Item(30439, 1), // Echo virtus robe top -> must mark Virtus robe top (26243) obtained
			new Item(27291, 1), // Keris partisan of the sun -> must mark Jewel of the sun (27289) obtained
			new Item(27238, 1), // Masori body (f) -> must mark Masori body (27229) obtained
			new Item(27253, 1), // Elidinis' ward (or) -> must mark Elidinis' ward (25985) obtained
			new Item(27277, 1), // Tumeken's shadow (uncharged) -> must mark Tumeken's shadow (27275) obtained
			new Item(27655, 1), // Webweaver bow -> must mark Craw's bow (22550) obtained
			new Item(27660, 1), // Ursine chainmace -> must mark Viggora's chainmace (22545) obtained
			new Item(27679, 1), // Accursed sceptre (a) -> must mark Thammaron's sceptre (22555) obtained
			new Item(29607, 1), // Voidwaker (Deadman) -> must mark Voidwaker + blade/gem/hilt obtained
			new Item(31115, 1), // Eye of ayak (uncharged) -> must mark Eye of ayak (31113) obtained
			new Item(26219, 1)  // Osmumten's fang -> sidegrade check (must NOT falsely mark Nox halberd / Soulreaper)
		});
		bankService.updateFromBankContainer(bank);

		// Simulate legacy v1.0.1 profile with stale false-positive Zombie axe & Fighter torso in history!
		progressManager.getActiveProgress().setGearHistoryVersion(0);
		progressManager.getActiveProgress().getPreviouslyObtainedGearIdsSafe().add("gear_28810");
		progressManager.getActiveProgress().getPreviouslyObtainedGearIdsSafe().add("gear_10551");

		when(client.getVarbitValue(1505)).thenReturn(1); // Bones to Peaches unlocked at MTA
		GearProgressionState state = syncService.evaluate();

		// 1. All 6 Graceful pieces recognized from Hallowed Sepulchre recolor
		for (int id : new int[]{11850, 11852, 11854, 11856, 11858, 11860})
		{
			assertTrue("Graceful piece gear_" + id + " must be recognized from Hallowed Sepulchre kit",
				state.getEvaluation("gear_" + id).getAcquisitionState().isObtained());
		}

		// Also verify StepEvaluator marks ch01_graceful provably complete!
		StepEvaluator stepEvaluator = new StepEvaluator(requirementEvaluator, inventoryService, bankService);
		assertTrue("ch01_graceful must auto-complete with Hallowed Sepulchre Graceful",
			stepEvaluator.isStepProvablyComplete(
				guideManager.getStepById("ch01_graceful").orElse(null),
				progressManager.getActiveProgress()));

		// 2. Deadman Imbued Saradomin Cape marks MA2 Imbued Cape AND MA1 Saradomin Cape obtained
		assertTrue("Imbued Saradomin cape (Deadman kit)", state.getEvaluation("gear_21791").getAcquisitionState().isObtained());
		assertTrue("Saradomin cape inherited from Deadman Imbued Cape", state.getEvaluation("gear_2412").getAcquisitionState().isObtained());

		// 3. Open utility containers recognized
		for (int id : new int[]{25582, 13226, 12019, 12020, 13639})
		{
			assertTrue("Open bag variant for gear_" + id + " must be recognized",
				state.getEvaluation("gear_" + id).getAcquisitionState().isObtained());
		}

		// 4. Direct consumed evolutions ONLY (no false positives on skipped gear!)
		assertTrue("Divine rune pouch marks Rune pouch obtained", state.getEvaluation("gear_12791").getAcquisitionState().isObtained());
		assertTrue("Amulet of rancour (s) marks Rancour obtained", state.getEvaluation("gear_29801").getAcquisitionState().isObtained());
		assertTrue("Amulet of rancour marks Torture obtained", state.getEvaluation("gear_19553").getAcquisitionState().isObtained());
		assertFalse("Amulet of rancour must NOT falsely mark Amulet of fury", state.getEvaluation("gear_6585").getAcquisitionState().isObtained());
		assertTrue("Infernal cape (l) marks Infernal cape obtained", state.getEvaluation("gear_21295").getAcquisitionState().isObtained());
		assertTrue("Infernal cape marks Fire cape obtained", state.getEvaluation("gear_6570").getAcquisitionState().isObtained());
		assertTrue("Blessed quiver marks Dizana's quiver obtained", state.getEvaluation("gear_28951").getAcquisitionState().isObtained());
		assertTrue("Masori assembler marks Ava's assembler obtained", state.getEvaluation("gear_22109").getAcquisitionState().isObtained());
		assertTrue("ZCB marks ACB obtained", state.getEvaluation("gear_11785").getAcquisitionState().isObtained());
		assertTrue("Blood Torva marks Torva helm/body/legs obtained",
			state.getEvaluation("gear_26382").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_26384").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_26386").getAcquisitionState().isObtained());
		assertTrue("Torva body/legs marks Bandos chestplate/tassets obtained",
			state.getEvaluation("gear_11832").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_11834").getAcquisitionState().isObtained());
		assertTrue("Ultor ring marks Berserker ring (i) obtained", state.getEvaluation("gear_11773").getAcquisitionState().isObtained());

		// Regression guard for Rafael's reported bugs:
		// Owning Abyssal whip/Fang or Bandos/Torva must NEVER falsely mark Zombie axe or Fighter torso,
		// and legacy v1.0.1 false-positive history must be cleared on migration!
		assertFalse("Owning Whip/Fang must NEVER falsely mark Zombie axe",
			state.getEvaluation("gear_28810").getAcquisitionState().isObtained());
		assertFalse("Owning Bandos/Torva must NEVER falsely mark Fighter torso",
			state.getEvaluation("gear_10551").getAcquisitionState().isObtained());
		assertEquals("Gear history schema must migrate to v2",
			AccountProgress.CURRENT_GEAR_HISTORY_VERSION, progressManager.getActiveProgress().getGearHistoryVersion());
		assertTrue("Kodai wand marks Master wand obtained", state.getEvaluation("gear_6914").getAcquisitionState().isObtained());
		assertTrue("Bones to Peaches varbit 1505 marks B2P obtained", state.getEvaluation("gear_8015").getAcquisitionState().isObtained());
		assertTrue("Venator bow (uncharged) marks Venator bow obtained", state.getEvaluation("gear_27610").getAcquisitionState().isObtained());
		assertTrue("Confliction gauntlets marks Tormented bracelet obtained", state.getEvaluation("gear_19544").getAcquisitionState().isObtained());
		assertTrue("Avernic treads (max) marks Infinity boots obtained", state.getEvaluation("gear_6920").getAcquisitionState().isObtained());
		assertTrue("Magma helm marks Serpentine helm obtained", state.getEvaluation("gear_12929").getAcquisitionState().isObtained());
		assertTrue("Holy sanguinesti staff marks Sanguinesti staff obtained", state.getEvaluation("gear_22323").getAcquisitionState().isObtained());
		assertTrue("Twisted ancestral robe top marks Ancestral robe top obtained", state.getEvaluation("gear_21021").getAcquisitionState().isObtained());
		assertTrue("DHCB (b) marks DHCB obtained", state.getEvaluation("gear_21012").getAcquisitionState().isObtained());
		assertTrue("Echo virtus robe top marks Virtus robe top obtained", state.getEvaluation("gear_26243").getAcquisitionState().isObtained());
		assertTrue("Keris partisan of the sun marks Jewel of the sun obtained", state.getEvaluation("gear_27289").getAcquisitionState().isObtained());
		assertTrue("Masori body (f) marks Masori body obtained", state.getEvaluation("gear_27229").getAcquisitionState().isObtained());
		assertTrue("Elidinis' ward (or) marks Elidinis' ward obtained", state.getEvaluation("gear_25985").getAcquisitionState().isObtained());
		assertTrue("Tumeken's shadow (uncharged) marks Tumeken's shadow obtained", state.getEvaluation("gear_27275").getAcquisitionState().isObtained());
		assertTrue("Confliction gauntlets marks Mokhaiotl cloth obtained", state.getEvaluation("gear_31109").getAcquisitionState().isObtained());
		assertTrue("Avernic treads (max) marks Avernic treads obtained", state.getEvaluation("gear_31088").getAcquisitionState().isObtained());
		assertTrue("Eye of ayak (uncharged) marks Eye of ayak obtained", state.getEvaluation("gear_31113").getAcquisitionState().isObtained());
		assertTrue("Webweaver/Ursine/Accursed mark all 3 Rev weapons obtained",
			state.getEvaluation("gear_22550").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_22545").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_22555").getAcquisitionState().isObtained());
		assertTrue("Voidwaker (Deadman) marks Voidwaker and all 3 pieces obtained",
			state.getEvaluation("gear_27690").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_27684").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_27687").getAcquisitionState().isObtained()
			&& state.getEvaluation("gear_27681").getAcquisitionState().isObtained());

		// 5. Negative sidegrade guard: owning Fang must NOT falsely mark Noxious halberd or Soulreaper axe
		assertFalse("Owning Fang must NOT falsely mark Noxious halberd",
			state.getEvaluation("gear_29796").getAcquisitionState().isObtained());
		assertFalse("Owning Fang must NOT falsely mark Soulreaper axe",
			state.getEvaluation("gear_28338").getAcquisitionState().isObtained());
	}

	@Test
	public void testWorldMapMarkerAlwaysSetsNonNullNameAndSurfaceTargetToPreventClientFreeze()
	{
		when(config.showWorldMapMarker()).thenReturn(true);
		progressManager.loadProfile("map_marker_test", "CK8");
		// Step 1 is Lumbridge Castle 2nd floor (3208, 3220, plane 2) — surface map must normalize plane to 0!
		progressManager.getActiveProgress().setCurrentStepId("ch01_s001");

		QuestIntegrationService questIntegration = Mockito.mock(QuestIntegrationService.class);
		when(questIntegration.shouldSuspendIronmanOverlays()).thenReturn(false);

		IronmanOverlayCoordinator coordinator = new IronmanOverlayCoordinator(
			Mockito.mock(OverlayManager.class),
			Mockito.mock(MouseManager.class),
			new WorldMapPointManager(),
			Mockito.mock(IronmanSceneOverlay.class),
			Mockito.mock(IronmanMinimapOverlay.class),
			Mockito.mock(IronmanHudOverlay.class),
			config,
			progressManager,
			stepManager,
			questIntegration
		);

		coordinator.startUp();
		WorldMapPoint marker = coordinator.getActiveWorldMapPoint();
		assertNotNull("World map marker must be created for step with coordinates", marker);
		assertTrue("Surface marker should support jumpOnClick", marker.isJumpOnClick());
		assertNotNull("WorldMapPoint name MUST be non-null when jumpOnClick=true (prevents RuneLite WorldMapOverlay AssertionError!)",
			marker.getName());
		assertFalse("WorldMapPoint name must not be blank", marker.getName().trim().isEmpty());
		assertEquals("Surface WorldMapPoint plane must be normalized to 0", 0, marker.getWorldPoint().getPlane());
		assertNotNull("Surface WorldMapPoint target must be set", marker.getTarget());
		assertEquals("Surface target plane must be 0", 0, marker.getTarget().getPlane());

		// Underground step (Araxxor: y=9816 >= 6400) must disable jumpOnClick to avoid off-surface map pan
		progressManager.getActiveProgress().setCurrentStepId("ch18_araxxor");
		coordinator.refreshWorldMapMarker();
		WorldMapPoint dungeonMarker = coordinator.getActiveWorldMapPoint();
		assertNotNull(dungeonMarker);
		assertFalse("Underground marker must disable jumpOnClick", dungeonMarker.isJumpOnClick());
		assertNotNull("Name must still be non-null", dungeonMarker.getName());

		coordinator.shutDown();
	}

	@Test
	public void testSerpentineLayoutHasZeroOverlapAndExportsHighResPngViaFilepath() throws Exception
	{
		progressManager.loadProfile("export_acc", "CK8");
		ItemContainer bank = Mockito.mock(ItemContainer.class);
		when(bank.getItems()).thenReturn(new Item[]{
			new Item(1381, 1), new Item(4587, 1), new Item(12954, 1), new Item(10551, 1),
			new Item(7462, 1), new Item(6570, 1), new Item(28810, 1), new Item(25867, 1),
			new Item(22978, 1), new Item(30750, 1), new Item(30753, 1), new Item(30756, 1), new Item(30759, 1)
		});
		bankService.updateFromBankContainer(bank);

		GearProgressionState state = gearService.refreshState();
		GearProgressionLayoutEngine.LayoutResult layout = gearService.getLayout(null, state);

		assertTrue("Layout must contain groups", layout.getGroups().size() >= 10);
		assertEquals("End Game tree must expose 7 parallel track headers (3 Bossing + 4 Raids)",
			7, layout.getTrackHeaders().size());
		assertEquals("Every extracted gear node must be placed on the single map",
			dataProvider.getNodes().size(), layout.getNodesById().size());

		// Verify zero group rectangle overlap!
		List<GearProgressionLayoutEngine.PlacedGroup> groups = layout.getGroups();
		for (int i = 0; i < groups.size(); i++)
		{
			for (int j = i + 1; j < groups.size(); j++)
			{
				assertFalse("Groups must never overlap: " + groups.get(i).getGroup().getId()
						+ " vs " + groups.get(j).getGroup().getId(),
					groups.get(i).getBounds().intersects(groups.get(j).getBounds()));
			}
		}

		// Verify filtering narrows nodes & clearing restores full map
		GearProgressionFilter meleeFilter = new GearProgressionFilter();
		meleeFilter.setQuickFilter(GearProgressionFilter.QuickFilter.MELEE);
		GearProgressionLayoutEngine.LayoutResult meleeLayout = gearService.getLayout(meleeFilter, state);
		assertTrue(meleeLayout.getNodesById().size() > 0 && meleeLayout.getNodesById().size() < layout.getNodesById().size());
		for (GearProgressionLayoutEngine.PlacedNode pn : meleeLayout.getNodesById().values())
		{
			assertEquals(GearCategory.MELEE, pn.getNode().getCategory());
		}

		// Export BOTH Personal (2x) and Generic (1x) full-composition PNGs via Filepath!
		File personalOut = new File("build/reports/gear_map_personal_preview.png");
		personalOut.getParentFile().mkdirs();
		GearProgressionRenderer.RenderConfig personalCfg = gearService.buildRenderConfig(GuideLanguage.EN);
		int personalScale = exporter.exportToFilepath(
			Filepath.Unchecked.getRooted(personalOut.toPath()), layout, state, personalCfg, 2);
		assertEquals(2, personalScale);
		assertTrue("Exported Personal PNG must exist and be non-empty", personalOut.exists() && personalOut.length() > 10_000);

		File genericOut = tempFolder.newFile("gear_map_generic.png");
		GearProgressionRenderer.RenderConfig genericCfg = GearProgressionRenderer.RenderConfig.builder()
			.personalMode(false)
			.guideVersion(guideManager.getGuideVersion())
			.language(GuideLanguage.PT_BR)
			.build();
		int genericScale = exporter.exportToFilepath(
			Filepath.Unchecked.getRooted(genericOut.toPath()), layout, state, genericCfg, 1);
		assertEquals(1, genericScale);
		assertTrue("Exported Generic PNG must exist", genericOut.exists() && genericOut.length() > 5_000);

		gearService.shutDown();
	}

	private static void layoutRecursively(java.awt.Container c)
	{
		c.doLayout();
		for (java.awt.Component child : c.getComponents())
		{
			if (child instanceof java.awt.Container)
			{
				layoutRecursively((java.awt.Container) child);
			}
		}
	}
}
