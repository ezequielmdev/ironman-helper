package com.mootrius.ironmanhelper.gear;

import java.awt.Color;

public enum GearCategory
{
	MELEE("gear.cat.melee", new Color(224, 96, 96)),
	RANGED("gear.cat.ranged", new Color(96, 200, 112)),
	MAGIC("gear.cat.magic", new Color(94, 166, 240)),
	SLAYER("gear.cat.slayer", new Color(180, 128, 224)),
	SKILLING("gear.cat.skilling", new Color(226, 176, 86)),
	UTILITY("gear.cat.utility", new Color(92, 205, 210));

	private final String i18nKey;
	private final Color accentColor;

	GearCategory(String i18nKey, Color accentColor)
	{
		this.i18nKey = i18nKey;
		this.accentColor = accentColor;
	}

	public String getI18nKey()
	{
		return i18nKey;
	}

	public Color getAccentColor()
	{
		return accentColor;
	}

	public static GearCategory fromStringOrNull(String raw)
	{
		if (raw == null || raw.trim().isEmpty())
		{
			return null;
		}
		try
		{
			return valueOf(raw.trim().toUpperCase());
		}
		catch (IllegalArgumentException ex)
		{
			return null;
		}
	}
}
