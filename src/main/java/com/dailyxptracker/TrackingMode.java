package com.dailyxptracker;

public enum TrackingMode
{
	LOCAL_DAY("Since local midnight", "Today"),
	UTC_DAY("Since 00:00 UTC", "Today (UTC)"),
	ROLLING_24H("Rolling 24 hours", "Last 24h");

	private final String label;
	private final String shortLabel;

	TrackingMode(String label, String shortLabel)
	{
		this.label = label;
		this.shortLabel = shortLabel;
	}

	public String getShortLabel()
	{
		return shortLabel;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
