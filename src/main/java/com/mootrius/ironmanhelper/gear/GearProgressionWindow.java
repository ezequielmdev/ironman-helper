package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import com.mootrius.ironmanhelper.model.GuideChapter;
import com.mootrius.ironmanhelper.model.GuideStep;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;

/**
 * Full-size, resizable & maximizable desktop window for exploring the entire
 * Ironman Helper Gear Progression Map with search, filters, zoom/pan, stage/chapter jump,
 * interactive item details inspector, Guide navigation, and high-res PNG export.
 */
public class GearProgressionWindow extends JFrame
{
	private static final Color COLOR_ACCENT = new Color(0, 200, 215);
	private static final Color COLOR_GOLD = new Color(245, 200, 75);
	private static final Color COLOR_GREEN = new Color(90, 215, 115);

	private final GearProgressionService service;
	private final GuideManager guideManager;
	private final IronmanHelperConfig config;
	private final Consumer<String> onGoToGuideStep;
	private final Consumer<String> onStatusMessage;

	private final GearProgressionCanvas canvas;
	private final GearProgressionFilter filter = new GearProgressionFilter();
	private GuideLanguage language = GuideLanguage.EN;

	// Toolbar widgets
	private final JTextField searchField = new JTextField(14);
	private final JComboBox<FilterItem> quickFilterCombo = new JComboBox<>();
	private final JComboBox<ChapterItem> chapterCombo = new JComboBox<>();
	private final JButton zoomOutBtn = new JButton("-");
	private final JButton zoomInBtn = new JButton("+");
	private final JButton fitAllBtn = new JButton("Fit All");
	private final JButton resetViewBtn = new JButton("Reset");
	private final JButton nextUpgradeBtn = new JButton("Next");
	private final JButton refreshBtn = new JButton("Refresh");
	private final JButton exportBtn = new JButton("Export PNG");
	private final JButton clearFilterBtn = new JButton("Clear");
	private final JLabel zoomLabel = new JLabel("100%");
	private final JLabel progressSummaryLabel = new JLabel();
	private final JProgressBar progressBar = new JProgressBar(0, 100);
	private final JLabel statusBarLabel = new JLabel(" ");

	// Stage quick-jump buttons
	private final List<JButton> stageJumpButtons = new ArrayList<>();

	// Right details inspector
	private final JPanel detailsPanel = new JPanel(new BorderLayout(0, 8));
	private final JPanel detailsContent = new JPanel();
	private GearProgressionNode selectedNode;

	private boolean suppressComboEvents = false;

	public GearProgressionWindow(
		GearProgressionService service,
		GuideManager guideManager,
		IronmanHelperConfig config,
		Consumer<String> onGoToGuideStep,
		Consumer<String> onStatusMessage)
	{
		super("Ironman Helper — Gear Progression Map");
		this.service = service;
		this.guideManager = guideManager;
		this.config = config;
		this.onGoToGuideStep = onGoToGuideStep;
		this.onStatusMessage = onStatusMessage;
		this.language = config != null && config.language() != null ? config.language() : GuideLanguage.EN;
		this.canvas = new GearProgressionCanvas(service.getRenderer());

		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		setMinimumSize(new Dimension(920, 620));
		setSize(new Dimension(1280, 820));
		setLocationRelativeTo(null);

		try
		{
			BufferedImage icon = ImageUtil.loadImageResource(
				GearProgressionWindow.class, "/com/mootrius/ironmanhelper/panel_icon.png");
			if (icon != null)
			{
				setIconImage(icon);
			}
		}
		catch (Exception ignored)
		{
		}

		if (config != null)
		{
			filter.setShowOptional(config.gearShowOptional());
			filter.setShowAlternatives(config.gearShowAlternatives());
		}

		setLayout(new BorderLayout());
		getContentPane().setBackground(ColorScheme.DARK_GRAY_COLOR);

		add(buildToolbar(), BorderLayout.NORTH);
		add(buildMainSplit(), BorderLayout.CENTER);
		add(buildStatusBar(), BorderLayout.SOUTH);

		canvas.setOnNodeSelected(this::selectNode);
		canvas.setOnZoomChanged(z -> zoomLabel.setText(Math.round(z * 100) + "%"));

		applyLocalizedLabels();
		refreshData();
	}

	public void setLanguage(GuideLanguage lang)
	{
		if (lang == null)
		{
			return;
		}
		this.language = lang;
		applyLocalizedLabels();
		if (selectedNode != null)
		{
			renderDetails(selectedNode);
		}
	}

	public void focusNode(String nodeId)
	{
		if (nodeId == null)
		{
			return;
		}
		GearProgressionNode node = service.getNodesById().get(nodeId);
		if (node != null)
		{
			selectNode(node);
			SwingUtilities.invokeLater(() -> canvas.centerOnNode(nodeId));
		}
	}

	public void refreshData()
	{
		GearProgressionState state = service.getLatestState();
		if (config != null)
		{
			filter.setShowOptional(config.gearShowOptional());
			filter.setShowAlternatives(config.gearShowAlternatives());
		}
		GearProgressionLayoutEngine.LayoutResult layout = service.getLayout(filter, state);
		GearProgressionRenderer.RenderConfig rc = service.buildRenderConfig(language);
		canvas.setData(layout, state, rc, service.getNodesById());

		// Update progress bar & summary
		int pct = state.getCompletionPercent();
		progressBar.setValue(pct);
		progressBar.setString(state.getObtainedCount() + "/" + state.getTotalGearCount() + " (" + pct + "%)");
		progressSummaryLabel.setText(
			t("gear.stat.obtained") + ": " + state.getObtainedCount()
			+ " | " + t("gear.stat.pending") + ": " + state.getPendingCount()
			+ " | " + t("gear.stat.unknown") + ": " + state.getUnknownCount()
		);

		if (selectedNode != null)
		{
			renderDetails(selectedNode);
		}
	}

	private JPanel buildToolbar()
	{
		JPanel wrapper = new JPanel();
		wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
		wrapper.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		wrapper.setBorder(new MatteBorder(0, 0, 1, 0, ColorScheme.MEDIUM_GRAY_COLOR));

		// Row 1: Search + Filters + Chapter + Clear + Export/Refresh
		JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		row1.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		searchField.setBackground(ColorScheme.DARK_GRAY_COLOR);
		searchField.setForeground(Color.WHITE);
		searchField.setCaretColor(Color.WHITE);
		searchField.setFont(FontManager.getRunescapeSmallFont());
		searchField.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(3, 6, 3, 6)
		));
		searchField.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e) { onFilterChanged(); }
			@Override
			public void removeUpdate(DocumentEvent e) { onFilterChanged(); }
			@Override
			public void changedUpdate(DocumentEvent e) { onFilterChanged(); }
		});

		quickFilterCombo.setFont(FontManager.getRunescapeSmallFont());
		quickFilterCombo.addActionListener(e -> {
			if (!suppressComboEvents)
			{
				FilterItem fi = (FilterItem) quickFilterCombo.getSelectedItem();
				filter.setQuickFilter(fi != null ? fi.filter : GearProgressionFilter.QuickFilter.ALL);
				refreshData();
				canvas.fitAll();
			}
		});

		chapterCombo.setFont(FontManager.getRunescapeSmallFont());
		chapterCombo.addActionListener(e -> {
			if (!suppressComboEvents)
			{
				ChapterItem ci = (ChapterItem) chapterCombo.getSelectedItem();
				filter.setChapterFilter(ci != null ? ci.chapterNumber : null);
				refreshData();
				if (ci != null && ci.chapterNumber != null)
				{
					canvas.centerOnChapter(ci.chapterNumber);
				}
				else
				{
					canvas.fitAll();
				}
			}
		});

		styleToolButton(clearFilterBtn, ColorScheme.DARK_GRAY_COLOR);
		clearFilterBtn.addActionListener(e -> {
			suppressComboEvents = true;
			searchField.setText("");
			filter.setSearchQuery("");
			filter.setQuickFilter(GearProgressionFilter.QuickFilter.ALL);
			filter.setChapterFilter(null);
			quickFilterCombo.setSelectedIndex(0);
			chapterCombo.setSelectedIndex(0);
			suppressComboEvents = false;
			refreshData();
			canvas.fitAll();
		});

		styleToolButton(refreshBtn, new Color(0, 110, 130));
		refreshBtn.addActionListener(e -> {
			service.refreshState();
			refreshData();
			setWindowStatus(t("gear.refreshed"));
		});

		styleToolButton(exportBtn, new Color(46, 122, 70));
		exportBtn.addActionListener(e -> service.exportMapPng(this, language));

		row1.add(searchField);
		row1.add(quickFilterCombo);
		row1.add(chapterCombo);
		row1.add(clearFilterBtn);
		row1.add(refreshBtn);
		row1.add(exportBtn);

		// Row 2: Zoom controls + Stage quick-jump + Progress bar
		JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 3));
		row2.setBackground(new Color(32, 32, 32));

		styleToolButton(zoomOutBtn, ColorScheme.DARKER_GRAY_COLOR);
		styleToolButton(zoomInBtn, ColorScheme.DARKER_GRAY_COLOR);
		styleToolButton(fitAllBtn, ColorScheme.DARKER_GRAY_COLOR);
		styleToolButton(resetViewBtn, ColorScheme.DARKER_GRAY_COLOR);
		styleToolButton(nextUpgradeBtn, new Color(138, 104, 24));

		zoomOutBtn.addActionListener(e -> canvas.zoomOut());
		zoomInBtn.addActionListener(e -> canvas.zoomIn());
		fitAllBtn.addActionListener(e -> canvas.fitAll());
		resetViewBtn.addActionListener(e -> {
			double initZoom = config != null ? (config.gearInitialZoomPercent() / 100.0) : 1.0;
			canvas.resetView(initZoom);
		});
		nextUpgradeBtn.addActionListener(e -> {
			List<GearProgressionNode> next = service.getLatestState().getNextRecommendedNodesView();
			if (!next.isEmpty())
			{
				GearProgressionNode target = next.get(0);
				selectNode(target);
				canvas.centerOnNode(target.getId());
			}
		});

		zoomLabel.setFont(FontManager.getRunescapeSmallFont());
		zoomLabel.setForeground(Color.LIGHT_GRAY);

		row2.add(zoomOutBtn);
		row2.add(zoomLabel);
		row2.add(zoomInBtn);
		row2.add(fitAllBtn);
		row2.add(resetViewBtn);
		row2.add(nextUpgradeBtn);
		row2.add(Box.createHorizontalStrut(8));

		// Stage jump buttons
		for (GearStage stage : GearStage.values())
		{
			JButton sb = new JButton(t(stage.getI18nKey()));
			styleToolButton(sb, new Color(46, 46, 46));
			sb.setForeground(stage.getAccentColor());
			sb.putClientProperty("gearStage", stage);
			sb.addActionListener(e -> canvas.centerOnStage(stage));
			stageJumpButtons.add(sb);
			row2.add(sb);
		}

		row2.add(Box.createHorizontalStrut(10));
		progressBar.setStringPainted(true);
		progressBar.setFont(FontManager.getRunescapeSmallFont());
		progressBar.setForeground(COLOR_GREEN);
		progressBar.setBackground(ColorScheme.DARK_GRAY_COLOR);
		progressBar.setPreferredSize(new Dimension(145, 18));
		row2.add(progressBar);

		progressSummaryLabel.setFont(FontManager.getRunescapeSmallFont());
		progressSummaryLabel.setForeground(new Color(200, 200, 200));
		row2.add(progressSummaryLabel);

		wrapper.add(row1);
		wrapper.add(row2);
		return wrapper;
	}

	private JSplitPane buildMainSplit()
	{
		detailsPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		detailsPanel.setPreferredSize(new Dimension(295, 600));
		detailsPanel.setMinimumSize(new Dimension(250, 200));
		detailsPanel.setBorder(new MatteBorder(0, 1, 0, 0, ColorScheme.MEDIUM_GRAY_COLOR));

		detailsContent.setLayout(new BoxLayout(detailsContent, BoxLayout.Y_AXIS));
		detailsContent.setBackground(ColorScheme.DARK_GRAY_COLOR);
		detailsContent.setBorder(new EmptyBorder(10, 10, 10, 10));

		JScrollPane detailsScroll = new JScrollPane(detailsContent);
		detailsScroll.setBorder(null);
		detailsScroll.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		detailsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		detailsPanel.add(detailsScroll, BorderLayout.CENTER);

		renderEmptyDetails();

		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, canvas, detailsPanel);
		split.setResizeWeight(1.0);
		split.setDividerSize(5);
		split.setContinuousLayout(true);
		split.setBorder(null);
		return split;
	}

	private JPanel buildStatusBar()
	{
		JPanel bar = new JPanel(new BorderLayout());
		bar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		bar.setBorder(new CompoundBorder(
			new MatteBorder(1, 0, 0, 0, ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(4, 10, 4, 10)
		));
		statusBarLabel.setFont(FontManager.getRunescapeSmallFont());
		statusBarLabel.setForeground(new Color(195, 200, 206));
		bar.add(statusBarLabel, BorderLayout.WEST);
		return bar;
	}

	private void onFilterChanged()
	{
		filter.setSearchQuery(searchField.getText());
		refreshData();
	}

	private void selectNode(GearProgressionNode node)
	{
		this.selectedNode = node;
		canvas.setSelectedNodeId(node != null ? node.getId() : null);
		if (node != null)
		{
			renderDetails(node);
		}
		else
		{
			renderEmptyDetails();
		}
	}

	private void renderEmptyDetails()
	{
		detailsContent.removeAll();
		JLabel hint = new JLabel("<html><body style='width:240px;color:#b8bec5;'>"
			+ t("gear.details.empty") + "</body></html>");
		hint.setFont(FontManager.getRunescapeSmallFont());
		hint.setAlignmentX(LEFT_ALIGNMENT);
		detailsContent.add(hint);
		detailsContent.revalidate();
		detailsContent.repaint();
	}

	private void renderDetails(GearProgressionNode node)
	{
		detailsContent.removeAll();
		GearProgressionState state = service.getLatestState();
		GearProgressionState.NodeEvaluation eval = state.getEvaluation(node.getId());
		Map<String, GearProgressionNode> allNodes = service.getNodesById();

		// Sprite + Name header card
		JPanel header = new JPanel(new BorderLayout(10, 4));
		header.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		header.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(8, 8, 8, 8)
		));
		header.setAlignmentX(LEFT_ALIGNMENT);

		BufferedImage rawSprite = service.getSpriteCache().getSprite(node, () -> SwingUtilities.invokeLater(() -> {
			if (selectedNode != null && selectedNode.getId().equals(node.getId()))
			{
				renderDetails(node);
			}
		}));
		JLabel spriteLabel = new JLabel();
		if (rawSprite != null)
		{
			Image scaled = scaleNearest(rawSprite, 56, 56);
			spriteLabel.setIcon(new ImageIcon(scaled));
		}
		header.add(spriteLabel, BorderLayout.WEST);

		JPanel titleCol = new JPanel();
		titleCol.setLayout(new BoxLayout(titleCol, BoxLayout.Y_AXIS));
		titleCol.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		JLabel nameLbl = new JLabel("<html><body style='width:170px;'><b>" + esc(node.getName()) + "</b></body></html>");
		nameLbl.setForeground(COLOR_GOLD);
		nameLbl.setFont(FontManager.getRunescapeBoldFont());
		titleCol.add(nameLbl);

		JLabel metaLbl = new JLabel("#" + node.getItemId() + " • " + t(node.getCategory().getI18nKey()));
		metaLbl.setForeground(new Color(165, 210, 235));
		metaLbl.setFont(FontManager.getRunescapeSmallFont());
		titleCol.add(metaLbl);

		JLabel stageLbl = new JLabel(t(node.getStage().getI18nKey())
			+ (node.getBadgeLabel() != null ? " • [" + node.getBadgeLabel() + "]" : ""));
		stageLbl.setForeground(node.getStage().getAccentColor());
		stageLbl.setFont(FontManager.getRunescapeSmallFont());
		titleCol.add(stageLbl);

		header.add(titleCol, BorderLayout.CENTER);
		detailsContent.add(header);
		detailsContent.add(Box.createVerticalStrut(8));

		// Status badge
		if (eval != null)
		{
			String statusText = eval.getPrimaryVisualStatus().getSymbol() + " "
				+ t(eval.getAcquisitionState().getI18nKey());
			if (eval.isAlternativeGroupSatisfied() && !eval.isObtained())
			{
				statusText += " (" + t("gear.alt.satisfied") + ")";
			}
			Color c = eval.isObtained() || eval.isAlternativeGroupSatisfied() ? COLOR_GREEN
				: (eval.isNextRecommended() ? COLOR_GOLD
				: (!eval.isRequirementsMet() ? new Color(235, 95, 95) : Color.LIGHT_GRAY));
			addDetailSection(t("gear.tt.status"), statusText, c);
		}

		// Location & Acquisition
		addDetailSection(t("gear.tt.chapter"),
			t("cap") + " " + node.getChapterNumber() + " — " + node.getChapterTitle(), Color.WHITE);
		addDetailSection(t("location"), node.getLocation(), new Color(165, 220, 255));
		addDetailSection(t("gear.tt.method"), node.getAcquisitionMethod(), Color.WHITE);

		// Requirements
		if (!node.getSkillRequirements().isEmpty() || !node.getQuestRequirements().isEmpty())
		{
			StringBuilder req = new StringBuilder();
			for (Map.Entry<String, Integer> sk : node.getSkillRequirements().entrySet())
			{
				if (req.length() > 0)
				{
					req.append("\n");
				}
				req.append("• ").append(sk.getValue()).append(" ").append(sk.getKey());
			}
			for (String q : node.getQuestRequirements())
			{
				if (req.length() > 0)
				{
					req.append("\n");
				}
				req.append("• ").append(q);
			}
			Color reqColor = (eval != null && !eval.isRequirementsMet()) ? new Color(235, 110, 110) : COLOR_GREEN;
			addDetailSection(t("requirements"), req.toString(), reqColor);
		}

		// Upgrade chain (clickable!)
		if (!node.getPredecessorIds().isEmpty() || !node.getSuccessorIds().isEmpty())
		{
			JPanel chainBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 3));
			chainBox.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			chainBox.setBorder(new CompoundBorder(
				BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
				new EmptyBorder(4, 6, 4, 6)
			));
			chainBox.setAlignmentX(LEFT_ALIGNMENT);

			for (String prevId : node.getPredecessorIds())
			{
				GearProgressionNode prev = allNodes.get(prevId);
				if (prev != null)
				{
					JButton btn = new JButton("← " + prev.getName());
					styleToolButton(btn, ColorScheme.DARK_GRAY_COLOR);
					btn.addActionListener(e -> focusNode(prev.getId()));
					chainBox.add(btn);
				}
			}
			for (String nextId : node.getSuccessorIds())
			{
				GearProgressionNode nxt = allNodes.get(nextId);
				if (nxt != null)
				{
					JButton btn = new JButton("→ " + nxt.getName());
					styleToolButton(btn, new Color(95, 76, 26));
					btn.addActionListener(e -> focusNode(nxt.getId()));
					chainBox.add(btn);
				}
			}
			addDetailHeader(t("gear.details.upgrades"));
			detailsContent.add(chainBox);
			detailsContent.add(Box.createVerticalStrut(8));
		}

		// Related Guide Steps & Navigation (NEVER mutates progress!)
		List<String> stepIds = new ArrayList<>(node.getRelatedStepIds());
		if (stepIds.isEmpty() && node.getPrimaryStepId() != null)
		{
			stepIds.add(node.getPrimaryStepId());
		}

		JComboBox<StepChoice> stepChoiceCombo = null;
		if (stepIds.size() > 1)
		{
			addDetailHeader(t("gear.details.related_steps"));
			DefaultComboBoxModel<StepChoice> model = new DefaultComboBoxModel<>();
			for (String sid : stepIds)
			{
				GuideStep gs = guideManager.getStepById(sid).orElse(null);
				String lbl = gs != null ? ("#" + gs.getOrderIndex() + " " + gs.getLocalizedTitle(language)) : sid;
				model.addElement(new StepChoice(sid, lbl));
			}
			stepChoiceCombo = new JComboBox<>(model);
			stepChoiceCombo.setFont(FontManager.getRunescapeSmallFont());
			stepChoiceCombo.setAlignmentX(LEFT_ALIGNMENT);
			stepChoiceCombo.setMaximumSize(new Dimension(270, 24));
			detailsContent.add(stepChoiceCombo);
			detailsContent.add(Box.createVerticalStrut(6));
		}

		final JComboBox<StepChoice> finalCombo = stepChoiceCombo;
		JButton goToStepBtn = new JButton(t("gear.btn.go_to_step"));
		styleToolButton(goToStepBtn, new Color(0, 125, 145));
		goToStepBtn.setAlignmentX(LEFT_ALIGNMENT);
		goToStepBtn.setMaximumSize(new Dimension(270, 28));
		goToStepBtn.addActionListener(e -> {
			String targetStepId = node.getPrimaryStepId();
			if (finalCombo != null && finalCombo.getSelectedItem() instanceof StepChoice)
			{
				targetStepId = ((StepChoice) finalCombo.getSelectedItem()).stepId;
			}
			if (onGoToGuideStep != null && targetStepId != null)
			{
				onGoToGuideStep.accept(targetStepId);
				setWindowStatus(t("gear.navigated_step") + targetStepId);
			}
		});

		JButton wikiBtn = new JButton(t("gear.btn.wiki"));
		styleToolButton(wikiBtn, new Color(74, 74, 74));
		wikiBtn.setAlignmentX(LEFT_ALIGNMENT);
		wikiBtn.setMaximumSize(new Dimension(270, 28));
		wikiBtn.addActionListener(e -> {
			if (node.getWikiUrl() != null && !node.getWikiUrl().isEmpty())
			{
				LinkBrowser.browse(node.getWikiUrl());
			}
		});

		detailsContent.add(goToStepBtn);
		detailsContent.add(Box.createVerticalStrut(5));
		detailsContent.add(wikiBtn);
		detailsContent.add(Box.createVerticalGlue());

		detailsContent.revalidate();
		detailsContent.repaint();
	}

	private void addDetailHeader(String title)
	{
		JLabel lbl = new JLabel(title);
		lbl.setFont(FontManager.getRunescapeSmallFont().deriveFont(Font.BOLD));
		lbl.setForeground(COLOR_ACCENT);
		lbl.setAlignmentX(LEFT_ALIGNMENT);
		detailsContent.add(lbl);
		detailsContent.add(Box.createVerticalStrut(2));
	}

	private void addDetailSection(String title, String body, Color bodyColor)
	{
		addDetailHeader(title);
		JTextArea area = new JTextArea(body != null ? body : "");
		area.setEditable(false);
		area.setOpaque(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setForeground(bodyColor);
		area.setFont(FontManager.getRunescapeSmallFont());
		area.setBorder(new EmptyBorder(0, 2, 4, 2));
		area.setAlignmentX(LEFT_ALIGNMENT);
		area.setMaximumSize(new Dimension(265, Integer.MAX_VALUE));
		detailsContent.add(area);
		detailsContent.add(Box.createVerticalStrut(4));
	}

	private void applyLocalizedLabels()
	{
		setTitle("Ironman Helper — " + t("gear.title"));
		searchField.setToolTipText(t("gear.search.tip"));
		fitAllBtn.setText(t("gear.btn.fit_all"));
		resetViewBtn.setText(t("gear.btn.reset_view"));
		nextUpgradeBtn.setText(t("gear.btn.next"));
		refreshBtn.setText(t("gear.btn.refresh_short"));
		exportBtn.setText(t("gear.btn.export_short"));
		clearFilterBtn.setText(t("gear.btn.clear"));

		for (JButton sb : stageJumpButtons)
		{
			GearStage st = (GearStage) sb.getClientProperty("gearStage");
			if (st != null)
			{
				sb.setText(t(st.getI18nKey()));
			}
		}

		suppressComboEvents = true;
		GearProgressionFilter.QuickFilter currentQ = filter.getQuickFilter();
		DefaultComboBoxModel<FilterItem> fModel = new DefaultComboBoxModel<>();
		int selectedIdx = 0;
		GearProgressionFilter.QuickFilter[] allFilters = GearProgressionFilter.QuickFilter.values();
		for (int i = 0; i < allFilters.length; i++)
		{
			fModel.addElement(new FilterItem(allFilters[i], t(allFilters[i].getI18nKey())));
			if (allFilters[i] == currentQ)
			{
				selectedIdx = i;
			}
		}
		quickFilterCombo.setModel(fModel);
		quickFilterCombo.setSelectedIndex(selectedIdx);

		Integer curCh = filter.getChapterFilter();
		DefaultComboBoxModel<ChapterItem> cModel = new DefaultComboBoxModel<>();
		cModel.addElement(new ChapterItem(null, t("gear.filter.all_chapters")));
		int chSelIdx = 0;
		int idx = 1;
		for (GuideChapter ch : guideManager.getChapters())
		{
			cModel.addElement(new ChapterItem(ch.getNumber(),
				t("cap") + " " + ch.getNumber() + " — " + ch.getLocalizedTitle(language)));
			if (curCh != null && curCh == ch.getNumber())
			{
				chSelIdx = idx;
			}
			idx++;
		}
		chapterCombo.setModel(cModel);
		chapterCombo.setSelectedIndex(chSelIdx);
		suppressComboEvents = false;
	}

	private void setWindowStatus(String msg)
	{
		statusBarLabel.setText(msg != null ? msg : " ");
		if (onStatusMessage != null && msg != null)
		{
			onStatusMessage.accept(msg);
		}
	}

	private String t(String key)
	{
		return LanguageService.t(language, key);
	}

	private static void styleToolButton(JButton btn, Color bg)
	{
		btn.setBackground(bg);
		btn.setForeground(Color.WHITE);
		btn.setFocusPainted(false);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(3, 8, 3, 8)
		));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
	}

	private static BufferedImage scaleNearest(BufferedImage src, int maxW, int maxH)
	{
		double s = Math.min((double) maxW / Math.max(1, src.getWidth()), (double) maxH / Math.max(1, src.getHeight()));
		int w = Math.max(1, (int) Math.round(src.getWidth() * s));
		int h = Math.max(1, (int) Math.round(src.getHeight() * s));
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		g.drawImage(src, 0, 0, w, h, null);
		g.dispose();
		return out;
	}

	private static String esc(String s)
	{
		return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private static final class FilterItem
	{
		final GearProgressionFilter.QuickFilter filter;
		final String label;

		FilterItem(GearProgressionFilter.QuickFilter filter, String label)
		{
			this.filter = filter;
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	private static final class ChapterItem
	{
		final Integer chapterNumber;
		final String label;

		ChapterItem(Integer chapterNumber, String label)
		{
			this.chapterNumber = chapterNumber;
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	private static final class StepChoice
	{
		final String stepId;
		final String label;

		StepChoice(String stepId, String label)
		{
			this.stepId = stepId;
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}
}
