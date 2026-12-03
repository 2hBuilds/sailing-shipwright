package com.sailingshipwright;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Facility families, from the names the game gives its rows: "Adamant cannon" and "Steel cannon" are one family, so
 * a built steel cannon upgrades to an adamant one. Tiers of a family are the rows in the hotspot's own option order.
 */
final class Families
{
	static final String CANNON = "cannon";
	static final String HOOK = "salvaging hook";
	static final String NET = "trawling net";
	static final String CHUM = "chum";
	static final String CARGO = "cargo hold";
	static final String INOCULATION = "inoculation station";
	static final String ANCHOR = "anchor";
	static final String BALLISTIC = "ballistic attractor";
	static final String KEG = "keg";

	/** Tier words the game puts before a family name. */
	private static final Set<String> TIERS = new HashSet<>(Arrays.asList(
		"bronze", "iron", "steel", "mithril", "adamant", "rune", "dragon",
		"basic", "wooden", "oak", "teak", "mahogany", "camphor", "ironwood", "rosewood",
		"rope", "linen", "hemp", "cotton"));

	private Families()
	{
	}

	/** Whether {@code word} (lower case) is a tier word. */
	static boolean isTier(String word)
	{
		return TIERS.contains(word);
	}

	static String of(String name)
	{
		String n = name.toLowerCase(Locale.ROOT).trim();
		final int space = n.indexOf(' ');
		if (space > 0 && TIERS.contains(n.substring(0, space)))
		{
			n = n.substring(space + 1);
		}
		if (n.contains("chum"))
		{
			return CHUM;
		}
		if (n.contains("teleport"))
		{
			return "teleport focus";
		}
		if (n.endsWith("catcher"))
		{
			return "wind catcher";
		}
		if (n.startsWith("fathom"))
		{
			return "fathom stone";
		}
		if (n.startsWith("innoculation") || n.startsWith("inoculation"))
		{
			return INOCULATION;
		}
		return n;
	}

	/**
	 * How many of a family one boat may hold when the DB gives no limit: two cannons (facilities.md 2.3), hooks, nets
	 * and kegs as many as there are spots (each ale its own effect), every other kind one, because a second gives
	 * nothing (wind catcher, focus, extractor and the like; facilities.md 7).
	 */
	static int defaultLimit(String family)
	{
		switch (family)
		{
			case CANNON:
				return 2;
			case HOOK:
			case NET:
			case KEG:
				return Integer.MAX_VALUE;
			default:
				return 1;
		}
	}
}
