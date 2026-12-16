package com.mootrius.ironmanhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestHandoffState
{
	private boolean active;
	private String integrationMode;
	private String stepId;
	private String returnStepId;
	private String questEnumName;
	private String diaryVarbitName;
	private String questHelperDisplayName;
	private long startedAtEpochMs;
	private boolean confirmedByQuestHelper;
	private boolean overlaysSuspended;
	private String statusMessage;

	public static QuestHandoffState inactive()
	{
		return QuestHandoffState.builder()
			.active(false)
			.overlaysSuspended(false)
			.confirmedByQuestHelper(false)
			.build();
	}
}
