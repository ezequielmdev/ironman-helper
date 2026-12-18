package com.mootrius.ironmanhelper.gear;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
public class GearCoverageReport
{
	@Data
	@AllArgsConstructor
	public static class ExcludedEntry
	{
		private final String stepId;
		private final int itemId;
		private final String name;
		private final String reason;
	}

	@Data
	@AllArgsConstructor
	public static class DeduplicatedEntry
	{
		private final String canonicalNodeId;
		private final String name;
		private final String mergedFromStepId;
	}

	private int totalCandidatesScanned;
	private int representedGearCount;
	private final List<DeduplicatedEntry> deduplicatedItems = new ArrayList<>();
	private final List<ExcludedEntry> excludedItems = new ArrayList<>();
	private final List<String> invalidItemIdEntries = new ArrayList<>();
	private final List<String> missingMethodEntries = new ArrayList<>();

	public String toSummaryText()
	{
		StringBuilder sb = new StringBuilder();
		sb.append("Gear Coverage Report:\n");
		sb.append("  Candidates scanned: ").append(totalCandidatesScanned).append('\n');
		sb.append("  Represented gear nodes: ").append(representedGearCount).append('\n');
		sb.append("  Deduplicated entries: ").append(deduplicatedItems.size()).append('\n');
		sb.append("  Excluded non-gear items: ").append(excludedItems.size()).append('\n');
		sb.append("  Invalid item IDs: ").append(invalidItemIdEntries.size()).append('\n');
		sb.append("  Missing acquisition methods: ").append(missingMethodEntries.size()).append('\n');
		for (ExcludedEntry ex : excludedItems)
		{
			sb.append("    [EXCLUDED] ").append(ex.getStepId())
				.append(" | ").append(ex.getName())
				.append(" (id=").append(ex.getItemId()).append(") -> ")
				.append(ex.getReason()).append('\n');
		}
		return sb.toString();
	}
}
