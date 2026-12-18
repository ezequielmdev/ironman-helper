package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;

/**
 * Sidebar panel rendered inside the "Gear" tab of IronmanHelperPanel.
 * Strictly fits RuneLite's 225px sidebar width, supports Compact mode and all 7 languages,
 * and shows: Gear Progression Map header, exclusive Gear progress summary + bar,
 * scaled live preview of the entire serpentine map, next recommended upgrades,
 * and the 3 primary actions (Open Full Gear Map, Export Gear Map PNG, Refresh Gear Progress).
 */
public class GearProgressionPanel extends JPanel
{
	private static final Color COLOR_CARD_BG = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color COLOR_ACCENT = new Color(0, 200, 215);
	private static final Color COLOR_COMPLETE = new Color(90, 215, 115);
	private static final Color COLOR_GOLD = new Color(255, 220, 100);

	private final GearProgressionService service;

	private GuideLanguage language = GuideLanguage.PT_BR;
	private boolean compactMode = false;
	private Consumer<String> onGoToGuideStep;
	private Runnable onRefreshRequested;

	private final JLabel titleLabel = new JLabel("Gear Progression Map");
	private final JLabel statsLine1 = new JLabel();
	private final JLabel statsLine2 = new JLabel();
	private final JLabel bankNoteLabel = new JLabel();
	private final JProgressBar gearProgressBar = new JProgressBar(0, 100);
	private final PreviewCanvas previewCanvas;
	private final JLabel previewHintLabel = new JLabel("", SwingConstants.CENTER);
	private final JLabel nextHeaderLabel = new JLabel();
	private final JPanel nextGearListPanel = new JPanel(new DynamicGridLayout(0, 1, 0, 3));

	private final JButton openFullMapBtn = new JButton();
	private final JButton exportPngBtn = new JButton();
	private final JButton refreshBtn = new JButton();

	private GearProgressionState currentState;
	private GearProgressionLayoutEngine.LayoutResult currentLayout;

	public GearProgressionPanel(GearProgressionService service)
	{
		super(new DynamicGridLayout(0, 1, 0, 6));
		this.service = service;
		this.previewCanvas = new PreviewCanvas();
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		buildUi();
		applyLanguage(language);
	}

	public void setCallbacks(Consumer<String> onGoToGuideStep, Runnable onRefreshRequested)
	{
		this.onGoToGuideStep = onGoToGuideStep;
		this.onRefreshRequested = onRefreshRequested;
	}

	public void setLanguage(GuideLanguage lang)
	{
		if (lang == null)
		{
			return;
		}
		this.language = lang;
		applyLanguage(lang);
		refreshView();
	}

	public void setCompactMode(boolean compact)
	{
		this.compactMode = compact;
		previewCanvas.setPreferredSize(new Dimension(190, compact ? 95 : 138));
		revalidate();
		refreshView();
	}

	public void refreshView()
	{
		if (service == null)
		{
			return;
		}
		GearProgressionState state = service.getLatestState();
		GearProgressionLayoutEngine.LayoutResult layout = service.getLayout(null, state);
		this.currentState = state;
		this.currentLayout = layout;

		int pct = state.getCompletionPercent();
		gearProgressBar.setValue(pct);
		gearProgressBar.setString(state.getObtainedCount() + " / " + state.getTotalGearCount() + " (" + pct + "%)");

		statsLine1.setText(
			t("gear.stat.total") + ": " + state.getTotalGearCount()
			+ "  •  " + t("gear.stat.obtained") + ": " + state.getObtainedCount()
		);
		statsLine2.setText(
			t("gear.stat.pending") + ": " + state.getPendingCount()
			+ "  •  " + t("gear.stat.optional") + ": " + state.getOptionalCount()
			+ "  •  ?: " + state.getUnknownCount()
		);

		if (!state.isLoggedIn())
		{
			bankNoteLabel.setText("<html><body style='width:170px'>" + t("gear.offline_hint") + "</body></html>");
			bankNoteLabel.setVisible(true);
		}
		else if (!state.isBankScanned())
		{
			bankNoteLabel.setText("<html><body style='width:170px'>" + t("gear.bank_hint") + "</body></html>");
			bankNoteLabel.setVisible(true);
		}
		else
		{
			bankNoteLabel.setVisible(false);
		}

		previewCanvas.repaint();
		rebuildNextGearList(state);
		revalidate();
		repaint();
	}

	private void buildUi()
	{
		// 1. Header & Summary card
		JPanel summaryCard = createCard();
		titleLabel.setFont(FontManager.getRunescapeBoldFont());
		titleLabel.setForeground(COLOR_GOLD);
		summaryCard.add(titleLabel);

		statsLine1.setFont(FontManager.getRunescapeSmallFont());
		statsLine1.setForeground(Color.WHITE);
		summaryCard.add(statsLine1);

		statsLine2.setFont(FontManager.getRunescapeSmallFont());
		statsLine2.setForeground(new Color(185, 192, 200));
		summaryCard.add(statsLine2);

		gearProgressBar.setStringPainted(true);
		gearProgressBar.setFont(FontManager.getRunescapeSmallFont());
		gearProgressBar.setForeground(COLOR_COMPLETE);
		gearProgressBar.setBackground(ColorScheme.DARK_GRAY_COLOR);
		gearProgressBar.setPreferredSize(new Dimension(0, 16));
		summaryCard.add(gearProgressBar);

		bankNoteLabel.setFont(FontManager.getRunescapeSmallFont());
		bankNoteLabel.setForeground(new Color(245, 200, 75));
		summaryCard.add(bankNoteLabel);
		add(summaryCard);

		// 2. Live mini-map preview card (clickable to open full window!)
		JPanel previewCard = new JPanel(new BorderLayout(0, 3));
		previewCard.setBackground(COLOR_CARD_BG);
		previewCard.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(4, 4, 4, 4)
		));
		previewCanvas.setPreferredSize(new Dimension(190, 138));
		previewCanvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		previewCanvas.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (service != null)
				{
					service.openFullMapWindow(language, null);
				}
			}
		});
		previewHintLabel.setFont(FontManager.getRunescapeSmallFont());
		previewHintLabel.setForeground(COLOR_ACCENT);
		previewCard.add(previewCanvas, BorderLayout.CENTER);
		previewCard.add(previewHintLabel, BorderLayout.SOUTH);
		add(previewCard);

		// 3. Action buttons (Open Full Gear Map, Export PNG, Refresh)
		JPanel btnCard = new JPanel(new GridLayout(0, 1, 0, 4));
		btnCard.setBackground(ColorScheme.DARK_GRAY_COLOR);

		styleButton(openFullMapBtn, new Color(0, 125, 145));
		openFullMapBtn.addActionListener(e -> {
			if (service != null)
			{
				service.openFullMapWindow(language, null);
			}
		});

		styleButton(exportPngBtn, new Color(46, 122, 70));
		exportPngBtn.addActionListener(e -> {
			if (service != null)
			{
				service.exportMapPng(this, language);
			}
		});

		styleButton(refreshBtn, ColorScheme.DARKER_GRAY_COLOR);
		refreshBtn.addActionListener(e -> {
			if (onRefreshRequested != null)
			{
				onRefreshRequested.run();
			}
			else if (service != null)
			{
				service.refreshState();
				refreshView();
			}
		});

		btnCard.add(openFullMapBtn);
		btnCard.add(exportPngBtn);
		btnCard.add(refreshBtn);
		add(btnCard);

		// 4. Next Recommended Gear card
		JPanel nextCard = createCard();
		nextHeaderLabel.setFont(FontManager.getRunescapeSmallFont().deriveFont(Font.BOLD));
		nextHeaderLabel.setForeground(COLOR_GOLD);
		nextCard.add(nextHeaderLabel);

		nextGearListPanel.setBackground(COLOR_CARD_BG);
		nextCard.add(nextGearListPanel);
		add(nextCard);
	}

	private void rebuildNextGearList(GearProgressionState state)
	{
		nextGearListPanel.removeAll();
		List<GearProgressionNode> next = state.getNextRecommendedNodesView();
		if (next.isEmpty())
		{
			JLabel done = new JLabel(t("gear.next.none"));
			done.setFont(FontManager.getRunescapeSmallFont());
			done.setForeground(COLOR_COMPLETE);
			nextGearListPanel.add(done);
			return;
		}

		int limit = compactMode ? Math.min(3, next.size()) : Math.min(6, next.size());
		for (int i = 0; i < limit; i++)
		{
			GearProgressionNode node = next.get(i);
			nextGearListPanel.add(buildNextGearRow(node));
		}
	}

	private JPanel buildNextGearRow(GearProgressionNode node)
	{
		JPanel row = new JPanel(new BorderLayout(5, 0));
		row.setBackground(new Color(42, 42, 42));
		row.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(new Color(68, 68, 68)),
			new EmptyBorder(3, 4, 3, 4)
		));
		row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		row.setToolTipText(node.getAcquisitionMethod());

		BufferedImage sprite = service.getSpriteCache().getSprite(node, () -> SwingUtilities.invokeLater(this::refreshView));
		if (sprite != null)
		{
			JLabel iconLbl = new JLabel(new ImageIcon(sprite.getScaledInstance(22, 20, Image.SCALE_FAST)));
			row.add(iconLbl, BorderLayout.WEST);
		}

		JPanel textCol = new JPanel();
		textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
		textCol.setOpaque(false);

		JLabel nameLbl = new JLabel(node.getName());
		nameLbl.setFont(FontManager.getRunescapeSmallFont().deriveFont(Font.BOLD));
		nameLbl.setForeground(Color.WHITE);
		textCol.add(nameLbl);

		JLabel chLbl = new JLabel(t("cap") + " " + node.getChapterNumber() + " • " + t(node.getCategory().getI18nKey()));
		chLbl.setFont(FontManager.getRunescapeSmallFont());
		chLbl.setForeground(new Color(165, 205, 225));
		textCol.add(chLbl);

		row.add(textCol, BorderLayout.CENTER);

		// Quick jump to guide step button
		JButton stepBtn = new JButton("→");
		stepBtn.setFont(FontManager.getRunescapeSmallFont());
		stepBtn.setBackground(new Color(55, 55, 55));
		stepBtn.setForeground(COLOR_GOLD);
		stepBtn.setFocusPainted(false);
		stepBtn.setBorder(new EmptyBorder(2, 5, 2, 5));
		stepBtn.setToolTipText(t("gear.btn.go_to_step"));
		stepBtn.addActionListener(e -> {
			if (onGoToGuideStep != null)
			{
				onGoToGuideStep.accept(node.getPrimaryStepId());
			}
		});
		row.add(stepBtn, BorderLayout.EAST);

		row.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (service != null)
				{
					service.openFullMapWindow(language, node.getId());
				}
			}
		});
		return row;
	}

	private void applyLanguage(GuideLanguage lang)
	{
		titleLabel.setText(LanguageService.t(lang, "gear.title"));
		previewHintLabel.setText(LanguageService.t(lang, "gear.preview.hint"));
		nextHeaderLabel.setText(LanguageService.t(lang, "gear.next.title"));
		openFullMapBtn.setText(LanguageService.t(lang, "gear.btn.open_full"));
		exportPngBtn.setText(LanguageService.t(lang, "gear.btn.export"));
		refreshBtn.setText(LanguageService.t(lang, "gear.btn.refresh"));
	}

	private String t(String key)
	{
		return LanguageService.t(language, key);
	}

	private static JPanel createCard()
	{
		JPanel card = new JPanel(new DynamicGridLayout(0, 1, 0, 3));
		card.setBackground(COLOR_CARD_BG);
		card.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(5, 6, 5, 6)
		));
		return card;
	}

	private static void styleButton(JButton btn, Color bg)
	{
		btn.setBackground(bg);
		btn.setForeground(Color.WHITE);
		btn.setFocusPainted(false);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(4, 6, 4, 6)
		));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
	}

	private final class PreviewCanvas extends JPanel
	{
		PreviewCanvas()
		{
			setBackground(new Color(17, 15, 13));
			setOpaque(true);
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			if (service == null || currentLayout == null || currentLayout.getWidth() <= 0 || currentLayout.getHeight() <= 0)
			{
				return;
			}
			Graphics2D g2 = (Graphics2D) g.create();
			try
			{
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				double sx = (getWidth() - 4.0) / currentLayout.getWidth();
				double sy = (getHeight() - 4.0) / currentLayout.getHeight();
				double scale = Math.min(sx, sy);
				double ox = (getWidth() - currentLayout.getWidth() * scale) / 2.0;
				double oy = (getHeight() - currentLayout.getHeight() * scale) / 2.0;
				g2.translate(ox, oy);
				g2.scale(scale, scale);

				GearProgressionRenderer.RenderConfig cfg = service.buildRenderConfig(language);
				service.getRenderer().render(g2, currentLayout, currentState, cfg, () -> SwingUtilities.invokeLater(this::repaint));
			}
			finally
			{
				g2.dispose();
			}
		}
	}
}
