package com.dailyxptracker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Experience;

/**
 * An immutable view of the current totals, handed from the client thread to the UI.
 * Nothing here reads from the client, so Swing and the overlay can use it freely.
 */
class XpSnapshot
{
	private final TrackingMode mode;
	private final Set<String> selection;
	private final Map<String, Integer> gains;
	private final long total;
	private final long overallTotal;
	private final long offlineTotal;
	private final long windowStartMillis;
	private final boolean partialWindow;
	private final List<DayTotal> history;
	private final long windowEndMillis;
	private final Map<String, Integer> startXp;
	private final int levelsGained;

	XpSnapshot(
		TrackingMode mode,
		Set<String> selection,
		Map<String, Integer> selectedGains,
		long overallTotal,
		long offlineTotal,
		long windowStartMillis,
		long windowEndMillis,
		boolean partialWindow,
		List<DayTotal> history,
		Map<String, Integer> startXp)
	{
		this.history = Collections.unmodifiableList(new ArrayList<>(history));
		this.mode = mode;
		this.selection = Collections.unmodifiableSet(new LinkedHashSet<>(selection));
		this.gains = Collections.unmodifiableMap(new LinkedHashMap<>(selectedGains));
		this.overallTotal = overallTotal;
		this.offlineTotal = offlineTotal;
		this.windowStartMillis = windowStartMillis;
		this.partialWindow = partialWindow;
		this.windowEndMillis = windowEndMillis;
		this.startXp = Collections.unmodifiableMap(new LinkedHashMap<>(startXp));

		long sum = 0;
		for (int v : selectedGains.values())
		{
			sum += v;
		}
		this.total = sum;
		int levels = 0;
		for (Map.Entry<String, Integer> entry : selectedGains.entrySet())
		{
			int from = startXp.getOrDefault(entry.getKey(), 0);
			levels += levelOf(from + entry.getValue()) - levelOf(from);
		}
		this.levelsGained = levels;
	}

	/** Level at the start of the window for a skill present in getGains(). */
	int startLevel(String skill)
	{
		return levelOf(startXp.getOrDefault(skill, 0));
	}

	/** Level right now for a skill present in getGains(). */
	int endLevel(String skill)
	{
		return levelOf(startXp.getOrDefault(skill, 0) + gains.getOrDefault(skill, 0));
	}

	/** Total levels gained across the selection. Virtual levels are not counted. */
	int getLevelsGained()
	{
		return levelsGained;
	}

	/** When the window closes, or 0 for the rolling window, which has no end. */
	long getWindowEndMillis()
	{
		return windowEndMillis;
	}

	private static int levelOf(int xp)
	{
		return xp <= 0 ? 1 : Math.min(99, Experience.getLevelForXp(xp));
	}

	TrackingMode getMode()
	{
		return mode;
	}

	/** The skills currently included in the total, whether or not they gained any XP. */
	Set<String> getSelection()
	{
		return selection;
	}

	/** Selected skills that gained XP, ordered highest first. */
	Map<String, Integer> getGains()
	{
		return gains;
	}

	/** Sum across the selected skills. */
	long getTotal()
	{
		return total;
	}

	/** Sum across every skill, regardless of selection. */
	long getOverallTotal()
	{
		return overallTotal;
	}

	/** How much of the total was earned while the client was closed. */
	long getOfflineTotal()
	{
		return offlineTotal;
	}

	/** True when the selection is a strict subset, so the headline is not overall XP. */
	boolean isFiltered()
	{
		return selection.size() < Skills.all().size();
	}

	long getWindowStartMillis()
	{
		return windowStartMillis;
	}

	/** Completed days, newest first, already totalled over the current selection. */
	List<DayTotal> getHistory()
	{
		return history;
	}

	/**
	 * True when the plugin has not been installed long enough to cover the whole window,
	 * so the number shown is smaller than the window implies.
	 */
	boolean isPartialWindow()
	{
		return partialWindow;
	}
}
