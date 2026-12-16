package com.mootrius.ironmanhelper;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.guide.GuideLoader;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.PreparationSummary;
import com.mootrius.ironmanhelper.model.SyncRecommendation;
import com.mootrius.ironmanhelper.progress.DataMigrationService;
import com.mootrius.ironmanhelper.progress.GuideSyncService;
import com.mootrius.ironmanhelper.progress.PreparationManager;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import com.mootrius.ironmanhelper.state.StepEvaluator;
import net.runelite.api.Client;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class ProgressSyncAndMultiAccountTest
{
	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	private GuideManager guideManager;
	private StepManager stepManager;
	private DataMigrationService migrationService;
	private ProgressManager progressManager;

	@Before
	public void setUp() throws Exception
	{
		Gson gson = new Gson();
		guideManager = new GuideManager(new GuideLoader(gson));
		guideManager.load();
		stepManager = new StepManager(guideManager);
		migrationService = new DataMigrationService(guideManager);
		progressManager = new ProgressManager(
			Filepath.Unchecked.getRooted(tempFolder.newFolder("profiles").toPath()),
			gson, guideManager, migrationService);
	}

	@Test
	public void testIndependentProfilesForCk8AndIronGyomeiH()
	{
		// Account 1: CK8 advances to step 10
		AccountProgress ck8 = progressManager.loadProfile("rsprofile_ck8", "CK8");
		GuideStep step10 = guideManager.getAllSteps().get(9);
		stepManager.moveToStep(ck8, step10.getId());
		stepManager.setStepCompleted(ck8, guideManager.getAllSteps().get(0).getId(), true);
		progressManager.saveActiveProgress();

		// Account 2: Iron GyomeiH advances to step 40 independently
		AccountProgress gyomei = progressManager.loadProfile("rsprofile_iron_gyomeih", "Iron GyomeiH");
		assertEquals("New Iron GyomeiH profile should start at step 1",
			guideManager.getFirstStep().getId(), gyomei.getCurrentStepId());

		GuideStep step40 = guideManager.getAllSteps().get(39);
		stepManager.moveToStep(gyomei, step40.getId());
		stepManager.setStepCompleted(gyomei, guideManager.getAllSteps().get(38).getId(), true);
		progressManager.saveActiveProgress();

		// Reload CK8 after simulated restart: must still be at step 10 with zero cross-contamination
		AccountProgress ck8Reloaded = progressManager.loadProfile("rsprofile_ck8", "CK8");
		assertEquals("CK8", ck8Reloaded.getCharacterName());
		assertEquals(step10.getId(), ck8Reloaded.getCurrentStepId());
		assertTrue(ck8Reloaded.getCompletedStepIdsSafe().contains(guideManager.getAllSteps().get(0).getId()));
		assertFalse(ck8Reloaded.getCompletedStepIdsSafe().contains(guideManager.getAllSteps().get(38).getId()));

		// Reload Iron GyomeiH after simulated restart: must still be at step 40
		AccountProgress gyomeiReloaded = progressManager.loadProfile("rsprofile_iron_gyomeih", "Iron GyomeiH");
		assertEquals("Iron GyomeiH", gyomeiReloaded.getCharacterName());
		assertEquals(step40.getId(), gyomeiReloaded.getCurrentStepId());
		assertTrue(gyomeiReloaded.getCompletedStepIdsSafe().contains(guideManager.getAllSteps().get(38).getId()));
	}

	@Test
	public void testCorruptionRecoveryFromBackupAndExportImport() throws Exception
	{
		AccountProgress ck8 = progressManager.loadProfile("ck8_backup_test", "CK8");
		GuideStep step5 = guideManager.getAllSteps().get(4);
		stepManager.moveToStep(ck8, step5.getId());
		progressManager.saveActiveProgress();
		// Second save guarantees .bak exists with valid snapshot
		stepManager.setStepCompleted(ck8, guideManager.getAllSteps().get(0).getId(), true);
		progressManager.saveActiveProgress();

		// Corrupt primary JSON file on disk
		Filepath primary = progressManager.getProfileFile("ck8_backup_test");
		primary.write("{ CORRUPTED JSON !!!");

		// Loading must recover automatically from .bak without crashing!
		AccountProgress recovered = progressManager.loadProfile("ck8_backup_test", "CK8");
		assertNotNull(recovered);
		assertEquals(step5.getId(), recovered.getCurrentStepId());

		// Export and import into another profile (using a rooted Filepath, matching Filepath.Chooser behavior)
		Filepath exportPath = Filepath.Unchecked.getRooted(tempFolder.newFile("export.json").toPath());
		progressManager.exportToFile(recovered, exportPath);
		AccountProgress imported = progressManager.importFromFile(exportPath, "iron_gyomeih_import", "Iron GyomeiH");
		assertEquals(step5.getId(), imported.getCurrentStepId());
		assertEquals("Iron GyomeiH", imported.getCharacterName());
	}

	@Test
	public void testDataMigrationRepairsRemovedStepIds()
	{
		AccountProgress legacy = AccountProgress.builder()
			.dataVersion(0)
			.guideVersion("0.1.0-old")
			.profileKey("legacy_ck8")
			.characterName("CK8")
			.currentStepId("removed_old_step_999")
			.build();
		legacy.getCompletedStepIdsSafe().add("removed_old_step_001");
		legacy.getCompletedStepIdsSafe().add(guideManager.getFirstStep().getId());

		boolean migrated = migrationService.migrateIfNeeded(legacy);
		assertTrue(migrated);
		assertEquals(AccountProgress.CURRENT_DATA_VERSION, legacy.getDataVersion());
		assertEquals(guideManager.getGuideVersion(), legacy.getGuideVersion());
		assertFalse(legacy.getCompletedStepIdsSafe().contains("removed_old_step_001"));
		assertTrue(legacy.getCompletedStepIdsSafe().contains(guideManager.getFirstStep().getId()));
		assertTrue(guideManager.getStepById(legacy.getCurrentStepId()).isPresent());
	}

	@Test
	public void testExistingAccountSyncNeverMarksUnverifiedManualStepsSilently()
	{
		RequirementEvaluator reqEval = Mockito.mock(RequirementEvaluator.class);
		Client mockClient = Mockito.mock(Client.class);
		InventoryService invSvc = new InventoryService(mockClient);
		BankService bankSvc = new BankService();
		StepEvaluator stepEval = new StepEvaluator(reqEval, invSvc, bankSvc);

		// Simulate an existing mid-early account (CK8) with 55 Thieving, 50 Agility, Waterfall Quest & Rune Mysteries done
		when(reqEval.meetsSkillLevel(anyString(), anyInt())).thenAnswer(inv -> {
			String sk = inv.getArgument(0);
			int req = inv.getArgument(1);
			if ("THIEVING".equals(sk)) return 55 >= req;
			if ("AGILITY".equals(sk)) return 50 >= req;
			if ("MAGIC".equals(sk)) return 30 >= req;
			return false;
		});
		when(reqEval.isQuestCompleted(anyString())).thenAnswer(inv -> {
			String q = inv.getArgument(0);
			return "WATERFALL_QUEST".equals(q) || "RUNE_MYSTERIES".equals(q) || "THE_FEUD".equals(q);
		});
		when(reqEval.getQuestState(anyString())).thenReturn(QuestState.NOT_STARTED);

		GuideSyncService syncService = new GuideSyncService(guideManager, reqEval, stepEval);
		AccountProgress ck8 = progressManager.loadProfile("sync_ck8", "CK8");
		SyncRecommendation rec = syncService.analyzeAccount("CK8", ck8);

		assertFalse("Should detect verified completed steps", rec.getVerifiedCompletedStepIds().isEmpty());
		assertFalse("Should separate earlier unverified manual steps", rec.getPotentiallyCompletedStepIds().isEmpty());
		assertNotNull(rec.getRecommendedStartStepId());

		// Applying with skipEarlier=false must NOT mark manual steps as completed
		syncService.applySync(ck8, rec, false);
		assertTrue(ck8.isSyncedInitially());
		for (String potentialId : rec.getPotentiallyCompletedStepIds())
		{
			assertFalse("Unverified manual step should NOT be auto-marked completed",
				ck8.getCompletedStepIdsSafe().contains(potentialId));
		}
	}

	@Test
	public void testPreparationManagerConsolidatesLookahead()
	{
		Client mockClient = Mockito.mock(Client.class);
		when(mockClient.getRealSkillLevel(Skill.THIEVING)).thenReturn(50);
		InventoryService invSvc = new InventoryService(mockClient);
		BankService bankSvc = new BankService();
		RequirementEvaluator reqEval = new RequirementEvaluator(mockClient, invSvc, bankSvc);
		PreparationManager prepManager = new PreparationManager(guideManager, invSvc, bankSvc, reqEval);
		AccountProgress progress = progressManager.loadProfile("prep_test", "Iron GyomeiH");

		PreparationSummary summary = prepManager.buildPreparationSummary(progress, 15);
		assertEquals(15, summary.getStepsLookedAhead());
		assertFalse("Should detect upcoming skill goals in Chapter 1", summary.getUpcomingSkillGoals().isEmpty());
		assertFalse("Should detect upcoming quests in first 15 steps", summary.getUpcomingQuests().isEmpty());
		assertNotNull(summary.getNextQuestTitle());
		// Verify reached Thieving skill goal is marked met (renders green in UI)
		assertTrue(summary.getUpcomingSkillStatuses().stream()
			.anyMatch(sk -> "THIEVING".equals(sk.getSkillName()) && sk.isMet()));
	}
}
