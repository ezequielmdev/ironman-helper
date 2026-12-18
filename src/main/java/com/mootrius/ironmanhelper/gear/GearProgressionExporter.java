package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * Exports the entire Gear Progression Map as a single high-resolution PNG using RuneLite's
 * official {@link Filepath} and {@link Filepath.Chooser} APIs (zero java.io.File / JFileChooser).
 * Renders asynchronously off the Swing EDT and respects strict memory bounds.
 */
@Slf4j
@Singleton
public class GearProgressionExporter
{
	private static final long MAX_EXPORT_PIXELS = 48_000_000L; // ~192MB ARGB cap to prevent OOM

	private final GearProgressionRenderer renderer;
	private ExecutorService exportExecutor;

	@Inject
	public GearProgressionExporter(GearProgressionRenderer renderer)
	{
		this.renderer = renderer;
	}

	public synchronized void shutDown()
	{
		if (exportExecutor != null)
		{
			exportExecutor.shutdownNow();
			exportExecutor = null;
		}
	}

	/**
	 * Prompts user for export mode (Generic vs Personal), scale (1x–4x), optional character name consent,
	 * and destination path via {@link Filepath.Chooser}, then renders and saves asynchronously.
	 */
	public void promptAndExport(
		Component parent,
		GearProgressionLayoutEngine.LayoutResult layout,
		@Nullable GearProgressionState state,
		GearProgressionRenderer.RenderConfig baseConfig,
		int defaultScale,
		GuideLanguage lang,
		Consumer<String> statusCallback)
	{
		if (layout == null || layout.getGroups().isEmpty())
		{
			if (statusCallback != null)
			{
				statusCallback.accept(LanguageService.t(lang, "gear.export.empty"));
			}
			return;
		}

		JPanel form = new JPanel(new GridLayout(0, 1, 4, 5));
		JRadioButton personalBtn = new JRadioButton(LanguageService.t(lang, "gear.export.personal"), true);
		JRadioButton genericBtn = new JRadioButton(LanguageService.t(lang, "gear.export.generic"), false);
		ButtonGroup modeGroup = new ButtonGroup();
		modeGroup.add(personalBtn);
		modeGroup.add(genericBtn);

		JCheckBox includeNameCheck = new JCheckBox(LanguageService.t(lang, "gear.export.include_name"), false);
		personalBtn.addActionListener(e -> includeNameCheck.setEnabled(true));
		genericBtn.addActionListener(e -> {
			includeNameCheck.setSelected(false);
			includeNameCheck.setEnabled(false);
		});

		JComboBox<String> scaleCombo = new JComboBox<>(new String[]{ "1x", "2x", "3x", "4x" });
		int clampedDefault = Math.max(1, Math.min(4, defaultScale));
		scaleCombo.setSelectedIndex(clampedDefault - 1);

		form.add(new JLabel(LanguageService.t(lang, "gear.export.mode_label")));
		form.add(personalBtn);
		form.add(genericBtn);
		form.add(includeNameCheck);
		form.add(new JLabel(LanguageService.t(lang, "gear.export.scale_label")));
		form.add(scaleCombo);

		int choice = JOptionPane.showConfirmDialog(
			parent,
			form,
			LanguageService.t(lang, "gear.btn.export"),
			JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.PLAIN_MESSAGE
		);
		if (choice != JOptionPane.OK_OPTION)
		{
			return;
		}

		boolean personalMode = personalBtn.isSelected();
		boolean includeName = personalMode && includeNameCheck.isSelected();
		int requestedScale = scaleCombo.getSelectedIndex() + 1;

		String defaultFileName = personalMode
			? "ironman-helper-gear-personal.png"
			: "ironman-helper-gear-generic.png";

		List<Filepath> selected = new Filepath.Chooser()
			.setIsSave()
			.setAcceptsFiles()
			.setDialogTitle(LanguageService.t(lang, "gear.btn.export"))
			.addExtensionFilter("PNG image (*.png)", "png")
			.setDefaultExtension("png")
			.setFileName(defaultFileName)
			.showDialog(parent);

		if (selected == null || selected.isEmpty())
		{
			return;
		}

		Filepath destination = selected.get(0);
		if (statusCallback != null)
		{
			statusCallback.accept(LanguageService.t(lang, "gear.export.rendering"));
		}

		GearProgressionRenderer.RenderConfig exportCfg = GearProgressionRenderer.RenderConfig.builder()
			.mainPathColor(baseConfig.getMainPathColor())
			.obtainedColor(baseConfig.getObtainedColor())
			.pendingColor(baseConfig.getPendingColor())
			.nextUpgradeColor(baseConfig.getNextUpgradeColor())
			.showChapters(baseConfig.isShowChapters())
			.showItemNames(baseConfig.isShowItemNames())
			.showPercentages(baseConfig.isShowPercentages())
			.highContrast(baseConfig.isHighContrast())
			.personalMode(personalMode)
			.includeCharacterName(includeName)
			.guideVersion(baseConfig.getGuideVersion())
			.language(lang)
			.hoveredNodeId(null)
			.selectedNodeId(null)
			.build();

		getOrCreateExecutor().submit(() -> {
			try
			{
				int actualScale = exportToFilepath(destination, layout, state, exportCfg, requestedScale);
				SwingUtilities.invokeLater(() -> {
					if (statusCallback != null)
					{
						statusCallback.accept(String.format(
							LanguageService.t(lang, "gear.export.done"),
							destination.getFileName(), actualScale));
					}
				});
			}
			catch (Exception ex)
			{
				log.error("Failed to export Gear Progression Map PNG", ex);
				SwingUtilities.invokeLater(() -> {
					if (statusCallback != null)
					{
						statusCallback.accept(LanguageService.t(lang, "gear.export.error") + ex.getMessage());
					}
				});
			}
		});
	}

	/**
	 * Renders the full logical Gear Progression Map composition to a {@link BufferedImage}
	 * and writes it to {@code destination} via {@link Filepath#openOutputStream}.
	 * Automatically clamps scale if the target image would exceed safe memory limits.
	 */
	public int exportToFilepath(
		Filepath destination,
		GearProgressionLayoutEngine.LayoutResult layout,
		@Nullable GearProgressionState state,
		GearProgressionRenderer.RenderConfig config,
		int requestedScale) throws IOException
	{
		int scale = computeSafeScale(layout.getWidth(), layout.getHeight(), requestedScale);
		BufferedImage image = renderFullComposition(layout, state, config, scale);
		if (!destination.isRoot())
		{
			destination.getParent().createDirectories();
		}
		try (OutputStream out = destination.openOutputStream())
		{
			if (!ImageIO.write(image, "png", out))
			{
				throw new IOException("No PNG ImageIO writer available.");
			}
		}
		return scale;
	}

	public BufferedImage renderFullComposition(
		GearProgressionLayoutEngine.LayoutResult layout,
		@Nullable GearProgressionState state,
		GearProgressionRenderer.RenderConfig config,
		int scale)
	{
		int safeScale = computeSafeScale(layout.getWidth(), layout.getHeight(), scale);
		int imgW = Math.max(1, (int) Math.ceil(layout.getWidth() * safeScale));
		int imgH = Math.max(1, (int) Math.ceil(layout.getHeight() * safeScale));

		BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = img.createGraphics();
		try
		{
			g2.scale(safeScale, safeScale);
			renderer.render(g2, layout, state, config, null);
		}
		finally
		{
			g2.dispose();
		}
		return img;
	}

	public static int computeSafeScale(double logicalW, double logicalH, int requestedScale)
	{
		int scale = Math.max(1, Math.min(4, requestedScale));
		while (scale > 1)
		{
			long pixels = (long) Math.ceil(logicalW * scale) * (long) Math.ceil(logicalH * scale);
			if (pixels <= MAX_EXPORT_PIXELS)
			{
				break;
			}
			scale--;
		}
		return scale;
	}

	private synchronized ExecutorService getOrCreateExecutor()
	{
		if (exportExecutor == null || exportExecutor.isShutdown())
		{
			exportExecutor = Executors.newSingleThreadExecutor(r -> {
				Thread t = new Thread(r, "ironman-helper-gear-export");
				t.setDaemon(true);
				return t;
			});
		}
		return exportExecutor;
	}
}
