package com.dailyxptracker;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.JComponent;
import java.awt.Color;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.util.QuantityFormatter;

class HistoryChart extends JComponent
{
	private static final int HEIGHT = 56;
	/** More than this and the bars get too narrow to read in a sidebar. */
	static final int MAX_BARS = 14;
	private static final DateTimeFormatter TOOLTIP_DAY = DateTimeFormatter.ofPattern("EEE d MMM");
	
	private long goal;
	private boolean showMean = true;
	private List<DayTotal> days = Collections.emptyList();

	HistoryChart()
	{
		// Registers with ToolTipManager; the real text comes from getToolTipText(MouseEvent).
		setToolTipText("");
	}

	void setGoal(long goal)
	{
		this.goal = Math.max(0, goal);
		repaint();
	}

	void setShowMean(boolean showMean)
	{
		this.showMean = showMean;
		repaint();
	}

	/** Takes the newest-first list used everywhere else and flips it for drawing. */
	void setDays(List<DayTotal> newestFirst)
	{
		List<DayTotal> trimmed = new ArrayList<>(
			newestFirst.subList(0, Math.min(MAX_BARS, newestFirst.size())));
		Collections.reverse(trimmed);
		this.days = trimmed;
		repaint();
	}

	@Override
	public Dimension getPreferredSize()
	{
		return new Dimension(0, HEIGHT);
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, HEIGHT);
	}

	@Override
	public Dimension getMinimumSize()
	{
		return new Dimension(0, HEIGHT);
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		if (days.isEmpty())
		{
			return;
		}

		Graphics2D g2 = (Graphics2D) g.create();
		int w = getWidth();
		int h = getHeight();

		long max = 0;
		long sum = 0;
		for (DayTotal day : days)
		{
			max = Math.max(max, day.getTotal());
			sum += day.getTotal();
		}

		// The goal shares the vertical scale, so its line is always on screen even in a week
		// where nothing came close to it.
		long scale = Math.max(max, goal);
		if (scale <= 0)
		{
			g2.dispose();
			return;
		}

		int slot = Math.max(2, w / days.size());
		int barWidth = Math.max(1, slot - 2);

		for (int i = 0; i < days.size(); i++)
		{
			long total = days.get(i).getTotal();
			int barHeight = (int) Math.round((double) total / scale * (h - 2));
			int x = i * slot;
			int y = h - barHeight;

			g2.setColor(barColour(total, max));
			g2.fillRect(x, y, barWidth, Math.max(1, barHeight));
		}

		if (showMean)
		{
			long mean = sum / days.size();
			int meanY = h - (int) Math.round((double) mean / scale * (h - 2));
			g2.setColor(ColorScheme.LIGHT_GRAY_COLOR);
			g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f,
				new float[]{2f, 3f}, 0f));
			g2.drawLine(0, meanY, w, meanY);
		}
		// Drawn last so it sits above the bars and the mean. Solid and white to separate it
		// from the dashed grey mean line.
		if (goal > 0)
		{
			int goalY = h - (int) Math.round((double) goal / scale * (h - 2));
			g2.setColor(Color.WHITE);
			g2.setStroke(new BasicStroke(1f));
			g2.drawLine(0, goalY, w, goalY);
		}

		g2.dispose();
	}

	/**
	 * Green once a day met the goal, orange otherwise. With no goal set there is nothing to
	 * pass or fail, so it falls back to highlighting the best day in view.
	 */
	private Color barColour(long total, long max)
	{
		if (goal > 0)
		{
			return total >= goal ? ColorScheme.PROGRESS_COMPLETE_COLOR : ColorScheme.BRAND_ORANGE;
		}
		return total >= max ? ColorScheme.BRAND_ORANGE : ColorScheme.PROGRESS_COMPLETE_COLOR;
	}

	@Override
	public String getToolTipText(MouseEvent event)
	{
		if (days.isEmpty())
		{
			return null;
		}

		int slot = Math.max(2, getWidth() / days.size());
		int index = event.getX() / slot;
		if (index < 0 || index >= days.size())
		{
			return null;
		}

		DayTotal day = days.get(index);
		String text = formatDay(day.getDate()) + ": " + QuantityFormatter.formatNumber(day.getTotal()) + " XP";
		if (goal <= 0)
		{
			return text;
		}

		long difference = day.getTotal() - goal;
		return difference >= 0
			? text + " (" + QuantityFormatter.formatNumber(difference) + " over goal)"
			: text + " (" + QuantityFormatter.formatNumber(-difference) + " short)";
	}

	private static String formatDay(String isoDate)
	{
		try
		{
			return TOOLTIP_DAY.format(LocalDate.parse(isoDate));
		}
		catch (DateTimeParseException ex)
		{
			return isoDate;
		}
	}
}