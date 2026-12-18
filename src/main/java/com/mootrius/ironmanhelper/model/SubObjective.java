package com.mootrius.ironmanhelper.model;

import java.util.Collections;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubObjective
{
	private String id;
	private String description;
	private String skill;
	private Integer level;
	private Integer itemId;
	private List<Integer> altItemIds;
	private Integer quantity;
	private Integer varbitId;
	private Integer minValue;
	private String quest;
	private Integer displayItemId;
	private boolean optional;
	private String alternativeGroup;
	private String badgeLabel;
	private String gearCategory;

	public boolean isAutoVerifiable()
	{
		return (skill != null && level != null)
			|| (itemId != null && itemId > 0)
			|| (altItemIds != null && !altItemIds.isEmpty())
			|| (varbitId != null && minValue != null)
			|| (quest != null && !quest.isEmpty());
	}

	public List<Integer> getAltItemIdsOrEmpty()
	{
		return altItemIds != null ? altItemIds : Collections.emptyList();
	}
}
