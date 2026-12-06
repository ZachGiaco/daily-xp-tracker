package com.dailyxptracker;

import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.StatChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.Notifier;
import net.runelite.client.util.QuantityFormatter;

@PluginDescriptor(
	name = "Daily XP Tracker",
	description = "Tracks the XP you have gained today, since midnight or over a rolling 24 hours",
	tags = {"xp", "experience", "daily", "today", "tracker", "skilling"}
)
public class DailyXpPlugin extends Plugin
{
	/** How often the stored state is written to disk while logged in. */
	private static final long FLUSH_INTERVAL_MILLIS = 15_000L;
	private static final long UI_INTERVAL_MILLIS = 1_000L;

	/**
	 * Measured from the last game tick the plugin saw to the moment it next loads. Under this,
	 * the gap is a disconnect, a world hop, or a client restart, and any XP found in it was
	 * earned at this client. Tagging it offline would wrongly exclude it from the goal. Over
	 * it, the whole gap counts as time away. XP is counted toward the day either way.
	 */
	private static final long AWAY_THRESHOLD_MILLIS = 3 * 60 * 1000L; // 3 minutes

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private DailyXpConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private SkillIconManager skillIconManager;

	@Inject
	private XpTracker tracker;

	@Inject
	private DailyXpOverlay overlay;

	@Inject
	private Notifier notifier;

	private DailyXpPanel panel;
	private NavigationButton navButton;

	/**
	 * Last XP value seen per skill this session. A skill missing from this map has not been
	 * observed yet, so its next StatChanged is a seeding value and not a gain — this is what
	 * stops the login flood of StatChanged events being counted as XP earned.
	 */
	private final Map<Skill, Integer> lastXp = new EnumMap<>(Skill.class);

	private boolean profileLoadPending;
	private long lastFlush;
	private long lastUiUpdate;

	@Provides
	DailyXpConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DailyXpConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new DailyXpPanel(skillIconManager, this::applySelection, this::applyPeriod, this::requestReset);

		BufferedImage icon = ImageUtil.loadImageResource(DailyXpPlugin.class, "/panel_icon.png");
		navButton = NavigationButton.builder()
			.tooltip("Daily XP Tracker")
			.icon(icon)
			.priority(6)
			.panel(panel)
			.build();

		clientToolbar.addNavigation(navButton);
		overlayManager.add(overlay);

		lastXp.clear();

		// Enabling the plugin mid-session: no StatChanged events are coming until the player
		// next gains XP, so seed and load straight away.
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			profileLoadPending = true;
		}
	}

	@Override
	protected void shutDown()
	{
		tracker.save();
		tracker.unload();

		clientToolbar.removeNavigation(navButton);
		overlayManager.remove(overlay);

		lastXp.clear();
		profileLoadPending = false;
		panel = null;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOGGING_IN:
				// A different account may be logging in, so drop the seed values. World hopping
				// is deliberately not handled here: XP does not reset on a hop, and the repeat
				// StatChanged events it produces resolve to a delta of zero.
				lastXp.clear();
				break;

			case LOGGED_IN:
				profileLoadPending = true;
				break;

			case LOGIN_SCREEN:
			case CONNECTION_LOST:
			case HOPPING:
				// Best effort — the RS profile is usually still active at this point. The periodic
				// flush is what actually guarantees durability.
				tracker.save();
				break;

			default:
				break;
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		Skill skill = event.getSkill();
		if (isOverall(skill))
		{
			return;
		}

		Integer previous = lastXp.put(skill, event.getXp());
		if (previous == null)
		{
			// First sighting this session. Seed only.
			return;
		}

		int delta = event.getXp() - previous;
		if (delta <= 0)
		{
			return;
		}

		if (tracker.isLoaded())
		{
			tracker.record(skill.name(), delta, System.currentTimeMillis());
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (client.getLocalPlayer() == null)
		{
			return;
		}

		long now = System.currentTimeMillis();

		Map<String, Integer> currentXp = readCurrentXp();
		if (!hasXpLoaded(currentXp))
		{
			return;
		}

		if (profileLoadPending)
		{
			loadProfile(now, currentXp);
			profileLoadPending = false;
		}

		if (!tracker.isLoaded())
		{
			return;
		}

		// Keep the last-observed XP level with live XP before testing for rollover, so a day
		// closed out at midnight includes everything up to the boundary.
		tracker.observe(currentXp, now);

		// Handles midnight passing while logged in: the date string changes, the finished day
		// is archived, and the baseline is re-snapshotted, all within one tick of 00:00.
		tracker.checkDayRollover(currentXp, zone(), now, config.historyDays());
		tracker.prune(now);

		if (tracker.isDirty() && now - lastFlush >= FLUSH_INTERVAL_MILLIS)
		{
			tracker.updateLastKnown(currentXp, now);
			tracker.save();
			lastFlush = now;
		}

		if (now - lastUiUpdate >= UI_INTERVAL_MILLIS)
		{
			publish(currentXp, now);
			lastUiUpdate = now;
		}
	}

	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		tracker.save();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!DailyXpConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}

		// Republish immediately so mode and selection changes are reflected without waiting
		// for the next UI tick.
		clientThread.invoke(() ->
		{
			if (!tracker.isLoaded() || client.getLocalPlayer() == null)
			{
				return;
			}
			tracker.enforceRetention(config.historyDays());
			publish(readCurrentXp(), System.currentTimeMillis());
		});
	}

	/** Persists a period chosen from the panel dropdown. */
	private void applyPeriod(String period)
	{
		configManager.setConfiguration(DailyXpConfig.GROUP, DailyXpConfig.KEY_SUMMARY_PERIOD, period);
	}

	/**
	 * Persists a selection made in the side panel. Recording is never filtered, so changing
	 * the selection re-totals existing history rather than discarding it.
	 */
	private void applySelection(Set<String> skills)
	{
		if (skills.size() == Skills.all().size())
		{
			configManager.setConfiguration(DailyXpConfig.GROUP, DailyXpConfig.KEY_SKILL_FILTER, SkillFilter.ALL);
			return;
		}

		configManager.setConfiguration(DailyXpConfig.GROUP, DailyXpConfig.KEY_CUSTOM_SKILLS,
			Skills.join(new LinkedHashSet<>(skills)));
		configManager.setConfiguration(DailyXpConfig.GROUP, DailyXpConfig.KEY_SKILL_FILTER, SkillFilter.CUSTOM);
	}

	private Set<String> selection()
	{
		return Skills.resolve(config.skillFilter(), config.customSkills());
	}

	/**
	 * Loads the stored state for the account that just logged in, reconciles anything that
	 * happened while we were not running, and seeds the per-skill XP map.
	 */
	private void loadProfile(long now, Map<String, Integer> currentXp)
	{
		tracker.load(now);
		tracker.enforceRetention(config.historyDays());

		// Roll over first: the new day's baseline is derived from lastKnownXp, so XP earned
		// while away lands on the day being entered. Recording the offline tally afterwards
		// files it against that same day rather than the one just closed.
		tracker.checkDayRollover(currentXp, zone(), now, config.historyDays());

		Map<String, Integer> offline = tracker.detectOfflineGains(currentXp);
		if (!offline.isEmpty())
		{
			// A short gap means the XP was earned at this client and only missed because we
			// were not watching such as a dropped connection mid-kill. Tagging that as offline
			// would wrongly exclude it from the goal, so only a long gap counts.
			if (tracker.millisSinceLastSeen(now) >= AWAY_THRESHOLD_MILLIS)
			{
				tracker.recordOffline(offline);
			}

			if (config.countOfflineGains())
			{
				offline.forEach((skill, delta) -> tracker.record(skill, delta, now));
			}
		}

		tracker.updateLastKnown(currentXp, now);

		lastXp.clear();
		for (Skill skill : Skill.values())
		{
			if (isOverall(skill))
			{
				continue;
			}
			lastXp.put(skill, client.getSkillExperience(skill));
		}

		tracker.save();
		lastFlush = now;
		publish(currentXp, now);
	}

	private void requestReset()
	{
		clientThread.invoke(() ->
		{
			if (!tracker.isLoaded() || client.getLocalPlayer() == null)
			{
				return;
			}

			Map<String, Integer> currentXp = readCurrentXp();
			if (!hasXpLoaded(currentXp))
			{
				return;
			}

			long now = System.currentTimeMillis();
			tracker.reset(currentXp, zone(), now, config.historyDays());
			publish(currentXp, now);
		});
	}

	private void publish(Map<String, Integer> currentXp, long now)
	{
		// Retention already bounds what is stored, so display shows everything that survived.
		int historyLimit = config.showHistory() ? Integer.MAX_VALUE : 0;
		XpSnapshot snapshot = tracker.snapshot(config.trackingMode(), selection(), currentXp, zone(), now, historyLimit);
		overlay.setSnapshot(snapshot);

		checkGoal(snapshot);

		boolean hideUntrained = config.hideUntrained();
		boolean showOverall = config.showOverallWhenFiltered();
		int goal = Math.max(0, config.xpGoal());
		boolean showChart = config.showChart();
		boolean showMean = config.showMeanLine();
		String period = config.summaryPeriod();
		boolean showSummary = config.showPeriodSummary();
		long goalProgress = goalProgress(snapshot);
		boolean countOfflineTowardGoal = config.countOfflineTowardGoal();

		DailyXpPanel target = panel;
		if (target != null)
		{
			SwingUtilities.invokeLater(() ->
			{
				if (target.isShowing())
				{
					target.update(snapshot, hideUntrained, showOverall, goal, showChart, showMean,
						period, showSummary, goalProgress, countOfflineTowardGoal);
				}
			});
		}
	}

	/** Goal progress, with offline XP excluded unless the player opted in. */
	private long goalProgress(XpSnapshot snapshot)
	{
		return config.countOfflineTowardGoal()
			? snapshot.getTotal()
			: Math.max(0, snapshot.getTotal() - snapshot.getOfflineTotal());
	}

	/**
	 * Fires once per day when the goal is first met. Keyed on the day so it survives a relog,
	 * and skipped for the rolling window, which never resets and so would fire forever.
	 */
	private void checkGoal(XpSnapshot snapshot)
	{
		int goal = config.xpGoal();
		if (goal <= 0 || !config.notifyOnGoal() || snapshot.getMode() == TrackingMode.ROLLING_24H)
		{
			return;
		}

		long progress = goalProgress(snapshot);
		if (progress < goal)
		{
			return;
		}

		String dayKey = tracker.currentDayKey(snapshot.getMode());
		if (!tracker.goalPending(dayKey))
		{
			return;
		}

		tracker.markGoalNotified(dayKey);
		notifier.notify("Daily XP goal reached: "
			+ QuantityFormatter.formatNumber(progress) + " XP");
	}

	private Map<String, Integer> readCurrentXp()
	{
		Map<String, Integer> current = new HashMap<>();
		for (Skill skill : Skill.values())
		{
			if (isOverall(skill))
			{
				continue;
			}
			current.put(skill.name(), client.getSkillExperience(skill));
		}
		return current;
	}

	private ZoneId zone()
	{
		return ZoneId.systemDefault();
	}

	/**
	 * Older API versions include an OVERALL constant in the Skill enum which would double count
	 * every gain. Compared by name so this compiles against versions where it has been removed.
	 */
	private static boolean isOverall(Skill skill)
	{
		return "OVERALL".equals(skill.name());
	}

	private static boolean hasXpLoaded(Map<String, Integer> xp)
	{
		for (int value : xp.values())
		{
			if (value > 0)
			{
				return true;
			}
		}
		return false;
	}
}
