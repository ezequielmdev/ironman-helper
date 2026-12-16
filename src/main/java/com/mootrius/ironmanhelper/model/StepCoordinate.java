package com.mootrius.ironmanhelper.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import net.runelite.api.coords.WorldPoint;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StepCoordinate
{
	private int x;
	private int y;
	private int plane;

	public WorldPoint toWorldPoint()
	{
		return new WorldPoint(x, y, plane);
	}

	public String format()
	{
		return "(" + x + ", " + y + ", plane " + plane + ")";
	}
}
