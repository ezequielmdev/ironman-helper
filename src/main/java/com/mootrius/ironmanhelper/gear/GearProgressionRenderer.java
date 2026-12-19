package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Builder;
import lombok.Data;

/**
 * High-craft Java2D renderer for the Ironman Helper Gear Progression Map.
 * Shared across the sidebar preview, full interactive zoomable window, and high-res PNG export.
 */
@Singleton
public class GearProgressionRenderer
{
	private static final Color BG_CENTER = new Color(34, 31, 25);
	private static final Color BG_EDGE = new Color(17, 15, 13);
	private static final Color PANEL_TOP = new Color(78, 69, 57);
	private static final Color PANEL_BOTTOM = new Color(57, 49, 40);
	private static final Color PANEL_BORDER_DARK = new Color(22, 18, 14);
	private static final Color PANEL_BORDER_LIGHT = new Color(118, 104, 86);
	private static final Color SLOT_BG = new Color(46, 40, 32, 195);
	private static final Color GOLD_TITLE = new Color(245, 200, 75);
	private static final Color SILVER_TITLE = new Color(232, 232, 224);
	private static final Color OPTIONAL_COLOR = new Color(82, 162, 240);
	private static final Color ALTERNATIVE_COLOR = new Color(176, 114, 238);
	private static final Color UNMET_COLOR = new Color(225, 78, 78);
	private static final Color UNKNOWN_COLOR = new Color(156, 162, 170);

	private final GearSpriteCache spriteCache;

	@Data
	@Builder
	public static class RenderConfig
	{
		@Builder.Default
		private Color mainPathColor = new Color(205, 36, 36);
		@Builder.Default
		private Color obtainedColor = new Color(76, 217, 100);
		@Builder.Default
		private Color pendingColor = new Color(148, 154, 162);
		@Builder.Default
		private Color nextUpgradeColor = new Color(245, 197, 66);
		@Builder.Default
		private boolean showChapters = true;
		@Builder.Default
		private boolean showItemNames = false;
		@Builder.Default
		private boolean showPercentages = true;
		@Builder.Default
		private boolean highContrast = false;
		@Builder.Default
		private boolean personalMode = true;
		@Builder.Default
		private boolean includeCharacterName = false;
		@Builder.Default
		private String guideVersion = "1.0.0";
		@Builder.Default
		private GuideLanguage language = GuideLanguage.EN;
		@Nullable
		private String hoveredNodeId;
		@Nullable
		private String selectedNodeId;
	}

	@Inject
	public GearProgressionRenderer(GearSpriteCache spriteCache)
	{
		this.spriteCache = spriteCache;
	}

	public void render(
		Graphics2D g,
		GearProgressionLayoutEngine.LayoutResult layout,
		@Nullable GearProgressionState state,
		RenderConfig cfg,
		@Nullable Runnable onSpriteLoaded)
	{
		if (layout == null)
		{
			return;
		}
		RenderConfig rc = cfg != null ? cfg : RenderConfig.builder().build();
		int w = (int) Math.ceil(layout.getWidth());
		int h = (int) Math.ceil(layout.getHeight());

		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

		// 1. Atmospheric OSRS stone/parchment backdrop + subtle grid texture
		drawBackdrop(g, w, h, rc.isHighContrast());

		// 2. Stage separation zones (Early / Mid / Late / End Game)
		drawStageZones(g, layout, w, rc);

		// 3. Title banner + guide version + optional personal stats
		drawHeader(g, w, state, rc);

		// 4. Serpentine main progression path (drawn behind groups like classic OSRS chart!)
		drawMainSerpentinePath(g, layout, rc);

		// 5. Branch connectors (Optional & Alternative)
		drawBranchConnectors(g, layout, rc);

		// 5b. End Game branching tree track headers (e.g. Bosses & Slayer, Wilderness & Capes, DT2 & Nex, ToA, CoX, ToB, TFA)
		drawTrackHeaders(g, layout);

		// 6. OSRS Inventory-style gear group panels & interactive item slots
		for (GearProgressionLayoutEngine.PlacedGroup pg : layout.getGroups())
		{
			drawGroupPanel(g, pg, state, rc, onSpriteLoaded);
		}

		// 7. Visual Legend at bottom
		drawLegend(g, layout.getLegendBounds(), rc);
	}

	private void drawBackdrop(Graphics2D g, int w, int h, boolean highContrast)
	{
		Color center = highContrast ? new Color(18, 18, 22) : BG_CENTER;
		Color edge = highContrast ? new Color(8, 8, 10) : BG_EDGE;
		float radius = Math.max(w, h) * 0.75f;
		RadialGradientPaint bgPaint = new RadialGradientPaint(
			new Point2D.Float(w / 2f, h * 0.35f),
			Math.max(1f, radius),
			new float[]{ 0f, 1f },
			new Color[]{ center, edge }
		);
		g.setPaint(bgPaint);
		g.fillRect(0, 0, w, h);

		// Subtle textured stone lattice
		g.setColor(new Color(255, 240, 210, highContrast ? 8 : 6));
		int step = 40;
		for (int x = 0; x < w; x += step)
		{
			g.drawLine(x, 0, x, h);
		}
		for (int y = 0; y < h; y += step)
		{
			g.drawLine(0, y, w, y);
		}
	}

	private void drawStageZones(
		Graphics2D g,
		GearProgressionLayoutEngine.LayoutResult layout,
		int canvasWidth,
		RenderConfig rc)
	{
		Font stageFont = new Font(Font.SANS_SERIF, Font.BOLD, 12);
		for (GearProgressionLayoutEngine.StageZone zone : layout.getStageZones())
		{
			Color c = zone.getStage().getAccentColor();
			double y = zone.getYTop();
			double zh = Math.max(24, zone.getYBottom() - zone.getYTop());

			g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), rc.isHighContrast() ? 22 : 13));
			g.fillRoundRect(18, (int) y, canvasWidth - 36, (int) zh, 14, 14);

			g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 70));
			g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, new float[]{ 6f, 6f }, 0f));
			g.drawRoundRect(18, (int) y, canvasWidth - 36, (int) zh, 14, 14);

			// Stage pill badge on left edge
			String label = LanguageService.t(rc.getLanguage(), zone.getStage().getI18nKey()).toUpperCase();
			g.setFont(stageFont);
			FontMetrics fm = g.getFontMetrics();
			int badgeW = fm.stringWidth(label) + 18;
			int badgeH = 20;
			g.setColor(new Color(24, 21, 18, 225));
			g.fillRoundRect(26, (int) y + 6, badgeW, badgeH, 8, 8);
			g.setColor(c);
			g.setStroke(new BasicStroke(1.2f));
			g.drawRoundRect(26, (int) y + 6, badgeW, badgeH, 8, 8);
			g.drawString(label, 35, (int) y + 20);
		}
	}

	private void drawHeader(Graphics2D g, int w, @Nullable GearProgressionState state, RenderConfig rc)
	{
		String mainTitle = "Ironman Helper";
		String subTitle = LanguageService.t(rc.getLanguage(), "gear.title");

		Font titleFont = new Font(Font.SERIF, Font.BOLD, 34);
		g.setFont(titleFont);
		FontMetrics tfm = g.getFontMetrics();
		int tx = (w - tfm.stringWidth(mainTitle)) / 2;
		int ty = 46;

		// Drop shadow + OSRS silver/bone title
		g.setColor(new Color(0, 0, 0, 210));
		g.drawString(mainTitle, tx + 2, ty + 2);
		g.setColor(SILVER_TITLE);
		g.drawString(mainTitle, tx, ty);

		Font subFont = new Font(Font.SANS_SERIF, Font.BOLD, 16);
		g.setFont(subFont);
		FontMetrics sfm = g.getFontMetrics();
		int sx = (w - sfm.stringWidth(subTitle)) / 2;
		int sy = 70;
		g.setColor(new Color(0, 0, 0, 200));
		g.drawString(subTitle, sx + 1, sy + 1);
		g.setColor(GOLD_TITLE);
		g.drawString(subTitle, sx, sy);

		// Meta line: Guide version + personal percentage if enabled
		StringBuilder meta = new StringBuilder();
		meta.append("Guide ").append(rc.getGuideVersion() != null ? rc.getGuideVersion() : "");
		if (rc.isPersonalMode() && state != null && rc.isShowPercentages())
		{
			meta.append("  •  ")
				.append(state.getObtainedCount()).append("/").append(state.getTotalGearCount())
				.append(" (").append(state.getCompletionPercent()).append("%)");
			if (rc.isIncludeCharacterName() && state.getCharacterName() != null && !state.getCharacterName().isEmpty())
			{
				meta.append("  •  ").append(state.getCharacterName());
			}
		}
		else if (!rc.isPersonalMode())
		{
			meta.append("  •  ").append(LanguageService.t(rc.getLanguage(), "gear.export.generic"));
		}

		Font metaFont = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
		g.setFont(metaFont);
		FontMetrics mfm = g.getFontMetrics();
		String metaStr = meta.toString();
		int mx = (w - mfm.stringWidth(metaStr)) / 2;
		g.setColor(new Color(185, 178, 162));
		g.drawString(metaStr, mx, 90);
	}

	private void drawMainSerpentinePath(Graphics2D g, GearProgressionLayoutEngine.LayoutResult layout, RenderConfig rc)
	{
		if (layout.getMainSerpentinePath() == null)
		{
			return;
		}
		Color base = rc.getMainPathColor() != null ? rc.getMainPathColor() : new Color(205, 36, 36);

		// Dark outer shadow stroke
		g.setColor(new Color(0, 0, 0, 170));
		g.setStroke(new BasicStroke(14f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(layout.getMainSerpentinePath());

		// Main glowing progression ribbon
		g.setColor(base);
		g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(layout.getMainSerpentinePath());

		// Crisp inner specular highlight
		Color highlight = new Color(
			Math.min(255, base.getRed() + 60),
			Math.min(255, base.getGreen() + 60),
			Math.min(255, base.getBlue() + 60),
			145
		);
		g.setColor(highlight);
		g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(layout.getMainSerpentinePath());

		// Start & end circular markers (just like classic OSRS gear progression roadmap!)
		if (layout.getPathStartPoint() != null)
		{
			drawPathCap(g, layout.getPathStartPoint(), base);
		}
		if (layout.getPathEndPoint() != null)
		{
			drawPathCap(g, layout.getPathEndPoint(), base);
		}
		if (layout.getExtraEndPoints() != null)
		{
			for (Point2D.Double extra : layout.getExtraEndPoints())
			{
				drawPathCap(g, extra, base);
			}
		}
	}

	private void drawTrackHeaders(Graphics2D g, GearProgressionLayoutEngine.LayoutResult layout)
	{
		if (layout.getTrackHeaders() == null || layout.getTrackHeaders().isEmpty())
		{
			return;
		}
		Font f = new Font(Font.SANS_SERIF, Font.BOLD, 11);
		g.setFont(f);
		FontMetrics fm = g.getFontMetrics();
		for (GearProgressionLayoutEngine.TrackHeader th : layout.getTrackHeaders())
		{
			String txt = th.getTitle().toUpperCase();
			int pillW = fm.stringWidth(txt) + 18;
			int pillH = 20;
			int px = (int) Math.round(th.getCenterX() - pillW / 2.0);
			int py = (int) Math.round(th.getY() - pillH / 2.0);
			Color accent = th.isRaidTrack() ? new Color(245, 165, 65) : GOLD_TITLE;

			g.setColor(new Color(22, 19, 16, 238));
			g.fillRoundRect(px, py, pillW, pillH, 9, 9);
			g.setColor(accent);
			g.setStroke(new BasicStroke(1.2f));
			g.drawRoundRect(px, py, pillW, pillH, 9, 9);
			g.drawString(txt, px + 9, py + 14);
		}
	}

	private static void drawPathCap(Graphics2D g, Point2D.Double pt, Color color)
	{
		double r = 7.5;
		g.setColor(new Color(0, 0, 0, 190));
		g.fill(new Ellipse2D.Double(pt.x - r - 1.5, pt.y - r - 1.5, (r + 1.5) * 2, (r + 1.5) * 2));
		g.setColor(color);
		g.fill(new Ellipse2D.Double(pt.x - r, pt.y - r, r * 2, r * 2));
	}

	private void drawBranchConnectors(Graphics2D g, GearProgressionLayoutEngine.LayoutResult layout, RenderConfig rc)
	{
		for (GearProgressionLayoutEngine.BranchConnector bc : layout.getBranchConnectors())
		{
			Color c = bc.getType() == GearGroup.BranchType.OPTIONAL ? OPTIONAL_COLOR : ALTERNATIVE_COLOR;
			g.setColor(new Color(0, 0, 0, 150));
			g.setStroke(new BasicStroke(5.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(new Line2D.Double(bc.getFrom(), bc.getTo()));

			g.setColor(c);
			g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, new float[]{ 6f, 4f }, 0f));
			g.draw(new Line2D.Double(bc.getFrom(), bc.getTo()));
		}
	}

	private void drawGroupPanel(
		Graphics2D g,
		GearProgressionLayoutEngine.PlacedGroup pg,
		@Nullable GearProgressionState state,
		RenderConfig rc,
		@Nullable Runnable onSpriteLoaded)
	{
		Rectangle2D.Double b = pg.getBounds();
		GearGroup grp = pg.getGroup();

		// Floating branch badge label above box (e.g. "Optional", "Either / Or", "Alternative", "On Task")
		if (grp.getBadgeLabel() != null && !grp.getBadgeLabel().isEmpty())
		{
			Font badgeFont = new Font(Font.SANS_SERIF, Font.BOLD, 11);
			g.setFont(badgeFont);
			FontMetrics fm = g.getFontMetrics();
			String txt = grp.getBadgeLabel();
			int tx = (int) (b.getCenterX() - fm.stringWidth(txt) / 2.0);
			int ty = (int) (b.y - 6.0);
			g.setColor(new Color(0, 0, 0, 220));
			g.drawString(txt, tx + 1, ty + 1);
			Color badgeColor = grp.getBranchType() == GearGroup.BranchType.OPTIONAL
				? new Color(135, 200, 255)
				: (grp.getBranchType() == GearGroup.BranchType.ALTERNATIVE
					? new Color(216, 168, 255)
					: GOLD_TITLE);
			g.setColor(badgeColor);
			g.drawString(txt, tx, ty);
		}

		// Drop shadow behind OSRS inventory panel
		g.setColor(new Color(0, 0, 0, 150));
		g.fill(new RoundRectangle2D.Double(b.x + 4, b.y + 5, b.width, b.height, 6, 6));

		// OSRS inventory stone-brown gradient body
		Color top = rc.isHighContrast() ? new Color(40, 38, 36) : PANEL_TOP;
		Color bot = rc.isHighContrast() ? new Color(26, 25, 24) : PANEL_BOTTOM;
		g.setPaint(new GradientPaint((float) b.x, (float) b.y, top, (float) b.x, (float) b.getMaxY(), bot));
		g.fill(new RoundRectangle2D.Double(b.x, b.y, b.width, b.height, 6, 6));

		// Outer dark frame + inner metallic/brown bevel (accented for branch boxes)
		Color accentBorder = grp.getBranchType() == GearGroup.BranchType.OPTIONAL
			? new Color(82, 162, 240, 180)
			: (grp.getBranchType() == GearGroup.BranchType.ALTERNATIVE
				? new Color(176, 114, 238, 180)
				: PANEL_BORDER_LIGHT);

		g.setColor(PANEL_BORDER_DARK);
		g.setStroke(new BasicStroke(2.5f));
		g.draw(new RoundRectangle2D.Double(b.x, b.y, b.width, b.height, 6, 6));

		g.setColor(accentBorder);
		g.setStroke(new BasicStroke(1.2f));
		g.draw(new RoundRectangle2D.Double(b.x + 2, b.y + 2, b.width - 4, b.height - 4, 4, 4));

		// Chapter / group title header inside panel
		if (rc.isShowChapters() && grp.getTitle() != null && !grp.getTitle().isEmpty())
		{
			g.setColor(new Color(28, 24, 19, 175));
			g.fillRect((int) b.x + 3, (int) b.y + 3, (int) b.width - 6, 16);
			g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 9));
			FontMetrics fm = g.getFontMetrics();
			String title = fitString(grp.getTitle(), fm, (int) b.width - 12);
			int tx = (int) (b.getCenterX() - fm.stringWidth(title) / 2.0);
			g.setColor(new Color(235, 214, 155));
			g.drawString(title, tx, (int) b.y + 14);
		}

		// Render every item slot inside this group
		for (GearProgressionLayoutEngine.PlacedNode pn : pg.getPlacedNodes())
		{
			drawItemSlot(g, pn, state, rc, onSpriteLoaded);
		}
	}

	private void drawItemSlot(
		Graphics2D g,
		GearProgressionLayoutEngine.PlacedNode pn,
		@Nullable GearProgressionState state,
		RenderConfig rc,
		@Nullable Runnable onSpriteLoaded)
	{
		GearProgressionNode node = pn.getNode();
		Rectangle2D.Double sb = pn.getSlotBounds();
		Rectangle2D.Double sp = pn.getSpriteBounds();
		GearProgressionState.NodeEvaluation eval = (rc.isPersonalMode() && state != null)
			? state.getEvaluation(node.getId())
			: null;

		boolean hovered = node.getId().equals(rc.getHoveredNodeId());
		boolean selected = node.getId().equals(rc.getSelectedNodeId());

		Color statusBorder = resolveStatusBorderColor(node, eval, rc);
		Color slotFill = resolveSlotFillColor(node, eval, rc, hovered, selected);

		// Slot recessed box
		g.setColor(slotFill);
		g.fill(new RoundRectangle2D.Double(sb.x, sb.y, sb.width, sb.height, 5, 5));

		// Status / selection border
		float borderWidth = selected ? 2.4f : (hovered ? 2.0f : (eval != null && (eval.isObtained() || eval.isNextRecommended()) ? 1.8f : 1.1f));
		g.setColor(selected ? Color.WHITE : (hovered ? GOLD_TITLE : statusBorder));
		g.setStroke(new BasicStroke(borderWidth));
		g.draw(new RoundRectangle2D.Double(sb.x, sb.y, sb.width, sb.height, 5, 5));

		// Crisp OSRS pixel-art sprite (preserving aspect ratio & transparency)
		BufferedImage sprite = spriteCache.getSprite(node, onSpriteLoaded);
		if (sprite != null)
		{
			Object oldInterp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

			int iw = Math.max(1, sprite.getWidth());
			int ih = Math.max(1, sprite.getHeight());
			double scale = Math.min(sp.width / iw, sp.height / ih);
			int dw = Math.max(1, (int) Math.round(iw * scale));
			int dh = Math.max(1, (int) Math.round(ih * scale));
			int dx = (int) Math.round(sp.x + (sp.width - dw) / 2.0);
			int dy = (int) Math.round(sp.y + (sp.height - dh) / 2.0);

			g.drawImage(sprite, dx, dy, dw, dh, null);
			if (oldInterp != null)
			{
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
			}
		}

		// Accessible symbol badge in top-right corner (never rely on color alone!)
		if (rc.isPersonalMode() && eval != null)
		{
			String sym = eval.getPrimaryVisualStatus().getSymbol();
			if (sym != null && !sym.isEmpty() && !"•".equals(sym))
			{
				drawCornerBadge(g, sb.getMaxX() - 12, sb.y + 2, sym, statusBorder);
			}
			// Secondary marker if optional/alternative AND already obtained (show combination!)
			if (eval.isObtained() && (node.isOptional() || node.isAlternative()))
			{
				String sec = node.isOptional() ? "○" : "⇄";
				Color secColor = node.isOptional() ? OPTIONAL_COLOR : ALTERNATIVE_COLOR;
				drawCornerBadge(g, sb.x + 2, sb.y + 2, sec, secColor);
			}
		}
		else if (!rc.isPersonalMode() && (node.isOptional() || node.isAlternative()))
		{
			String sec = node.isOptional() ? "○" : "⇄";
			Color secColor = node.isOptional() ? OPTIONAL_COLOR : ALTERNATIVE_COLOR;
			drawCornerBadge(g, sb.getMaxX() - 12, sb.y + 2, sec, secColor);
		}

		// Optional item name below sprite
		if (rc.isShowItemNames())
		{
			g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 9));
			FontMetrics fm = g.getFontMetrics();
			String label = fitString(node.getName(), fm, (int) sb.width - 6);
			int lx = (int) (sb.getCenterX() - fm.stringWidth(label) / 2.0);
			int ly = (int) (sb.getMaxY() - 5);
			g.setColor(new Color(235, 232, 224));
			g.drawString(label, lx, ly);
		}
	}

	private static void drawCornerBadge(Graphics2D g, double x, double y, String symbol, Color color)
	{
		g.setColor(new Color(18, 16, 14, 225));
		g.fillOval((int) x, (int) y, 11, 11);
		g.setColor(color);
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 8));
		FontMetrics fm = g.getFontMetrics();
		int tx = (int) x + (11 - fm.stringWidth(symbol)) / 2;
		int ty = (int) y + 9;
		g.drawString(symbol, tx, ty);
	}

	private static Color resolveStatusBorderColor(
		GearProgressionNode node,
		@Nullable GearProgressionState.NodeEvaluation eval,
		RenderConfig rc)
	{
		if (!rc.isPersonalMode() || eval == null)
		{
			if (node.isOptional())
			{
				return OPTIONAL_COLOR;
			}
			if (node.isAlternative())
			{
				return ALTERNATIVE_COLOR;
			}
			return new Color(102, 90, 74);
		}
		switch (eval.getPrimaryVisualStatus())
		{
			case OBTAINED:
				return rc.getObtainedColor();
			case NEXT_RECOMMENDED:
				return rc.getNextUpgradeColor();
			case REQUIREMENTS_UNMET:
				return UNMET_COLOR;
			case OPTIONAL:
				return OPTIONAL_COLOR;
			case ALTERNATIVE:
				return ALTERNATIVE_COLOR;
			case UNKNOWN:
				return UNKNOWN_COLOR;
			case PENDING:
			default:
				return rc.getPendingColor();
		}
	}

	private static Color resolveSlotFillColor(
		GearProgressionNode node,
		@Nullable GearProgressionState.NodeEvaluation eval,
		RenderConfig rc,
		boolean hovered,
		boolean selected)
	{
		if (selected)
		{
			return new Color(84, 76, 52, 230);
		}
		if (hovered)
		{
			return new Color(72, 65, 52, 225);
		}
		if (!rc.isPersonalMode() || eval == null)
		{
			return SLOT_BG;
		}
		if (eval.isObtained())
		{
			Color c = rc.getObtainedColor();
			return new Color(c.getRed(), c.getGreen(), c.getBlue(), rc.isHighContrast() ? 70 : 42);
		}
		if (eval.isNextRecommended())
		{
			Color c = rc.getNextUpgradeColor();
			return new Color(c.getRed(), c.getGreen(), c.getBlue(), rc.isHighContrast() ? 68 : 42);
		}
		if (!eval.isRequirementsMet())
		{
			return new Color(180, 48, 48, rc.isHighContrast() ? 58 : 34);
		}
		return SLOT_BG;
	}

	private void drawLegend(Graphics2D g, Rectangle2D.Double lb, RenderConfig rc)
	{
		if (lb == null)
		{
			return;
		}
		g.setColor(new Color(26, 23, 19, 225));
		g.fill(new RoundRectangle2D.Double(lb.x, lb.y, lb.width, lb.height, 8, 8));
		g.setColor(PANEL_BORDER_LIGHT);
		g.setStroke(new BasicStroke(1.1f));
		g.draw(new RoundRectangle2D.Double(lb.x, lb.y, lb.width, lb.height, 8, 8));

		Object[][] items = {
			{ rc.getObtainedColor(), "✓", LanguageService.t(rc.getLanguage(), "gear.status.obtained") },
			{ rc.getNextUpgradeColor(), "★", LanguageService.t(rc.getLanguage(), "gear.status.next") },
			{ rc.getPendingColor(), "•", LanguageService.t(rc.getLanguage(), "gear.status.pending") },
			{ UNMET_COLOR, "!", LanguageService.t(rc.getLanguage(), "gear.status.unmet") },
			{ OPTIONAL_COLOR, "○", LanguageService.t(rc.getLanguage(), "gear.status.optional") },
			{ ALTERNATIVE_COLOR, "⇄", LanguageService.t(rc.getLanguage(), "gear.status.alternative") },
			{ UNKNOWN_COLOR, "?", LanguageService.t(rc.getLanguage(), "gear.status.unknown") }
		};

		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
		FontMetrics fm = g.getFontMetrics();
		int totalW = 0;
		for (Object[] item : items)
		{
			totalW += 22 + fm.stringWidth((String) item[2]) + 18;
		}
		int x = (int) Math.max(lb.x + 14, lb.getCenterX() - totalW / 2.0);
		int cy = (int) (lb.getCenterY() + 4);

		for (Object[] item : items)
		{
			Color c = (Color) item[0];
			String sym = (String) item[1];
			String text = (String) item[2];

			g.setColor(c);
			g.fillRoundRect(x, cy - 11, 15, 15, 4, 4);
			g.setColor(Color.BLACK);
			g.drawString(sym, x + (15 - fm.stringWidth(sym)) / 2, cy + 1);

			g.setColor(new Color(225, 222, 214));
			g.drawString(text, x + 20, cy + 1);
			x += 22 + fm.stringWidth(text) + 18;
		}
	}

	private static String fitString(String text, FontMetrics fm, int maxWidth)
	{
		if (text == null || fm.stringWidth(text) <= maxWidth)
		{
			return text != null ? text : "";
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < text.length(); i++)
		{
			if (fm.stringWidth(sb.toString() + text.charAt(i) + "…") > maxWidth)
			{
				break;
			}
			sb.append(text.charAt(i));
		}
		return sb.append("…").toString();
	}
}
