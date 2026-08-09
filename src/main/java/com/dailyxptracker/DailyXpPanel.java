package com.dailyxptracker;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.api.Skill;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.QuantityFormatter;
import java.awt.Color;
import java.awt.FlowLayout;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import javax.swing.JComboBox;
import java.time.ZoneOffset;
import javax.swing.JComponent;

class DailyXpPanel extends PluginPanel
{
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a");
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM");
	private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE");

	private final SkillIconManager skillIconManager;
	private final Consumer<Set<String>> onSelectionChanged;

	private final JLabel modeLabel = new JLabel();
	private final JLabel totalLabel = new JLabel();
	private final JLabel windowLabel = new JLabel();
	private final JLabel overallLabel = new JLabel();
	private final JLabel levelsLabel = new JLabel();
	private final JLabel offlineLabel = new WideLabel();
	private final GoalBar goalBar = new GoalBar();
	private final HistoryChart chart = new HistoryChart();
	private final JLabel chartTitle = new WideLabel();
	private final JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
	private final JLabel meanKey = new JLabel("\u2504 average");
	private final JLabel goalKey = new JLabel("\u2501 goal");

	private final JPanel summaryPanel = new WidePanel();
	private final JComboBox<PeriodOption> periodCombo = new JComboBox<>();
	private final JLabel summaryTotal = new WideLabel();
	private final JLabel summaryDetail = new WideLabel();
	private final JLabel summaryDays = new WideLabel();

	private final Consumer<String> onPeriodChanged;

	/** Guards against option rebuilds firing the user-change callback. */
	private boolean syncingPeriod;

	private final JPanel skillList = new JPanel(new GridLayout(0, 1, 0, 3));
	private final JLabel emptyLabel = new JLabel("No XP gained yet.");

	private final JPanel historySection = new WidePanel();
	private final JPanel historyList = new JPanel(new GridLayout(0, 1, 0, 2));
	private final JLabel historyTitle = new WideLabel();

	private final JPanel pickerBody = new JPanel();
	private final JButton pickerToggle = new JButton("Choose skills");
	private final Map<String, JCheckBox> checkBoxes = new LinkedHashMap<>();

	/** Guards against the programmatic sync in update() firing user-change callbacks. */
	private boolean syncing;

	DailyXpPanel(SkillIconManager skillIconManager, Consumer<Set<String>> onSelectionChanged,
		Consumer<String> onPeriodChanged, Runnable onReset)
	{
		this.skillIconManager = skillIconManager;
		this.onSelectionChanged = onSelectionChanged;
		this.onPeriodChanged = onPeriodChanged;

		setLayout(new BorderLayout(0, 8));
		setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel centre = new JPanel();
		centre.setLayout(new BoxLayout(centre, BoxLayout.Y_AXIS));
		centre.setBackground(ColorScheme.DARK_GRAY_COLOR);
		centre.add(buildPicker());
		centre.add(javax.swing.Box.createVerticalStrut(8));
		skillList.setAlignmentX(Component.LEFT_ALIGNMENT);
		centre.add(skillList);
		centre.add(javax.swing.Box.createVerticalStrut(10));
		centre.add(buildHistorySection());

		JButton reset = new JButton("Reset counter");
		reset.setFocusPainted(false);
		reset.setToolTipText("Clears the current windows and starts counting again from now. Archived days are kept.");
		reset.addActionListener(e -> onReset.run());

		add(buildHeader(), BorderLayout.NORTH);
		add(centre, BorderLayout.CENTER);
		add(reset, BorderLayout.SOUTH);
	}

	private JPanel buildHeader()
	{
		modeLabel.setFont(FontManager.getRunescapeSmallFont());
		modeLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		modeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

		totalLabel.setFont(FontManager.getRunescapeFont().deriveFont(Font.BOLD, 22f));
		totalLabel.setForeground(ColorScheme.BRAND_ORANGE);
		totalLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		totalLabel.setText("0");

		windowLabel.setFont(FontManager.getRunescapeSmallFont());
		windowLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		windowLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

		overallLabel.setFont(FontManager.getRunescapeSmallFont());
		overallLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		overallLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

		levelsLabel.setFont(FontManager.getRunescapeSmallFont());
		levelsLabel.setForeground(ColorScheme.PROGRESS_COMPLETE_COLOR);
		levelsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		levelsLabel.setVisible(false);

		offlineLabel.setFont(FontManager.getRunescapeSmallFont());
		offlineLabel.setForeground(ColorScheme.BRAND_ORANGE);
		offlineLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		offlineLabel.setVisible(false);

		goalBar.setAlignmentX(Component.LEFT_ALIGNMENT);
		goalBar.setVisible(false);

		JPanel header = new JPanel();
		header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
		header.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		header.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		header.add(modeLabel);
		header.add(totalLabel);
		header.add(goalBar);
		header.add(windowLabel);
		header.add(levelsLabel);
		header.add(offlineLabel);
		header.add(overallLabel);
		return header;
	}

	/**
	 * A collapsible checkbox list. Ticking a box writes the whole selection back through the
	 * callback, which persists it to config; config then flows back in through update().
	 */
	private JPanel buildPicker()
	{
		pickerToggle.setFocusPainted(false);
		pickerToggle.addActionListener(e ->
		{
			pickerBody.setVisible(!pickerBody.isVisible());
			pickerToggle.setText(pickerBody.isVisible() ? "Hide skills" : "Choose skills");
			revalidate();
			repaint();
		});

		JPanel presets = new JPanel(new GridLayout(1, 0, 4, 0));
		presets.setBackground(ColorScheme.DARK_GRAY_COLOR);
		presets.add(presetButton("All", new LinkedHashSet<>(Skills.all())));
		presets.add(presetButton("Combat", Skills.resolve(SkillFilter.COMBAT, "")));
		presets.add(presetButton("None", new LinkedHashSet<>()));

		JPanel grid = new JPanel(new GridLayout(0, 2, 4, 0));
		grid.setBackground(ColorScheme.DARK_GRAY_COLOR);
		for (String skill : Skills.all())
		{
			JCheckBox box = new JCheckBox(Skills.display(skill));
			box.setFont(FontManager.getRunescapeSmallFont());
			box.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			box.setBackground(ColorScheme.DARK_GRAY_COLOR);
			box.setFocusPainted(false);
			box.addActionListener(e -> emitSelection());
			checkBoxes.put(skill, box);
			grid.add(box);
		}

		pickerBody.setLayout(new BoxLayout(pickerBody, BoxLayout.Y_AXIS));
		pickerBody.setBackground(ColorScheme.DARK_GRAY_COLOR);
		pickerBody.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
		pickerBody.add(presets);
		pickerBody.add(javax.swing.Box.createVerticalStrut(4));
		pickerBody.add(grid);
		pickerBody.setVisible(false);

		JPanel picker = new JPanel(new BorderLayout());
		picker.setBackground(ColorScheme.DARK_GRAY_COLOR);
		picker.add(pickerToggle, BorderLayout.NORTH);
		picker.add(pickerBody, BorderLayout.CENTER);
		picker.setAlignmentX(Component.LEFT_ALIGNMENT);
		return picker;
	}

	private JPanel buildHistorySection()
	{
		chartTitle.setFont(FontManager.getRunescapeSmallFont());
		chartTitle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		chartTitle.setBorder(BorderFactory.createEmptyBorder(0, 2, 4, 0));
		stretch(chartTitle);

		chart.setAlignmentX(Component.LEFT_ALIGNMENT);

		meanKey.setFont(FontManager.getRunescapeSmallFont());
		meanKey.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		meanKey.setToolTipText("Your average per day across the chart, counting days with no XP as zero");

		goalKey.setFont(FontManager.getRunescapeSmallFont());
		goalKey.setForeground(Color.WHITE);
		goalKey.setToolTipText("Your daily XP goal");

		legend.setBackground(ColorScheme.DARK_GRAY_COLOR);
		legend.setAlignmentX(Component.LEFT_ALIGNMENT);
		legend.add(meanKey);
		legend.add(goalKey);

		historyTitle.setFont(FontManager.getRunescapeSmallFont());
		historyTitle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		historyTitle.setBorder(BorderFactory.createEmptyBorder(8, 2, 4, 0));
		stretch(historyTitle);

		historyList.setBackground(ColorScheme.DARK_GRAY_COLOR);
		historyList.setAlignmentX(Component.LEFT_ALIGNMENT);

		historySection.setLayout(new BoxLayout(historySection, BoxLayout.Y_AXIS));
		historySection.setBackground(ColorScheme.DARK_GRAY_COLOR);
		historySection.setAlignmentX(Component.LEFT_ALIGNMENT);
		historySection.add(chartTitle);
		historySection.add(chart);
		historySection.add(legend);
		historySection.add(javax.swing.Box.createVerticalStrut(8));
		historySection.add(buildSummary());
		historySection.add(historyTitle);
		historySection.add(historyList);
		historySection.setVisible(false);
		return historySection;
	}

	private JPanel buildSummary()
	{
		periodCombo.setFont(FontManager.getRunescapeSmallFont());
		periodCombo.setFocusable(false);
		periodCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, periodCombo.getPreferredSize().height));
		periodCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
		periodCombo.addActionListener(e ->
		{
			if (syncingPeriod)
			{
				return;
			}

			PeriodOption selected = (PeriodOption) periodCombo.getSelectedItem();
			if (selected != null)
			{
				onPeriodChanged.accept(selected.key());
			}
		});

		summaryTotal.setFont(FontManager.getRunescapeFont().deriveFont(Font.BOLD, 16f));
		summaryTotal.setForeground(ColorScheme.BRAND_ORANGE);
		stretch(summaryTotal);

		summaryDetail.setFont(FontManager.getRunescapeSmallFont());
		summaryDetail.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		stretch(summaryDetail);

		summaryDays.setFont(FontManager.getRunescapeSmallFont());
		summaryDays.setForeground(ColorScheme.MEDIUM_GRAY_COLOR);
		stretch(summaryDays);

		summaryPanel.setLayout(new BoxLayout(summaryPanel, BoxLayout.Y_AXIS));
		summaryPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		summaryPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		summaryPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
		summaryPanel.add(periodCombo);
		summaryPanel.add(javax.swing.Box.createVerticalStrut(4));
		summaryPanel.add(summaryTotal);
		summaryPanel.add(summaryDetail);
		summaryPanel.add(summaryDays);
		return summaryPanel;
	}

	private JPanel buildHistoryRow(DayTotal day, TrackingMode mode)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));

		JLabel date = new JLabel(formatDate(day.getDate(), mode));
		date.setFont(FontManager.getRunescapeSmallFont());
		date.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		JLabel value = new JLabel(QuantityFormatter.formatNumber(day.getTotal()));
		value.setFont(FontManager.getRunescapeSmallFont());
		value.setForeground(day.getTotal() > 0
			? ColorScheme.PROGRESS_COMPLETE_COLOR
			: ColorScheme.MEDIUM_GRAY_COLOR);

		String breakdown = describe(day);
		if (breakdown != null)
		{
			row.setToolTipText(breakdown);
		}

		// Always present so rows with and without a marker keep the same indent.
		JLabel marker = new JLabel();
		marker.setPreferredSize(new Dimension(14, 0));
		marker.setMinimumSize(new Dimension(14, 0));
		if (day.getOffline() > 0)
		{
			marker.setText("\u25C6");
			marker.setForeground(ColorScheme.BRAND_ORANGE);
			marker.setToolTipText(QuantityFormatter.formatNumber(day.getOffline())
				+ " XP earned while the client was closed");
		}

		row.add(marker, BorderLayout.WEST);
		row.add(date, BorderLayout.CENTER);
		row.add(value, BorderLayout.EAST);
		return row;
	}

	/** Top few skills for that day, shown on hover. */
	private static String describe(DayTotal day)
	{
		if (day.getGains().isEmpty())
		{
			return null;
		}

		StringBuilder sb = new StringBuilder("<html>");
		int shown = 0;
		for (Map.Entry<String, Integer> entry : day.getGains().entrySet())
		{
			if (shown++ == 5)
			{
				sb.append("...");
				break;
			}
			sb.append(Skills.display(entry.getKey()))
				.append(": ")
				.append(QuantityFormatter.formatNumber(entry.getValue()))
				.append("<br>");
		}
		return sb.append("</html>").toString();
	}

	private static String formatDate(String isoDate, TrackingMode mode)
	{
		try
		{
			LocalDate date = LocalDate.parse(isoDate);
			LocalDate today = today(mode);

			if (date.equals(today.minusDays(1)))
			{
				return "Yesterday";
			}
			if (date.isAfter(today.minusDays(7)))
			{
				return WEEKDAY.format(date);
			}
			return DAY.format(date);
		}
		catch (DateTimeParseException ex)
		{
			return isoDate;
		}
	}

	private JButton presetButton(String label, Set<String> selection)
	{
		JButton button = new JButton(label);
		button.setFont(FontManager.getRunescapeSmallFont());
		button.setFocusPainted(false);
		button.addActionListener(e ->
		{
			syncing = true;
			checkBoxes.forEach((skill, box) -> box.setSelected(selection.contains(skill)));
			syncing = false;
			emitSelection();
		});
		return button;
	}

	private void emitSelection()
	{
		if (syncing)
		{
			return;
		}

		Set<String> selected = new LinkedHashSet<>();
		checkBoxes.forEach((skill, box) ->
		{
			if (box.isSelected())
			{
				selected.add(skill);
			}
		});
		onSelectionChanged.accept(selected);
	}

	/**
	 * Called on the EDT with an immutable snapshot. The checkbox states are synced in place,
	 * but the gain rows are rebuilt: at most 23 rows once a second is cheap enough that
	 * diffing would only add bugs.
	 */
	void update(XpSnapshot snapshot, boolean hideUntrained, boolean showOverall, int goal,
		boolean showChart, boolean showMean, String period, boolean showSummary, long goalProgress,
		boolean countOfflineTowardGoal)
	{
		updateHistory(snapshot, showChart, goal, showMean, period, showSummary, countOfflineTowardGoal);

		goalBar.setVisible(goal > 0);
		if (goal > 0)
		{
			goalBar.setProgress(goalProgress, goal);
			goalBar.setToolTipText(QuantityFormatter.formatNumber(goalProgress)
				+ " of " + QuantityFormatter.formatNumber(goal) + " XP");
		}

		long offline = snapshot.getOfflineTotal();
		offlineLabel.setVisible(offline > 0);
		if (offline > 0)
		{
			offlineLabel.setText(QuantityFormatter.formatNumber(offline) + " earned while client closed");
		}

		int levels = snapshot.getLevelsGained();
		levelsLabel.setVisible(levels > 0);
		levelsLabel.setText(levels == 1 ? "1 level gained" : levels + " levels gained");
		syncSelection(snapshot.getSelection());

		modeLabel.setText(snapshot.getMode().getShortLabel() + selectionSuffix(snapshot));
		totalLabel.setText(QuantityFormatter.formatNumber(snapshot.getTotal()));

		String since = TIME.format(Instant.ofEpochMilli(snapshot.getWindowStartMillis())
			.atZone(ZoneId.systemDefault()));
		String prefix = snapshot.isPartialWindow() ? "tracking since " : "since ";
		windowLabel.setText(prefix + since + formatTimeLeft(snapshot.getWindowEndMillis()));

		boolean showOverallLine = showOverall && snapshot.isFiltered();
		overallLabel.setVisible(showOverallLine);
		if (showOverallLine)
		{
			overallLabel.setText("of " + QuantityFormatter.formatNumber(snapshot.getOverallTotal()) + " overall");
		}

		skillList.removeAll();

		int shown = 0;
		for (Map.Entry<String, Integer> entry : snapshot.getGains().entrySet())
		{
			if (hideUntrained && entry.getValue() <= 0)
			{
				continue;
			}
			skillList.add(buildRow(entry.getKey(), entry.getValue(), snapshot));
			shown++;
		}

		if (!hideUntrained)
		{
			// Selected skills with no gains are still worth a row when the user asked to see them.
			for (String skill : snapshot.getSelection())
			{
				if (!snapshot.getGains().containsKey(skill))
				{
					skillList.add(buildRow(skill, 0, null));
					shown++;
				}
			}
		}

		if (shown == 0)
		{
			emptyLabel.setText(snapshot.getSelection().isEmpty()
				? "No skills selected."
				: "No XP gained yet.");
			skillList.add(emptyLabel);
		}

		skillList.revalidate();
		skillList.repaint();
	}

	private void updateHistory(XpSnapshot snapshot, boolean showChart, int goal, boolean showMean,
		String period, boolean showSummary, boolean countOfflineTowardGoal)
	{
		List<DayTotal> days = snapshot.getHistory();
		historySection.setVisible(!days.isEmpty());
		if (days.isEmpty())
		{
			return;
		}

		chartTitle.setVisible(showChart);
		chart.setVisible(showChart);
		legend.setVisible(showChart && (showMean || goal > 0));
		if (showChart)
		{
			meanKey.setVisible(showMean);
			goalKey.setVisible(goal > 0);
			chart.setShowMean(showMean);
			chart.setCountOfflineTowardGoal(countOfflineTowardGoal);
			chart.setGoal(goal);
			chart.setDays(days, today(snapshot.getMode()));

			int barCount = chart.getBarCount();
			chartTitle.setText(barCount == 1 ? "Past day" : "Past " + barCount + " days");
		}

		updateSummary(days, period, snapshot.getMode(), showSummary);

		historyTitle.setText(days.size() == 1
			? "All recorded days (1)"
			: "All recorded days (" + days.size() + ")");

		historyList.removeAll();
		for (DayTotal day : days)
		{
			historyList.add(buildHistoryRow(day, snapshot.getMode()));
		}
		historyList.revalidate();
		historyList.repaint();
	}

	/**
	 * Totals the archive over the selected period. The archive only holds completed days, so
	 * today is excluded by construction rather than by filtering.
	 */
	private void updateSummary(List<DayTotal> days, String period, TrackingMode mode, boolean showSummary)
	{
		if (!showSummary)
		{
			summaryPanel.setVisible(false);
			return;
		}

		// The UTC archive is keyed by UTC dates, so the period boundary has to be measured in
		// the same zone or it lands a day out for part of every evening.
		LocalDate today = today(mode);
		LocalDate oldest = parseOrNull(days.get(days.size() - 1).getDate());
		int spanDays = oldest == null ? 0 : (int) ChronoUnit.DAYS.between(oldest, today);

		summaryPanel.setVisible(spanDays > 0);
		if (spanDays <= 0)
		{
			return;
		}

		List<PeriodOption> options = buildOptions(spanDays);
		syncOptions(options, period);

		PeriodOption selected = (PeriodOption) periodCombo.getSelectedItem();
		int periodDays = selected == null ? 0 : selected.days;
		int divisor = periodDays > 0 ? periodDays : spanDays;
		LocalDate cutoff = periodDays > 0 ? today.minusDays(periodDays) : oldest;

		long total = 0;
		long best = 0;
		int active = 0;
		for (DayTotal day : days)
		{
			LocalDate date = parseOrNull(day.getDate());
			if (date == null || date.isBefore(cutoff))
			{
				continue;
			}

			total += day.getTotal();
			best = Math.max(best, day.getTotal());
			active++;
		}

		summaryTotal.setText(QuantityFormatter.formatNumber(total) + " XP");
		summaryDetail.setText(QuantityFormatter.formatNumber(total / divisor) + " / day");
		summaryDays.setText("best " + QuantityFormatter.formatNumber(best) + "  \u00b7  "
			+ active + " of " + divisor + (divisor == 1 ? " day played" : " days played"));
	}

	/**
	 * Only offers periods the archive can actually fill, so a selected period is never a
	 * partial one. Months are approximated as 30 days.
	 */
	private static List<PeriodOption> buildOptions(int spanDays)
	{
		List<PeriodOption> options = new ArrayList<>();
		if (spanDays >= 7)
		{
			options.add(new PeriodOption("Last 7 days", 7));
		}
		if (spanDays >= 14)
		{
			options.add(new PeriodOption("Last 14 days", 14));
		}
		for (int month = 1; month <= 12 && month * 30 <= spanDays; month++)
		{
			options.add(new PeriodOption(month == 1 ? "Last month" : "Last " + month + " months", month * 30));
		}

		options.add(new PeriodOption("Whole history", 0));
		return options;
	}

	/**
	 * Rebuilds the dropdown only when the available periods actually changed, so the combo is
	 * not torn down and rebuilt every second while the user is looking at it.
	 */
	private void syncOptions(List<PeriodOption> options, String period)
	{
		boolean same = periodCombo.getItemCount() == options.size();
		for (int i = 0; same && i < options.size(); i++)
		{
			same = periodCombo.getItemAt(i).key().equals(options.get(i).key());
		}

		syncingPeriod = true;
		if (!same)
		{
			periodCombo.removeAllItems();
			for (PeriodOption option : options)
			{
				periodCombo.addItem(option);
			}
		}

		// Falls back to whole history when a stored period is no longer on offer, which happens
		// if retention was lowered or the archive was cleared.
		int index = options.size() - 1;
		for (int i = 0; i < options.size(); i++)
		{
			if (options.get(i).key().equals(period))
			{
				index = i;
				break;
			}
		}
		periodCombo.setSelectedIndex(index);
		syncingPeriod = false;
	}

	private static LocalDate parseOrNull(String isoDate)
	{
		try
		{
			return LocalDate.parse(isoDate);
		}
		catch (DateTimeParseException ex)
		{
			return null;
		}
	}

	/** The current date in whichever zone the active window is keyed by. */
	private static LocalDate today(TrackingMode mode)
	{
		return mode == TrackingMode.UTC_DAY ? LocalDate.now(ZoneOffset.UTC) : LocalDate.now();
	}

	private void syncSelection(Set<String> selection)
	{
		syncing = true;
		checkBoxes.forEach((skill, box) -> box.setSelected(selection.contains(skill)));
		syncing = false;
	}

	private static String selectionSuffix(XpSnapshot snapshot)
	{
		if (snapshot.getSelection().isEmpty())
		{
			return " \u00b7 none selected";
		}
		if (!snapshot.isFiltered())
		{
			return " \u00b7 overall";
		}
		if (snapshot.getSelection().size() == 1)
		{
			return " \u00b7 " + Skills.display(snapshot.getSelection().iterator().next());
		}
		return " \u00b7 " + snapshot.getSelection().size() + " skills";
	}

	private JPanel buildRow(String skillName, int xp, XpSnapshot snapshot)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

		JLabel name = new JLabel(Skills.display(skillName) + levelSuffix(skillName, snapshot));
		name.setFont(FontManager.getRunescapeSmallFont());
		name.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		BufferedImage icon = skillIcon(skillName);
		if (icon != null)
		{
			JLabel iconLabel = new JLabel(new ImageIcon(icon));
			iconLabel.setPreferredSize(new Dimension(20, 20));
			row.add(iconLabel, BorderLayout.WEST);
		}

		JLabel value = new JLabel(QuantityFormatter.formatNumber(xp));
		value.setFont(FontManager.getRunescapeSmallFont());
		value.setForeground(xp > 0 ? ColorScheme.PROGRESS_COMPLETE_COLOR : ColorScheme.MEDIUM_GRAY_COLOR);

		row.add(name, BorderLayout.CENTER);
		row.add(value, BorderLayout.EAST);
		return row;
	}

	/** "  78→79" when the skill levelled inside the window, blank otherwise. */
	private static String levelSuffix(String skillName, XpSnapshot snapshot)
	{
		if (snapshot == null)
		{
			return "";
		}

		int from = snapshot.startLevel(skillName);
		int to = snapshot.endLevel(skillName);
		return to > from ? "  " + from + "\u2192" + to : "";
	}

	/** " · 4h 12m left" for day windows, blank for the rolling window. */
	private static String formatTimeLeft(long windowEndMillis)
	{
		if (windowEndMillis <= 0)
		{
			return "";
		}

		long remaining = windowEndMillis - System.currentTimeMillis();
		if (remaining <= 0)
		{
			return "";
		}

		Duration duration = Duration.ofMillis(remaining);
		long hours = duration.toHours();
		long minutes = duration.toMinutes() % 60;

		if (hours > 0)
		{
			return " \u00b7 " + hours + "h " + minutes + "m left";
		}
		return minutes > 0 ? " \u00b7 " + minutes + "m left" : " \u00b7 under a minute left";
	}

	private BufferedImage skillIcon(String skillName)
	{
		try
		{
			return skillIconManager.getSkillImage(Skill.valueOf(skillName), true);
		}
		catch (IllegalArgumentException ex)
		{
			// Stored data references a skill this client version does not know about.
			return null;
		}
	}

	/** Left-aligns a child of a vertical BoxLayout. Width is handled by WideLabel/WidePanel. */
	private static void stretch(JComponent component)
	{
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
	}

	/** One entry in the period dropdown. days of 0 means the whole archive. */
	private static final class PeriodOption
	{
		private final String label;
		private final int days;

		PeriodOption(String label, int days)
		{
			this.label = label;
			this.days = days;
		}

		String key()
		{
			return days <= 0 ? "ALL" : Integer.toString(days);
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	/**
	 * Fills the width of a vertical BoxLayout instead of shrinking to its text, while keeping
	 * its natural height. Recomputed on every layout pass rather than captured once, so it
	 * stays correct when text, font, or border are set later.
	 */
	private static class WideLabel extends JLabel
	{
		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/** Same, for a container that should fill the width but not absorb vertical slack. */
	private static class WidePanel extends JPanel
	{
		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}
}
