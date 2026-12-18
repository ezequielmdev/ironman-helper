package com.mootrius.ironmanhelper.gear;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GearProgressionNode
{
	private final String id;
	private final int itemId;
	@Builder.Default
	private final List<Integer> altItemIds = new ArrayList<>();
	private final Integer varbitId;
	private final Integer varbitMinValue;
	private final String name;
	private final GearCategory category;
	private final GearStage stage;
	private final String chapterId;
	private final int chapterNumber;
	private final String chapterTitle;
	private final String primaryStepId;
	private final int stepOrderIndex;
	@Builder.Default
	private final Set<String> relatedStepIds = new LinkedHashSet<>();
	private final String acquisitionMethod;
	private final String location;
	private final String wikiUrl;
	@Builder.Default
	private final Map<String, Integer> skillRequirements = new LinkedHashMap<>();
	@Builder.Default
	private final List<String> questRequirements = new ArrayList<>();
	private final boolean optional;
	private final String alternativeGroup;
	private final String badgeLabel;
	@Builder.Default
	private final List<String> predecessorIds = new ArrayList<>();
	@Builder.Default
	private final List<String> successorIds = new ArrayList<>();

	public boolean isAlternative()
	{
		return alternativeGroup != null && !alternativeGroup.isEmpty();
	}

	public List<Integer> getAllRecognizedItemIds()
	{
		List<Integer> ids = new ArrayList<>();
		if (itemId > 0)
		{
			ids.add(itemId);
		}
		if (altItemIds != null)
		{
			for (Integer alt : altItemIds)
			{
				if (alt != null && alt > 0 && !ids.contains(alt))
				{
					ids.add(alt);
				}
			}
		}
		return Collections.unmodifiableList(ids);
	}
}
