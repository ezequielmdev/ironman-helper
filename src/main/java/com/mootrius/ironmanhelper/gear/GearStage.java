package com.mootrius.ironmanhelper.gear;

import java.awt.Color;

public enum GearStage
{
	EARLY_GAME("EARLY", "gear.stage.early", new Color(86, 178, 120)),
	MID_GAME("MID", "gear.stage.mid", new Color(78, 160, 214)),
	LATE_GAME("LATE", "gear.stage.late", new Color(176, 114, 232)),
	END_GAME("END", "gear.stage.end", new Color(235, 168, 62));

	private final String code;
	private final String i18nKey;
	private final Color accentColor;

	GearStage(String code, String i18nKey, Color accentColor)
	{
		this.code = code;
		this.i18nKey = i18nKey;
		this.accentColor = accentColor;
	}

	public String getCode()
	{
		return code;
	}

	public String getI18nKey()
	{
		return i18nKey;
	}

	public Color getAccentColor()
	{
		return accentColor;
	}

	public static GearStage fromCodeOrChapter(String code, int chapterNumber)
	{
		if (code != null)
		{
			String norm = code.trim().toUpperCase();
			for (GearStage s : values())
			{
				if (s.code.equals(norm) || s.name().equals(norm))
				{
					return s;
				}
			}
		}
		if (chapterNumber <= 5)
		{
			return EARLY_GAME;
		}
		if (chapterNumber <= 13)
		{
			return MID_GAME;
		}
		if (chapterNumber <= 17)
		{
			return LATE_GAME;
		}
		return END_GAME;
	}
}
