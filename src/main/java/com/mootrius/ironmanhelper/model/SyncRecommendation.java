package com.mootrius.ironmanhelper.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

@Data
public class SyncRecommendation
{
	private final List<String> verifiedCompletedStepIds = new ArrayList<>();
	private final List<String> potentiallyCompletedStepIds = new ArrayList<>();
	private final List<String> verifiedCompletedQuests = new ArrayList<>();
	private String recommendedStartStepId;
	private String recommendedStartStepTitle;
	private String recommendedChapterTitle;
	private String accountName;
	private int totalStepsAnalyzed;
}
