package com.mootrius.ironmanhelper.overlay;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import com.mootrius.ironmanhelper.model.AccountProgress;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.model.QuestHandoffState;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import com.mootrius.ironmanhelper.state.LocationService;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseListener;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Custom-rendered in-game HUD overlay styled identically to the sidebar Active Step Card:
 * dark slate background, cyan left accent bar, gold bold localized title, location/distance,
 * and clickable buttons (Prev, Complete, Skip, Next, Wiki, and Start Quest Helper).
 * Automatically suspends while Quest Helper handoff is active and respects Alt+Drag positioning.
 */
@Singleton
public class IronmanHudOverlay extends Overlay
{
	private static final int CARD_WIDTH = 236;
	private static final int PAD_X = 9;
	private static final int PAD_Y = 7;
	private static final int BTN_H = 20;

	private static final Color BG_COLOR = new Color(32, 46, 56, 228);
	private static final Color BORDER_COLOR = new Color(0, 185, 200, 220);
	private static final Color ACCENT_CYAN = new Color(0, 205, 220);
	private static final Color TITLE_GOLD = new Color(255, 220, 100);
	private static final Color LOC_BLUE = new Color(165, 220, 255);
	private static final Color PROGRESS_GREEN = new Color(95, 220, 120);

	private static final Color BTN_DARK = new Color(42, 42, 42, 235);
	private static final Color BTN_DARK_HOVER = new Color(62, 62, 62, 245);
	private static final Color BTN_COMPLETE = new Color(40, 125, 65, 240);
	private static final Color BTN_COMPLETE_HOVER = new Color(55, 155, 82, 250);
	private static final Color BTN_SKIP = new Color(115, 85, 35, 240);
	private static final Color BTN_SKIP_HOVER = new Color(142, 105, 45, 250);
	private static final Color BTN_QH = new Color(0, 125, 145, 240);
	private static final Color BTN_QH_HOVER = new Color(0, 152, 175, 250);
	private static final Color BTN_BORDER = new Color(95, 105, 112, 200);

	private final Client client;
	private final IronmanHelperConfig config;
	private final GuideManager guideManager;
	private final ProgressManager progressManager;
	private final StepManager stepManager;
	private final LocationService locationService;
	private final QuestIntegrationService questIntegrationService;

	// Action callbacks bound by IronmanHelperPlugin
	private Runnable onPrevStep;
	private Runnable onCompleteStep;
	private Runnable onSkipStep;
	private Runnable onNextStep;
	private Runnable onStartQuestHelper;
	private IntConsumer onScaleChanged;

	// Scale bounds (70% - 150%, step 10%)
	public static final int MIN_SCALE_PERCENT = 70;
	public static final int MAX_SCALE_PERCENT = 150;
	public static final int SCALE_STEP_PERCENT = 10;
	private volatile int lastRenderedScalePercent = 100;
	private volatile int localScaleOverridePercent = -1;

	// Button hitboxes in unscaled overlay-local coordinates (updated every render)
	private volatile Rectangle scaleDownRect;
	private volatile Rectangle scaleUpRect;
	private volatile Rectangle qhRect;
	private volatile Rectangle prevRect;
	private volatile Rectangle completeRect;
	private volatile Rectangle skipRect;
	private volatile Rectangle nextRect;
	private volatile String hoveredButtonId;
	private volatile boolean currentlyVisible;

	private final MouseListener mouseListener = new MouseAdapter()
	{
		@Override
		public MouseEvent mouseMoved(MouseEvent e)
		{
			if (!currentlyVisible)
			{
				hoveredButtonId = null;
				return e;
			}
			Point local = toOverlayLocal(e.getPoint());
			hoveredButtonId = local != null ? hitTestButton(local) : null;
			return e;
		}

		@Override
		public MouseEvent mousePressed(MouseEvent e)
		{
			if (!currentlyVisible || e.isAltDown() || e.getButton() != MouseEvent.BUTTON1)
			{
				return e;
			}
			Point local = toOverlayLocal(e.getPoint());
			if (local == null)
			{
				return e;
			}
			String hit = hitTestButton(local);
			if (hit == null)
			{
				return e;
			}
			e.consume();
			triggerButtonAction(hit);
			return e;
		}
	};

	@Inject
	public IronmanHudOverlay(
		Client client,
		IronmanHelperConfig config,
		GuideManager guideManager,
		ProgressManager progressManager,
		StepManager stepManager,
		LocationService locationService,
		QuestIntegrationService questIntegrationService)
	{
		this.client = client;
		this.config = config;
		this.guideManager = guideManager;
		this.progressManager = progressManager;
		this.stepManager = stepManager;
		this.locationService = locationService;
		this.questIntegrationService = questIntegrationService;
		setPosition(OverlayPosition.TOP_LEFT);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	public void bindActions(
		Runnable onPrevStep,
		Runnable onCompleteStep,
		Runnable onSkipStep,
		Runnable onNextStep,
		Runnable onStartQuestHelper)
	{
		bindActions(onPrevStep, onCompleteStep, onSkipStep, onNextStep, onStartQuestHelper, null);
	}

	public void bindActions(
		Runnable onPrevStep,
		Runnable onCompleteStep,
		Runnable onSkipStep,
		Runnable onNextStep,
		Runnable onStartQuestHelper,
		IntConsumer onScaleChanged)
	{
		this.onPrevStep = onPrevStep;
		this.onCompleteStep = onCompleteStep;
		this.onSkipStep = onSkipStep;
		this.onNextStep = onNextStep;
		this.onStartQuestHelper = onStartQuestHelper;
		this.onScaleChanged = onScaleChanged;
	}

	public int getEffectiveScalePercent()
	{
		int raw = localScaleOverridePercent > 0
			? localScaleOverridePercent
			: (config != null ? config.hudScalePercent() : 100);
		if (raw <= 0)
		{
			raw = 100;
		}
		return Math.max(MIN_SCALE_PERCENT, Math.min(MAX_SCALE_PERCENT, raw));
	}

	public void clearLocalScaleOverride()
	{
		this.localScaleOverridePercent = -1;
	}

	public MouseListener getMouseListener()
	{
		return mouseListener;
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		if (client == null || client.getGameState() != GameState.LOGGED_IN || !config.showHudOverlay())
		{
			currentlyVisible = false;
			clearHitboxes();
			return null;
		}
		if (questIntegrationService.shouldSuspendIronmanOverlays())
		{
			currentlyVisible = false;
			clearHitboxes();
			return null;
		}

		AccountProgress progress = progressManager.getActiveProgress();
		GuideStep step = stepManager.getCurrentStep(progress);
		if (step == null)
		{
			currentlyVisible = false;
			clearHitboxes();
			return null;
		}

		return renderCard(g, progress, step);
	}

	/**
	 * Public card renderer (also usable directly by offscreen UI preview tests).
	 */
	public Dimension renderCard(Graphics2D g, AccountProgress progress, GuideStep step)
	{
		currentlyVisible = true;
		GuideLanguage lang = config != null && config.language() != null ? config.language() : GuideLanguage.PT_BR;
		int totalSteps = guideManager.getAllSteps().size();
		double pct = stepManager.getOverallCompletionPercent(progress);

		int scalePct = getEffectiveScalePercent();
		this.lastRenderedScalePercent = scalePct;
		double scale = scalePct / 100.0;

		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

		AffineTransform savedTransform = g.getTransform();
		if (scalePct != 100)
		{
			g.scale(scale, scale);
		}

		Font smallFont = lang.usesNonLatinScript()
			? new Font(Font.SANS_SERIF, Font.PLAIN, 11)
			: FontManager.getRunescapeSmallFont();
		Font boldFont = lang.usesNonLatinScript()
			? new Font(Font.SANS_SERIF, Font.BOLD, 12)
			: FontManager.getRunescapeBoldFont();

		int innerX = PAD_X + 2; // space after 3px left accent stripe
		int innerW = CARD_WIDTH - innerX - PAD_X;

		// Measure title lines
		g.setFont(boldFont);
		FontMetrics boldFm = g.getFontMetrics();
		String titleText = step.getLocalizedTitle(lang);
		List<String> titleLines = wrapLines(titleText, boldFm, innerW);

		// Measure location line(s)
		g.setFont(smallFont);
		FontMetrics smallFm = g.getFontMetrics();
		String locText = buildLocationText(lang, step);
		List<String> locLines = locText != null ? wrapLines(locText, smallFm, innerW) : new ArrayList<>();

		boolean showQhBtn = step.isQuestOrDiaryHelperStep() && step.getQuestHelperName() != null;
		QuestHandoffState handoff = questIntegrationService != null
			? questIntegrationService.getCurrentHandoffState()
			: QuestHandoffState.inactive();

		// Compute total height dynamically
		int y = PAD_Y;
		int headerH = 16;
		y += headerH + 4;
		y += titleLines.size() * (boldFm.getHeight() - 1) + 3;
		if (!locLines.isEmpty())
		{
			y += locLines.size() * (smallFm.getHeight() - 1) + 5;
		}
		if (handoff != null && handoff.isActive())
		{
			y += smallFm.getHeight() + 3;
		}
		if (showQhBtn)
		{
			y += BTN_H + 4;
		}
		y += BTN_H + PAD_Y;
		int totalH = y;

		// Background + border + 3px cyan left bar (exact match to sidebar card!)
		g.setColor(BG_COLOR);
		g.fillRect(0, 0, CARD_WIDTH, totalH);
		g.setColor(BORDER_COLOR);
		g.drawRect(0, 0, CARD_WIDTH - 1, totalH - 1);
		g.setColor(ACCENT_CYAN);
		g.fillRect(0, 0, 3, totalH);

		// 1. Header row: "Cap. X • Passo N/282" + progress % + compact [-] [+] HUD resize buttons
		int curY = PAD_Y;
		g.setFont(smallFont);
		String meta = LanguageService.t(lang, "cap") + " " + step.getChapterNumber()
			+ " • " + LanguageService.t(lang, "step") + " " + step.getOrderIndex() + "/" + totalSteps;
		drawShadowString(g, meta, innerX, curY + smallFm.getAscent(), ACCENT_CYAN);

		int sizeBtnW = 14;
		int sizeBtnH = 14;
		int sizeBtnGap = 2;
		int plusX = CARD_WIDTH - PAD_X - sizeBtnW;
		int minusX = plusX - sizeBtnGap - sizeBtnW;
		int sizeBtnY = curY;

		scaleDownRect = new Rectangle(minusX, sizeBtnY, sizeBtnW, sizeBtnH);
		drawButton(g, scaleDownRect, "-", smallFont,
			"scale_down".equals(hoveredButtonId) ? BTN_DARK_HOVER : BTN_DARK,
			scalePct > MIN_SCALE_PERCENT ? Color.WHITE : Color.GRAY);

		scaleUpRect = new Rectangle(plusX, sizeBtnY, sizeBtnW, sizeBtnH);
		drawButton(g, scaleUpRect, "+", smallFont,
			"scale_up".equals(hoveredButtonId) ? BTN_DARK_HOVER : BTN_DARK,
			scalePct < MAX_SCALE_PERCENT ? Color.WHITE : Color.GRAY);

		String pctStr = String.format("%.0f%%", pct);
		int pctW = smallFm.stringWidth(pctStr);
		drawShadowString(g, pctStr, minusX - 5 - pctW, curY + smallFm.getAscent(), PROGRESS_GREEN);

		curY += headerH + 4;

		// 2. Bold gold localized title
		g.setFont(boldFont);
		for (String line : titleLines)
		{
			drawShadowString(g, line, innerX, curY + boldFm.getAscent(), TITLE_GOLD);
			curY += boldFm.getHeight() - 1;
		}
		curY += 3;

		// 3. Location + distance
		g.setFont(smallFont);
		if (!locLines.isEmpty())
		{
			for (String line : locLines)
			{
				drawShadowString(g, line, innerX, curY + smallFm.getAscent(), LOC_BLUE);
				curY += smallFm.getHeight() - 1;
			}
			curY += 5;
		}

		if (handoff != null && handoff.isActive())
		{
			drawShadowString(g, "QH: " + handoff.getQuestHelperDisplayName(), innerX, curY + smallFm.getAscent(), Color.YELLOW);
			curY += smallFm.getHeight() + 3;
		}

		// 4. Optional Quest Helper launch button (when step is a Quest/Diary)
		if (showQhBtn)
		{
			qhRect = new Rectangle(innerX, curY, innerW, BTN_H);
			String qhLabel = "▶ Quest Helper: " + truncate(step.getQuestHelperName(), 18);
			drawButton(g, qhRect, qhLabel, boldFont,
				"qh".equals(hoveredButtonId) ? BTN_QH_HOVER : BTN_QH, Color.WHITE);
			curY += BTN_H + 4;
		}
		else
		{
			qhRect = null;
		}

		// 5. Navigation & action button row: [ ◄ ] [ ✓ Concluir ] [ Pular ] [ ► ]
		int gap = 4;
		int arrowW = 28;
		int skipW = 54;
		int completeW = innerW - (arrowW * 2) - skipW - (gap * 3);

		int bx = innerX;
		prevRect = new Rectangle(bx, curY, arrowW, BTN_H);
		drawButton(g, prevRect, "◄", smallFont,
			"prev".equals(hoveredButtonId) ? BTN_DARK_HOVER : BTN_DARK, Color.WHITE);
		bx += arrowW + gap;

		completeRect = new Rectangle(bx, curY, completeW, BTN_H);
		drawButton(g, completeRect, LanguageService.t(lang, "btn.complete"), smallFont,
			"complete".equals(hoveredButtonId) ? BTN_COMPLETE_HOVER : BTN_COMPLETE, Color.WHITE);
		bx += completeW + gap;

		skipRect = new Rectangle(bx, curY, skipW, BTN_H);
		drawButton(g, skipRect, LanguageService.t(lang, "btn.skip"), smallFont,
			"skip".equals(hoveredButtonId) ? BTN_SKIP_HOVER : BTN_SKIP, Color.WHITE);
		bx += skipW + gap;

		nextRect = new Rectangle(bx, curY, arrowW, BTN_H);
		drawButton(g, nextRect, "►", smallFont,
			"next".equals(hoveredButtonId) ? BTN_DARK_HOVER : BTN_DARK, Color.WHITE);

		g.setTransform(savedTransform);
		return new Dimension(
			(int) Math.round(CARD_WIDTH * scale),
			(int) Math.round(totalH * scale)
		);
	}

	private String buildLocationText(GuideLanguage lang, GuideStep step)
	{
		if (step.getLocation() == null || step.getLocation().isEmpty())
		{
			return null;
		}
		int dist = locationService != null ? locationService.distanceTo(step.getCoordinates()) : -1;
		String base = LanguageService.t(lang, "location") + " " + step.getLocation();
		return base + LanguageService.formatDistanceSuffix(lang, dist, step.getCoordinates());
	}

	private Point toOverlayLocal(Point canvasPoint)
	{
		Rectangle bounds = getBounds();
		if (bounds == null || canvasPoint == null || !bounds.contains(canvasPoint))
		{
			return null;
		}
		double scale = Math.max(0.5, lastRenderedScalePercent / 100.0);
		int lx = (int) Math.round((canvasPoint.x - bounds.x) / scale);
		int ly = (int) Math.round((canvasPoint.y - bounds.y) / scale);
		return new Point(lx, ly);
	}

	private String hitTestButton(Point local)
	{
		if (scaleDownRect != null && scaleDownRect.contains(local)) return "scale_down";
		if (scaleUpRect != null && scaleUpRect.contains(local)) return "scale_up";
		if (qhRect != null && qhRect.contains(local)) return "qh";
		if (prevRect != null && prevRect.contains(local)) return "prev";
		if (completeRect != null && completeRect.contains(local)) return "complete";
		if (skipRect != null && skipRect.contains(local)) return "skip";
		if (nextRect != null && nextRect.contains(local)) return "next";
		return null;
	}

	private void triggerButtonAction(String id)
	{
		switch (id)
		{
			case "scale_down":
				adjustScale(-SCALE_STEP_PERCENT);
				break;
			case "scale_up":
				adjustScale(SCALE_STEP_PERCENT);
				break;
			case "prev":
				if (onPrevStep != null) onPrevStep.run();
				break;
			case "complete":
				if (onCompleteStep != null) onCompleteStep.run();
				break;
			case "skip":
				if (onSkipStep != null) onSkipStep.run();
				break;
			case "next":
				if (onNextStep != null) onNextStep.run();
				break;
			case "qh":
				if (onStartQuestHelper != null) onStartQuestHelper.run();
				break;
			default:
				break;
		}
	}

	private void adjustScale(int delta)
	{
		int current = getEffectiveScalePercent();
		int updated = Math.max(MIN_SCALE_PERCENT, Math.min(MAX_SCALE_PERCENT, current + delta));
		if (updated == current)
		{
			return;
		}
		this.localScaleOverridePercent = updated;
		if (onScaleChanged != null)
		{
			onScaleChanged.accept(updated);
		}
	}

	private void clearHitboxes()
	{
		scaleDownRect = null;
		scaleUpRect = null;
		qhRect = null;
		prevRect = null;
		completeRect = null;
		skipRect = null;
		nextRect = null;
		hoveredButtonId = null;
	}

	private void drawButton(Graphics2D g, Rectangle rect, String text, Font font, Color bg, Color fg)
	{
		g.setColor(bg);
		g.fillRect(rect.x, rect.y, rect.width, rect.height);
		g.setColor(BTN_BORDER);
		g.drawRect(rect.x, rect.y, rect.width - 1, rect.height - 1);

		g.setFont(font);
		FontMetrics fm = g.getFontMetrics();
		int tx = rect.x + (rect.width - fm.stringWidth(text)) / 2;
		int ty = rect.y + ((rect.height - fm.getHeight()) / 2) + fm.getAscent();
		drawShadowString(g, text, tx, ty, fg);
	}

	private void drawShadowString(Graphics2D g, String text, int x, int y, Color color)
	{
		g.setColor(new Color(0, 0, 0, 190));
		g.drawString(text, x + 1, y + 1);
		g.setColor(color);
		g.drawString(text, x, y);
	}

	private List<String> wrapLines(String text, FontMetrics fm, int maxWidth)
	{
		List<String> lines = new ArrayList<>();
		if (text == null || text.trim().isEmpty())
		{
			return lines;
		}
		String[] words = text.trim().split("\\s+");
		StringBuilder current = new StringBuilder();
		for (String word : words)
		{
			String candidate = current.length() == 0 ? word : current + " " + word;
			if (fm.stringWidth(candidate) <= maxWidth || current.length() == 0)
			{
				current.setLength(0);
				current.append(candidate);
			}
			else
			{
				lines.add(current.toString());
				current.setLength(0);
				current.append(word);
			}
		}
		if (current.length() > 0)
		{
			lines.add(current.toString());
		}
		return lines;
	}

	private String truncate(String s, int max)
	{
		if (s == null || s.length() <= max)
		{
			return s != null ? s : "";
		}
		return s.substring(0, max - 2) + "..";
	}
}
