package com.mootrius.ironmanhelper.i18n;

public enum GuideLanguage
{
	EN("English (US)", "/com/mootrius/ironmanhelper/flag_us.png"),
	ES("Español", "/com/mootrius/ironmanhelper/flag_es.png"),
	PT_BR("Português (BR)", "/com/mootrius/ironmanhelper/flag_br.png");

	private final String displayName;
	private final String flagResourcePath;

	GuideLanguage(String displayName, String flagResourcePath)
	{
		this.displayName = displayName;
		this.flagResourcePath = flagResourcePath;
	}

	public String getDisplayName()
	{
		return displayName;
	}

	public String getFlagResourcePath()
	{
		return flagResourcePath;
	}
}
