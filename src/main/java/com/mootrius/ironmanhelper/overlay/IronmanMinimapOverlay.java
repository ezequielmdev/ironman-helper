package com.mootrius.ironmanhelper.overlay;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws destination markers and directional edge arrows on the RuneLite minimap.
 * Automatically suspends while Quest Helper handoff is active.
 */
@Singleton
public class IronmanMinimapOverlay extends Overlay
{
	private static final int MINIMAP_RADIUS = 72;

	private final Client client;
	private final IronmanHelperConfig config;
	private final ProgressManager progressManager;
	private final StepManager stepManager;
	private final QuestIntegrationService questIntegrationService;

	@Inject
	public IronmanMinimapOverlay(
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
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (client == null || client.getGameState() != GameState.LOGGED_IN || !config.showMinimapArrow())
		{
			return null;
		}
		if (questIntegrationService.shouldSuspendIronmanOverlays())
		{
			return null;
		}

		GuideStep step = stepManager.getCurrentStep(progressManager.getActiveProgress());
		if (step == null || step.getCoordinates() == null)
		{
			return null;
		}

		Player localPlayer = client.getLocalPlayer();
		if (localPlayer == null)
		{
			return null;
		}

		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		Color color = config.highlightColor();

		WorldPoint dest = step.getCoordinates().toWorldPoint();
		LocalPoint localDest = LocalPoint.fromWorld(client, dest);
		if (localDest != null)
		{
			Point minimapPoint = Perspective.localToMinimap(client, localDest);
			if (minimapPoint != null)
			{
				graphics.setColor(color);
				graphics.fillOval(minimapPoint.getX() - 4, minimapPoint.getY() - 4, 8, 8);
				graphics.setColor(Color.BLACK);
				graphics.drawOval(minimapPoint.getX() - 4, minimapPoint.getY() - 4, 8, 8);
				return null;
			}
		}

		// Destination is off-minimap: draw directional arrow around the player's minimap center
		LocalPoint playerLocal = localPlayer.getLocalLocation();
		Point playerMinimap = playerLocal != null ? Perspective.localToMinimap(client, playerLocal) : null;
		if (playerMinimap == null)
		{
			return null;
		}

		WorldPoint playerWorld = localPlayer.getWorldLocation();
		double dx = dest.getX() - playerWorld.getX();
		double dy = dest.getY() - playerWorld.getY();
		double worldAngle = Math.atan2(dy, dx);
		// Adjust for RuneLite camera yaw (2048 units = 2*PI)
		double cameraAngle = (client.getCameraYaw() / 2048.0) * 2.0 * Math.PI;
		double screenAngle = -(worldAngle + cameraAngle);

		int tipX = (int) Math.round(playerMinimap.getX() + Math.cos(screenAngle) * MINIMAP_RADIUS);
		int tipY = (int) Math.round(playerMinimap.getY() + Math.sin(screenAngle) * MINIMAP_RADIUS);

		drawArrowHead(graphics, tipX, tipY, screenAngle, color);
		return null;
	}

	private void drawArrowHead(Graphics2D g, int tipX, int tipY, double angle, Color color)
	{
		int size = 8;
		int leftX = (int) Math.round(tipX - Math.cos(angle - 0.5) * size);
		int leftY = (int) Math.round(tipY - Math.sin(angle - 0.5) * size);
		int rightX = (int) Math.round(tipX - Math.cos(angle + 0.5) * size);
		int rightY = (int) Math.round(tipY - Math.sin(angle + 0.5) * size);

		Polygon arrow = new Polygon(new int[]{tipX, leftX, rightX}, new int[]{tipY, leftY, rightY}, 3);
		g.setColor(color);
		g.fillPolygon(arrow);
		g.setColor(Color.BLACK);
		g.setStroke(new BasicStroke(1.2f));
		g.drawPolygon(arrow);
	}
}
