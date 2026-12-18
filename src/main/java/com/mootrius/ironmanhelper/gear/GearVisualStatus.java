package com.mootrius.ironmanhelper.gear;

public enum GearVisualStatus
{
	OBTAINED("gear.status.obtained", "✓"),
	NEXT_RECOMMENDED("gear.status.next", "★"),
	PENDING("gear.status.pending", "•"),
	REQUIREMENTS_UNMET("gear.status.unmet", "!"),
	OPTIONAL("gear.status.optional", "○"),
	ALTERNATIVE("gear.status.alternative", "⇄"),
	UNKNOWN("gear.status.unknown", "?");

	private final String i18nKey;
	private final String symbol;

	GearVisualStatus(String i18nKey, String symbol)
	{
		this.i18nKey = i18nKey;
		this.symbol = symbol;
	}

	public String getI18nKey()
	{
		return i18nKey;
	}

	public String getSymbol()
	{
		return symbol;
	}
}
