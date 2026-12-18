package com.mootrius.ironmanhelper.gear;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class GearProgressionEdge
{
	public enum EdgeType
	{
		MAIN_PATH,
		OPTIONAL_BRANCH,
		ALTERNATIVE_BRANCH,
		UPGRADE_LINK
	}

	private final String fromId;
	private final String toId;
	private final EdgeType type;
	private final String label;
}
