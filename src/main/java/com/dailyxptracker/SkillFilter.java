package com.dailyxptracker;

public enum SkillFilter
{
	ALL("All skills"),
	COMBAT("Combat skills"),
	NON_COMBAT("Non-combat skills"),
	CUSTOM("Custom selection");

	private final String label;

	SkillFilter(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
