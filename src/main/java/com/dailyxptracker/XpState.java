package com.dailyxptracker;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Everything persisted for a single RuneScape account, stored as one JSON blob in the
 * RS profile config. Skills are keyed by their enum constant name ("ATTACK") rather than
 * ordinal so that the stored data survives skills being added to or removed from the API.
 */
class XpState
{
	static final int CURRENT_VERSION = 1;

	int version = CURRENT_VERSION;

	/** ISO date the localBaseline snapshot was taken on, in the user's zone. */
	String localDayKey;

	/** ISO date the utcBaseline snapshot was taken on, in UTC. */
	String utcDayKey;

	/** skill -> total XP at the start of the current local day */
	Map<String, Integer> localBaseline = new HashMap<>();

	/** skill -> total XP at the start of the current UTC day */
	Map<String, Integer> utcBaseline = new HashMap<>();

	/** bucket index (epoch millis / BUCKET_MILLIS) -> skill -> XP gained inside that bucket */
	TreeMap<Long, Map<String, Integer>> buckets = new TreeMap<>();

	/** skill -> the last XP value we observed, used to detect gains made while we were not running */
	Map<String, Integer> lastKnownXp = new HashMap<>();

	/** Offline XP attributed to the day currently in progress, per window. */
	Map<String, Integer> offlineLocal = new HashMap<>();
	Map<String, Integer> offlineUtc = new HashMap<>();

	/** Offline XP for completed days, ISO date -> skill -> XP. */
	TreeMap<String, Map<String, Integer>> offlineHistoryLocal = new TreeMap<>();
	TreeMap<String, Map<String, Integer>> offlineHistoryUtc = new TreeMap<>();

	/**
	 * Completed days, ISO date -> skill -> XP gained that day. Written when a baseline is
	 * about to be overwritten at rollover. Always covers every skill, never just the
	 * selected ones, so that changing the selection re-totals history rather than losing it.
	 */
	TreeMap<String, Map<String, Integer>> historyLocal = new TreeMap<>();
	TreeMap<String, Map<String, Integer>> historyUtc = new TreeMap<>();

	/** the day key the goal notification last fired for, so it fires once per day */
	String goalNotifiedDayKey;

	/** when we last observed this account */
	long lastSeenMillis;

	/** when this account was first seen by the plugin, so the UI can say "tracking since ..." */
	long trackingStartedMillis;

	/**
	 * Gson leaves fields absent from the JSON as null, so anything read off disk gets repaired here.
	 */
	void repair()
	{
		if (localBaseline == null)
		{
			localBaseline = new HashMap<>();
		}
		if (utcBaseline == null)
		{
			utcBaseline = new HashMap<>();
		}
		if (buckets == null)
		{
			buckets = new TreeMap<>();
		}
		if (lastKnownXp == null)
		{
			lastKnownXp = new HashMap<>();
		}
		if (historyLocal == null)
		{
			historyLocal = new TreeMap<>();
		}
		if (historyUtc == null)
		{
			historyUtc = new TreeMap<>();
		}
		if (offlineLocal == null)
		{
			offlineLocal = new HashMap<>();
		}
		if (offlineUtc == null)
		{
			offlineUtc = new HashMap<>();
		}
		if (offlineHistoryLocal == null)
		{
			offlineHistoryLocal = new TreeMap<>();
		}
		if (offlineHistoryUtc == null)
		{
			offlineHistoryUtc = new TreeMap<>();
		}
	}
}
