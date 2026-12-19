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
	public static final int CURRENT_GEAR_HISTORY_VERSION = 2;

	@Builder.Default
	private int dataVersion = CURRENT_DATA_VERSION;

	// Defaults to 0 so legacy v1.0.1 profiles lacking this field migrate cleanly once on bank scan
	@Builder.Default
	private int gearHistoryVersion = 0;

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
	private Set<String> previouslyObtainedGearIds = new LinkedHashSet<>();

	@Builder.Default
	private Map<String, Long> gearObtainedEpochMs = new LinkedHashMap<>();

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

	public Set<String> getPreviouslyObtainedGearIdsSafe()
	{
		if (previouslyObtainedGearIds == null)
		{
			previouslyObtainedGearIds = new LinkedHashSet<>();
		}
		return previouslyObtainedGearIds;
	}

	public Map<String, Long> getGearObtainedEpochMsSafe()
	{
		if (gearObtainedEpochMs == null)
		{
			gearObtainedEpochMs = new LinkedHashMap<>();
		}
		return gearObtainedEpochMs;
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
