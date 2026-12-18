package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

/**
 * Interactive Java2D zoom/pan canvas for the Gear Progression Map.
 * Uses AffineTransform for smooth cursor-centered zoom and drag panning, with exact
 * inverse-transform hit-testing for hover tooltips and click selection.
 */
public class GearProgressionCanvas extends JPanel
{
	private static final double MIN_ZOOM = 0.20;
	private static final double MAX_ZOOM = 3.00;

	private final GearProgressionRenderer renderer;

	private GearProgressionLayoutEngine.LayoutResult layout;
	private GearProgressionState state;
	private GearProgressionRenderer.RenderConfig renderConfig = GearProgressionRenderer.RenderConfig.builder().build();
	private final Map<String, GearProgressionNode> nodesById = new HashMap<>();

	private double zoom = 1.0;
	private double panX = 0.0;
	private double panY = 0.0;
	private boolean hasInitialFit = false;

	private Point dragStartScreen;
	private double dragStartPanX;
	private double dragStartPanY;
	private boolean dragging = false;

	private String hoveredNodeId;
	private String selectedNodeId;
	private Consumer<GearProgressionNode> onNodeSelected;
	private Consumer<Double> onZoomChanged;

	public GearProgressionCanvas(GearProgressionRenderer renderer)
	{
		this.renderer = renderer;
		setBackground(new Color(17, 15, 13));
		setOpaque(true);
		ToolTipManager.sharedInstance().registerComponent(this);
		installMouseHandlers();
	}

	public void setOnNodeSelected(Consumer<GearProgressionNode> onNodeSelected)
	{
		this.onNodeSelected = onNodeSelected;
	}

	public void setOnZoomChanged(Consumer<Double> onZoomChanged)
	{
		this.onZoomChanged = onZoomChanged;
	}

	public void setData(
		GearProgressionLayoutEngine.LayoutResult layout,
		GearProgressionState state,
		GearProgressionRenderer.RenderConfig config,
		Map<String, GearProgressionNode> allNodesById)
	{
		this.layout = layout;
		this.state = state;
		this.renderConfig = config != null ? config : GearProgressionRenderer.RenderConfig.builder().build();
		this.nodesById.clear();
		if (allNodesById != null)
		{
			this.nodesById.putAll(allNodesById);
		}
		if (!hasInitialFit && getWidth() > 50 && getHeight() > 50 && layout != null)
		{
			fitAll();
			hasInitialFit = true;
		}
		repaint();
	}

	public void setSelectedNodeId(String nodeId)
	{
		this.selectedNodeId = nodeId;
		repaint();
	}

	public double getZoom()
	{
		return zoom;
	}

	public void zoomIn()
	{
		zoomAroundScreenPoint(zoom * 1.22, getWidth() / 2.0, getHeight() / 2.0);
	}

	public void zoomOut()
	{
		zoomAroundScreenPoint(zoom / 1.22, getWidth() / 2.0, getHeight() / 2.0);
	}

	public void resetView(double initialZoom)
	{
		if (layout == null)
		{
			return;
		}
		this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, initialZoom));
		this.panX = (getWidth() - layout.getWidth() * zoom) / 2.0;
		this.panY = 12.0;
		notifyZoom();
		repaint();
	}

	public void fitAll()
	{
		if (layout == null || layout.getWidth() <= 0 || layout.getHeight() <= 0)
		{
			return;
		}
		int vw = Math.max(100, getWidth());
		int vh = Math.max(100, getHeight());
		double pad = 20.0;
		double sx = (vw - pad * 2.0) / layout.getWidth();
		double sy = (vh - pad * 2.0) / layout.getHeight();
		this.zoom = Math.max(MIN_ZOOM, Math.min(1.25, Math.min(sx, sy)));
		this.panX = (vw - layout.getWidth() * zoom) / 2.0;
		this.panY = (vh - layout.getHeight() * zoom) / 2.0;
		this.hasInitialFit = true;
		notifyZoom();
		repaint();
	}

	public void centerOnNode(String nodeId)
	{
		if (layout == null || nodeId == null)
		{
			return;
		}
		GearProgressionLayoutEngine.PlacedNode placed = layout.getNodesById().get(nodeId);
		if (placed == null)
		{
			return;
		}
		this.selectedNodeId = nodeId;
		double targetZoom = Math.max(zoom, 1.05);
		centerOnLogicalPoint(placed.getSlotBounds().getCenterX(), placed.getSlotBounds().getCenterY(), targetZoom);
	}

	public void centerOnChapter(int chapterNumber)
	{
		if (layout == null)
		{
			return;
		}
		Rectangle2D.Double cb = layout.getChapterBounds().get(chapterNumber);
		if (cb == null)
		{
			return;
		}
		centerOnLogicalRect(cb);
	}

	public void centerOnStage(GearStage stage)
	{
		if (layout == null || stage == null)
		{
			return;
		}
		for (GearProgressionLayoutEngine.StageZone z : layout.getStageZones())
		{
			if (z.getStage() == stage)
			{
				Rectangle2D.Double r = new Rectangle2D.Double(20, z.getYTop(), layout.getWidth() - 40, Math.max(100, z.getYBottom() - z.getYTop()));
				centerOnLogicalRect(r);
				return;
			}
		}
	}

	private void centerOnLogicalRect(Rectangle2D.Double r)
	{
		int vw = Math.max(100, getWidth());
		int vh = Math.max(100, getHeight());
		double sx = (vw - 60.0) / Math.max(120.0, r.width);
		double sy = (vh - 60.0) / Math.max(120.0, r.height);
		double targetZoom = Math.max(MIN_ZOOM, Math.min(1.25, Math.min(sx, sy)));
		centerOnLogicalPoint(r.getCenterX(), r.getCenterY(), targetZoom);
	}

	private void centerOnLogicalPoint(double lx, double ly, double targetZoom)
	{
		this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom));
		this.panX = getWidth() / 2.0 - lx * zoom;
		this.panY = getHeight() / 2.0 - ly * zoom;
		notifyZoom();
		repaint();
	}

	private void zoomAroundScreenPoint(double newZoom, double sx, double sy)
	{
		double clamped = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, newZoom));
		if (Math.abs(clamped - zoom) < 0.0001)
		{
			return;
		}
		double lx = (sx - panX) / zoom;
		double ly = (sy - panY) / zoom;
		this.zoom = clamped;
		this.panX = sx - lx * zoom;
		this.panY = sy - ly * zoom;
		notifyZoom();
		repaint();
	}

	private void notifyZoom()
	{
		if (onZoomChanged != null)
		{
			onZoomChanged.accept(zoom);
		}
	}

	private AffineTransform buildTransform()
	{
		AffineTransform tx = new AffineTransform();
		tx.translate(panX, panY);
		tx.scale(zoom, zoom);
		return tx;
	}

	private GearProgressionNode hitTest(Point screenPt)
	{
		if (layout == null || screenPt == null)
		{
			return null;
		}
		try
		{
			Point2D logical = buildTransform().inverseTransform(screenPt, null);
			for (GearProgressionLayoutEngine.PlacedGroup pg : layout.getGroups())
			{
				if (!pg.getBounds().contains(logical))
				{
					continue;
				}
				for (GearProgressionLayoutEngine.PlacedNode pn : pg.getPlacedNodes())
				{
					if (pn.getSlotBounds().contains(logical))
					{
						return pn.getNode();
					}
				}
			}
		}
		catch (NoninvertibleTransformException ignored)
		{
		}
		return null;
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		super.paintComponent(g);
		if (layout == null)
		{
			return;
		}
		if (!hasInitialFit && getWidth() > 50 && getHeight() > 50)
		{
			fitAll();
		}

		Graphics2D g2 = (Graphics2D) g.create();
		try
		{
			g2.transform(buildTransform());
			GearProgressionRenderer.RenderConfig activeCfg = GearProgressionRenderer.RenderConfig.builder()
				.mainPathColor(renderConfig.getMainPathColor())
				.obtainedColor(renderConfig.getObtainedColor())
				.pendingColor(renderConfig.getPendingColor())
				.nextUpgradeColor(renderConfig.getNextUpgradeColor())
				.showChapters(renderConfig.isShowChapters())
				.showItemNames(renderConfig.isShowItemNames())
				.showPercentages(renderConfig.isShowPercentages())
				.highContrast(renderConfig.isHighContrast())
				.personalMode(renderConfig.isPersonalMode())
				.includeCharacterName(renderConfig.isIncludeCharacterName())
				.guideVersion(renderConfig.getGuideVersion())
				.language(renderConfig.getLanguage())
				.hoveredNodeId(hoveredNodeId)
				.selectedNodeId(selectedNodeId)
				.build();
			renderer.render(g2, layout, state, activeCfg, () -> SwingUtilities.invokeLater(this::repaint));
		}
		finally
		{
			g2.dispose();
		}
	}

	private void installMouseHandlers()
	{
		MouseAdapter adapter = new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (SwingUtilities.isLeftMouseButton(e) || SwingUtilities.isMiddleMouseButton(e))
				{
					dragStartScreen = e.getPoint();
					dragStartPanX = panX;
					dragStartPanY = panY;
					dragging = false;
				}
			}

			@Override
			public void mouseDragged(MouseEvent e)
			{
				if (dragStartScreen != null)
				{
					int dx = e.getX() - dragStartScreen.x;
					int dy = e.getY() - dragStartScreen.y;
					if (Math.abs(dx) > 3 || Math.abs(dy) > 3)
					{
						dragging = true;
						setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
					}
					if (dragging)
					{
						panX = dragStartPanX + dx;
						panY = dragStartPanY + dy;
						repaint();
					}
				}
			}

			@Override
			public void mouseReleased(MouseEvent e)
			{
				boolean wasDragging = dragging;
				dragStartScreen = null;
				dragging = false;
				setCursor(hoveredNodeId != null
					? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
					: Cursor.getDefaultCursor());

				if (!wasDragging && SwingUtilities.isLeftMouseButton(e))
				{
					GearProgressionNode hit = hitTest(e.getPoint());
					if (hit != null)
					{
						selectedNodeId = hit.getId();
						repaint();
						if (onNodeSelected != null)
						{
							onNodeSelected.accept(hit);
						}
					}
				}
			}

			@Override
			public void mouseMoved(MouseEvent e)
			{
				GearProgressionNode hit = hitTest(e.getPoint());
				String nextHover = hit != null ? hit.getId() : null;
				if ((nextHover == null && hoveredNodeId != null)
					|| (nextHover != null && !nextHover.equals(hoveredNodeId)))
				{
					hoveredNodeId = nextHover;
					setCursor(hit != null
						? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
						: Cursor.getDefaultCursor());
					if (hit != null)
					{
						GuideLanguage lang = renderConfig != null ? renderConfig.getLanguage() : GuideLanguage.EN;
						GearProgressionState.NodeEvaluation eval = state != null ? state.getEvaluation(hit.getId()) : null;
						setToolTipText(GearProgressionTooltip.buildTooltipHtml(hit, eval, nodesById, lang));
					}
					else
					{
						setToolTipText(null);
					}
					repaint();
				}
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				if (hoveredNodeId != null)
				{
					hoveredNodeId = null;
					setToolTipText(null);
					repaint();
				}
			}

			@Override
			public void mouseWheelMoved(MouseWheelEvent e)
			{
				double factor = e.getPreciseWheelRotation() < 0 ? 1.15 : (1.0 / 1.15);
				zoomAroundScreenPoint(zoom * factor, e.getX(), e.getY());
			}
		};

		addMouseListener(adapter);
		addMouseMotionListener(adapter);
		addMouseWheelListener(adapter);
	}
}
