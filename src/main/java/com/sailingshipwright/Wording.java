package com.sailingshipwright;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/** The plain-words lines for effects the stats table has no number for, and the one-line summaries. */
final class Wording
{
	/**
	 * Sea creatures and their max hit, the only hand-kept data: a keel fully blocks a creature whose max hit is at or
	 * below its flat armour. OSRS Wiki, Keel, damage table (boats-and-parts.md 3.4, fetched 2026-12-02).
	 */
	private static final Map<String, Integer> CREATURE_MAX_HIT = new LinkedHashMap<>();

	static
	{
		CREATURE_MAX_HIT.put("dolphins", 2);
		CREATURE_MAX_HIT.put("eagle rays", 3);
		CREATURE_MAX_HIT.put("terns", 3);
		CREATURE_MAX_HIT.put("butterfly rays", 4);
		CREATURE_MAX_HIT.put("bull sharks", 5);
		CREATURE_MAX_HIT.put("mogres", 6);
		CREATURE_MAX_HIT.put("stingrays", 6);
		CREATURE_MAX_HIT.put("ospreys", 6);
		CREATURE_MAX_HIT.put("narwhals", 7);
		CREATURE_MAX_HIT.put("hammerhead sharks", 7);
		CREATURE_MAX_HIT.put("manta rays", 8);
		CREATURE_MAX_HIT.put("frigatebirds", 8);
		CREATURE_MAX_HIT.put("tiger sharks", 9);
		CREATURE_MAX_HIT.put("pygmy krakens", 10);
		CREATURE_MAX_HIT.put("albatross", 10);
		CREATURE_MAX_HIT.put("orcas", 13);
		CREATURE_MAX_HIT.put("spined krakens", 14);
		CREATURE_MAX_HIT.put("great whites", 15);
		CREATURE_MAX_HIT.put("armoured krakens", 18);
		CREATURE_MAX_HIT.put("veiled krakens", 19);
		CREATURE_MAX_HIT.put("vampyre krakens", 22);
	}

	/** What a tier with no stat change and no known effect does, said plainly. */
	static final String NO_CHANGE = "no change to the boat's stats";

	private Wording()
	{
	}

	/** The creatures a keel newly blocks going from {@code flatBefore} to {@code flatAfter} flat armour, A-Z. */
	static List<String> newlyBlocked(int flatBefore, int flatAfter)
	{
		final TreeSet<String> out = new TreeSet<>();
		for (Map.Entry<String, Integer> e : CREATURE_MAX_HIT.entrySet())
		{
			if (e.getValue() > flatBefore && e.getValue() <= flatAfter)
			{
				out.add(e.getKey());
			}
		}
		return new ArrayList<>(out);
	}

	/**
	 * One plain sentence for a facility whose effect has no number in the tables (facilities.md; "not published"
	 * where the wiki says so). "" when the stats say it already.
	 */
	static String sentence(Part part)
	{
		final String family = part.family();
		switch (family)
		{
			case Families.HOOK:
				return "higher salvage success chance (rate not published)";
			case Families.NET:
				return "trawl fish at sea";
			case Families.CHUM:
				return "cuts more offcuts per tick";
			case "teleport focus":
				return part.name.toLowerCase(Locale.ROOT).contains("greater") ? "also Teleport to Boat" : "Summon Boat spell";
			case "salvaging station":
				return "sort salvage at sea";
			case "bosun's workbench":
				return "crew repair the boat with repair kits from the cargo hold";
			case "fathom stone":
				return "locate trawling shoals";
			case Families.KEG:
				return "passive boat effect from its ale";
			case Families.ANCHOR:
				return "stop and hold position";
			case "range":
				return "cook food at sea";
			case "crystal extractor":
				return "harvests wind motes";
			default:
				return "";
		}
	}

	/** The build list's shorter wording of the sentences above that run long; an opened row keeps the full sentence. */
	private static final Map<String, String> BRIEF = new LinkedHashMap<>();

	static
	{
		BRIEF.put("higher salvage success chance", "better salvage odds");
		BRIEF.put("cuts more offcuts per tick", "more offcuts per tick");
		BRIEF.put("crew repair the boat with repair kits from the cargo hold", "crew repairs at sea");
		BRIEF.put("locate trawling shoals", "finds trawling shoals");
		BRIEF.put("passive boat effect from its ale", "passive ale effect");
		BRIEF.put("stop and hold position", "holds position");
		BRIEF.put("also Teleport to Boat", "Teleport to Boat");
		BRIEF.put("60% of fired cannonballs come back", "saves 60% of shots");
		BRIEF.put(NO_CHANGE, "no stat change");
	}

	/** The list's shorter wording of {@code line}, or null when it has none. */
	static String brief(String line)
	{
		return BRIEF.get(line);
	}

	/** The one-line effect of an upgrade: its first three changes, else its sentence, else the DB description. */
	static String summary(List<StatDelta.Change> changes, Part target)
	{
		final List<String> parts = new ArrayList<>();
		for (StatDelta.Change c : changes)
		{
			if (parts.size() < 3 && !c.worse)
			{
				parts.add(c.brief);
			}
		}
		if (!parts.isEmpty())
		{
			return String.join(" · ", parts);
		}
		final String s = sentence(target);
		return s.isEmpty() ? NO_CHANGE : s;
	}
}
