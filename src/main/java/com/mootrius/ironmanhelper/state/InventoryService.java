package com.mootrius.ironmanhelper.state;

import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;

/**
 * Reads live player inventory and worn equipment counts from RuneLite's official ItemContainer API.
 * Must be queried on the RuneLite client thread when reading directly, or via cached snapshot.
 */
@Singleton
public class InventoryService
{
	private final Client client;
	private volatile Map<Integer, Integer> inventoryCounts = new HashMap<>();
	private volatile Map<Integer, Integer> equipmentCounts = new HashMap<>();
	private volatile boolean inventoryObserved = false;

	@Inject
	public InventoryService(Client client)
	{
		this.client = client;
	}

	/**
	 * Refreshes live snapshots from client containers. Call on client thread (e.g. onItemContainerChanged / GameTick).
	 */
	public void refreshFromClient()
	{
		if (client == null)
		{
			return;
		}
		ItemContainer inv = client.getItemContainer(InventoryID.INVENTORY);
		if (inv != null)
		{
			inventoryCounts = countItems(inv);
			inventoryObserved = true;
		}
		ItemContainer eq = client.getItemContainer(InventoryID.EQUIPMENT);
		equipmentCounts = eq != null ? countItems(eq) : new HashMap<>();
	}

	public void updateInventoryContainer(ItemContainer container)
	{
		if (container != null)
		{
			inventoryCounts = countItems(container);
			inventoryObserved = true;
		}
	}

	public void updateEquipmentContainer(ItemContainer container)
	{
		if (container != null)
		{
			equipmentCounts = countItems(container);
		}
	}

	public void clear()
	{
		inventoryCounts = new HashMap<>();
		equipmentCounts = new HashMap<>();
		inventoryObserved = false;
	}

	public boolean isInventoryAndEquipmentEmpty()
	{
		return inventoryObserved && inventoryCounts.isEmpty() && equipmentCounts.isEmpty();
	}

	public int getInventoryCount(int itemId)
	{
		if (itemId <= 0)
		{
			return 0;
		}
		return inventoryCounts.getOrDefault(itemId, 0);
	}

	public int getEquipmentCount(int itemId)
	{
		if (itemId <= 0)
		{
			return 0;
		}
		return equipmentCounts.getOrDefault(itemId, 0);
	}

	public int getOnPlayerCount(int itemId)
	{
		return getInventoryCount(itemId) + getEquipmentCount(itemId);
	}

	public boolean hasOnPlayer(int itemId, int quantity)
	{
		return getOnPlayerCount(itemId) >= Math.max(1, quantity);
	}

	private Map<Integer, Integer> countItems(ItemContainer container)
	{
		Map<Integer, Integer> map = new HashMap<>();
		for (Item item : container.getItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				map.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		return map;
	}
}
