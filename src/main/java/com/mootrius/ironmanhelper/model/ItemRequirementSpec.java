package com.mootrius.ironmanhelper.model;

import java.util.Collections;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItemRequirementSpec
{
	private String name;
	private int itemId = -1;
	private int quantity = 1;
	private boolean preserveForLater;
	private List<Integer> altItemIds;
	private boolean optional;
	private String alternativeGroup;
	private String badgeLabel;
	private String gearCategory;

	public ItemRequirementSpec(String name, int itemId, int quantity, boolean preserveForLater)
	{
		this.name = name;
		this.itemId = itemId;
		this.quantity = quantity;
		this.preserveForLater = preserveForLater;
	}

	public List<Integer> getAltItemIdsOrEmpty()
	{
		return altItemIds != null ? altItemIds : Collections.emptyList();
	}
}
