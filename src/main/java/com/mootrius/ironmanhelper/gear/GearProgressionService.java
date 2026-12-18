package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.IronmanHelperConfig;
import com.mootrius.ironmanhelper.guide.GuideManager;
import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import java.awt.Color;
import java.awt.Component;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;

/**
 * Central coordinator for the Ironman Helper Gear Progression Map.
 * Manages cached layout/state snapshots, the full-screen map window, PNG exports,
 * and clean shutdown of resources.
 */
@Singleton
public class GearProgressionService
{
	private final GuideManager guideManager;
	private final GearProgressionDataProvider dataProvider;
	private final GearProgressionSyncService syncService;
	private final GearProgressionLayoutEngine layoutEngine;
	private final GearProgressionRenderer renderer;
	private final GearProgressionExporter exporter;
	private final GearSpriteCache spriteCache;
	private final IronmanHelperConfig config;

	private volatile GearProgressionState latestState;
	private volatile GearProgressionLayoutEngine.LayoutResult cachedUnfilteredLayout;
	private volatile String cachedLayoutKey = "";
	private GearProgressionWindow openWindow;
	private Consumer<String> onGoToGuideStep;
	private Consumer<String> onStatusMessage;

	@Inject
	public GearProgressionService(
		GuideManager guideManager,
		GearProgressionDataProvider dataProvider,
		GearProgressionSyncService syncService,
		GearProgressionLayoutEngine layoutEngine,
		GearProgressionRenderer renderer,
		GearProgressionExporter exporter,
		GearSpriteCache spriteCache,
		IronmanHelperConfig config)
	{
		this.guideManager = guideManager;
		this.dataProvider = dataProvider;
		this.syncService = syncService;
		this.layoutEngine = layoutEngine;
		this.renderer = renderer;
		this.exporter = exporter;
		this.spriteCache = spriteCache;
		this.config = config;
	}

	public void setCallbacks(Consumer<String> onGoToGuideStep, Consumer<String> onStatusMessage)
	{
		this.onGoToGuideStep = onGoToGuideStep;
		this.onStatusMessage = onStatusMessage;
	}

	public GearProgressionDataProvider getDataProvider()
	{
		return dataProvider;
	}

	public GearProgressionRenderer getRenderer()
	{
		return renderer;
	}

	public GearSpriteCache getSpriteCache()
	{
		return spriteCache;
	}

	public GearProgressionExporter getExporter()
	{
		return exporter;
	}

	public GearProgressionState refreshState()
	{
		dataProvider.ensureLoaded();
		GearProgressionState state = syncService.evaluate();
		this.latestState = state;
		if (openWindow != null && openWindow.isDisplayable())
		{
			SwingUtilities.invokeLater(() -> {
				if (openWindow != null && openWindow.isDisplayable())
				{
					openWindow.refreshData();
				}
			});
		}
		return state;
	}

	public GearProgressionState getLatestState()
	{
		if (latestState == null)
		{
			return refreshState();
		}
		return latestState;
	}

	public Map<String, GearProgressionNode> getNodesById()
	{
		dataProvider.ensureLoaded();
		Map<String, GearProgressionNode> map = new LinkedHashMap<>();
		for (GearProgressionNode n : dataProvider.getNodes())
		{
			map.put(n.getId(), n);
		}
		return Collections.unmodifiableMap(map);
	}

	public List<GearGroup> getGroups()
	{
		dataProvider.ensureLoaded();
		return dataProvider.getGroups();
	}

	public GearProgressionLayoutEngine.LayoutResult getLayout(GearProgressionFilter filter, GearProgressionState state)
	{
		dataProvider.ensureLoaded();
		GearProgressionLayoutEngine.LayoutOptions opts = buildLayoutOptions();
		if (filter == null || filter.isDefaultUnfiltered())
		{
			String key = guideManager.getGuideVersion() + ":" + dataProvider.getNodes().size()
				+ ":" + opts.getSpriteSize() + ":" + opts.isShowItemNames() + ":" + opts.isShowChapters()
				+ ":" + (config != null ? config.gearShowOptional() : true)
				+ ":" + (config != null ? config.gearShowAlternatives() : true);
			if (cachedUnfilteredLayout != null && key.equals(cachedLayoutKey))
			{
				return cachedUnfilteredLayout;
			}
			GearProgressionFilter defaultFilter = new GearProgressionFilter();
			if (config != null)
			{
				defaultFilter.setShowOptional(config.gearShowOptional());
				defaultFilter.setShowAlternatives(config.gearShowAlternatives());
			}
			GearProgressionLayoutEngine.LayoutResult res = layoutEngine.computeLayout(dataProvider.getGroups(), defaultFilter, state, opts);
			cachedUnfilteredLayout = res;
			cachedLayoutKey = key;
			return res;
		}
		return layoutEngine.computeLayout(dataProvider.getGroups(), filter, state, opts);
	}

	public void invalidateLayoutCache()
	{
		cachedUnfilteredLayout = null;
		cachedLayoutKey = "";
	}

	public GearProgressionLayoutEngine.LayoutOptions buildLayoutOptions()
	{
		return GearProgressionLayoutEngine.LayoutOptions.builder()
			.spriteSize(config != null ? config.gearSpriteSize() : 36)
			.showItemNames(config != null && config.gearShowItemNames())
			.showChapters(config == null || config.gearShowChapters())
			.build();
	}

	public GearProgressionRenderer.RenderConfig buildRenderConfig(GuideLanguage lang)
	{
		return GearProgressionRenderer.RenderConfig.builder()
			.mainPathColor(config != null && config.gearPathColor() != null ? config.gearPathColor() : new Color(205, 36, 36))
			.obtainedColor(config != null && config.gearObtainedColor() != null ? config.gearObtainedColor() : new Color(76, 217, 100))
			.pendingColor(config != null && config.gearPendingColor() != null ? config.gearPendingColor() : new Color(148, 154, 162))
			.nextUpgradeColor(config != null && config.gearNextUpgradeColor() != null ? config.gearNextUpgradeColor() : new Color(245, 197, 66))
			.showChapters(config == null || config.gearShowChapters())
			.showItemNames(config != null && config.gearShowItemNames())
			.showPercentages(config == null || config.gearShowPercentages())
			.highContrast(config != null && config.gearHighContrastMode())
			.personalMode(true)
			.includeCharacterName(false)
			.guideVersion(guideManager.getGuideVersion())
			.language(lang != null ? lang : (config != null ? config.language() : GuideLanguage.EN))
			.build();
	}

	public void openFullMapWindow(GuideLanguage lang, String focusNodeId)
	{
		SwingUtilities.invokeLater(() -> {
			if (openWindow == null || !openWindow.isDisplayable())
			{
				openWindow = new GearProgressionWindow(
					this,
					guideManager,
					config,
					stepId -> {
						if (onGoToGuideStep != null)
						{
							onGoToGuideStep.accept(stepId);
						}
					},
					msg -> {
						if (onStatusMessage != null)
						{
							onStatusMessage.accept(msg);
						}
					}
				);
			}
			openWindow.setLanguage(lang);
			openWindow.refreshData();
			openWindow.setVisible(true);
			openWindow.toFront();
			if (focusNodeId != null)
			{
				openWindow.focusNode(focusNodeId);
			}
		});
	}

	public void exportMapPng(Component parent, GuideLanguage lang)
	{
		GearProgressionState state = getLatestState();
		GearProgressionLayoutEngine.LayoutResult fullLayout = getLayout(null, state);
		GearProgressionRenderer.RenderConfig cfg = buildRenderConfig(lang);
		int defaultScale = config != null ? config.gearDefaultExportScale() : 2;
		exporter.promptAndExport(parent, fullLayout, state, cfg, defaultScale, lang, msg -> {
			if (onStatusMessage != null)
			{
				onStatusMessage.accept(msg);
			}
		});
	}

	public void onLanguageOrConfigChanged(GuideLanguage lang)
	{
		invalidateLayoutCache();
		if (openWindow != null && openWindow.isDisplayable())
		{
			SwingUtilities.invokeLater(() -> {
				if (openWindow != null && openWindow.isDisplayable())
				{
					openWindow.setLanguage(lang);
					openWindow.refreshData();
				}
			});
		}
	}

	public void shutDown()
	{
		exporter.shutDown();
		spriteCache.clear();
		if (openWindow != null)
		{
			GearProgressionWindow win = openWindow;
			openWindow = null;
			SwingUtilities.invokeLater(win::dispose);
		}
	}
}
