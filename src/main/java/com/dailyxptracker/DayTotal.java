package com.dailyxptracker;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** One completed day, already filtered down to the user's current skill selection. */
class DayTotal
{
	private final String date;
	private final long total;
	private final long offline;
	private final Map<String, Integer> gains;

	DayTotal(String date, long total, long offline, Map<String, Integer> gains)
	{
		this.date = date;
		this.total = total;
		this.offline = offline;
		this.gains = Collections.unmodifiableMap(new LinkedHashMap<>(gains));
	}

	/** How much of the day's total was earned while the client was closed. */
	long getOffline()
	{
		return offline;
	}

	/** ISO date, e.g. 2026-07-27. */
	String getDate()
	{
		return date;
	}

	long getTotal()
	{
		return total;
	}

	Map<String, Integer> getGains()
	{
		return gains;
	}
}
