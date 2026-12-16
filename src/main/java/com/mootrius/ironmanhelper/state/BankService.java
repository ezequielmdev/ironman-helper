package com.mootrius.ironmanhelper.state;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Singleton;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;

/**
 * Tracks bank contents observed during the current active login session.
 * Never persists or assumes stale bank data across logins or account switches.
 */
@Singleton
public class BankService
{
	private static final long BANK_FRESHNESS_WINDOW_MS = 15L * 60L * 1000L; // 15 minutes

	private volatile Map<Integer, Integer> observedBankCounts = Collections.emptyMap();
	private volatile long lastObservedEpochMs = 0L;
	private volatile boolean observedThisSession = false;

	public void updateFromBankContainer(ItemContainer bankContainer)
	{
		if (bankContainer == null)
		{
			return;
		}
		Map<Integer, Integer> counts = new HashMap<>();
		for (Item item : bankContainer.getItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				counts.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		this.observedBankCounts = counts;
		this.lastObservedEpochMs = System.currentTimeMillis();
		this.observedThisSession = true;
	}

	/**
	 * Clears observed bank state on logout, world hop account switch, or shutdown
	 * so stale bank data is never treated as authoritative.
	 */
	public void invalidate()
	{
		this.observedBankCounts = Collections.emptyMap();
		this.lastObservedEpochMs = 0L;
		this.observedThisSession = false;
	}

	public boolean isBankFresh()
	{
		if (!observedThisSession || lastObservedEpochMs <= 0L)
		{
			return false;
		}
		return (System.currentTimeMillis() - lastObservedEpochMs) <= BANK_FRESHNESS_WINDOW_MS;
	}

	public boolean hasObservedThisSession()
	{
		return observedThisSession;
	}

	public long getLastObservedEpochMs()
	{
		return lastObservedEpochMs;
	}

	public int getObservedCount(int itemId)
	{
		if (!isBankFresh() || itemId <= 0)
		{
			return 0;
		}
		return observedBankCounts.getOrDefault(itemId, 0);
	}

	public boolean hasObservedItems()
	{
		return isBankFresh() && !observedBankCounts.isEmpty();
	}
}
