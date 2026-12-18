package com.mootrius.ironmanhelper.gear;

import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GearGroup
{
	public enum BranchType
	{
		MAIN,
		OPTIONAL,
		ALTERNATIVE
	}

	private final String id;
	private final String title;
	private final GearStage stage;
	private final String chapterId;
	private final int chapterNumber;
	private final int orderIndex;
	private final BranchType branchType;
	private final String badgeLabel;
	private final String anchorMainGroupId;
	@Builder.Default
	private final List<GearProgressionNode> nodes = new ArrayList<>();

	public boolean isBranch()
	{
		return branchType != BranchType.MAIN;
	}
}
