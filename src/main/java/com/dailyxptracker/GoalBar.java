package com.dailyxptracker;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

class GoalBar extends JComponent
{
	private static final int HEIGHT = 16;

	private long value;
	private long goal;

	GoalBar()
	{
		setToolTipText("Progress toward your daily XP goal");
	}

	void setProgress(long value, long goal)
	{
		this.value = value;
		this.goal = goal;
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
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		int w = getWidth();
		int h = getHeight();

		g2.setColor(ColorScheme.DARK_GRAY_COLOR);
		g2.fillRect(0, 0, w, h);

		double fraction = goal <= 0 ? 0 : Math.min(1.0, (double) value / (double) goal);
		g2.setColor(fraction >= 1.0 ? ColorScheme.PROGRESS_COMPLETE_COLOR : ColorScheme.BRAND_ORANGE);
		g2.fillRect(0, 0, (int) Math.round(w * fraction), h);

		String text = Math.round(fraction * 100) + "%";
		g2.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics fm = g2.getFontMetrics();
		g2.setColor(Color.WHITE);
		g2.drawString(text, (w - fm.stringWidth(text)) / 2, (h + fm.getAscent()) / 2 - 1);

		g2.dispose();
	}
}