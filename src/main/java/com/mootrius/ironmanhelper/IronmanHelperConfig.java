package com.mootrius.ironmanhelper;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup("mootriusironmanhelper")
public interface IronmanHelperConfig extends Config
{
	@ConfigSection(
		name = "Quest Helper Integration",
		description = "Automatic handoff and synchronization with Quest Helper",
		position = 0
	)
	String questSection = "questSection";

	@ConfigSection(
		name = "Overlays & Visuals",
		description = "Customize world, minimap, world map, and HUD overlays",
		position = 1
	)
	String overlaySection = "overlaySection";

	@ConfigSection(
		name = "Progression & Preparation",
		description = "Auto-advancement, preparation lookahead, and UI preferences",
		position = 2
	)
	String progressionSection = "progressionSection";

	@ConfigSection(
		name = "Gear Progression Map",
		description = "Customize colors, visibility, sprites, zoom, and PNG export for the Gear Progression Map",
		position = 3,
		closedByDefault = true
	)
	String gearSection = "gearSection";

	// --- Quest Helper Integration ---

	@ConfigItem(
		keyName = "autoLaunchQuestHelper",
		name = "Auto-launch Quest Helper",
		description = "Automatically send a PluginMessage (PR #2756) to start Quest Helper when reaching an incomplete quest or diary step",
		section = questSection,
		position = 0
	)
	default boolean autoLaunchQuestHelper()
	{
		return true;
	}

	@ConfigItem(
		keyName = "suspendOverlaysDuringQuest",
		name = "Suspend overlays during quest",
		description = "Temporarily hide Ironman Helper overlays while Quest Helper is active to prevent visual conflicts",
		section = questSection,
		position = 1
	)
	default boolean suspendOverlaysDuringQuest()
	{
		return true;
	}

	@ConfigItem(
		keyName = "autoReopenPanelAfterQuest",
		name = "Reopen Ironman panel after quest",
		description = "Automatically switch back to the Ironman Helper sidebar panel when a tracked quest finishes",
		section = questSection,
		position = 2
	)
	default boolean autoReopenPanelAfterQuest()
	{
		return true;
	}

	@ConfigItem(
		keyName = "copyQuestNameOnFallback",
		name = "Copy quest name in Assisted mode",
		description = "Copy the exact Quest Helper name to the clipboard when running an official Quest Helper release without PR #2756",
		section = questSection,
		position = 3
	)
	default boolean copyQuestNameOnFallback()
	{
		return true;
	}

	// --- Overlays & Visuals ---

	@ConfigItem(
		keyName = "showWorldHighlights",
		name = "Show NPC, object & tile highlights",
		description = "Highlight relevant NPCs, objects, items, and destination tiles in the game world",
		section = overlaySection,
		position = 0
	)
	default boolean showWorldHighlights()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showMinimapArrow",
		name = "Show minimap destination & arrow",
		description = "Display destination markers and directional arrows on the minimap",
		section = overlaySection,
		position = 1
	)
	default boolean showMinimapArrow()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showWorldMapMarker",
		name = "Show world map marker",
		description = "Place a marker on the RuneLite World Map for the current step destination",
		section = overlaySection,
		position = 2
	)
	default boolean showWorldMapMarker()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showHudOverlay",
		name = "Show compact in-game HUD",
		description = "Display a compact in-game overlay box showing the active step objective and distance",
		section = overlaySection,
		position = 3
	)
	default boolean showHudOverlay()
	{
		return true;
	}

	@Range(min = 70, max = 150)
	@ConfigItem(
		keyName = "hudScalePercent",
		name = "In-game HUD size (%)",
		description = "Scale the in-game HUD overlay from 70% (smaller) to 150% (larger). You can also use the - / + buttons directly on the HUD.",
		section = overlaySection,
		position = 4
	)
	default int hudScalePercent()
	{
		return 100;
	}

	@Alpha
	@ConfigItem(
		keyName = "highlightColor",
		name = "Primary highlight color",
		description = "Color used for NPC, object, tile, and arrow highlights",
		section = overlaySection,
		position = 5
	)
	default Color highlightColor()
	{
		return new Color(0, 210, 220, 220);
	}

	@Alpha
	@ConfigItem(
		keyName = "fillColor",
		name = "Tile/object fill color",
		description = "Translucent fill color for highlighted tiles and objects",
		section = overlaySection,
		position = 6
	)
	default Color fillColor()
	{
		return new Color(0, 210, 220, 45);
	}

	@Alpha
	@ConfigItem(
		keyName = "npcHighlightColor",
		name = "NPC highlight color",
		description = "Color used to highlight relevant NPCs for the current step",
		section = overlaySection,
		position = 7
	)
	default Color npcHighlightColor()
	{
		return new Color(255, 215, 0, 225);
	}

	// --- Progression & Preparation ---

	@ConfigItem(
		keyName = "autoAdvanceCompletedSteps",
		name = "Auto-advance verified steps",
		description = "Automatically mark steps complete and advance when completion is provably confirmed by RuneLite APIs",
		section = progressionSection,
		position = 0
	)
	default boolean autoAdvanceCompletedSteps()
	{
		return true;
	}

	@Range(min = 1, max = 25)
	@ConfigItem(
		keyName = "preparationLookaheadSteps",
		name = "Preparation lookahead steps",
		description = "Number of upcoming steps analyzed in the Preparation tab (1 to 25)",
		section = progressionSection,
		position = 1
	)
	default int preparationLookaheadSteps()
	{
		return 8;
	}

	@ConfigItem(
		keyName = "compactMode",
		name = "Compact sidebar mode",
		description = "Use a condensed layout in the Ironman Helper sidebar panel",
		section = progressionSection,
		position = 2
	)
	default boolean compactMode()
	{
		return false;
	}

	@ConfigItem(
		keyName = "language",
		name = "Guide language",
		description = "UI & instruction language (English, Español, Português BR, Deutsch, Français, Nederlands, 日本語). OSRS items, quests, skills, and locations remain in official English.",
		section = progressionSection,
		position = 3
	)
	default GuideLanguage language()
	{
		return GuideLanguage.PT_BR;
	}

	// --- Gear Progression Map ---

	@ConfigItem(
		keyName = "gearPathColor",
		name = "Main path color",
		description = "Color of the serpentine main progression path on the Gear Map",
		section = gearSection,
		position = 0
	)
	default Color gearPathColor()
	{
		return new Color(205, 36, 36);
	}

	@ConfigItem(
		keyName = "gearObtainedColor",
		name = "Obtained gear color",
		description = "Highlight color for obtained equipment slots",
		section = gearSection,
		position = 1
	)
	default Color gearObtainedColor()
	{
		return new Color(76, 217, 100);
	}

	@ConfigItem(
		keyName = "gearPendingColor",
		name = "Pending gear color",
		description = "Border color for pending equipment slots",
		section = gearSection,
		position = 2
	)
	default Color gearPendingColor()
	{
		return new Color(148, 154, 162);
	}

	@ConfigItem(
		keyName = "gearNextUpgradeColor",
		name = "Next upgrade color",
		description = "Highlight color for recommended next gear upgrades",
		section = gearSection,
		position = 3
	)
	default Color gearNextUpgradeColor()
	{
		return new Color(245, 197, 66);
	}

	@ConfigItem(
		keyName = "gearShowOptional",
		name = "Show optional gear",
		description = "Display optional gear branches on the Gear Progression Map",
		section = gearSection,
		position = 4
	)
	default boolean gearShowOptional()
	{
		return true;
	}

	@ConfigItem(
		keyName = "gearShowAlternatives",
		name = "Show alternative gear",
		description = "Display alternative (Either / Or) gear groups on the Gear Progression Map",
		section = gearSection,
		position = 5
	)
	default boolean gearShowAlternatives()
	{
		return true;
	}

	@Range(min = 24, max = 56)
	@ConfigItem(
		keyName = "gearSpriteSize",
		name = "Gear sprite size (px)",
		description = "Sprite size in pixels for equipment icons on the Gear Map (24-56)",
		section = gearSection,
		position = 6
	)
	default int gearSpriteSize()
	{
		return 36;
	}

	@ConfigItem(
		keyName = "gearShowItemNames",
		name = "Show item names on map",
		description = "Display item names beneath icons on the Gear Progression Map",
		section = gearSection,
		position = 7
	)
	default boolean gearShowItemNames()
	{
		return false;
	}

	@ConfigItem(
		keyName = "gearShowChapters",
		name = "Show chapter headers",
		description = "Display chapter headers inside gear groups on the map",
		section = gearSection,
		position = 8
	)
	default boolean gearShowChapters()
	{
		return true;
	}

	@ConfigItem(
		keyName = "gearShowPercentages",
		name = "Show gear percentage",
		description = "Display gear completion count and percentage in the map header",
		section = gearSection,
		position = 9
	)
	default boolean gearShowPercentages()
	{
		return true;
	}

	@ConfigItem(
		keyName = "gearAutoRefresh",
		name = "Auto-refresh gear states",
		description = "Automatically refresh Gear Progression Map states when inventory, bank, skills, or quests change",
		section = gearSection,
		position = 10
	)
	default boolean gearAutoRefresh()
	{
		return true;
	}

	@Range(min = 30, max = 200)
	@ConfigItem(
		keyName = "gearInitialZoomPercent",
		name = "Initial zoom (%)",
		description = "Default zoom percentage when clicking Reset View in the Gear Map window",
		section = gearSection,
		position = 11
	)
	default int gearInitialZoomPercent()
	{
		return 100;
	}

	@Range(min = 1, max = 4)
	@ConfigItem(
		keyName = "gearDefaultExportScale",
		name = "Default PNG export scale",
		description = "Default resolution multiplier (1x to 4x) when exporting the Gear Map as PNG",
		section = gearSection,
		position = 12
	)
	default int gearDefaultExportScale()
	{
		return 2;
	}

	@ConfigItem(
		keyName = "gearHighContrastMode",
		name = "High contrast mode",
		description = "Increase visual contrast on the Gear Progression Map for readability",
		section = gearSection,
		position = 13
	)
	default boolean gearHighContrastMode()
	{
		return false;
	}
}
