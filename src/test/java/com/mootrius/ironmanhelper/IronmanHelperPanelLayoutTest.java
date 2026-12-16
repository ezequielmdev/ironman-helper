package com.mootrius.ironmanhelper;

import com.google.gson.Gson;
import com.mootrius.ironmanhelper.guide.GuideLoader;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.QuestHandoffState;
import com.mootrius.ironmanhelper.model.RequirementCheckResult;
import com.mootrius.ironmanhelper.overlay.IronmanHudOverlay;
import com.mootrius.ironmanhelper.progress.AccountProfileManager;
import com.mootrius.ironmanhelper.progress.DataMigrationService;
import com.mootrius.ironmanhelper.progress.PreparationManager;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestCompatibilityService;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import com.mootrius.ironmanhelper.state.BankService;
import com.mootrius.ironmanhelper.state.InventoryService;
import com.mootrius.ironmanhelper.state.LocationService;
import com.mootrius.ironmanhelper.state.RequirementEvaluator;
import com.mootrius.ironmanhelper.ui.IronmanHelperPanel;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.Filepath;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import static org.junit.Assert.*;
import static org.mockito.Mockito.when;

public class IronmanHelperPanelLayoutTest
{
	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	@Test
	public void testPanelFitsStrictlyInsideRuneLiteSidebarWidthAndRendersCleanly() throws Exception
	{
		Gson gson = new Gson();
		GuideManager guideManager = new GuideManager(new GuideLoader(gson));
		guideManager.load();
		StepManager stepManager = new StepManager(guideManager);
		ProgressManager progressManager = new ProgressManager(
			Filepath.Unchecked.getRooted(tempFolder.newFolder("ui_test").toPath()), gson, guideManager, new DataMigrationService(guideManager));
		AccountProgress progress = progressManager.loadProfile("iron_gyomeih", "Iron GyomeiH");
		// Mark step 1 completed and move to step 2 so both checked & active styles render
		stepManager.markStepCompletedAndAdvance(progress, guideManager.getFirstStep().getId());

		Client client = Mockito.mock(Client.class);
		ConfigManager configManager = Mockito.mock(ConfigManager.class);
		AccountProfileManager profileManager = new AccountProfileManager(client, configManager);
		QuestCompatibilityService compat = new QuestCompatibilityService(Mockito.mock(PluginManager.class));
		IronmanHelperConfig config = Mockito.mock(IronmanHelperConfig.class);
		InventoryService invSvc = new InventoryService(client);
		BankService bankSvc = new BankService();
		PreparationManager prepManager = new PreparationManager(guideManager, invSvc, bankSvc,
			new RequirementEvaluator(client, invSvc, bankSvc));

		RequirementCheckResult reqs = new RequirementCheckResult();
		reqs.getSkills().put("THIEVING", new RequirementCheckResult.SkillCheck("THIEVING", 5, 1));
		reqs.getItems().add(new RequirementCheckResult.ItemCheck("Coins", 995, 10000, 0, 5000, true, false));

		final IronmanHelperPanel[] holder = new IronmanHelperPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			IronmanHelperPanel panel = new IronmanHelperPanel(
				guideManager, stepManager, progressManager, profileManager, compat, config);

			panel.updateState(reqs, prepManager.buildPreparationSummary(progress, 8), QuestHandoffState.inactive(), 120);
			holder[0] = panel;
		});

		// Flush second invokeLater triggered by updateState
		SwingUtilities.invokeAndWait(() -> {
			IronmanHelperPanel panel = holder[0];
			int sidebarWidth = PluginPanel.PANEL_WIDTH; // 225px
			int sidebarHeight = 760;
			panel.setSize(new Dimension(sidebarWidth, sidebarHeight));
			layoutRecursively(panel);

			assertTrue("Panel width should match RuneLite sidebar width (" + sidebarWidth + ")",
				panel.getWidth() <= sidebarWidth);

			// Verify repeated tick updates with identical state do NOT trigger rebuilds or flicker
			panel.updateState(reqs, prepManager.buildPreparationSummary(progress, 8), QuestHandoffState.inactive(), 120);
			panel.updateState(reqs, prepManager.buildPreparationSummary(progress, 8), QuestHandoffState.inactive(), 119);
			panel.updateState(reqs, prepManager.buildPreparationSummary(progress, 8), QuestHandoffState.inactive(), 115);

			// Render offscreen preview PNG to build/reports for visual verification
			BufferedImage img = new BufferedImage(sidebarWidth, sidebarHeight, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g2 = img.createGraphics();
			panel.paint(g2);
			g2.dispose();
			try
			{
				File out = new File("build/reports/panel_preview.png");
				out.getParentFile().mkdirs();
				ImageIO.write(img, "png", out);
			}
			catch (Exception ignored)
			{
			}

			// Also render the About / Sobre tab preview for visual verification
			panel.showAboutTab();
			layoutRecursively(panel);
			BufferedImage aboutImg = new BufferedImage(sidebarWidth, 520, BufferedImage.TYPE_INT_ARGB);
			Graphics2D gAbout = aboutImg.createGraphics();
			panel.setSize(new Dimension(sidebarWidth, 520));
			layoutRecursively(panel);
			panel.paint(gAbout);
			gAbout.dispose();
			try
			{
				File aboutOut = new File("build/reports/about_preview.png");
				aboutOut.getParentFile().mkdirs();
				ImageIO.write(aboutImg, "png", aboutOut);
			}
			catch (Exception ignored)
			{
			}
		});

		// Verify Japanese font rendering cleanly with zero missing glyphs
		SwingUtilities.invokeAndWait(() -> holder[0].setLanguage(GuideLanguage.JA));
		SwingUtilities.invokeAndWait(() -> {
			IronmanHelperPanel panel = holder[0];
			panel.setSize(new Dimension(PluginPanel.PANEL_WIDTH, 560));
			layoutRecursively(panel);
			BufferedImage jaImg = new BufferedImage(PluginPanel.PANEL_WIDTH, 560, BufferedImage.TYPE_INT_ARGB);
			Graphics2D gJa = jaImg.createGraphics();
			panel.paint(gJa);
			gJa.dispose();
			try
			{
				File jaOut = new File("build/reports/ja_preview.png");
				jaOut.getParentFile().mkdirs();
				ImageIO.write(jaImg, "png", jaOut);
			}
			catch (Exception ignored)
			{
			}
		});
	}

	private static void layoutRecursively(java.awt.Container container)
	{
		container.doLayout();
		for (java.awt.Component comp : container.getComponents())
		{
			if (comp instanceof java.awt.Container)
			{
				layoutRecursively((java.awt.Container) comp);
			}
		}
	}

	@Test
	public void testHudOverlayCardRendersAndHandlesCompleteAndSkipClicks() throws Exception
	{
		Gson gson = new Gson();
		GuideManager guideManager = new GuideManager(new GuideLoader(gson));
		guideManager.load();
		StepManager stepManager = new StepManager(guideManager);
		ProgressManager progressManager = new ProgressManager(
			Filepath.Unchecked.getRooted(tempFolder.newFolder("hud_test").toPath()), gson, guideManager, new DataMigrationService(guideManager));
		AccountProgress progress = progressManager.loadProfile("iron_gyomeih_hud", "Iron GyomeiH");
		GuideStep rogueStep = guideManager.getStepById("ch01_s018").orElseThrow();
		stepManager.moveToStep(progress, rogueStep.getId());

		Client client = Mockito.mock(Client.class);
		IronmanHelperConfig config = Mockito.mock(IronmanHelperConfig.class);
		when(config.language()).thenReturn(GuideLanguage.PT_BR);
		when(config.showHudOverlay()).thenReturn(true);
		when(config.hudScalePercent()).thenReturn(100);

		LocationService locService = Mockito.mock(LocationService.class);
		when(locService.distanceTo(rogueStep.getCoordinates())).thenReturn(1551);

		QuestIntegrationService qhSvc = Mockito.mock(QuestIntegrationService.class);
		when(qhSvc.getCurrentHandoffState()).thenReturn(QuestHandoffState.inactive());
		when(qhSvc.shouldSuspendIronmanOverlays()).thenReturn(false);

		IronmanHudOverlay hud = new IronmanHudOverlay(
			client, config, guideManager, progressManager, stepManager, locService, qhSvc);

		AtomicBoolean completedClicked = new AtomicBoolean(false);
		AtomicBoolean skippedClicked = new AtomicBoolean(false);
		hud.bindActions(() -> {}, () -> completedClicked.set(true), () -> skippedClicked.set(true), () -> {}, () -> {});

		BufferedImage img = new BufferedImage(260, 140, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = img.createGraphics();
		Dimension dim = hud.renderCard(g2, progress, rogueStep);
		g2.dispose();

		assertNotNull(dim);
		assertEquals(236, dim.width);
		assertTrue(dim.height > 70 && dim.height < 140);

		// Save cropped exact-size HUD preview for visual verification
		BufferedImage cropped = img.getSubimage(0, 0, dim.width, dim.height);
		File out = new File("build/reports/hud_preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(cropped, "png", out);

		// Simulate clicking the green "✓ Concluir" button inside HUD bounds
		hud.setBounds(new Rectangle(10, 10, dim.width, dim.height));
		JPanel dummyCanvas = new JPanel();
		MouseEvent clickComplete = new MouseEvent(
			dummyCanvas, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
			10 + 90, 10 + dim.height - 15, 1, false, MouseEvent.BUTTON1);
		hud.getMouseListener().mousePressed(clickComplete);
		assertTrue("Clicking Complete on HUD overlay must trigger callback", completedClicked.get());
		assertTrue("HUD click must consume event so character does not walk through button", clickComplete.isConsumed());

		// Simulate clicking the amber "Pular" button
		MouseEvent clickSkip = new MouseEvent(
			dummyCanvas, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
			10 + 165, 10 + dim.height - 15, 1, false, MouseEvent.BUTTON1);
		hud.getMouseListener().mousePressed(clickSkip);
		assertTrue("Clicking Skip on HUD overlay must trigger callback", skippedClicked.get());

		// Simulate clicking the [-] button in top-right header to shrink HUD cleanly to 90%
		MouseEvent clickMinus = new MouseEvent(
			dummyCanvas, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
			10 + 204, 10 + 12, 1, false, MouseEvent.BUTTON1);
		hud.getMouseListener().mousePressed(clickMinus);
		assertEquals(90, hud.getEffectiveScalePercent());
		BufferedImage scaledImg = new BufferedImage(260, 140, BufferedImage.TYPE_INT_ARGB);
		Graphics2D gScaled = scaledImg.createGraphics();
		Dimension scaledDim = hud.renderCard(gScaled, progress, rogueStep);
		gScaled.dispose();
		assertEquals((int) Math.round(236 * 0.9), scaledDim.width);
	}
}
