package com.mootrius.ironmanhelper.i18n;

public enum GuideLanguage
{
	EN("English (US / UK / AU)", "/com/mootrius/ironmanhelper/flag_us.png", false),
	ES("Español", "/com/mootrius/ironmanhelper/flag_es.png", false),
	PT_BR("Português (BR)", "/com/mootrius/ironmanhelper/flag_br.png", false),
	DE("Deutsch", "/com/mootrius/ironmanhelper/flag_de.png", false),
	FR("Français", "/com/mootrius/ironmanhelper/flag_fr.png", false),
	NL("Nederlands", "/com/mootrius/ironmanhelper/flag_nl.png", false),
	JA("日本語 (Japanese)", "/com/mootrius/ironmanhelper/flag_jp.png", true);

	private final String displayName;
	private final String flagResourcePath;
	private final boolean nonLatinScript;

	GuideLanguage(String displayName, String flagResourcePath, boolean nonLatinScript)
	{
		this.displayName = displayName;
		this.flagResourcePath = flagResourcePath;
		this.nonLatinScript = nonLatinScript;
	}

	public String getDisplayName()
	{
		return displayName;
	}

	public String getFlagResourcePath()
	{
		return flagResourcePath;
	}

	/**
	 * True for scripts (such as Japanese) whose glyphs are not included in the RuneScape bitmap font
	 * and should render with Java's system SansSerif composite font instead.
	 */
	public boolean usesNonLatinScript()
	{
		return nonLatinScript;
	}
}
