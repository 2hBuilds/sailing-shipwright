package com.sailingshipwright;

/** The player's real Sailing and Construction levels. */
final class Levels
{
	final int sailing;
	final int construction;

	Levels(int sailing, int construction)
	{
		this.sailing = sailing;
		this.construction = construction;
	}

	/**
	 * How many boats the player may own at this Sailing level: 1 / 2 / 3 / 4 / 5 at Sailing 1 / 15 / 50 / 78 / 91
	 * (OSRS Wiki, Boat; boats-and-parts.md section 1).
	 */
	int boatLimit()
	{
		final int[] at = {1, 15, 50, 78, 91};
		int limit = 0;
		for (int level : at)
		{
			if (sailing >= level)
			{
				limit++;
			}
		}
		return Math.max(1, limit);
	}
}
