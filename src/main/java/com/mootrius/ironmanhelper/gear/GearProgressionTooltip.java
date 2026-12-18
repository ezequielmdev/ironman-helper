package com.mootrius.ironmanhelper.gear;

import com.mootrius.ironmanhelper.i18n.GuideLanguage;
import com.mootrius.ironmanhelper.i18n.LanguageService;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Builds rich, localized HTML tooltips for hovered gear items in the Gear Progression Map.
 */
public final class GearProgressionTooltip
{
	private GearProgressionTooltip()
	{
	}

	public static String buildTooltipHtml(
		GearProgressionNode node,
		GearProgressionState.NodeEvaluation eval,
		Map<String, GearProgressionNode> allNodesById,
		GuideLanguage lang)
	{
		if (node == null)
		{
			return null;
		}
		StringBuilder sb = new StringBuilder();
		sb.append("<html><body style='width:255px;padding:4px;font-family:sans-serif;font-size:11px;'>");
		sb.append("<b style='color:#ffdc64;font-size:12px;'>").append(esc(node.getName())).append("</b>");
		sb.append(" <span style='color:#9aa0a6;'>(#").append(node.getItemId()).append(")</span><br/>");

		// Category & Stage & Badges
		sb.append("<span style='color:#8ad4f5;'>")
			.append(esc(LanguageService.t(lang, node.getCategory().getI18nKey())))
			.append(" • ")
			.append(esc(LanguageService.t(lang, node.getStage().getI18nKey())))
			.append("</span>");
		if (node.getBadgeLabel() != null && !node.getBadgeLabel().isEmpty())
		{
			sb.append(" <span style='color:#e0b0ff;'>[").append(esc(node.getBadgeLabel())).append("]</span>");
		}
		sb.append("<br/>");

		// Status
		if (eval != null)
		{
			String statusText = LanguageService.t(lang, eval.getAcquisitionState().getI18nKey());
			String color = eval.isObtained() ? "#5ad773"
				: (eval.isNextRecommended() ? "#f5c542"
				: (!eval.isRequirementsMet() ? "#eb5f5f" : "#c8ccd0"));
			sb.append("<b>").append(esc(LanguageService.t(lang, "gear.tt.status"))).append("</b> ")
				.append("<span style='color:").append(color).append(";'>")
				.append(esc(eval.getPrimaryVisualStatus().getSymbol())).append(" ")
				.append(esc(statusText)).append("</span><br/>");
		}

		// Chapter & Step
		sb.append("<b>").append(esc(LanguageService.t(lang, "gear.tt.chapter"))).append("</b> ")
			.append(esc(LanguageService.t(lang, "cap"))).append(" ").append(node.getChapterNumber())
			.append(" — ").append(esc(node.getChapterTitle())).append("<br/>");

		// Acquisition Method
		sb.append("<b>").append(esc(LanguageService.t(lang, "gear.tt.method"))).append("</b> ")
			.append(esc(node.getAcquisitionMethod())).append("<br/>");

		// Requirements
		if (!node.getSkillRequirements().isEmpty() || !node.getQuestRequirements().isEmpty())
		{
			sb.append("<b>").append(esc(LanguageService.t(lang, "requirements"))).append("</b> ");
			StringBuilder reqSb = new StringBuilder();
			for (Map.Entry<String, Integer> sk : node.getSkillRequirements().entrySet())
			{
				if (reqSb.length() > 0)
				{
					reqSb.append(", ");
				}
				reqSb.append(sk.getValue()).append(" ").append(formatSkill(sk.getKey()));
			}
			for (String q : node.getQuestRequirements())
			{
				if (reqSb.length() > 0)
				{
					reqSb.append(", ");
				}
				reqSb.append(q);
			}
			sb.append(esc(reqSb.toString())).append("<br/>");
		}

		// Upgrade chain (previous -> next)
		if (allNodesById != null)
		{
			if (!node.getPredecessorIds().isEmpty())
			{
				String prevNames = joinNames(node.getPredecessorIds(), allNodesById);
				if (!prevNames.isEmpty())
				{
					sb.append("<b>").append(esc(LanguageService.t(lang, "gear.tt.prev"))).append("</b> ")
						.append(esc(prevNames)).append("<br/>");
				}
			}
			if (!node.getSuccessorIds().isEmpty())
			{
				String nextNames = joinNames(node.getSuccessorIds(), allNodesById);
				if (!nextNames.isEmpty())
				{
					sb.append("<b>").append(esc(LanguageService.t(lang, "gear.tt.next"))).append("</b> ")
						.append("<span style='color:#ffdc64;'>").append(esc(nextNames)).append("</span><br/>");
				}
			}
		}

		sb.append("<i style='color:#a0a6ad;'>").append(esc(LanguageService.t(lang, "gear.tt.click_hint"))).append("</i>");
		sb.append("</body></html>");
		return sb.toString();
	}

	private static String joinNames(List<String> ids, Map<String, GearProgressionNode> map)
	{
		return ids.stream()
			.map(map::get)
			.filter(n -> n != null)
			.map(GearProgressionNode::getName)
			.collect(Collectors.joining(", "));
	}

	private static String formatSkill(String raw)
	{
		if (raw == null || raw.isEmpty())
		{
			return "";
		}
		String lower = raw.toLowerCase();
		return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
	}

	private static String esc(String s)
	{
		if (s == null)
		{
			return "";
		}
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
