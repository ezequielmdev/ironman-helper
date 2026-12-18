package com.mootrius.ironmanhelper.gear;

public enum GearAcquisitionState
{
	CURRENTLY_OWNED("gear.acq.owned"),
	PREVIOUSLY_OBTAINED("gear.acq.previous"),
	NOT_OBTAINED("gear.acq.missing"),
	UNKNOWN("gear.acq.unknown");

	private final String i18nKey;

	GearAcquisitionState(String i18nKey)
	{
		this.i18nKey = i18nKey;
	}

	public String getI18nKey()
	{
		return i18nKey;
	}

	public boolean isObtained()
	{
		return this == CURRENTLY_OWNED || this == PREVIOUSLY_OBTAINED;
	}
}
