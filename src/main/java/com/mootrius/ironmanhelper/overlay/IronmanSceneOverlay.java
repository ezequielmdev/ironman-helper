package com.mootrius.ironmanhelper.overlay;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.Tile;
import net.runelite.api.WallObject;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/**
 * Renders world highlights for the active Mootrius Ironman Helper step:
 * destination tile marker, relevant NPCs, relevant objects/doors/stalls, and directional arrow.
 * Automatically suspends rendering whenever Quest Helper handoff is active.
 */
@Singleton
public class IronmanSceneOverlay extends Overlay
{
	private static final int MAX_OBJECT_SCAN_RADIUS = 18;

	private final Client client;
	private final IronmanHelperConfig config;
	private final ProgressManager progressManager;
	private final StepManager stepManager;
	private final QuestIntegrationService questIntegrationService;

	@Inject
	public IronmanSceneOverlay(
		Client client,
		IronmanHelperConfig config,
		ProgressManager progressManager,
		StepManager stepManager,
		QuestIntegrationService questIntegrationService)
	{
		this.client = client;
		this.config = config;
		this.progressManager = progressManager;
		this.stepManager = stepManager;
		this.questIntegrationService = questIntegrationService;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (client == null || client.getGameState() != GameState.LOGGED_IN || !config.showWorldHighlights())
		{
			return null;
		}
		if (questIntegrationService.shouldSuspendIronmanOverlays())
		{
			return null;
		}

		GuideStep step = stepManager.getCurrentStep(progressManager.getActiveProgress());
		if (step == null)
		{
			return null;
		}

		renderDestinationTile(graphics, step);
		renderRelevantNpcs(graphics, step.getNpcsOrEmpty());
		renderRelevantObjects(graphics, step.getObjectsOrEmpty());
		return null;
	}

	private void renderDestinationTile(Graphics2D graphics, GuideStep step)
	{
		if (step.getCoordinates() == null)
		{
			return;
		}
		WorldPoint dest = step.getCoordinates().toWorldPoint();
		if (dest.getPlane() != client.getPlane())
		{
			return;
		}
		LocalPoint localDest = LocalPoint.fromWorld(client, dest);
		if (localDest == null)
		{
			return;
		}
		Polygon poly = Perspective.getCanvasTilePoly(client, localDest);
		if (poly != null)
		{
			OverlayUtil.renderPolygon(graphics, poly, config.highlightColor(), config.fillColor(), new BasicStroke(2f));
			String label = step.getLocation() != null ? step.getLocation() : "Objective";
			Point textPt = Perspective.getCanvasTextLocation(client, graphics, localDest, label, 30);
			if (textPt != null)
			{
				OverlayUtil.renderTextLocation(graphics, textPt, label, config.highlightColor());
			}
		}
	}

	private void renderRelevantNpcs(Graphics2D graphics, List<String> targetNpcs)
	{
		if (targetNpcs.isEmpty())
		{
			return;
		}
		Color npcColor = config.npcHighlightColor();
		for (NPC npc : client.getNpcs())
		{
			if (npc == null || npc.getName() == null)
			{
				continue;
			}
			if (matchesAny(npc.getName(), targetNpcs))
			{
				Shape hull = npc.getConvexHull();
				if (hull != null)
				{
					graphics.setColor(npcColor);
					graphics.setStroke(new BasicStroke(2f));
					graphics.draw(hull);
				}
				Point textLocation = npc.getCanvasTextLocation(graphics, npc.getName(), npc.getLogicalHeight() + 30);
				if (textLocation != null)
				{
					OverlayUtil.renderTextLocation(graphics, textLocation, npc.getName(), npcColor);
				}
			}
		}
	}

	private void renderRelevantObjects(Graphics2D graphics, List<String> targetObjects)
	{
		if (targetObjects.isEmpty() || client.getLocalPlayer() == null)
		{
			return;
		}
		Tile[][][] tiles = client.getScene().getTiles();
		int plane = client.getPlane();
		if (tiles == null || plane < 0 || plane >= tiles.length)
		{
			return;
		}
		LocalPoint playerLocal = client.getLocalPlayer().getLocalLocation();
		if (playerLocal == null)
		{
			return;
		}
		int px = playerLocal.getSceneX();
		int py = playerLocal.getSceneY();
		int minX = Math.max(0, px - MAX_OBJECT_SCAN_RADIUS);
		int maxX = Math.min(tiles[plane].length - 1, px + MAX_OBJECT_SCAN_RADIUS);
		int minY = Math.max(0, py - MAX_OBJECT_SCAN_RADIUS);
		int maxY = Math.min(tiles[plane][0].length - 1, py + MAX_OBJECT_SCAN_RADIUS);

		Color border = config.highlightColor();
		Color fill = config.fillColor();

		for (int x = minX; x <= maxX; x++)
		{
			for (int y = minY; y <= maxY; y++)
			{
				Tile tile = tiles[plane][x][y];
				if (tile == null)
				{
					continue;
				}
				for (GameObject obj : tile.getGameObjects())
				{
					if (obj == null)
					{
						continue;
					}
					ObjectComposition comp = client.getObjectDefinition(obj.getId());
					if (comp != null && comp.getName() != null && matchesAny(comp.getName(), targetObjects))
					{
						Shape clickbox = obj.getClickbox();
						if (clickbox != null)
						{
							graphics.setColor(fill);
							graphics.fill(clickbox);
							graphics.setColor(border);
							graphics.setStroke(new BasicStroke(2f));
							graphics.draw(clickbox);
						}
					}
				}
				WallObject wall = tile.getWallObject();
				if (wall != null)
				{
					ObjectComposition comp = client.getObjectDefinition(wall.getId());
					if (comp != null && comp.getName() != null && matchesAny(comp.getName(), targetObjects))
					{
						Shape clickbox = wall.getClickbox();
						if (clickbox != null)
						{
							graphics.setColor(border);
							graphics.setStroke(new BasicStroke(2f));
							graphics.draw(clickbox);
						}
					}
				}
			}
		}
	}

	private boolean matchesAny(String actualName, List<String> targets)
	{
		String lower = actualName.toLowerCase(Locale.ROOT);
		for (String target : targets)
		{
			if (target != null && !target.isEmpty() && lower.contains(target.toLowerCase(Locale.ROOT)))
			{
				return true;
			}
		}
		return false;
	}
}
