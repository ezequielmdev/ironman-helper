package com.mootrius.ironmanhelper.gear;

import java.util.Locale;
import lombok.Data;

@Data
public class GearProgressionFilter
{
	public enum QuickFilter
	{
		ALL("gear.filter.all"),
		OBTAINED("gear.filter.obtained"),
		MISSING("gear.filter.missing"),
		UNKNOWN("gear.filter.unknown"),
		NEXT_UPGRADES("gear.filter.next"),
		MELEE("gear.cat.melee"),
		RANGED("gear.cat.ranged"),
		MAGIC("gear.cat.magic"),
		SLAYER("gear.cat.slayer"),
		SKILLING("gear.cat.skilling"),
		UTILITY("gear.cat.utility"),
		OPTIONAL("gear.filter.optional"),
		ALTERNATIVES("gear.filter.alternatives"),
		EARLY_GAME("gear.stage.early"),
		MID_GAME("gear.stage.mid"),
		LATE_GAME("gear.stage.late"),
		END_GAME("gear.stage.end");

		private final String i18nKey;

		QuickFilter(String i18nKey)
		{
			this.i18nKey = i18nKey;
		}

		public String getI18nKey()
		{
			return i18nKey;
		}
	}

	private String searchQuery = "";
	private QuickFilter quickFilter = QuickFilter.ALL;
	private Integer chapterFilter = null;
	private boolean showOptional = true;
	private boolean showAlternatives = true;

	public boolean matches(GearProgressionNode node, GearProgressionState.NodeEvaluation eval)
	{
		if (node == null)
		{
			return false;
		}
		if (!showOptional && node.isOptional() && quickFilter != QuickFilter.OPTIONAL)
		{
			return false;
		}
		if (!showAlternatives && node.isAlternative() && quickFilter != QuickFilter.ALTERNATIVES)
		{
			return false;
		}
		if (chapterFilter != null && node.getChapterNumber() != chapterFilter)
		{
			return false;
		}
		if (searchQuery != null && !searchQuery.trim().isEmpty())
		{
			String q = searchQuery.trim().toLowerCase(Locale.ROOT);
			boolean hit = contains(node.getName(), q)
				|| contains(node.getLocation(), q)
				|| contains(node.getAcquisitionMethod(), q)
				|| contains(node.getChapterTitle(), q)
				|| String.valueOf(node.getItemId()).equals(q);
			if (!hit)
			{
				return false;
			}
		}

		if (quickFilter == null || quickFilter == QuickFilter.ALL)
		{
			return true;
		}

		switch (quickFilter)
		{
			case OBTAINED:
				return eval != null && eval.isObtained();
			case MISSING:
				return eval == null || (!eval.isObtained() && eval.getAcquisitionState() != GearAcquisitionState.UNKNOWN);
			case UNKNOWN:
				return eval != null && eval.getAcquisitionState() == GearAcquisitionState.UNKNOWN;
			case NEXT_UPGRADES:
				return eval != null && eval.isNextRecommended();
			case MELEE:
				return node.getCategory() == GearCategory.MELEE;
			case RANGED:
				return node.getCategory() == GearCategory.RANGED;
			case MAGIC:
				return node.getCategory() == GearCategory.MAGIC;
			case SLAYER:
				return node.getCategory() == GearCategory.SLAYER;
			case SKILLING:
				return node.getCategory() == GearCategory.SKILLING;
			case UTILITY:
				return node.getCategory() == GearCategory.UTILITY;
			case OPTIONAL:
				return node.isOptional();
			case ALTERNATIVES:
				return node.isAlternative();
			case EARLY_GAME:
				return node.getStage() == GearStage.EARLY_GAME;
			case MID_GAME:
				return node.getStage() == GearStage.MID_GAME;
			case LATE_GAME:
				return node.getStage() == GearStage.LATE_GAME;
			case END_GAME:
				return node.getStage() == GearStage.END_GAME;
			default:
				return true;
		}
	}

	public boolean isDefaultUnfiltered()
	{
		return (searchQuery == null || searchQuery.trim().isEmpty())
			&& (quickFilter == null || quickFilter == QuickFilter.ALL)
			&& chapterFilter == null
			&& showOptional
			&& showAlternatives;
	}

	private static boolean contains(String haystack, String needle)
	{
		return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needle);
	}
}
