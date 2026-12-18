package com.mootrius.ironmanhelper.overlay;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.guide.StepManager;
import com.mootrius.ironmanhelper.model.GuideStep;
import com.mootrius.ironmanhelper.progress.ProgressManager;
import com.mootrius.ironmanhelper.quest.QuestIntegrationService;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Point;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.input.MouseManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.ImageUtil;

/**
 * Coordinates registration, world map markers, and clean suspension/restoration of all
 * Ironman Helper overlays when alternating with Quest Helper.
 */
@Slf4j
@Singleton
public class IronmanOverlayCoordinator
{
	private final OverlayManager overlayManager;
	private final MouseManager mouseManager;
	private final WorldMapPointManager worldMapPointManager;
	private final IronmanSceneOverlay sceneOverlay;
	private final IronmanMinimapOverlay minimapOverlay;
	private final IronmanHudOverlay hudOverlay;
	private final IronmanHelperConfig config;
	private final ProgressManager progressManager;
	private final StepManager stepManager;
	private final QuestIntegrationService questIntegrationService;

	private BufferedImage mapMarkerIcon;
	private WorldMapPoint activeWorldMapPoint;
	private boolean registered = false;

	@Inject
	public IronmanOverlayCoordinator(
		OverlayManager overlayManager,
		MouseManager mouseManager,
		WorldMapPointManager worldMapPointManager,
		IronmanSceneOverlay sceneOverlay,
		IronmanMinimapOverlay minimapOverlay,
		IronmanHudOverlay hudOverlay,
		IronmanHelperConfig config,
		ProgressManager progressManager,
		StepManager stepManager,
		QuestIntegrationService questIntegrationService)
	{
		this.overlayManager = overlayManager;
		this.mouseManager = mouseManager;
		this.worldMapPointManager = worldMapPointManager;
		this.sceneOverlay = sceneOverlay;
		this.minimapOverlay = minimapOverlay;
		this.hudOverlay = hudOverlay;
		this.config = config;
		this.progressManager = progressManager;
		this.stepManager = stepManager;
		this.questIntegrationService = questIntegrationService;
	}

	public synchronized void startUp()
	{
		if (registered)
		{
			return;
		}
		try
		{
			mapMarkerIcon = ImageUtil.loadImageResource(IronmanOverlayCoordinator.class,
				"/com/mootrius/ironmanhelper/map_marker.png");
		}
		catch (Exception ex)
		{
			log.debug("Could not load map marker icon: {}", ex.getMessage());
		}

		overlayManager.add(sceneOverlay);
		overlayManager.add(minimapOverlay);
		overlayManager.add(hudOverlay);
		if (mouseManager != null)
		{
			mouseManager.registerMouseListener(hudOverlay.getMouseListener());
		}
		registered = true;
		refreshWorldMapMarker();
	}

	public synchronized void shutDown()
	{
		if (!registered)
		{
			return;
		}
		if (mouseManager != null)
		{
			mouseManager.unregisterMouseListener(hudOverlay.getMouseListener());
		}
		overlayManager.remove(sceneOverlay);
		overlayManager.remove(minimapOverlay);
		overlayManager.remove(hudOverlay);
		clearWorldMapMarker();
		registered = false;
	}

	public IronmanHudOverlay getHudOverlay()
	{
		return hudOverlay;
	}

	public synchronized void refreshWorldMapMarker()
	{
		clearWorldMapMarker();
		if (!registered || !config.showWorldMapMarker() || questIntegrationService.shouldSuspendIronmanOverlays())
		{
			return;
		}

		GuideStep step = stepManager.getCurrentStep(progressManager.getActiveProgress());
		if (step == null || step.getCoordinates() == null || mapMarkerIcon == null)
		{
			return;
		}

		WorldPoint rawPoint = step.getCoordinates().toWorldPoint();
		if (rawPoint == null)
		{
			return;
		}
		boolean isSurface = rawPoint.getY() < 6400;
		WorldPoint mapPoint = isSurface
			? new WorldPoint(rawPoint.getX(), rawPoint.getY(), 0)
			: rawPoint;

		String stepTitle = step.getTitle() != null && !step.getTitle().trim().isEmpty()
			? step.getTitle().trim()
			: "Next Step";
		String markerName = "Ironman Helper";

		activeWorldMapPoint = WorldMapPoint.builder()
			.worldPoint(mapPoint)
			.target(isSurface ? mapPoint : null)
			.image(mapMarkerIcon)
			.imagePoint(new Point(mapMarkerIcon.getWidth() / 2, mapMarkerIcon.getHeight()))
			.name(markerName)
			.tooltip("Ironman Helper: " + stepTitle)
			.snapToEdge(true)
			.jumpOnClick(isSurface)
			.build();
		worldMapPointManager.add(activeWorldMapPoint);
	}

	public synchronized WorldMapPoint getActiveWorldMapPoint()
	{
		return activeWorldMapPoint;
	}

	private void clearWorldMapMarker()
	{
		if (activeWorldMapPoint != null && worldMapPointManager != null)
		{
			worldMapPointManager.remove(activeWorldMapPoint);
			activeWorldMapPoint = null;
		}
	}
}
