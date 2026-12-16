package com.mootrius.ironmanhelper.model;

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
}
