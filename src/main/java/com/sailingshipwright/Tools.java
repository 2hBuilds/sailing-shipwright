package com.sailingshipwright;

import java.util.Arrays;
import net.runelite.api.gameval.ItemID;

/**
 * The tools a boat facility is built with, a saw and a hammer (OSRS Wiki, Boat facilities), and every item that is
 * one of them. The shipyard has free crates of both.
 */
final class Tools
{
	/** One of the two, with the items that serve as it, the one to picture first. */
	enum Kind
	{
		SAW("saw", ItemID.POH_SAW, ItemID.WEARABLE_SAW, ItemID.WEARABLE_SAW_OFFHAND, ItemID.EYEGLO_CRYSTAL_SAW),
		HAMMER("hammer", ItemID.HAMMER, ItemID.IMCANDO_HAMMER, ItemID.IMCANDO_HAMMER_OFFHAND);

		/** "saw" or "hammer". */
		final String word;
		private final int[] ids;

		Kind(String word, int... ids)
		{
			this.word = word;
			this.ids = ids;
		}

		/** The items that serve, in order of preference. */
		int[] ids()
		{
			return ids.clone();
		}
	}

	private Tools()
	{
	}

	/** Whether an item is a saw or a hammer: a facility is built with them, so they are never "in the way". */
	static boolean is(int itemId)
	{
		return Arrays.stream(Kind.values()).anyMatch(k -> Arrays.stream(k.ids).anyMatch(id -> id == itemId));
	}
}
