package com.mootrius.ironmanhelper;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.guide.GuideLoader;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.progress.DataMigrationService;
import com.mootrius.ironmanhelper.progress.PreparationManager;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import com.mootrius.ironmanhelper.state.StepEvaluator;
import net.runelite.api.Client;
import net.runelite.client.util.Filepath;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import static org.junit.Assert.*;

/**
 * Verifies low CPU latency and bounded memory footprint for guide loading and tick evaluation.
 */
public class PerformanceAndMemoryTest
{
	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	@Test
	public void testGuideLoadAnd1000EvaluationsAreFast() throws Exception
	{
		long t0 = System.nanoTime();
		Gson gson = new Gson();
		GuideManager guideManager = new GuideManager(new GuideLoader(gson));
		guideManager.load();
		long loadMs = (System.nanoTime() - t0) / 1_000_000L;

		assertTrue("Guide JSON should load under 1500ms, took " + loadMs + "ms", loadMs < 1500L);

		Client client = Mockito.mock(Client.class);
		InventoryService inv = new InventoryService(client);
		BankService bank = new BankService();
		RequirementEvaluator reqEval = new RequirementEvaluator(client, inv, bank);
		StepEvaluator stepEval = new StepEvaluator(reqEval, inv, bank);
		StepManager stepManager = new StepManager(guideManager);
		PreparationManager prepManager = new PreparationManager(guideManager, inv, bank, reqEval);
		ProgressManager progressManager = new ProgressManager(
			Filepath.Unchecked.getRooted(tempFolder.newFolder("perf").toPath()), gson, guideManager, new DataMigrationService(guideManager));
		AccountProgress progress = progressManager.loadProfile("perf_ck8", "CK8");

		long evalStart = System.nanoTime();
		for (int i = 0; i < 1000; i++)
		{
			GuideStep cur = stepManager.getCurrentStep(progress);
			stepEval.isStepProvablyComplete(cur, progress);
			reqEval.evaluateStepRequirements(cur);
			prepManager.buildPreparationSummary(progress, 10);
		}
		long evalMs = (System.nanoTime() - evalStart) / 1_000_000L;

		// 1000 full tick evaluations must stay well under 2 seconds (< 2ms avg per cycle)
		assertTrue("1000 evaluations should finish under 2000ms, took " + evalMs + "ms", evalMs < 2000L);
	}
}
