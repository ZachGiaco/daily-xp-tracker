package com.dailyxptracker;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;
import net.runelite.client.util.QuantityFormatter;

import static net.runelite.api.MenuAction.RUNELITE_OVERLAY_CONFIG;
import static net.runelite.client.ui.overlay.OverlayManager.OPTION_CONFIGURE;

class DailyXpOverlay extends OverlayPanel
{
	private final DailyXpConfig config;

	/** Written from the client thread, read from the EDT during render. */
	private volatile XpSnapshot snapshot;

	@Inject
	DailyXpOverlay(DailyXpPlugin plugin, DailyXpConfig config)
	{
		super(plugin);
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		getMenuEntries().add(new OverlayMenuEntry(RUNELITE_OVERLAY_CONFIG, OPTION_CONFIGURE, "Daily XP overlay"));
	}

	void setSnapshot(XpSnapshot snapshot)
	{
		this.snapshot = snapshot;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		panelComponent.getChildren().clear();
		XpSnapshot current = snapshot;
		if (!config.showOverlay() || current == null || current.getTotal() <= 0)
		{
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(140, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text(current.getMode().getShortLabel())
			.color(Color.WHITE)
			.build());

		panelComponent.getChildren().add(LineComponent.builder()
			.left("Total")
			.right(QuantityFormatter.quantityToRSDecimalStack(clampToInt(current.getTotal())))
			.build());

		int rows = Math.max(0, config.overlaySkillCount());
		int added = 0;
		for (Map.Entry<String, Integer> entry : current.getGains().entrySet())
		{
			if (added >= rows)
			{
				break;
			}

			panelComponent.getChildren().add(LineComponent.builder()
				.left(Skills.display(entry.getKey()))
				.right(QuantityFormatter.quantityToRSDecimalStack(entry.getValue()))
				.build());
			added++;
		}

		return super.render(graphics);
	}

	private static int clampToInt(long value)
	{
		return (int) Math.min(value, Integer.MAX_VALUE);
	}
}
