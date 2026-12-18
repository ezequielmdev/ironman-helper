package com.mootrius.ironmanhelper.gear;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Data;

@Data
public class GearProgressionState
{
	@Data
	@Builder
	public static class NodeEvaluation
	{
		private final String nodeId;
		private final GearAcquisitionState acquisitionState;
		private final boolean requirementsMet;
		private final boolean nextRecommended;
		private final boolean optional;
		private final boolean alternative;
		private final boolean alternativeGroupSatisfied;
		private final GearVisualStatus primaryVisualStatus;

		public boolean isObtained()
		{
			return acquisitionState != null && acquisitionState.isObtained();
		}
	}

	private final Map<String, NodeEvaluation> evaluations = new LinkedHashMap<>();
	private final List<GearProgressionNode> nextRecommendedNodes = new ArrayList<>();
	private int totalGearCount;
	private int obtainedCount;
	private int pendingCount;
	private int optionalCount;
	private int unknownCount;
	private int completionPercent;
	private boolean loggedIn;
	private boolean bankScanned;
	private String characterName = "";

	public NodeEvaluation getEvaluation(String nodeId)
	{
		return evaluations.get(nodeId);
	}

	public Map<String, NodeEvaluation> getEvaluationsView()
	{
		return Collections.unmodifiableMap(evaluations);
	}

	public List<GearProgressionNode> getNextRecommendedNodesView()
	{
		return Collections.unmodifiableList(nextRecommendedNodes);
	}
}
