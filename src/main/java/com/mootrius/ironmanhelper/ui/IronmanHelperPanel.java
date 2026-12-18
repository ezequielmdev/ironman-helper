package com.mootrius.ironmanhelper.ui;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.gear.GearProgressionPanel;
import com.mootrius.ironmanhelper.gear.GearProgressionService;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideChapter;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.PreparationSummary;
import com.mootrius.ironmanhelper.model.QuestHandoffState;
import com.mootrius.ironmanhelper.model.RequirementCheckResult;
import com.mootrius.ironmanhelper.model.StepStatus;
import com.mootrius.ironmanhelper.model.SubObjective;
import com.mootrius.ironmanhelper.model.SyncRecommendation;
import com.mootrius.ironmanhelper.progress.AccountProfileManager;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestCompatibilityService;
import com.mootrius.ironmanhelper.quest.QuestIntegrationMode;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.DefaultCaret;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;

/**
 * Quest-Helper-style interactive RuneLite sidebar panel.
 * Built with FixedWidthPanel + DynamicGridLayout so all text wraps cleanly inside
 * RuneLite's 225px sidebar with zero clipping, collapsible chapter accordions,
 * clickable completion checkboxes on every step, and integrated Quest Helper handoff controls.
 */
public class IronmanHelperPanel extends PluginPanel
{
	public static final String DISCORD_INVITE_URL = "https://discord.gg/Y7AAmYTDJY";
	public static final String GITHUB_REPO_URL = "https://github.com/ezequielmdev/ironman-helper";
	public static final String PLUGIN_VERSION = "v1.0.0";

	private static final String VIEW_GUIDE = "GUIDE";
	private static final String VIEW_PREP = "PREP";
	private static final String VIEW_SYNC = "SYNC";
	private static final String VIEW_GEAR = "GEAR";
	private static final String VIEW_ABOUT = "ABOUT";

	private static final Color COLOR_COMPLETE = new Color(90, 215, 115);
	private static final Color COLOR_UNMET = new Color(235, 95, 95);
	private static final Color COLOR_BANK = new Color(245, 200, 75);
	private static final Color COLOR_ACCENT = new Color(0, 200, 215);
	private static final Color COLOR_DISCORD = new Color(88, 101, 242);
	private static final Color COLOR_ICON_BTN_BG = new Color(45, 45, 45);
	private static final Color COLOR_ICON_BTN_HOVER = new Color(64, 64, 64);
	private static final Color COLOR_ICON_BTN_BORDER = new Color(20, 20, 20);
	private static final Color COLOR_ACTIVE_STEP_BG = new Color(36, 52, 64);
	private static final Color COLOR_ACTIVE_TITLE = new Color(255, 220, 100);
	private static final Color COLOR_CHAPTER_HEADER_BG = new Color(32, 32, 32);
	private static final Color COLOR_CARD_BG = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color COLOR_TAB_ACTIVE = new Color(0, 125, 145);
	private static final Color COLOR_TAB_INACTIVE = ColorScheme.DARKER_GRAY_COLOR;

	private final GuideManager guideManager;
	private final StepManager stepManager;
	private final ProgressManager progressManager;
	private final AccountProfileManager profileManager;
	private final QuestCompatibilityService compatibilityService;

	// Plugin controller callbacks
	private Runnable onNextStep;
	private Runnable onPrevStep;
	private Runnable onSkipStep;
	private Runnable onCompleteStep;
	private Consumer<String> onJumpToStep;
	private BiConsumer<String, Boolean> onToggleStepCompleted;
	private BiConsumer<String, Boolean> onToggleSubObjective;
	private Runnable onStartQuestHelper;
	private Runnable onCancelHandoff;
	private Runnable onRunSyncAnalysis;
	private BiConsumer<SyncRecommendation, Boolean> onApplySync;
	private Consumer<Filepath> onExportProgress;
	private Consumer<Filepath> onImportProgress;
	private Runnable onResetProgress;
	private Consumer<GuideLanguage> onLanguageSelected;
	private Runnable onOpenSettings;
	private Consumer<String> onSelectChapterStep;

	// Header widgets
	private final JLabel accountLabel = new JLabel();
	private final JLabel qhStatusLabel = new JLabel();
	private final JCheckBox compactToggle = new JCheckBox("Compact");
	private final JButton headerConfigBtn = new JButton();
	private final JButton headerDiscordBtn = new JButton();
	private final JButton headerGithubBtn = new JButton();
	private final Map<GuideLanguage, JButton> flagButtons = new EnumMap<>(GuideLanguage.class);
	private final JProgressBar overallProgressBar = new JProgressBar(0, 100);
	private final JButton tabGuideBtn = new JButton("Guia");
	private final JButton tabPrepBtn = new JButton("Prep");
	private final JButton tabSyncBtn = new JButton("Sync");
	private final JButton tabGearBtn = new JButton("Gear");
	private final JButton tabAboutBtn = new JButton("Sobre");

	private final GearProgressionPanel gearPanel;
	private final Map<String, JPanel> stepRowComponents = new HashMap<>();
	private String inspectedStepId;

	// Quest Helper handoff banner
	private final JPanel handoffBanner = new JPanel(new BorderLayout(0, 4));
	private final JTextArea handoffTitleArea = createWrapTextArea(true, Color.YELLOW);
	private final JTextArea handoffMessageArea = createWrapTextArea(false, Color.WHITE);
	private final JButton handoffCopyBtn = createCompactButton("Copiar", ColorScheme.DARKER_GRAY_COLOR);
	private final JButton handoffRetryBtn = createCompactButton("Reenviar", new Color(0, 110, 130));
	private final JButton handoffCancelBtn = createCompactButton("Voltar", new Color(120, 65, 45));

	// View switcher (matches QuestHelperPanel viewportContent so hidden tabs don't inflate scroll height)
	private final CardLayout viewCards = new CardLayout();
	private final JPanel viewContainer = new JPanel(viewCards)
	{
		@Override
		public Dimension getPreferredSize()
		{
			for (java.awt.Component comp : getComponents())
			{
				if (comp.isVisible())
				{
					return comp.getPreferredSize();
				}
			}
			return super.getPreferredSize();
		}
	};
	private String activeView = VIEW_GUIDE;

	// Guide view: Active Step Card + Collapsible Chapter Checklist
	private final JPanel activeStepCard = new JPanel(new BorderLayout(0, 0));
	private final JLabel activeStepMetaLabel = new JLabel();
	private final JLabel activeCardToggleLabel = new JLabel("▼");
	private final JLabel activeStepTitleLabel = createHtmlLabel(true, COLOR_ACTIVE_TITLE);
	private final JLabel activeStepLocationLabel = createHtmlLabel(false, new Color(165, 220, 255));
	private final JLabel activeStepDescLabel = createHtmlLabel(false, new Color(225, 225, 225));
	private final JLabel activeStepNotesLabel = createHtmlLabel(false, COLOR_BANK);
	private final JPanel activeStepBodyStack = new JPanel();
	private final JPanel activeStepActionsStack = new JPanel();
	private boolean activeCardCollapsed = false;
	private final JPanel subObjectivesPanel = new JPanel();
	private final JPanel requirementsPanel = new JPanel();
	private final JPanel itemsPanel = new JPanel();
	private final JButton startQhButton = new JButton("Iniciar no Quest Helper");
	private final JButton prevNavBtn = createCompactButton("◄", ColorScheme.DARKER_GRAY_COLOR);
	private final JButton doneNavBtn = createCompactButton("✓ Concluir", new Color(40, 125, 65));
	private final JButton skipNavBtn = createCompactButton("Pular", new Color(115, 85, 35));
	private final JButton nextNavBtn = createCompactButton("►", ColorScheme.DARKER_GRAY_COLOR);

	private final IconTextField searchField = new IconTextField();
	private final JLabel filterLabel = new JLabel("Mostrar:");
	private final JComboBox<String> filterCombo = new JComboBox<>(new String[]{"Todos", "Pendentes", "Concluídos"});
	private final JPanel chaptersAccordionPanel = new JPanel(new DynamicGridLayout(0, 1, 0, 4));

	// Prep & Sync views
	private final JPanel prepContentPanel = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
	private final JPanel syncPreviewPanel = new JPanel(new DynamicGridLayout(0, 1, 0, 3));
	private final JButton analyzeSyncBtn = createCompactButton("Analisar Conta Logada (Sync)", new Color(40, 105, 150));
	private final JButton exportSyncBtn = createCompactButton("Exportar Progresso (JSON)...", COLOR_CARD_BG);
	private final JButton importSyncBtn = createCompactButton("Importar Progresso (JSON)...", COLOR_CARD_BG);
	private final JButton resetSyncBtn = createCompactButton("Resetar Progresso da Conta...", new Color(135, 45, 45));
	private final JTextArea syncAttributionArea = createWrapTextArea(false, Color.GRAY);

	// About view widgets
	private final JLabel aboutDevLabel = new JLabel();
	private final JTextArea aboutDescArea = createWrapTextArea(false, new Color(225, 225, 225));
	private final JLabel aboutStatsLabel = new JLabel();
	private final JLabel aboutSupportTitleLabel = new JLabel();
	private final JTextArea aboutSupportDescArea = createWrapTextArea(false, Color.LIGHT_GRAY);
	private final JButton aboutDiscordBtn = createCompactButton("Abrir Discord de Suporte", COLOR_DISCORD);
	private final JButton aboutGithubBtn = createCompactButton("Abrir no GitHub", COLOR_ICON_BTN_BG);
	private final JButton aboutConfigBtn = createCompactButton("Configurações (Configure)", COLOR_ICON_BTN_BG);
	private final JTextArea aboutLicenseArea = createWrapTextArea(false, Color.GRAY);

	// Footer feedback
	private final JTextArea statusFeedbackArea = createWrapTextArea(false, COLOR_ACCENT);
	private JScrollPane mainScrollPane;

	// UI state & dirty-diff fingerprints (prevents rebuilding Swing trees while scrolling!)
	private final Set<String> expandedChapterIds = new HashSet<>();
	private String lastAutoExpandedChapterId;
	private String lastHeaderFingerprint = "";
	private String lastActiveStepFingerprint = "";
	private String lastAccordionFingerprint = "";
	private String lastPrepFingerprint = "";
	private RequirementCheckResult latestRequirements;
	private PreparationSummary latestPreparation;
	private QuestHandoffState latestHandoff = QuestHandoffState.inactive();
	private int latestDistanceTiles = -1;
	private SyncRecommendation latestSyncRecommendation;
	private boolean compactModeLocal;
	private GuideLanguage currentLanguage = GuideLanguage.PT_BR;

	public IronmanHelperPanel(
		GuideManager guideManager,
		StepManager stepManager,
		ProgressManager progressManager,
		AccountProfileManager profileManager,
		QuestCompatibilityService compatibilityService,
		IronmanHelperConfig config)
	{
		this(guideManager, stepManager, progressManager, profileManager, compatibilityService, config, null);
	}

	public IronmanHelperPanel(
		GuideManager guideManager,
		StepManager stepManager,
		ProgressManager progressManager,
		AccountProfileManager profileManager,
		QuestCompatibilityService compatibilityService,
		IronmanHelperConfig config,
		GearProgressionService gearProgressionService)
	{
		super(false);
		this.guideManager = guideManager;
		this.stepManager = stepManager;
		this.progressManager = progressManager;
		this.profileManager = profileManager;
		this.compatibilityService = compatibilityService;
		this.compactModeLocal = config != null && config.compactMode();
		this.currentLanguage = (config != null && config.language() != null) ? config.language() : GuideLanguage.PT_BR;
		this.gearPanel = new GearProgressionPanel(gearProgressionService);
		this.gearPanel.setCallbacks(
			this::inspectGuideStep,
			() -> {
				if (gearProgressionService != null)
				{
					gearProgressionService.refreshState();
					this.gearPanel.refreshView();
					showStatusMessage(t("gear.refreshed"));
				}
			}
		);

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		// Fixed top header + navigation tabs (use BoxLayout so hidden handoffBanner takes 0px height!)
		FixedWidthPanel topFixed = new FixedWidthPanel();
		topFixed.setLayout(new BoxLayout(topFixed, BoxLayout.Y_AXIS));
		topFixed.setBackground(ColorScheme.DARK_GRAY_COLOR);
		topFixed.setBorder(new EmptyBorder(6, 6, 4, 6));
		JPanel headerCard = buildHeaderCard();
		headerCard.setAlignmentX(LEFT_ALIGNMENT);
		topFixed.add(headerCard);
		topFixed.add(Box.createVerticalStrut(4));
		JPanel handoff = buildHandoffBanner();
		handoff.setAlignmentX(LEFT_ALIGNMENT);
		topFixed.add(handoff);
		JPanel tabBar = buildTabBar();
		tabBar.setAlignmentX(LEFT_ALIGNMENT);
		topFixed.add(tabBar);
		add(topFixed, BorderLayout.NORTH);

		// Main scrollable content wrapped in FixedWidthPanel so NOTHING ever clips horizontally
		viewContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);
		viewContainer.add(buildGuideView(), VIEW_GUIDE);
		viewContainer.add(buildPrepView(), VIEW_PREP);
		viewContainer.add(buildSyncView(), VIEW_SYNC);
		viewContainer.add(gearPanel, VIEW_GEAR);
		viewContainer.add(buildAboutView(), VIEW_ABOUT);

		FixedWidthPanel scrollHost = new FixedWidthPanel(new BorderLayout());
		scrollHost.setBackground(ColorScheme.DARK_GRAY_COLOR);
		scrollHost.setBorder(new EmptyBorder(0, 6, 6, 6));
		scrollHost.add(viewContainer, BorderLayout.NORTH);

		mainScrollPane = new JScrollPane(scrollHost);
		mainScrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		mainScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
		mainScrollPane.setBorder(null);
		mainScrollPane.getVerticalScrollBar().setUnitIncrement(20);
		mainScrollPane.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		add(mainScrollPane, BorderLayout.CENTER);

		// Bottom compact feedback bar
		JPanel footer = new JPanel(new BorderLayout());
		footer.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		footer.setBorder(new CompoundBorder(
			new MatteBorder(1, 0, 0, 0, ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(3, 6, 3, 6)
		));
		statusFeedbackArea.setText(t("ready"));
		footer.add(statusFeedbackArea, BorderLayout.CENTER);
		add(footer, BorderLayout.SOUTH);

		applyLanguageToStaticWidgets();
		switchView(VIEW_GUIDE);
	}

	public void bindActions(
		Runnable onNextStep,
		Runnable onPrevStep,
		Runnable onSkipStep,
		Runnable onCompleteStep,
		Consumer<String> onJumpToStep,
		BiConsumer<String, Boolean> onToggleStepCompleted,
		BiConsumer<String, Boolean> onToggleSubObjective,
		Runnable onStartQuestHelper,
		Runnable onCancelHandoff,
		Runnable onRunSyncAnalysis,
		BiConsumer<SyncRecommendation, Boolean> onApplySync,
		Consumer<Filepath> onExportProgress,
		Consumer<Filepath> onImportProgress,
		Runnable onResetProgress,
		Consumer<GuideLanguage> onLanguageSelected,
		Runnable onOpenSettings,
		Consumer<String> onSelectChapterStep)
	{
		this.onNextStep = onNextStep;
		this.onPrevStep = onPrevStep;
		this.onSkipStep = onSkipStep;
		this.onCompleteStep = onCompleteStep;
		this.onJumpToStep = onJumpToStep;
		this.onToggleStepCompleted = onToggleStepCompleted;
		this.onToggleSubObjective = onToggleSubObjective;
		this.onStartQuestHelper = onStartQuestHelper;
		this.onCancelHandoff = onCancelHandoff;
		this.onRunSyncAnalysis = onRunSyncAnalysis;
		this.onApplySync = onApplySync;
		this.onExportProgress = onExportProgress;
		this.onImportProgress = onImportProgress;
		this.onResetProgress = onResetProgress;
		this.onLanguageSelected = onLanguageSelected;
		this.onOpenSettings = onOpenSettings;
		this.onSelectChapterStep = onSelectChapterStep;
	}

	public void showAboutTab()
	{
		switchView(VIEW_ABOUT);
	}

	public void showGearTab()
	{
		switchView(VIEW_GEAR);
	}

	public List<JButton> getTabButtonsInOrder()
	{
		return Arrays.asList(tabGuideBtn, tabPrepBtn, tabSyncBtn, tabGearBtn, tabAboutBtn);
	}

	public void refreshGearView()
	{
		SwingUtilities.invokeLater(gearPanel::refreshView);
	}

	/**
	 * Navigates to the Guide tab, expands the chapter containing {@code stepId}, highlights
	 * the target step row, and scrolls it into view — strictly WITHOUT mutating AccountProgress.
	 */
	public void inspectGuideStep(String stepId)
	{
		if (stepId == null || stepId.isEmpty())
		{
			return;
		}
		SwingUtilities.invokeLater(() -> {
			GuideStep target = guideManager.getStepById(stepId).orElse(null);
			if (target == null)
			{
				return;
			}
			this.inspectedStepId = target.getId();
			searchField.setText("");
			if (filterCombo.getSelectedIndex() != 0)
			{
				filterCombo.setSelectedIndex(0);
			}
			expandedChapterIds.add(target.getChapterId());
			lastAccordionFingerprint = "";
			switchView(VIEW_GUIDE);
			refreshAllViews();
			showStatusMessage(t("gear.navigated_step") + target.getOrderIndex() + ". " + target.getLocalizedTitle(currentLanguage));
			SwingUtilities.invokeLater(() -> {
				JPanel row = stepRowComponents.get(target.getId());
				if (row != null)
				{
					row.scrollRectToVisible(row.getBounds());
				}
			});
		});
	}

	public void setLanguage(GuideLanguage language)
	{
		if (language == null)
		{
			return;
		}
		SwingUtilities.invokeLater(() -> {
			final int savedScrollY = mainScrollPane != null ? mainScrollPane.getVerticalScrollBar().getValue() : 0;
			this.currentLanguage = language;
			this.lastHeaderFingerprint = "";
			this.lastActiveStepFingerprint = "";
			this.lastAccordionFingerprint = "";
			this.lastPrepFingerprint = "";
			applyLanguageToStaticWidgets();
			renderSyncPreview();
			refreshAllViews();
			if (mainScrollPane != null)
			{
				SwingUtilities.invokeLater(() -> {
					int max = mainScrollPane.getVerticalScrollBar().getMaximum();
					mainScrollPane.getVerticalScrollBar().setValue(Math.max(0, Math.min(savedScrollY, max)));
				});
			}
		});
	}

	private String t(String key)
	{
		return LanguageService.t(currentLanguage, key);
	}

	private Font uiSmallFont()
	{
		return currentLanguage != null && currentLanguage.usesNonLatinScript()
			? new Font(Font.SANS_SERIF, Font.PLAIN, 11)
			: FontManager.getRunescapeSmallFont();
	}

	private Font uiBoldFont()
	{
		return currentLanguage != null && currentLanguage.usesNonLatinScript()
			? new Font(Font.SANS_SERIF, Font.BOLD, 12)
			: FontManager.getRunescapeBoldFont();
	}

	private void applyLanguageToStaticWidgets()
	{
		Font small = uiSmallFont();
		Font bold = uiBoldFont();

		compactToggle.setFont(small);
		compactToggle.setText(t("compact"));
		qhStatusLabel.setFont(small);
		headerConfigBtn.setToolTipText(t("btn.config.tip"));
		headerDiscordBtn.setToolTipText(t("btn.discord.tip"));
		headerGithubBtn.setToolTipText(t("btn.github.tip"));
		tabGuideBtn.setFont(small);
		tabPrepBtn.setFont(small);
		tabSyncBtn.setFont(small);
		tabGearBtn.setFont(small);
		tabAboutBtn.setFont(small);
		tabGuideBtn.setText(t("tab.guide"));
		tabPrepBtn.setText(t("tab.prep"));
		tabSyncBtn.setText(t("tab.sync"));
		tabGearBtn.setText(t("tab.gear"));
		tabAboutBtn.setText(t("tab.about"));
		gearPanel.setLanguage(currentLanguage);
		handoffTitleArea.setFont(bold);
		handoffMessageArea.setFont(small);
		handoffCopyBtn.setFont(small);
		handoffRetryBtn.setFont(small);
		handoffCancelBtn.setFont(small);
		handoffCopyBtn.setText(t("btn.copy"));
		handoffRetryBtn.setText(t("btn.retry"));
		handoffCancelBtn.setText(t("btn.resume"));
		activeStepMetaLabel.setFont(small);
		activeStepTitleLabel.setFont(bold);
		activeStepLocationLabel.setFont(small);
		activeStepDescLabel.setFont(small);
		activeStepNotesLabel.setFont(small);
		startQhButton.setFont(bold);
		prevNavBtn.setToolTipText(t("btn.prev.tip"));
		doneNavBtn.setFont(small);
		doneNavBtn.setText(t("btn.complete"));
		doneNavBtn.setToolTipText(t("btn.complete.tip"));
		skipNavBtn.setFont(small);
		skipNavBtn.setText(t("btn.skip"));
		skipNavBtn.setToolTipText(t("btn.skip.tip"));
		nextNavBtn.setToolTipText(t("btn.next.tip"));
		searchField.setToolTipText(t("search.tip"));
		filterLabel.setFont(small);
		filterLabel.setText(t("show"));

		int prevIdx = Math.max(0, filterCombo.getSelectedIndex());
		filterCombo.setFont(small);
		filterCombo.setModel(new DefaultComboBoxModel<>(new String[]{
			t("filter.all"), t("filter.pending"), t("filter.done")
		}));
		filterCombo.setSelectedIndex(Math.min(prevIdx, 2));

		analyzeSyncBtn.setFont(bold);
		analyzeSyncBtn.setText(t("btn.analyze"));
		exportSyncBtn.setFont(small);
		exportSyncBtn.setText(t("btn.export"));
		importSyncBtn.setFont(small);
		importSyncBtn.setText(t("btn.import"));
		resetSyncBtn.setFont(small);
		resetSyncBtn.setText(t("btn.reset"));
		syncAttributionArea.setFont(small);
		syncAttributionArea.setText(t("sync.attribution"));
		aboutDevLabel.setFont(small);
		aboutDevLabel.setText(t("about.dev_label"));
		aboutDescArea.setFont(small);
		aboutDescArea.setText(t("about.desc"));
		aboutStatsLabel.setFont(small);
		aboutStatsLabel.setText(t("about.stats"));
		aboutSupportTitleLabel.setFont(bold);
		aboutSupportTitleLabel.setText(t("about.support_title"));
		aboutSupportDescArea.setFont(small);
		aboutSupportDescArea.setText(t("about.support_desc"));
		aboutDiscordBtn.setFont(bold);
		aboutDiscordBtn.setText(t("about.btn_discord"));
		aboutGithubBtn.setFont(small);
		aboutGithubBtn.setText(t("about.btn_github"));
		aboutConfigBtn.setFont(small);
		aboutConfigBtn.setText(t("about.btn_config"));
		aboutLicenseArea.setFont(small);
		aboutLicenseArea.setText(t("about.license"));
		statusFeedbackArea.setFont(small);
		updateFlagButtonBorders();
	}

	private void updateFlagButtonBorders()
	{
		for (Map.Entry<GuideLanguage, JButton> entry : flagButtons.entrySet())
		{
			boolean active = entry.getKey() == currentLanguage;
			entry.getValue().setBorder(BorderFactory.createLineBorder(
				active ? COLOR_ACCENT : ColorScheme.MEDIUM_GRAY_COLOR, active ? 2 : 1));
			entry.getValue().setBackground(active ? COLOR_ACTIVE_STEP_BG : ColorScheme.DARK_GRAY_COLOR);
		}
	}

	public void showStatusMessage(String message)
	{
		SwingUtilities.invokeLater(() -> statusFeedbackArea.setText(message != null ? message : ""));
	}

	public void setSyncRecommendation(SyncRecommendation recommendation)
	{
		SwingUtilities.invokeLater(() -> {
			this.latestSyncRecommendation = recommendation;
			renderSyncPreview();
			switchView(VIEW_SYNC);
		});
	}

	public void updateState(
		RequirementCheckResult requirements,
		PreparationSummary preparation,
		QuestHandoffState handoff,
		int distanceTiles)
	{
		SwingUtilities.invokeLater(() -> {
			this.latestRequirements = requirements;
			this.latestPreparation = preparation;
			this.latestHandoff = handoff != null ? handoff : QuestHandoffState.inactive();
			this.latestDistanceTiles = distanceTiles;
			refreshAllViews();
		});
	}

	public void setCompactMode(boolean compact)
	{
		SwingUtilities.invokeLater(() -> {
			this.compactModeLocal = compact;
			compactToggle.setSelected(compact);
			gearPanel.setCompactMode(compact);
			refreshAllViews();
		});
	}

	private JPanel buildHeaderCard()
	{
		JPanel card = new JPanel(new DynamicGridLayout(0, 1, 0, 6));
		card.setBackground(COLOR_CARD_BG);
		card.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(6, 6, 6, 6)
		));

		JPanel titleRow = new JPanel(new BorderLayout(4, 0));
		titleRow.setBackground(COLOR_CARD_BG);
		titleRow.setBorder(new EmptyBorder(0, 0, 3, 0));
		JLabel title = new JLabel("Ironman Helper");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(COLOR_ACCENT);
		titleRow.add(title, BorderLayout.WEST);

		// Square dark icon buttons matching RuneLite style: [Configure Gear] [Discord] [GitHub]
		JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		headerActions.setBackground(COLOR_CARD_BG);
		configureHeaderIconButton(headerConfigBtn, "/com/mootrius/ironmanhelper/config_icon.png", "⚙", COLOR_ICON_BTN_HOVER);
		headerConfigBtn.addActionListener(e -> {
			if (onOpenSettings != null)
			{
				onOpenSettings.run();
			}
		});
		configureHeaderIconButton(headerDiscordBtn, "/com/mootrius/ironmanhelper/discord_icon.png", "D", COLOR_DISCORD);
		headerDiscordBtn.addActionListener(e -> LinkBrowser.browse(DISCORD_INVITE_URL));
		configureHeaderIconButton(headerGithubBtn, "/com/mootrius/ironmanhelper/github_icon.png", "G", COLOR_ICON_BTN_HOVER);
		headerGithubBtn.addActionListener(e -> LinkBrowser.browse(GITHUB_REPO_URL));
		headerActions.add(headerConfigBtn);
		headerActions.add(headerDiscordBtn);
		headerActions.add(headerGithubBtn);
		titleRow.add(headerActions, BorderLayout.EAST);
		card.add(titleRow);

		// Row 2: Account name + Compact toggle
		JPanel accountRow = new JPanel(new BorderLayout(4, 0));
		accountRow.setBackground(COLOR_CARD_BG);
		accountLabel.setFont(FontManager.getRunescapeSmallFont());
		accountLabel.setForeground(Color.WHITE);
		accountRow.add(accountLabel, BorderLayout.WEST);

		compactToggle.setBackground(COLOR_CARD_BG);
		compactToggle.setForeground(Color.LIGHT_GRAY);
		compactToggle.setFont(FontManager.getRunescapeSmallFont());
		compactToggle.setSelected(compactModeLocal);
		compactToggle.setFocusPainted(false);
		compactToggle.setBorder(null);
		compactToggle.addActionListener(e -> {
			compactModeLocal = compactToggle.isSelected();
			gearPanel.setCompactMode(compactModeLocal);
			refreshAllViews();
		});
		accountRow.add(compactToggle, BorderLayout.EAST);
		card.add(accountRow);

		// Row 3: Dedicated 7-flag language bar (EN / ES / PT-BR / DE / FR / NL / JA) with crisp spacing
		JPanel flagsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
		flagsPanel.setBackground(COLOR_CARD_BG);
		flagsPanel.setBorder(new EmptyBorder(2, 0, 2, 0));
		for (GuideLanguage lang : GuideLanguage.values())
		{
			JButton flagBtn = new JButton();
			flagBtn.setPreferredSize(new Dimension(23, 17));
			flagBtn.setFocusPainted(false);
			flagBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			flagBtn.setToolTipText(lang.getDisplayName());
			try
			{
				BufferedImage img = ImageUtil.loadImageResource(IronmanHelperPanel.class, lang.getFlagResourcePath());
				if (img != null)
				{
					flagBtn.setIcon(new ImageIcon(img));
				}
				else
				{
					flagBtn.setText(lang.name().substring(0, 2));
				}
			}
			catch (Exception ex)
			{
				flagBtn.setText(lang.name().substring(0, 2));
			}
			flagBtn.addActionListener(e -> {
				if (onLanguageSelected != null)
				{
					onLanguageSelected.accept(lang);
				}
				else
				{
					setLanguage(lang);
				}
			});
			flagButtons.put(lang, flagBtn);
			flagsPanel.add(flagBtn);
		}
		card.add(flagsPanel);

		// Row 4: Quest Helper status badge
		JPanel statusRow = new JPanel(new BorderLayout(4, 0));
		statusRow.setBackground(COLOR_CARD_BG);
		qhStatusLabel.setFont(FontManager.getRunescapeSmallFont());
		qhStatusLabel.setForeground(COLOR_ACCENT);
		statusRow.add(qhStatusLabel, BorderLayout.WEST);
		card.add(statusRow);

		overallProgressBar.setStringPainted(true);
		overallProgressBar.setFont(FontManager.getRunescapeSmallFont());
		overallProgressBar.setForeground(COLOR_COMPLETE);
		overallProgressBar.setBackground(ColorScheme.DARK_GRAY_COLOR);
		overallProgressBar.setPreferredSize(new Dimension(0, 15));
		card.add(overallProgressBar);

		return card;
	}

	private JPanel buildHandoffBanner()
	{
		handoffBanner.setBackground(COLOR_ACTIVE_STEP_BG);
		handoffBanner.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(COLOR_ACCENT),
			new EmptyBorder(5, 6, 5, 6)
		));
		handoffBanner.setVisible(false);

		JPanel textStack = new JPanel(new DynamicGridLayout(0, 1, 0, 2));
		textStack.setBackground(COLOR_ACTIVE_STEP_BG);
		textStack.add(handoffTitleArea);
		textStack.add(handoffMessageArea);
		handoffBanner.add(textStack, BorderLayout.CENTER);

		JPanel btnRow = new JPanel(new GridLayout(1, 3, 4, 0));
		btnRow.setBackground(COLOR_ACTIVE_STEP_BG);

		handoffCopyBtn.addActionListener(e -> {
			if (latestHandoff != null && latestHandoff.getQuestHelperDisplayName() != null)
			{
				try
				{
					Toolkit.getDefaultToolkit().getSystemClipboard()
						.setContents(new StringSelection(latestHandoff.getQuestHelperDisplayName()), null);
					showStatusMessage(t("copied") + latestHandoff.getQuestHelperDisplayName());
				}
				catch (Exception ex)
				{
					showStatusMessage("Copy error.");
				}
			}
		});

		handoffRetryBtn.addActionListener(e -> {
			if (onStartQuestHelper != null)
			{
				onStartQuestHelper.run();
			}
		});

		handoffCancelBtn.addActionListener(e -> {
			if (onCancelHandoff != null)
			{
				onCancelHandoff.run();
			}
		});

		btnRow.add(handoffCopyBtn);
		btnRow.add(handoffRetryBtn);
		btnRow.add(handoffCancelBtn);
		handoffBanner.add(btnRow, BorderLayout.SOUTH);
		return handoffBanner;
	}

	private JPanel buildTabBar()
	{
		JPanel bar = new JPanel(new GridLayout(1, 5, 2, 0));
		bar.setBackground(ColorScheme.DARK_GRAY_COLOR);

		styleTabButton(tabGuideBtn, true);
		styleTabButton(tabPrepBtn, false);
		styleTabButton(tabSyncBtn, false);
		styleTabButton(tabGearBtn, false);
		styleTabButton(tabAboutBtn, false);

		tabGuideBtn.addActionListener(e -> switchView(VIEW_GUIDE));
		tabPrepBtn.addActionListener(e -> switchView(VIEW_PREP));
		tabSyncBtn.addActionListener(e -> switchView(VIEW_SYNC));
		tabGearBtn.addActionListener(e -> switchView(VIEW_GEAR));
		tabAboutBtn.addActionListener(e -> switchView(VIEW_ABOUT));

		bar.add(tabGuideBtn);
		bar.add(tabPrepBtn);
		bar.add(tabSyncBtn);
		bar.add(tabGearBtn);
		bar.add(tabAboutBtn);
		return bar;
	}

	private void switchView(String view)
	{
		this.activeView = view;
		viewCards.show(viewContainer, view);
		styleTabButton(tabGuideBtn, VIEW_GUIDE.equals(view));
		styleTabButton(tabPrepBtn, VIEW_PREP.equals(view));
		styleTabButton(tabSyncBtn, VIEW_SYNC.equals(view));
		styleTabButton(tabGearBtn, VIEW_GEAR.equals(view));
		styleTabButton(tabAboutBtn, VIEW_ABOUT.equals(view));
		if (VIEW_PREP.equals(view))
		{
			renderPreparationView(false);
		}
		else if (VIEW_GEAR.equals(view))
		{
			gearPanel.refreshView();
		}
		if (mainScrollPane != null)
		{
			mainScrollPane.getVerticalScrollBar().setValue(0);
		}
		viewContainer.revalidate();
		viewContainer.repaint();
	}

	private JPanel buildGuideView()
	{
		JPanel panel = new JPanel(new DynamicGridLayout(0, 1, 0, 6));
		panel.setBackground(ColorScheme.DARK_GRAY_COLOR);

		panel.add(buildActiveStepCard());
		panel.add(buildSearchAndFilterPanel());

		chaptersAccordionPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		panel.add(chaptersAccordionPanel);
		return panel;
	}

	private JPanel buildActiveStepCard()
	{
		activeStepCard.setBackground(COLOR_ACTIVE_STEP_BG);
		activeStepCard.setBorder(new CompoundBorder(
			new MatteBorder(1, 3, 1, 1, COLOR_ACCENT),
			new EmptyBorder(6, 6, 6, 6)
		));

		// Top meta row: "Cap. 1 • Passo 18/282" + collapse/expand toggle (side panel ONLY — does not affect in-game HUD!)
		JPanel topRow = new JPanel(new BorderLayout(4, 0));
		topRow.setBackground(COLOR_ACTIVE_STEP_BG);
		topRow.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		activeStepMetaLabel.setFont(FontManager.getRunescapeSmallFont());
		activeStepMetaLabel.setForeground(COLOR_ACCENT);
		activeStepMetaLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		topRow.add(activeStepMetaLabel, BorderLayout.CENTER);

		activeCardToggleLabel.setFont(FontManager.getRunescapeSmallFont());
		activeCardToggleLabel.setForeground(COLOR_ACCENT);
		activeCardToggleLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		topRow.add(activeCardToggleLabel, BorderLayout.EAST);

		MouseAdapter toggleActiveCard = new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (SwingUtilities.isLeftMouseButton(e))
				{
					setActiveCardCollapsed(!activeCardCollapsed);
				}
			}
		};
		topRow.addMouseListener(toggleActiveCard);
		activeStepMetaLabel.addMouseListener(toggleActiveCard);
		activeCardToggleLabel.addMouseListener(toggleActiveCard);
		activeStepCard.add(topRow, BorderLayout.NORTH);

		// Center body stack (BoxLayout respects exact wrapped HTML JLabel heights and collapses hidden sections to 0px)
		activeStepBodyStack.setLayout(new BoxLayout(activeStepBodyStack, BoxLayout.Y_AXIS));
		activeStepBodyStack.setBackground(COLOR_ACTIVE_STEP_BG);
		activeStepBodyStack.setBorder(new EmptyBorder(4, 0, 0, 0));
		activeStepBodyStack.add(activeStepTitleLabel);
		activeStepBodyStack.add(Box.createVerticalStrut(2));
		activeStepBodyStack.add(activeStepLocationLabel);
		activeStepBodyStack.add(Box.createVerticalStrut(2));
		activeStepBodyStack.add(activeStepDescLabel);
		activeStepBodyStack.add(activeStepNotesLabel);

		subObjectivesPanel.setLayout(new BoxLayout(subObjectivesPanel, BoxLayout.Y_AXIS));
		subObjectivesPanel.setBackground(COLOR_ACTIVE_STEP_BG);
		subObjectivesPanel.setAlignmentX(LEFT_ALIGNMENT);

		requirementsPanel.setLayout(new BoxLayout(requirementsPanel, BoxLayout.Y_AXIS));
		requirementsPanel.setBackground(COLOR_ACTIVE_STEP_BG);
		requirementsPanel.setAlignmentX(LEFT_ALIGNMENT);

		itemsPanel.setLayout(new BoxLayout(itemsPanel, BoxLayout.Y_AXIS));
		itemsPanel.setBackground(COLOR_ACTIVE_STEP_BG);
		itemsPanel.setAlignmentX(LEFT_ALIGNMENT);

		activeStepBodyStack.add(subObjectivesPanel);
		activeStepBodyStack.add(requirementsPanel);
		activeStepBodyStack.add(itemsPanel);
		activeStepCard.add(activeStepBodyStack, BorderLayout.CENTER);

		// Bottom action buttons (BoxLayout so hidden startQhButton takes 0px height)
		activeStepActionsStack.setLayout(new BoxLayout(activeStepActionsStack, BoxLayout.Y_AXIS));
		activeStepActionsStack.setBackground(COLOR_ACTIVE_STEP_BG);
		activeStepActionsStack.setBorder(new EmptyBorder(4, 0, 0, 0));

		startQhButton.setFont(FontManager.getRunescapeBoldFont());
		startQhButton.setBackground(new Color(0, 130, 150));
		startQhButton.setForeground(Color.WHITE);
		startQhButton.setFocusPainted(false);
		startQhButton.setMargin(new Insets(3, 4, 3, 4));
		startQhButton.setAlignmentX(LEFT_ALIGNMENT);
		startQhButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		startQhButton.addActionListener(e -> {
			if (onStartQuestHelper != null)
			{
				onStartQuestHelper.run();
			}
		});
		activeStepActionsStack.add(startQhButton);
		activeStepActionsStack.add(Box.createVerticalStrut(3));

		// Clean 4-button Quest-Helper-style nav bar that always fits inside 210px
		JPanel navRow = new JPanel(new GridBagLayout());
		navRow.setBackground(COLOR_ACTIVE_STEP_BG);
		GridBagConstraints c = new GridBagConstraints();
		c.fill = GridBagConstraints.HORIZONTAL;
		c.gridy = 0;

		prevNavBtn.addActionListener(e -> { if (onPrevStep != null) onPrevStep.run(); });
		doneNavBtn.addActionListener(e -> { if (onCompleteStep != null) onCompleteStep.run(); });
		skipNavBtn.addActionListener(e -> { if (onSkipStep != null) onSkipStep.run(); });
		nextNavBtn.addActionListener(e -> { if (onNextStep != null) onNextStep.run(); });

		c.gridx = 0; c.weightx = 0.15; c.insets = new Insets(0, 0, 0, 2);
		navRow.add(prevNavBtn, c);
		c.gridx = 1; c.weightx = 0.45; c.insets = new Insets(0, 0, 0, 2);
		navRow.add(doneNavBtn, c);
		c.gridx = 2; c.weightx = 0.25; c.insets = new Insets(0, 0, 0, 2);
		navRow.add(skipNavBtn, c);
		c.gridx = 3; c.weightx = 0.15; c.insets = new Insets(0, 0, 0, 0);
		navRow.add(nextNavBtn, c);

		navRow.setAlignmentX(LEFT_ALIGNMENT);
		activeStepActionsStack.add(navRow);
		activeStepCard.add(activeStepActionsStack, BorderLayout.SOUTH);

		return activeStepCard;
	}

	/**
	 * Minimizes or expands ONLY the Active Step Card inside the side panel to save space,
	 * without affecting the in-game HUD overlay or any active step state.
	 */
	public void setActiveCardCollapsed(boolean collapsed)
	{
		this.activeCardCollapsed = collapsed;
		activeStepBodyStack.setVisible(!collapsed);
		activeStepActionsStack.setVisible(!collapsed);
		activeCardToggleLabel.setText(collapsed ? "►" : "▼");
		activeStepCard.revalidate();
		activeStepCard.repaint();
		viewContainer.revalidate();
		viewContainer.repaint();
	}

	private JPanel buildSearchAndFilterPanel()
	{
		JPanel box = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		box.setBackground(ColorScheme.DARK_GRAY_COLOR);

		searchField.setIcon(IconTextField.Icon.SEARCH);
		searchField.setPreferredSize(new Dimension(0, 26));
		searchField.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		searchField.setHoverBackgroundColor(ColorScheme.DARK_GRAY_HOVER_COLOR);
		searchField.setToolTipText("Buscar etapa, missão, skill ou local...");
		searchField.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override public void insertUpdate(DocumentEvent e) { renderChaptersAccordion(true); }
			@Override public void removeUpdate(DocumentEvent e) { renderChaptersAccordion(true); }
			@Override public void changedUpdate(DocumentEvent e) { renderChaptersAccordion(true); }
		});
		box.add(searchField);

		JPanel filterRow = new JPanel(new BorderLayout(4, 0));
		filterRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
		filterLabel.setFont(FontManager.getRunescapeSmallFont());
		filterLabel.setForeground(Color.LIGHT_GRAY);
		filterRow.add(filterLabel, BorderLayout.WEST);

		filterCombo.setFont(FontManager.getRunescapeSmallFont());
		filterCombo.setPreferredSize(new Dimension(0, 22));
		filterCombo.addActionListener(e -> renderChaptersAccordion(true));
		filterRow.add(filterCombo, BorderLayout.CENTER);
		box.add(filterRow);

		return box;
	}

	private JPanel buildPrepView()
	{
		prepContentPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		return prepContentPanel;
	}

	private JPanel buildSyncView()
	{
		JPanel panel = new JPanel(new DynamicGridLayout(0, 1, 0, 6));
		panel.setBackground(ColorScheme.DARK_GRAY_COLOR);

		analyzeSyncBtn.setFont(FontManager.getRunescapeBoldFont());
		analyzeSyncBtn.addActionListener(e -> {
			if (onRunSyncAnalysis != null)
			{
				onRunSyncAnalysis.run();
			}
		});
		panel.add(analyzeSyncBtn);

		syncPreviewPanel.setBackground(COLOR_CARD_BG);
		syncPreviewPanel.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(6, 6, 6, 6)
		));
		panel.add(syncPreviewPanel);

		JPanel profileBtns = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		profileBtns.setBackground(ColorScheme.DARK_GRAY_COLOR);

		exportSyncBtn.addActionListener(e -> chooseAndExport());
		importSyncBtn.addActionListener(e -> chooseAndImport());
		resetSyncBtn.addActionListener(e -> confirmAndReset());

		profileBtns.add(exportSyncBtn);
		profileBtns.add(importSyncBtn);
		profileBtns.add(resetSyncBtn);
		panel.add(profileBtns);

		panel.add(syncAttributionArea);

		renderSyncPreview();
		return panel;
	}

	private JPanel buildAboutView()
	{
		JPanel panel = new JPanel(new DynamicGridLayout(0, 1, 0, 6));
		panel.setBackground(ColorScheme.DARK_GRAY_COLOR);

		// 1. Developer / Plugin Info Card
		JPanel heroCard = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		heroCard.setBackground(COLOR_ACTIVE_STEP_BG);
		heroCard.setBorder(new CompoundBorder(
			new MatteBorder(1, 3, 1, 1, COLOR_ACCENT),
			new EmptyBorder(6, 7, 6, 7)
		));

		JPanel nameRow = new JPanel(new BorderLayout(4, 0));
		nameRow.setBackground(COLOR_ACTIVE_STEP_BG);
		JLabel pluginTitle = new JLabel("Ironman Helper");
		pluginTitle.setFont(FontManager.getRunescapeBoldFont());
		pluginTitle.setForeground(COLOR_ACTIVE_TITLE);
		nameRow.add(pluginTitle, BorderLayout.WEST);

		JLabel versionLbl = new JLabel(PLUGIN_VERSION);
		versionLbl.setFont(FontManager.getRunescapeSmallFont());
		versionLbl.setForeground(COLOR_ACCENT);
		nameRow.add(versionLbl, BorderLayout.EAST);
		heroCard.add(nameRow);

		// Prominent CK8 developer credit (ALL CAPS, flush left with title)
		JPanel devRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		devRow.setBackground(COLOR_ACTIVE_STEP_BG);
		aboutDevLabel.setFont(FontManager.getRunescapeSmallFont());
		aboutDevLabel.setForeground(Color.LIGHT_GRAY);
		devRow.add(aboutDevLabel);
		devRow.add(Box.createHorizontalStrut(4));

		JLabel ck8Badge = new JLabel("CK8");
		ck8Badge.setFont(FontManager.getRunescapeBoldFont());
		ck8Badge.setForeground(COLOR_ACCENT);
		devRow.add(ck8Badge);
		heroCard.add(devRow);

		heroCard.add(aboutDescArea);

		aboutStatsLabel.setFont(FontManager.getRunescapeSmallFont());
		aboutStatsLabel.setForeground(COLOR_COMPLETE);
		heroCard.add(aboutStatsLabel);

		panel.add(heroCard);

		// 2. Support & Discord Card
		JPanel supportCard = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
		supportCard.setBackground(COLOR_CARD_BG);
		supportCard.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(7, 7, 7, 7)
		));

		aboutSupportTitleLabel.setFont(FontManager.getRunescapeBoldFont());
		aboutSupportTitleLabel.setForeground(COLOR_ACCENT);
		supportCard.add(aboutSupportTitleLabel);
		supportCard.add(aboutSupportDescArea);

		try
		{
			BufferedImage discImg = ImageUtil.loadImageResource(
				IronmanHelperPanel.class, "/com/mootrius/ironmanhelper/discord_icon.png");
			if (discImg != null)
			{
				aboutDiscordBtn.setIcon(new ImageIcon(discImg));
			}
		}
		catch (Exception ignored)
		{
		}
		aboutDiscordBtn.setFont(FontManager.getRunescapeBoldFont());
		aboutDiscordBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		aboutDiscordBtn.setToolTipText(DISCORD_INVITE_URL);
		aboutDiscordBtn.addActionListener(e -> LinkBrowser.browse(DISCORD_INVITE_URL));
		supportCard.add(aboutDiscordBtn);

		try
		{
			BufferedImage ghImg = ImageUtil.loadImageResource(
				IronmanHelperPanel.class, "/com/mootrius/ironmanhelper/github_icon.png");
			if (ghImg != null)
			{
				aboutGithubBtn.setIcon(new ImageIcon(ghImg));
			}
		}
		catch (Exception ignored)
		{
		}
		aboutGithubBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		aboutGithubBtn.setToolTipText(GITHUB_REPO_URL);
		aboutGithubBtn.addActionListener(e -> LinkBrowser.browse(GITHUB_REPO_URL));
		supportCard.add(aboutGithubBtn);

		try
		{
			BufferedImage cfgImg = ImageUtil.loadImageResource(
				IronmanHelperPanel.class, "/com/mootrius/ironmanhelper/config_icon.png");
			if (cfgImg != null)
			{
				aboutConfigBtn.setIcon(new ImageIcon(cfgImg));
			}
		}
		catch (Exception ignored)
		{
		}
		aboutConfigBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		aboutConfigBtn.addActionListener(e -> {
			if (onOpenSettings != null)
			{
				onOpenSettings.run();
			}
		});
		supportCard.add(aboutConfigBtn);

		panel.add(supportCard);

		// 3. Privacy & Attribution Note
		panel.add(aboutLicenseArea);
		return panel;
	}

	private void configureHeaderIconButton(JButton btn, String resourcePath, String fallbackText, Color hoverBg)
	{
		btn.setPreferredSize(new Dimension(22, 22));
		btn.setMinimumSize(new Dimension(22, 22));
		btn.setMaximumSize(new Dimension(22, 22));
		btn.setBackground(COLOR_ICON_BTN_BG);
		btn.setForeground(Color.WHITE);
		btn.setFocusPainted(false);
		btn.setContentAreaFilled(true);
		btn.setOpaque(true);
		btn.setMargin(new Insets(0, 0, 0, 0));
		btn.setBorder(BorderFactory.createLineBorder(COLOR_ICON_BTN_BORDER, 1));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		try
		{
			BufferedImage img = ImageUtil.loadImageResource(IronmanHelperPanel.class, resourcePath);
			if (img != null)
			{
				btn.setIcon(new ImageIcon(img));
			}
			else
			{
				btn.setText(fallbackText);
			}
		}
		catch (Exception ex)
		{
			btn.setText(fallbackText);
		}
		btn.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseEntered(MouseEvent e)
			{
				btn.setBackground(hoverBg);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				btn.setBackground(COLOR_ICON_BTN_BG);
			}
		});
	}

	private void refreshAllViews()
	{
		AccountProgress progress = progressManager.getActiveProgress();
		GuideStep current = stepManager.getCurrentStep(progress);

		// Auto-expand current chapter ONLY when moving into a new chapter
		if (current != null && !current.getChapterId().equals(lastAutoExpandedChapterId))
		{
			expandedChapterIds.add(current.getChapterId());
			lastAutoExpandedChapterId = current.getChapterId();
		}

		// 1. Update Header & Handoff Banner only when header state actually changed
		double overallPct = stepManager.getOverallCompletionPercent(progress);
		int doneCount = stepManager.getCompletedCount(progress);
		int totalSteps = guideManager.getAllSteps().size();

		String qhKey = !compatibilityService.isQuestHelperInstalled() ? "qh.absent"
			: (!compatibilityService.isQuestHelperEnabled() ? "qh.off"
			: (compatibilityService.isConfirmedInboundPluginMessageSupport() ? "qh.auto" : "qh.assisted"));
		String handoffKey = latestHandoff != null && latestHandoff.isActive()
			? latestHandoff.getQuestHelperDisplayName() + "|" + latestHandoff.getStatusMessage()
			: "inactive";
		String headerFp = currentLanguage.name() + "|" + profileManager.getActiveCharacterName() + "|" + qhKey + "|" + doneCount + "|" + handoffKey;

		if (!headerFp.equals(lastHeaderFingerprint))
		{
			lastHeaderFingerprint = headerFp;
			accountLabel.setText(truncate(profileManager.getActiveCharacterName(), 16));
			qhStatusLabel.setText(t(qhKey));
			if ("qh.absent".equals(qhKey))
			{
				qhStatusLabel.setForeground(COLOR_UNMET);
			}
			else if ("qh.off".equals(qhKey))
			{
				qhStatusLabel.setForeground(COLOR_BANK);
			}
			else if ("qh.auto".equals(qhKey))
			{
				qhStatusLabel.setForeground(COLOR_COMPLETE);
			}
			else
			{
				qhStatusLabel.setForeground(COLOR_ACCENT);
			}

			overallProgressBar.setValue((int) Math.round(overallPct));
			overallProgressBar.setString(String.format("%d/%d (%.1f%%)", doneCount, totalSteps, overallPct));

			boolean showHandoff = latestHandoff != null && latestHandoff.isActive();
			if (showHandoff)
			{
				handoffTitleArea.setText("Quest Helper: " + latestHandoff.getQuestHelperDisplayName());
				handoffMessageArea.setText(latestHandoff.getStatusMessage() != null
					? latestHandoff.getStatusMessage()
					: t("handoff.default"));
			}
			if (handoffBanner.isVisible() != showHandoff)
			{
				handoffBanner.setVisible(showHandoff);
				if (handoffBanner.getParent() != null)
				{
					handoffBanner.getParent().revalidate();
					handoffBanner.getParent().repaint();
				}
				revalidate();
				repaint();
			}
		}

		// 2. Update Active Step Card only when step/requirements/distance/compact changed
		renderActiveStepCard(progress, current, totalSteps);

		// 3. Update Chapters Accordion ONLY when progress, active step, expansion, or filters changed!
		//    Never tears down Swing checkboxes while the user is scrolling!
		renderChaptersAccordion(false);

		// 4. Only update Prep / Gear tab when visible
		if (VIEW_PREP.equals(activeView))
		{
			renderPreparationView(false);
		}
		else if (VIEW_GEAR.equals(activeView))
		{
			gearPanel.refreshView();
		}
	}

	private void renderActiveStepCard(AccountProgress progress, GuideStep current, int totalSteps)
	{
		if (current == null)
		{
			return;
		}
		int roundedDist = latestDistanceTiles >= 0 ? (latestDistanceTiles / 3) * 3 : -1;
		String reqFp = latestRequirements != null ? latestRequirements.toString() : "null";
		Object subDoneObj = progress.getCompletedSubObjectivesSafe().get(current.getId());
		String stepFp = currentLanguage.name() + "|" + current.getId() + "|" + compactModeLocal + "|" + roundedDist + "|" + reqFp + "|" + subDoneObj;

		if (stepFp.equals(lastActiveStepFingerprint))
		{
			return;
		}
		boolean onlyDistanceChanged = lastActiveStepFingerprint.startsWith(currentLanguage.name() + "|" + current.getId() + "|" + compactModeLocal + "|")
			&& lastActiveStepFingerprint.endsWith("|" + reqFp + "|" + subDoneObj);
		lastActiveStepFingerprint = stepFp;

		// Fast path: update location text in-place without re-laying out the whole card or disrupting scroll
		if (onlyDistanceChanged)
		{
			updateActiveStepLocationText(current);
			return;
		}

		activeStepMetaLabel.setText(t("cap") + " " + current.getChapterNumber() + " • " + t("step") + " " + current.getOrderIndex() + "/" + totalSteps);

		String localizedTitle = current.getLocalizedTitle(currentLanguage);
		activeStepTitleLabel.setText(wrapHtml(localizedTitle, 144));
		updateActiveStepLocationText(current);

		String desc = current.getLocalizedDescription(currentLanguage);
		if (desc == null)
		{
			desc = "";
		}
		boolean showDesc = !compactModeLocal && !desc.isEmpty() && !desc.equalsIgnoreCase(localizedTitle);
		activeStepDescLabel.setText(showDesc ? wrapHtml(desc, 144) : "");
		activeStepDescLabel.setVisible(showDesc);

		boolean hasNotes = !compactModeLocal && current.getNotes() != null && !current.getNotes().trim().isEmpty();
		activeStepNotesLabel.setVisible(hasNotes);
		if (hasNotes)
		{
			activeStepNotesLabel.setText(wrapHtml(t("tip") + " " + current.getNotes(), 144));
		}

		// Sub-objectives checklist (auto-verifiable sub-objectives are locked until earned in-game!)
		subObjectivesPanel.removeAll();
		List<SubObjective> subs = current.getSubObjectivesOrEmpty();
		subObjectivesPanel.setVisible(!subs.isEmpty());
		if (!subs.isEmpty())
		{
			subObjectivesPanel.add(Box.createVerticalStrut(4));
			subObjectivesPanel.add(createSectionLabel(t("objectives"), COLOR_ACCENT));
			for (SubObjective sub : subs)
			{
				boolean checked = stepManager.isSubObjectiveCompleted(progress, current.getId(), sub.getId());
				boolean lockedSub = sub.isAutoVerifiable();
				JPanel subRow = buildChecklistRow(
					checked,
					sub.getDescription(),
					checked ? COLOR_COMPLETE : COLOR_UNMET,
					checked,
					!lockedSub,
					lockedSub ? t("lock.tip") : null,
					COLOR_ACTIVE_STEP_BG,
					isChecked -> {
						if (!lockedSub && onToggleSubObjective != null)
						{
							onToggleSubObjective.accept(sub.getId(), isChecked);
						}
					},
					null
				);
				subRow.setAlignmentX(LEFT_ALIGNMENT);
				subObjectivesPanel.add(subRow);
			}
		}

		// Requirements & Items
		requirementsPanel.removeAll();
		itemsPanel.removeAll();
		if (latestRequirements != null)
		{
			boolean hasReqs = !latestRequirements.getSkills().isEmpty() || !latestRequirements.getQuests().isEmpty();
			requirementsPanel.setVisible(hasReqs);
			if (hasReqs)
			{
				requirementsPanel.add(Box.createVerticalStrut(4));
				requirementsPanel.add(createSectionLabel(t("requirements"), COLOR_ACCENT));
				for (RequirementCheckResult.SkillCheck sk : latestRequirements.getSkills().values())
				{
					String txt = String.format("%s %d %s (%s %d)",
						sk.isMet() ? "✓" : "✗", sk.getRequiredLevel(), sk.getSkillName(), t("you"), sk.getCurrentLevel());
					requirementsPanel.add(createHtmlLine(txt, sk.isMet() ? COLOR_COMPLETE : COLOR_UNMET, 144));
				}
				for (Map.Entry<String, Boolean> q : latestRequirements.getQuests().entrySet())
				{
					boolean met = Boolean.TRUE.equals(q.getValue());
					requirementsPanel.add(createHtmlLine((met ? "✓ " : "✗ ") + q.getKey(),
						met ? COLOR_COMPLETE : COLOR_UNMET, 144));
				}
			}

			boolean hasItems = !latestRequirements.getItems().isEmpty() && !compactModeLocal;
			itemsPanel.setVisible(hasItems);
			if (hasItems)
			{
				itemsPanel.add(Box.createVerticalStrut(4));
				itemsPanel.add(createSectionLabel(t("items"), COLOR_ACCENT));
				for (RequirementCheckResult.ItemCheck ic : latestRequirements.getItems())
				{
					String tag;
					Color color;
					if (ic.isMetOnPlayer())
					{
						tag = "✓ ";
						color = COLOR_COMPLETE;
					}
					else if (ic.isMetIncludingBank())
					{
						tag = "✓ [" + t("bank") + "] ";
						color = COLOR_COMPLETE;
					}
					else
					{
						tag = "✗ ";
						color = COLOR_UNMET;
					}
					String keep = ic.isPreserveForLater() ? " (" + t("keep") + ")" : "";
					itemsPanel.add(createHtmlLine(tag + ic.getRequiredQuantity() + "x " + ic.getItemName() + keep, color, 144));
				}
			}
		}
		else
		{
			requirementsPanel.setVisible(false);
			itemsPanel.setVisible(false);
		}

		// Quest Helper launch button
		boolean showQh = current.isQuestOrDiaryHelperStep() && current.getQuestHelperName() != null;
		startQhButton.setVisible(showQh);
		if (showQh)
		{
			QuestIntegrationMode mode = compatibilityService.determineModeForStep(current);
			startQhButton.setText("▶ Quest Helper: " + truncate(current.getQuestHelperName(), 18));
			startQhButton.setToolTipText(current.getQuestHelperName() + " (" + mode.getDisplayLabel() + ")");
		}

		// Lock "✓ Complete" button on active card if step is auto-verifiable and not yet completed
		boolean currentLocked = isStepCheckboxLocked(current, progress);
		doneNavBtn.setEnabled(!currentLocked);
		doneNavBtn.setToolTipText(currentLocked ? t("lock.tip") : t("btn.complete.tip"));

		activeStepCard.revalidate();
		activeStepCard.repaint();
	}

	private boolean isStepCheckboxLocked(GuideStep step, AccountProgress progress)
	{
		if (step == null || step.getCompletionCondition() == null)
		{
			return false;
		}
		// Already completed steps stay checked (auto-verifiable ones also cannot be unchecked manually)
		String type = step.getCompletionCondition().getType();
		if (type == null || "MANUAL".equals(type))
		{
			return false;
		}
		if ("SUB_OBJECTIVES".equals(type))
		{
			if (step.getSubObjectivesOrEmpty().isEmpty())
			{
				return false;
			}
			for (SubObjective sub : step.getSubObjectivesOrEmpty())
			{
				if (!sub.isAutoVerifiable())
				{
					return false;
				}
			}
			return true;
		}
		return true;
	}

	private void updateActiveStepLocationText(GuideStep current)
	{
		StringBuilder loc = new StringBuilder();
		if (current.getLocation() != null && !current.getLocation().isEmpty())
		{
			loc.append(t("location")).append(" ").append(current.getLocation());
		}
		if (latestDistanceTiles >= 0)
		{
			loc.append(LanguageService.formatDistanceSuffix(currentLanguage, latestDistanceTiles, current.getCoordinates()));
		}
		if (loc.length() > 0)
		{
			activeStepLocationLabel.setText(wrapHtml(loc.toString(), 144));
			activeStepLocationLabel.setVisible(true);
		}
		else
		{
			activeStepLocationLabel.setVisible(false);
		}
	}

	/**
	 * Renders all 15 chapters as Quest-Helper-style collapsible sections.
	 * Uses a state fingerprint so scrolling is 100% smooth with zero flicker or rebuilds
	 * unless progress, active step, expanded chapters, language, or search/filter actually changed.
	 */
	private void renderChaptersAccordion(boolean force)
	{
		AccountProgress progress = progressManager.getActiveProgress();
		GuideStep activeStep = stepManager.getCurrentStep(progress);
		String query = searchField.getText() != null ? searchField.getText().trim().toLowerCase() : "";
		int filterIdx = filterCombo.getSelectedIndex();

		String accordionFp = currentLanguage.name()
			+ "|" + (activeStep != null ? activeStep.getId() : "none")
			+ "|" + progress.getCompletedStepIdsSafe().hashCode()
			+ "|" + progress.getCompletedStepIdsSafe().size()
			+ "|" + progress.getSkippedStepIdsSafe().hashCode()
			+ "|" + expandedChapterIds.hashCode()
			+ "|" + expandedChapterIds.size()
			+ "|" + query
			+ "|" + filterIdx;

		if (!force && accordionFp.equals(lastAccordionFingerprint))
		{
			return;
		}
		lastAccordionFingerprint = accordionFp;

		// Preserve current scroll position so expanding/checking a step never jumps the scrollbar!
		final int savedScrollY = mainScrollPane != null ? mainScrollPane.getVerticalScrollBar().getValue() : 0;

		chaptersAccordionPanel.removeAll();
		stepRowComponents.clear();
		boolean searching = !query.isEmpty();

		int totalMatched = 0;

		for (GuideChapter chapter : guideManager.getChapters())
		{
			List<GuideStep> chSteps = guideManager.getStepsForChapter(chapter.getId());
			int chCompleted = 0;
			for (GuideStep s : chSteps)
			{
				if (progress.getCompletedStepIdsSafe().contains(s.getId()))
				{
					chCompleted++;
				}
			}

			// Filter steps for this chapter (0=All, 1=Pending, 2=Completed)
			java.util.List<GuideStep> visibleSteps = new java.util.ArrayList<>();
			for (GuideStep s : chSteps)
			{
				StepStatus st = stepManager.getStepStatus(progress, s);
				if (filterIdx == 1 && st == StepStatus.COMPLETED)
				{
					continue;
				}
				if (filterIdx == 2 && st != StepStatus.COMPLETED)
				{
					continue;
				}
				if (searching && !matchesSearch(s, query))
				{
					continue;
				}
				visibleSteps.add(s);
			}

			if (searching && visibleSteps.isEmpty())
			{
				continue;
			}
			totalMatched += visibleSteps.size();

			boolean isCurrentChapter = activeStep != null && chapter.getId().equals(activeStep.getChapterId());
			boolean isExpanded = searching || expandedChapterIds.contains(chapter.getId());
			boolean chAllDone = !chSteps.isEmpty() && chCompleted == chSteps.size();

			JPanel chapterBox = new JPanel(new BorderLayout());
			chapterBox.setBackground(COLOR_CARD_BG);
			chapterBox.setBorder(BorderFactory.createLineBorder(
				isCurrentChapter ? COLOR_ACCENT : ColorScheme.MEDIUM_GRAY_COLOR));

			// Chapter Accordion Header
			JPanel header = new JPanel(new BorderLayout(4, 0));
			header.setBackground(COLOR_CHAPTER_HEADER_BG);
			header.setBorder(new EmptyBorder(5, 6, 5, 6));
			header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

			String arrow = isExpanded ? "▼ " : "► ";
			String chDisplayTitle = chapter.getLocalizedTitle(currentLanguage);
			JLabel chTitleLbl = new JLabel(arrow + chapter.getNumber() + ". " + truncate(chDisplayTitle, 20));
			chTitleLbl.setFont(uiBoldFont());
			chTitleLbl.setForeground(chAllDone ? COLOR_COMPLETE : (isCurrentChapter ? COLOR_ACTIVE_TITLE : Color.WHITE));
			chTitleLbl.setToolTipText(t("cap") + " " + chapter.getNumber() + ": " + chDisplayTitle);

			JLabel chCountLbl = new JLabel(chCompleted + "/" + chSteps.size());
			chCountLbl.setFont(FontManager.getRunescapeSmallFont());
			chCountLbl.setForeground(chAllDone ? COLOR_COMPLETE : Color.LIGHT_GRAY);

			header.add(chTitleLbl, BorderLayout.CENTER);
			header.add(chCountLbl, BorderLayout.EAST);

			MouseAdapter toggleChapterClick = new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					if (!SwingUtilities.isLeftMouseButton(e))
					{
						return;
					}
					if (expandedChapterIds.contains(chapter.getId()) && isCurrentChapter)
					{
						expandedChapterIds.remove(chapter.getId());
						renderChaptersAccordion(true);
					}
					else
					{
						expandedChapterIds.add(chapter.getId());
						lastAutoExpandedChapterId = chapter.getId();
						// Sync BOTH the side-panel Active Step Card AND the in-game HUD to this chapter!
						GuideStep targetStep = findFirstPendingOrFirstStep(chSteps, progress);
						if (targetStep != null && onSelectChapterStep != null)
						{
							onSelectChapterStep.accept(targetStep.getId());
						}
						else
						{
							renderChaptersAccordion(true);
						}
					}
				}
			};
			// Attach to header AND both child labels (setToolTipText on JLabel otherwise swallows mouse events!)
			header.addMouseListener(toggleChapterClick);
			chTitleLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			chTitleLbl.addMouseListener(toggleChapterClick);
			chCountLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			chCountLbl.addMouseListener(toggleChapterClick);
			chapterBox.add(header, BorderLayout.NORTH);

			// Expanded Step Checklist Rows (Quest Helper style with clickable checkboxes!)
			if (isExpanded)
			{
				JPanel stepsBody = new JPanel(new DynamicGridLayout(0, 1, 0, 1));
				stepsBody.setBackground(ColorScheme.DARK_GRAY_COLOR);
				stepsBody.setBorder(new EmptyBorder(3, 3, 3, 3));

				if (visibleSteps.isEmpty())
				{
					stepsBody.add(createWrapTextAreaWithText(t("no_steps_filter"), Color.GRAY));
				}
				else
				{
					String lastSub = null;
					for (GuideStep step : visibleSteps)
					{
						if (step.getSubsectionTitle() != null && !step.getSubsectionTitle().equals(lastSub))
						{
							lastSub = step.getSubsectionTitle();
							JLabel subLbl = new JLabel(truncate(lastSub, 28));
							subLbl.setFont(FontManager.getRunescapeSmallFont());
							subLbl.setForeground(COLOR_ACCENT);
							subLbl.setBorder(new EmptyBorder(3, 3, 1, 2));
							stepsBody.add(subLbl);
						}

						StepStatus st = stepManager.getStepStatus(progress, step);
						boolean isDone = st == StepStatus.COMPLETED;
						boolean isActive = activeStep != null && step.getId().equals(activeStep.getId());
						boolean isSkipped = st == StepStatus.SKIPPED;

						Color rowBg = isActive ? COLOR_ACTIVE_STEP_BG : COLOR_CARD_BG;
						Color textColor = isDone
							? COLOR_COMPLETE
							: (isActive ? COLOR_ACTIVE_TITLE : (isSkipped ? Color.GRAY : Color.WHITE));

						String qhTag = step.isQuestOrDiaryHelperStep() && step.getQuestHelperName() != null ? " [QH]" : "";
						String labelText = step.getOrderIndex() + ". " + step.getLocalizedTitle(currentLanguage) + qhTag;
						boolean lockedStep = isStepCheckboxLocked(step, progress);

						JPanel row = buildChecklistRow(
							isDone,
							labelText,
							textColor,
							isDone,
							!lockedStep,
							lockedStep ? t("lock.tip") : null,
							rowBg,
							checked -> {
								if (!lockedStep && onToggleStepCompleted != null)
								{
									onToggleStepCompleted.accept(step.getId(), checked);
								}
							},
							() -> {
								if (onJumpToStep != null)
								{
									onJumpToStep.accept(step.getId());
								}
							}
						);
						if (isActive)
						{
							row.setBorder(new CompoundBorder(
								new MatteBorder(0, 2, 0, 0, COLOR_ACCENT),
								new EmptyBorder(3, 4, 3, 4)
							));
						}
						else if (step.getId().equals(inspectedStepId))
						{
							row.setBorder(new CompoundBorder(
								BorderFactory.createLineBorder(COLOR_ACTIVE_TITLE, 1),
								new EmptyBorder(2, 3, 2, 3)
							));
						}
						stepRowComponents.put(step.getId(), row);
						stepsBody.add(row);
					}
				}
				chapterBox.add(stepsBody, BorderLayout.CENTER);
			}

			chaptersAccordionPanel.add(chapterBox);
		}

		if (totalMatched == 0)
		{
			chaptersAccordionPanel.add(createWrapTextAreaWithText(t("no_steps_found"), Color.GRAY));
		}

		chaptersAccordionPanel.revalidate();
		chaptersAccordionPanel.repaint();
		viewContainer.revalidate();
		if (mainScrollPane != null)
		{
			mainScrollPane.revalidate();
			SwingUtilities.invokeLater(() -> {
				int max = mainScrollPane.getVerticalScrollBar().getMaximum();
				mainScrollPane.getVerticalScrollBar().setValue(Math.max(0, Math.min(savedScrollY, max)));
			});
		}
	}

	/**
	 * Builds a single Quest-Helper-style checklist row with a crisp checkbox on the left
	 * and wrapping text on the right (green strikethrough when completed).
	 */
	private JPanel buildChecklistRow(
		boolean checked,
		String text,
		Color textColor,
		boolean strikethrough,
		boolean checkboxEnabled,
		String checkboxTooltip,
		Color background,
		Consumer<Boolean> onCheckboxToggle,
		Runnable onRowClick)
	{
		JPanel row = new JPanel(new BorderLayout(5, 0));
		row.setBackground(background);
		row.setBorder(new EmptyBorder(3, 4, 3, 4));

		JCheckBox cb = new JCheckBox();
		cb.setSelected(checked);
		cb.setEnabled(checkboxEnabled);
		if (checkboxTooltip != null)
		{
			cb.setToolTipText(checkboxTooltip);
		}
		cb.setBackground(background);
		cb.setFocusPainted(false);
		cb.setBorder(new EmptyBorder(1, 0, 0, 0));
		cb.setVerticalAlignment(JCheckBox.TOP);
		cb.addActionListener(e -> {
			if (!checkboxEnabled)
			{
				cb.setSelected(checked);
				showStatusMessage(t("lock.blocked"));
				return;
			}
			if (onCheckboxToggle != null)
			{
				onCheckboxToggle.accept(cb.isSelected());
			}
		});
		row.add(cb, BorderLayout.WEST);

		// Use HTML JLabel with width=124px so checkbox + scrollbar + padding NEVER clip a single character in 225px!
		String html = strikethrough
			? "<html><body style='width:124px'><s>" + escapeHtml(text) + "</s></body></html>"
			: "<html><body style='width:124px'>" + escapeHtml(text) + "</body></html>";

		JLabel textLbl = new JLabel(html);
		textLbl.setFont(uiSmallFont());
		textLbl.setForeground(textColor);
		if (onRowClick != null)
		{
			MouseAdapter rowClickAdapter = new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					if (SwingUtilities.isLeftMouseButton(e))
					{
						onRowClick.run();
					}
				}
			};
			row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			row.addMouseListener(rowClickAdapter);
			textLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			textLbl.addMouseListener(rowClickAdapter);
		}
		row.add(textLbl, BorderLayout.CENTER);

		return row;
	}

	private void renderPreparationView(boolean force)
	{
		String prepFp = currentLanguage.name() + "|" + (latestPreparation != null ? latestPreparation.toString() : "null");
		if (!force && prepFp.equals(lastPrepFingerprint))
		{
			return;
		}
		lastPrepFingerprint = prepFp;

		prepContentPanel.removeAll();
		if (latestPreparation == null)
		{
			prepContentPanel.add(createWrapTextAreaWithText(t("prep.loading"), Color.GRAY));
			return;
		}

		prepContentPanel.add(createInfoCard(String.format(t("prep.next_steps"), latestPreparation.getStepsLookedAhead()), card -> {
			if (latestPreparation.getNextQuestTitle() != null)
			{
				Color qColor = latestPreparation.isNextQuestCompleted() ? COLOR_COMPLETE : COLOR_ACTIVE_TITLE;
				String qPrefix = latestPreparation.isNextQuestCompleted() ? "✓ " : t("prep.next_qh");
				card.add(createWrapTextAreaWithText(qPrefix + latestPreparation.getNextQuestTitle(), qColor));
				if (latestPreparation.getNextQuestPrerequisiteStatuses().isEmpty())
				{
					card.add(createWrapTextAreaWithText(t("prep.no_extra_prereqs"), COLOR_COMPLETE));
				}
				else
				{
					for (PreparationSummary.PrerequisiteStatus pre : latestPreparation.getNextQuestPrerequisiteStatuses())
					{
						String mark = pre.isMet() ? "✓ " : "✗ ";
						Color preColor = pre.isMet() ? COLOR_COMPLETE : COLOR_UNMET;
						String localizedLabel = pre.getLabel()
							.replace("(you: ", "(" + t("you") + " ")
							.replace("[Bank]", "[" + t("bank") + "]");
						card.add(createWrapTextAreaWithText(mark + localizedLabel, preColor));
					}
				}
			}
			else
			{
				card.add(createWrapTextAreaWithText(t("prep.no_quests"), Color.LIGHT_GRAY));
			}
		}));

		prepContentPanel.add(createInfoCard(t("prep.items_needed"), card -> {
			if (latestPreparation.getRequiredItems().isEmpty())
			{
				card.add(createWrapTextAreaWithText(t("prep.no_items"), COLOR_COMPLETE));
			}
			else
			{
				for (PreparationSummary.ConsolidatedItem item : latestPreparation.getRequiredItems())
				{
					if (item.isSatisfied())
					{
						String where = item.isSatisfiedFromBank() ? " [" + t("bank") + "]" : "";
						card.add(createWrapTextAreaWithText("✓ " + item.getTotalQuantity() + "x " + item.getName() + where, COLOR_COMPLETE));
					}
					else
					{
						String note = item.isBankFresh() ? "" : " " + t("bank_not_scanned");
						card.add(createWrapTextAreaWithText("✗ " + item.getMissingQuantity() + "x " + item.getName() + note, COLOR_UNMET));
					}
				}
			}
		}));

		if (!latestPreparation.getPreserveItems().isEmpty())
		{
			prepContentPanel.add(createInfoCard(t("prep.preserve"), card -> {
				for (PreparationSummary.ConsolidatedItem item : latestPreparation.getPreserveItems())
				{
					boolean hasIt = item.getAvailableQuantity() > 0;
					String prefix = hasIt ? (item.getOnPlayerQuantity() > 0 ? "✓ " : "✓ [" + t("bank") + "] ") : "✗ ";
					card.add(createWrapTextAreaWithText(prefix + item.getName(), hasIt ? COLOR_COMPLETE : COLOR_UNMET));
				}
			}));
		}

		if (!latestPreparation.getUpcomingSkillStatuses().isEmpty())
		{
			prepContentPanel.add(createInfoCard(t("prep.skills"), card -> {
				for (PreparationSummary.SkillGoalStatus sk : latestPreparation.getUpcomingSkillStatuses())
				{
					String curInfo = sk.getCurrentLevel() > 0 ? " (" + t("you") + " " + sk.getCurrentLevel() + ")" : "";
					if (sk.isMet())
					{
						card.add(createWrapTextAreaWithText("✓ " + sk.getTargetLevel() + " " + sk.getSkillName() + curInfo, COLOR_COMPLETE));
					}
					else
					{
						card.add(createWrapTextAreaWithText("✗ " + sk.getTargetLevel() + " " + sk.getSkillName() + curInfo, COLOR_UNMET));
					}
				}
			}));
		}

		if (!latestPreparation.getUpcomingQuestStatuses().isEmpty())
		{
			prepContentPanel.add(createInfoCard(t("prep.quests"), card -> {
				for (PreparationSummary.QuestGoalStatus q : latestPreparation.getUpcomingQuestStatuses())
				{
					if (q.isCompleted())
					{
						card.add(createWrapTextAreaWithText("✓ " + q.getName(), COLOR_COMPLETE));
					}
					else
					{
						card.add(createWrapTextAreaWithText("✗ " + q.getName(), COLOR_UNMET));
					}
				}
			}));
		}

		prepContentPanel.revalidate();
		prepContentPanel.repaint();
	}

	private void renderSyncPreview()
	{
		syncPreviewPanel.removeAll();
		if (latestSyncRecommendation == null)
		{
			syncPreviewPanel.add(createWrapTextAreaWithText(
				String.format(t("sync.hint"), profileManager.getActiveCharacterName()),
				Color.LIGHT_GRAY));
		}
		else
		{
			SyncRecommendation rec = latestSyncRecommendation;
			syncPreviewPanel.add(createWrapTextAreaWithText(t("sync.account") + rec.getAccountName(), COLOR_ACCENT));
			syncPreviewPanel.add(createWrapTextAreaWithText(t("sync.verified") + rec.getVerifiedCompletedStepIds().size(), COLOR_COMPLETE));
			syncPreviewPanel.add(createWrapTextAreaWithText(t("sync.manual") + rec.getPotentiallyCompletedStepIds().size(), COLOR_BANK));
			syncPreviewPanel.add(createWrapTextAreaWithText(t("sync.recommended") + rec.getRecommendedStartStepTitle(), COLOR_ACTIVE_TITLE));

			JCheckBox skipEarlier = new JCheckBox(t("sync.skip_earlier"), false);
			skipEarlier.setBackground(COLOR_CARD_BG);
			skipEarlier.setForeground(Color.LIGHT_GRAY);
			skipEarlier.setFont(FontManager.getRunescapeSmallFont());
			skipEarlier.setFocusPainted(false);
			syncPreviewPanel.add(skipEarlier);

			JButton applyBtn = createCompactButton(t("btn.apply_sync"), new Color(40, 125, 65));
			applyBtn.setFont(FontManager.getRunescapeBoldFont());
			applyBtn.addActionListener(e -> {
				if (onApplySync != null)
				{
					onApplySync.accept(rec, skipEarlier.isSelected());
					switchView(VIEW_GUIDE);
				}
			});
			syncPreviewPanel.add(applyBtn);
		}
		syncPreviewPanel.revalidate();
		syncPreviewPanel.repaint();
	}

	private JPanel createInfoCard(String title, Consumer<JPanel> bodyPopulator)
	{
		JPanel card = new JPanel(new DynamicGridLayout(0, 1, 0, 3));
		card.setBackground(COLOR_CARD_BG);
		card.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(5, 6, 5, 6)
		));
		card.add(createSectionLabel(title, COLOR_ACCENT));
		bodyPopulator.accept(card);
		return card;
	}

	private void chooseAndExport()
	{
		String safeKey = AccountProfileManager.sanitizeKey(profileManager.getActiveProfileKey());
		List<Filepath> selected = new Filepath.Chooser()
			.setIsSave()
			.setAcceptsFiles()
			.setDialogTitle("Export Ironman Helper Progress")
			.addExtensionFilter("JSON files (*.json)", "json")
			.setDefaultExtension("json")
			.setFileName("mootrius-progress-" + safeKey + ".json")
			.showDialog(this);
		if (selected != null && !selected.isEmpty() && onExportProgress != null)
		{
			onExportProgress.accept(selected.get(0));
		}
	}

	private void chooseAndImport()
	{
		List<Filepath> selected = new Filepath.Chooser()
			.setIsOpen()
			.setAcceptsFiles()
			.setDialogTitle("Import Ironman Helper Progress")
			.addExtensionFilter("JSON files (*.json)", "json")
			.showDialog(this);
		if (selected != null && !selected.isEmpty() && onImportProgress != null)
		{
			onImportProgress.accept(selected.get(0));
		}
	}

	private void confirmAndReset()
	{
		int choice = JOptionPane.showConfirmDialog(
			this,
			"Resetar TODO o progresso salvo de '" + profileManager.getActiveCharacterName() + "'?\n"
				+ "Os perfis de outras contas (ex: CK8 / Iron GyomeiH) não serão afetados.",
			"Confirmar Reset",
			JOptionPane.YES_NO_OPTION,
			JOptionPane.WARNING_MESSAGE
		);
		if (choice == JOptionPane.YES_OPTION && onResetProgress != null)
		{
			onResetProgress.run();
		}
	}

	private boolean matchesSearch(GuideStep s, String q)
	{
		return contains(s.getTitle(), q)
			|| contains(s.getDescription(), q)
			|| contains(s.getChapterTitle(), q)
			|| contains(s.getSubsectionTitle(), q)
			|| contains(s.getLocation(), q)
			|| contains(s.getQuestHelperName(), q);
	}

	private GuideStep findFirstPendingOrFirstStep(List<GuideStep> chSteps, AccountProgress progress)
	{
		if (chSteps == null || chSteps.isEmpty())
		{
			return null;
		}
		for (GuideStep s : chSteps)
		{
			StepStatus st = stepManager.getStepStatus(progress, s);
			if (st != StepStatus.COMPLETED)
			{
				return s;
			}
		}
		return chSteps.get(0);
	}

	private boolean contains(String haystack, String needle)
	{
		return haystack != null && haystack.toLowerCase().contains(needle);
	}

	private void styleTabButton(JButton btn, boolean active)
	{
		btn.setFont(uiSmallFont());
		btn.setBackground(active ? COLOR_TAB_ACTIVE : COLOR_TAB_INACTIVE);
		btn.setForeground(active ? Color.WHITE : Color.LIGHT_GRAY);
		btn.setFocusPainted(false);
		btn.setMargin(new Insets(3, 0, 3, 0));
		btn.setBorder(new CompoundBorder(
			BorderFactory.createLineBorder(active ? COLOR_ACCENT : ColorScheme.MEDIUM_GRAY_COLOR, 1),
			new EmptyBorder(3, 1, 3, 1)
		));
	}

	private JButton createCompactButton(String text, Color bg)
	{
		JButton btn = new JButton(text);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setBackground(bg);
		btn.setForeground(Color.WHITE);
		btn.setFocusPainted(false);
		btn.setMargin(new Insets(3, 4, 3, 4));
		return btn;
	}

	private JLabel createSectionLabel(String text, Color color)
	{
		JLabel lbl = new JLabel(text);
		lbl.setFont(uiBoldFont());
		lbl.setForeground(color);
		lbl.setAlignmentX(LEFT_ALIGNMENT);
		return lbl;
	}

	private static JLabel createHtmlLabel(boolean bold, Color fg)
	{
		JLabel lbl = new JLabel();
		lbl.setFont(bold ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont());
		lbl.setForeground(fg);
		lbl.setAlignmentX(LEFT_ALIGNMENT);
		return lbl;
	}

	private JLabel createHtmlLine(String text, Color fg, int widthPx)
	{
		JLabel lbl = createHtmlLabel(false, fg);
		lbl.setFont(uiSmallFont());
		lbl.setText(wrapHtml(text, widthPx));
		return lbl;
	}

	private static String wrapHtml(String text, int widthPx)
	{
		return "<html><body style='width:" + widthPx + "px'>" + escapeHtml(text) + "</body></html>";
	}

	private static JTextArea createWrapTextArea(boolean bold, Color fg)
	{
		JTextArea area = new JTextArea();
		if (area.getCaret() instanceof DefaultCaret)
		{
			// Prevent setText() from auto-scrolling the enclosing JScrollPane to the bottom!
			((DefaultCaret) area.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
		}
		area.setColumns(1);
		area.setWrapStyleWord(true);
		area.setLineWrap(true);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setForeground(fg);
		area.setFont(bold ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont());
		area.setBorder(null);
		return area;
	}

	private JTextArea createWrapTextAreaWithText(String text, Color fg)
	{
		JTextArea area = createWrapTextArea(false, fg);
		area.setFont(uiSmallFont());
		area.setText(text);
		return area;
	}

	private static String truncate(String s, int max)
	{
		if (s == null)
		{
			return "";
		}
		return s.length() <= max ? s : s.substring(0, max - 2) + "..";
	}

	private static String escapeHtml(String s)
	{
		if (s == null)
		{
			return "";
		}
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
