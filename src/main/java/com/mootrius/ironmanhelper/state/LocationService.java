package com.mootrius.ironmanhelper.state;

import com.mootrius.ironmanhelper.model.StepCoordinate;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;

/**
 * Provides player location and distance helpers via official RuneLite WorldPoint API.
 */
@Singleton
public class LocationService
{
	private final Client client;
	private volatile WorldPoint lastKnownLocation;

	@Inject
	public LocationService(Client client)
	{
		this.client = client;
	}

	public WorldPoint refreshLocation()
	{
		if (client == null)
		{
			return lastKnownLocation;
		}
		Player local = client.getLocalPlayer();
		if (local != null)
		{
			lastKnownLocation = local.getWorldLocation();
		}
		return lastKnownLocation;
	}

	public WorldPoint getLastKnownLocation()
	{
		return lastKnownLocation;
	}

	public void clear()
	{
		lastKnownLocation = null;
	}

	public int distanceTo(StepCoordinate target)
	{
		WorldPoint player = lastKnownLocation;
		if (player == null || target == null)
		{
			return -1;
		}
		WorldPoint dest = target.toWorldPoint();
		if (player.getPlane() != dest.getPlane())
		{
			return player.distanceTo2D(dest);
		}
		return player.distanceTo(dest);
	}

	public boolean isWithinTiles(StepCoordinate target, int maxDistance)
	{
		int dist = distanceTo(target);
		return dist >= 0 && dist <= maxDistance;
	}

	public boolean isAtPlaneWithinTiles(StepCoordinate target, int maxDistance)
	{
		WorldPoint player = lastKnownLocation;
		if (player == null || target == null)
		{
			return false;
		}
		WorldPoint dest = target.toWorldPoint();
		return player.getPlane() == dest.getPlane() && player.distanceTo(dest) <= maxDistance;
	}
}
