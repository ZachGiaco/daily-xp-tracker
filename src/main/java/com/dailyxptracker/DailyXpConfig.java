package com.dailyxptracker;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(DailyXpConfig.GROUP)
public interface DailyXpConfig extends Config
{
	String GROUP = "dailyxp";

	String KEY_SKILL_FILTER = "skillFilter";
	String KEY_CUSTOM_SKILLS = "customSkills";
	String KEY_SUMMARY_PERIOD = "summaryPeriod";

	@ConfigSection(
		name = "Window",
		description = "What span of time to total over",
		position = 0
	)
	String windowSection = "window";

	@ConfigSection(
		name = "Skills",
		description = "Which skills to include in the total",
		position = 10
	)
	String skillsSection = "skills";

	@ConfigSection(
		name = "Goal",
		description = "Daily XP target",
		position = 15
	)
	String goalSection = "goal";

	@ConfigSection(
		name = "History",
		description = "Keeping totals for completed days",
		position = 25
	)
	String historySection = "history";

	@ConfigSection(
		name = "Display",
		description = "Panel and overlay options",
		position = 30
	)
	String displaySection = "display";

	@ConfigItem(
		keyName = "trackingMode",
		name = "Tracking window",
		description = "Which window of time to total XP over.<br>"
			+ "All windows are recorded at all times, so switching between them never loses data.",
		section = windowSection,
		position = 1
	)
	default TrackingMode trackingMode()
	{
		return TrackingMode.LOCAL_DAY;
	}

	@ConfigItem(
		keyName = "countOfflineGains",
		name = "Count XP gained while closed",
		description = "On login, add XP earned while the client was closed (for example on mobile) to the "
			+ "rolling 24 hour window. The exact time it was earned is unknown, so it is attributed to the "
			+ "moment it is detected.<br>"
			+ "The day windows count it regardless of this setting, attributed to the day you next log in.",
		section = windowSection,
		position = 2
	)
	default boolean countOfflineGains()
	{
		return true;
	}

	@ConfigItem(
		keyName = KEY_SKILL_FILTER,
		name = "Skills to include",
		description = "Which skills count toward the headline total. Choose Custom selection to pick individual "
			+ "skills from the side panel.",
		section = skillsSection,
		position = 11
	)
	default SkillFilter skillFilter()
	{
		return SkillFilter.ALL;
	}

	@ConfigItem(
		keyName = KEY_CUSTOM_SKILLS,
		name = "Custom skills",
		description = "Comma separated skill names, used when Skills to include is set to Custom selection.<br>"
			+ "Easier to set from the side panel, but editable here if you prefer.",
		section = skillsSection,
		position = 12
	)
	default String customSkills()
	{
		return "";
	}

	@ConfigItem(
		keyName = "xpGoal",
		name = "Daily XP goal",
		description = "Target XP for the selected window. Set to 0 to hide the goal bar.",
		section = goalSection,
		position = 16
	)
	default int xpGoal()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "notifyOnGoal",
		name = "Notify when reached",
		description = "Fire a notification the first time you hit the goal each day. Day windows only, "
			+ "since the rolling window has no natural reset point.",
		section = goalSection,
		position = 17
	)
	default boolean notifyOnGoal()
	{
		return true;
	}

	@ConfigItem(
		keyName = "countOfflineTowardGoal",
		name = "Offline XP counts toward goal",
		description = "Count XP earned while the client was closed toward your daily goal.<br>"
			+ "Off by default, so XP earned before you logged in does not fill the bar before you "
			+ "start training. Turn it on if you play mostly on mobile.",
		section = goalSection,
		position = 18
	)
	default boolean countOfflineTowardGoal()
	{
		return false;
	}
	
	@ConfigItem(
		keyName = "historyDays",
		name = "Days of history to keep",
		description = "How many days with recorded XP to archive. Days with no XP are not stored, "
			+ "so keeping 30 can span more than 30 calendar days if you play intermittently.<br>"
			+ "Set to 0 to keep no history, which deletes anything already archived. To hide the "
			+ "list without deleting it, use the toggle below.<br>"
			+ "History records every skill, so changing your skill selection re-totals past days "
			+ "rather than blanking them.",
		section = historySection,
		position = 26
	)
	default int historyDays()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "showHistory",
		name = "Show past days in panel",
		description = "List completed days underneath the current total.",
		section = historySection,
		position = 27
	)
	default boolean showHistory()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showChart",
		name = "Show history chart",
		description = "Draw the past 14 days as a bar chart above the list.<br>"
			+ "Days with no XP recorded appear as flat grey bars.",
		section = historySection,
		position = 28
	)
	default boolean showChart()
	{
		return true;
	}
	
	@ConfigItem(
		keyName = "showMeanLine",
		name = "Show average line",
		description = "Draw a dashed grey line across the chart at your average XP per day.<br>"
			+ "Averaged across every day in the chart, including days with no XP, so it matches "
			+ "the per-day figure in the period summary when Last 14 days is selected.",
		section = historySection,
		position = 29
	)
	default boolean showMeanLine()
	{
		return true;
	}

	@ConfigItem(
		keyName = KEY_SUMMARY_PERIOD,
		name = "Summary period",
		description = "Set from the dropdown in the side panel.",
		section = historySection,
		position = 30,
		hidden = true
	)
	default String summaryPeriod()
	{
		return "7";
	}

	@ConfigItem(
		keyName = "showPeriodSummary",
		name = "Show period summary",
		description = "Show the box totalling your XP across a chosen period of past days.<br>"
			+ "The average is per calendar day, so days with no XP lower it.",
		section = historySection,
		position = 31
	)
	default boolean showPeriodSummary()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hideUntrained",
		name = "Hide untrained skills",
		description = "Hide selected skills with no XP gained in the current window from the side panel.",
		section = displaySection,
		position = 21
	)
	default boolean hideUntrained()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showOverallWhenFiltered",
		name = "Show overall alongside",
		description = "When a subset of skills is selected, also show the total across all skills.",
		section = displaySection,
		position = 22
	)
	default boolean showOverallWhenFiltered()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show overlay",
		description = "Show a small total on the game screen.",
		section = displaySection,
		position = 23
	)
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overlaySkillCount",
		name = "Overlay skill rows",
		description = "How many of your top selected skills to list on the overlay. Set to 0 for the total only.",
		section = displaySection,
		position = 24
	)
	default int overlaySkillCount()
	{
		return 3;
	}
}
