package com.mootrius.ironmanhelper.model;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountProgress
{
	public static final int CURRENT_DATA_VERSION = 1;

	@Builder.Default
	private int dataVersion = CURRENT_DATA_VERSION;

	private String guideVersion;
	private String profileKey;
	private String characterName;
	private long lastUpdatedEpochMs;
	private String currentChapterId;
	private String currentStepId;

	@Builder.Default
	private Set<String> completedStepIds = new LinkedHashSet<>();

	@Builder.Default
	private Set<String> skippedStepIds = new LinkedHashSet<>();

	@Builder.Default
	private Map<String, Set<String>> completedSubObjectives = new LinkedHashMap<>();

	@Builder.Default
	private QuestHandoffState questHandoffState = QuestHandoffState.inactive();

	private boolean syncedInitially;

	public Set<String> getCompletedStepIdsSafe()
	{
		if (completedStepIds == null)
		{
			completedStepIds = new LinkedHashSet<>();
		}
		return completedStepIds;
	}

	public Set<String> getSkippedStepIdsSafe()
	{
		if (skippedStepIds == null)
		{
			skippedStepIds = new LinkedHashSet<>();
		}
		return skippedStepIds;
	}

	public Map<String, Set<String>> getCompletedSubObjectivesSafe()
	{
		if (completedSubObjectives == null)
		{
			completedSubObjectives = new LinkedHashMap<>();
		}
		return completedSubObjectives;
	}

	public QuestHandoffState getQuestHandoffStateSafe()
	{
		if (questHandoffState == null)
		{
			questHandoffState = QuestHandoffState.inactive();
		}
		return questHandoffState;
	}
}
