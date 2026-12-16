package com.mootrius.ironmanhelper;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.guide.GuideLoader;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.RequirementCheckResult;
import com.mootrius.ironmanhelper.progress.DataMigrationService;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestCompatibilityService;
import com.mootrius.ironmanhelper.quest.QuestCompletionListener;
import com.mootrius.ironmanhelper.quest.QuestIntegrationMode;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import com.mootrius.ironmanhelper.quest.QuestStateManager;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.runelite.api.QuestState;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class QuestIntegrationServiceTest
{
	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	private EventBus eventBus;
	private GuideManager guideManager;
	private StepManager stepManager;
	private ProgressManager progressManager;
	private PluginManager pluginManager;
	private RequirementEvaluator requirementEvaluator;
	private QuestCompatibilityService compatibilityService;
	private QuestStateManager questStateManager;
	private QuestCompletionListener completionListener;
	private IronmanHelperConfig config;
	private QuestIntegrationService integrationService;

	private GuideStep waterfallStep;

	@PluginDescriptor(name = "Quest Helper")
	private static class MockQuestHelperPlugin extends Plugin
	{
	}

	@Before
	public void setUp() throws Exception
	{
		eventBus = new EventBus();
		Gson gson = new Gson();
		guideManager = new GuideManager(new GuideLoader(gson));
		guideManager.load();
		stepManager = new StepManager(guideManager);
		progressManager = new ProgressManager(
			Filepath.Unchecked.getRooted(tempFolder.newFolder("qh_profiles").toPath()),
			gson,
			guideManager,
			new DataMigrationService(guideManager)
		);

		pluginManager = Mockito.mock(PluginManager.class);
		MockQuestHelperPlugin mockQh = new MockQuestHelperPlugin();
		when(pluginManager.getPlugins()).thenReturn(Collections.singletonList(mockQh));
		when(pluginManager.isPluginEnabled(mockQh)).thenReturn(true);

		requirementEvaluator = Mockito.mock(RequirementEvaluator.class);
		when(requirementEvaluator.evaluateStepRequirements(any())).thenReturn(new RequirementCheckResult());
		when(requirementEvaluator.getQuestState(anyString())).thenReturn(QuestState.NOT_STARTED);
		when(requirementEvaluator.isQuestCompleted(anyString())).thenReturn(false);

		compatibilityService = new QuestCompatibilityService(pluginManager);
		questStateManager = new QuestStateManager(progressManager);
		completionListener = new QuestCompletionListener(requirementEvaluator);

		config = Mockito.mock(IronmanHelperConfig.class);
		when(config.suspendOverlaysDuringQuest()).thenReturn(true);
		when(config.autoReopenPanelAfterQuest()).thenReturn(true);
		when(config.copyQuestNameOnFallback()).thenReturn(false);
		when(config.autoLaunchQuestHelper()).thenReturn(false);

		integrationService = new QuestIntegrationService(
			eventBus,
			compatibilityService,
			questStateManager,
			completionListener,
			requirementEvaluator,
			guideManager,
			stepManager,
			progressManager,
			config
		);

		waterfallStep = guideManager.getAllSteps().stream()
			.filter(s -> "WATERFALL_QUEST".equals(s.getQuestName()))
			.findFirst()
			.orElseThrow();
	}

	@Test
	public void testFullPr2756AndPr2846HandoffLifecycleWithRealEventBus()
	{
		AccountProgress ck8 = progressManager.loadProfile("ck8_qh", "CK8");
		stepManager.moveToStep(ck8, waterfallStep.getId());

		AtomicReference<PluginMessage> receivedStartMsg = new AtomicReference<>();
		AtomicBoolean panelRestored = new AtomicBoolean(false);

		// Simulated Quest Helper implementing PR #2756 inbound + PR #2846 outbound
		Object simulatedQuestHelperReceiver = new Object()
		{
			@Subscribe
			public void onPluginMessage(PluginMessage msg)
			{
				if ("questhelper".equals(msg.getNamespace()) && "start".equals(msg.getName()))
				{
					receivedStartMsg.set(msg);
					// Respond via PR #2846 outbound selected broadcast
					eventBus.post(new PluginMessage("questhelper", "selected",
						Map.of("quest", msg.getData().get("quest"))));
				}
			}
		};
		// Also register our integration service listener on the real EventBus
		Object ironmanBusAdapter = new Object()
		{
			@Subscribe
			public void onPluginMessage(PluginMessage msg)
			{
				integrationService.handleIncomingPluginMessage(msg);
			}
		};

		eventBus.register(simulatedQuestHelperReceiver);
		eventBus.register(ironmanBusAdapter);
		integrationService.setCallbacks(() -> {}, () -> panelRestored.set(true));

		// 1. Trigger handoff
		QuestIntegrationService.HandoffResult res = integrationService.startQuestStep(waterfallStep, true);
		assertEquals(QuestIntegrationService.HandoffResult.Status.STARTED, res.getStatus());

		// 2. Verify exact PR #2756 PluginMessage payload
		assertNotNull("Quest Helper receiver should have received PR #2756 PluginMessage", receivedStartMsg.get());
		assertEquals("questhelper", receivedStartMsg.get().getNamespace());
		assertEquals("start", receivedStartMsg.get().getName());
		assertEquals("Waterfall Quest", receivedStartMsg.get().getData().get("quest"));
		assertEquals("Ironman Helper", receivedStartMsg.get().getData().get("source"));

		// 3. Verify confirmation promoted mode to PLUGIN_MESSAGE_PR2756 & suspended overlays
		assertTrue(compatibilityService.isConfirmedInboundPluginMessageSupport());
		assertTrue(integrationService.getCurrentHandoffState().isActive());
		assertTrue(integrationService.getCurrentHandoffState().isConfirmedByQuestHelper());
		assertTrue(integrationService.shouldSuspendIronmanOverlays());

		// 4. Simulate quest IN_PROGRESS: still active
		when(requirementEvaluator.getQuestState("WATERFALL_QUEST")).thenReturn(QuestState.IN_PROGRESS);
		assertFalse(integrationService.pollActiveHandoffOnClientThread());
		assertTrue(integrationService.shouldSuspendIronmanOverlays());

		// 5. Simulate official RuneLite QuestState.FINISHED!
		when(requirementEvaluator.getQuestState("WATERFALL_QUEST")).thenReturn(QuestState.FINISHED);
		assertTrue(integrationService.pollActiveHandoffOnClientThread());

		// 6. Verify overlays restored, panel reopened, step marked completed, and advanced to next step!
		assertFalse(integrationService.getCurrentHandoffState().isActive());
		assertFalse(integrationService.shouldSuspendIronmanOverlays());
		assertTrue("Ironman panel should be restored on quest completion", panelRestored.get());
		assertTrue(ck8.getCompletedStepIdsSafe().contains(waterfallStep.getId()));
		assertEquals(waterfallStep.getNextStepId(), ck8.getCurrentStepId());
	}

	@Test
	public void testAssistedFallbackWhenQuestHelperDoesNotAcknowledgePr2756()
	{
		AccountProgress gyomei = progressManager.loadProfile("gyomei_fallback", "Iron GyomeiH");
		stepManager.moveToStep(gyomei, waterfallStep.getId());

		// No PR #2756 receiver registered (mirrors current official Plugin Hub release)
		QuestIntegrationService.HandoffResult res = integrationService.startQuestStep(waterfallStep, true);
		assertEquals(QuestIntegrationService.HandoffResult.Status.STARTED, res.getStatus());
		assertEquals(QuestIntegrationMode.ASSISTED_FALLBACK, res.getMode());
		assertTrue(integrationService.shouldSuspendIronmanOverlays());

		// Even in Assisted Fallback mode, finishing the quest auto-resumes the guide!
		when(requirementEvaluator.getQuestState("WATERFALL_QUEST")).thenReturn(QuestState.FINISHED);
		assertTrue(integrationService.pollActiveHandoffOnClientThread());
		assertFalse(integrationService.shouldSuspendIronmanOverlays());
		assertTrue(gyomei.getCompletedStepIdsSafe().contains(waterfallStep.getId()));
		assertEquals(waterfallStep.getNextStepId(), gyomei.getCurrentStepId());
	}

	@Test
	public void testAlreadyCompletedQuestDoesNotLaunchQuestHelper()
	{
		AccountProgress ck8 = progressManager.loadProfile("ck8_done", "CK8");
		stepManager.moveToStep(ck8, waterfallStep.getId());
		when(requirementEvaluator.isQuestCompleted("WATERFALL_QUEST")).thenReturn(true);

		QuestIntegrationService.HandoffResult res = integrationService.startQuestStep(waterfallStep, true);
		assertEquals(QuestIntegrationService.HandoffResult.Status.ALREADY_COMPLETED, res.getStatus());
		assertFalse(integrationService.getCurrentHandoffState().isActive());
		assertEquals(waterfallStep.getNextStepId(), ck8.getCurrentStepId());
	}

	@Test
	public void testRecoveryAfterClientRestartDuringActiveQuest()
	{
		AccountProgress ck8 = progressManager.loadProfile("ck8_restart", "CK8");
		stepManager.moveToStep(ck8, waterfallStep.getId());

		integrationService.startQuestStep(waterfallStep, true);
		assertTrue(integrationService.getCurrentHandoffState().isActive());

		// Simulate RuneLite shutdown & fresh reload from disk
		AccountProgress reloaded = progressManager.loadProfile("ck8_restart", "CK8");
		assertTrue("Handoff state must persist across restarts", reloaded.getQuestHandoffStateSafe().isActive());
		assertEquals("Waterfall Quest", reloaded.getQuestHandoffStateSafe().getQuestHelperDisplayName());

		// Quest finished while client was closed/reconnecting -> reconcile must advance guide immediately!
		when(requirementEvaluator.getQuestState("WATERFALL_QUEST")).thenReturn(QuestState.FINISHED);
		integrationService.reconcileAfterLoginOnClientThread();
		assertFalse(reloaded.getQuestHandoffStateSafe().isActive());
		assertTrue(reloaded.getCompletedStepIdsSafe().contains(waterfallStep.getId()));
		assertEquals(waterfallStep.getNextStepId(), reloaded.getCurrentStepId());
	}

	@Test
	public void testQuestHelperNotInstalledAndDisabledStates()
	{
		AccountProgress ck8 = progressManager.loadProfile("ck8_noqh", "CK8");
		stepManager.moveToStep(ck8, waterfallStep.getId());

		// Not installed
		when(pluginManager.getPlugins()).thenReturn(Collections.emptyList());
		QuestIntegrationService.HandoffResult notInstalled = integrationService.startQuestStep(waterfallStep, true);
		assertEquals(QuestIntegrationService.HandoffResult.Status.UNAVAILABLE, notInstalled.getStatus());
		assertEquals(QuestIntegrationMode.QUEST_HELPER_NOT_INSTALLED, notInstalled.getMode());

		// Installed but disabled
		MockQuestHelperPlugin mockQh = new MockQuestHelperPlugin();
		when(pluginManager.getPlugins()).thenReturn(Collections.singletonList(mockQh));
		when(pluginManager.isPluginEnabled(mockQh)).thenReturn(false);
		QuestIntegrationService.HandoffResult disabled = integrationService.startQuestStep(waterfallStep, true);
		assertEquals(QuestIntegrationService.HandoffResult.Status.UNAVAILABLE, disabled.getStatus());
		assertEquals(QuestIntegrationMode.QUEST_HELPER_DISABLED, disabled.getMode());
	}

	@Test
	public void testAchievementDiaryHandoffAndAutoResumeOnCompletion()
	{
		GuideStep moryHard = guideManager.getAllSteps().stream()
			.filter(s -> "Morytania Hard Diary".equals(s.getQuestHelperName()) && s.getStepType().name().equals("DIARY"))
			.findFirst()
			.orElseThrow();

		AccountProgress ck8 = progressManager.loadProfile("ck8_diary", "CK8");
		stepManager.moveToStep(ck8, moryHard.getId());
		when(requirementEvaluator.isDiaryCompleted("DIARY_MORYTANIA_HARD")).thenReturn(false);

		AtomicReference<PluginMessage> receivedMsg = new AtomicReference<>();
		eventBus.register(new Object()
		{
			@Subscribe
			public void onPluginMessage(PluginMessage msg)
			{
				if ("questhelper".equals(msg.getNamespace()) && "start".equals(msg.getName()))
				{
					receivedMsg.set(msg);
				}
			}
		});

		QuestIntegrationService.HandoffResult res = integrationService.startQuestStep(moryHard, true);
		assertEquals(QuestIntegrationService.HandoffResult.Status.STARTED, res.getStatus());
		assertNotNull(receivedMsg.get());
		assertEquals("Morytania Hard Diary", receivedMsg.get().getData().get("quest"));
		assertTrue(integrationService.shouldSuspendIronmanOverlays());

		// Complete Morytania Hard Diary -> must auto-clear handoff, restore overlays, and advance!
		when(requirementEvaluator.isDiaryCompleted("DIARY_MORYTANIA_HARD")).thenReturn(true);
		assertTrue(integrationService.pollActiveHandoffOnClientThread());
		assertFalse(integrationService.shouldSuspendIronmanOverlays());
		assertTrue(ck8.getCompletedStepIdsSafe().contains(moryHard.getId()));
	}
}
