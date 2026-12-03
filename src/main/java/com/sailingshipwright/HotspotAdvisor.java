package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What could go in a boat's free hotspots: per family the best tier you can build, and the best pick. */
final class HotspotAdvisor
{
	/** One thing that fits a free hotspot. */
	static final class Option
	{
		final Part part;
		final boolean buildable;
		final boolean schematic;
		/** "Sailing 73, 3 to go" when locked, else "". */
		final String lock;
		final List<StatDelta.Change> changes;
		/** "2nd cannon" when one of the family is built already, else "". */
		final String ordinal;

		Option(Part part, boolean buildable, boolean schematic, String lock, List<StatDelta.Change> changes, String ordinal)
		{
			this.part = part;
			this.buildable = buildable;
			this.schematic = schematic;
			this.lock = lock;
			this.changes = changes;
			this.ordinal = ordinal;
		}

		String summary()
		{
			return Wording.summary(changes, part);
		}
	}

	/** Free hotspots that take the same things, shown together. */
	static final class Group
	{
		final String label;
		final List<Integer> spots;
		/** The options not already listed by an earlier group. */
		final List<Option> options;
		/** true when some of this group's options were listed by an earlier group. */
		final boolean alsoAbove;

		Group(String label, List<Integer> spots, List<Option> options, boolean alsoAbove)
		{
			this.label = label;
			this.spots = spots;
			this.options = options;
			this.alsoAbove = alsoAbove;
		}
	}

	private HotspotAdvisor()
	{
	}

	/** The options for one free hotspot, in the game's family order. */
	static List<Option> options(Boat boat, Boat.Hotspot spot, Levels levels, boolean showLocked)
	{
		final Map<String, List<Part>> families = new LinkedHashMap<>();
		for (Part p : spot.options)
		{
			families.computeIfAbsent(p.family(), k -> new ArrayList<>()).add(p);
		}
		final List<Option> out = new ArrayList<>();
		for (Map.Entry<String, List<Part>> e : families.entrySet())
		{
			final String family = e.getKey();
			final int built = boat.built(family);
			if (built >= Families.defaultLimit(family))
			{
				continue;
			}
			final List<Part> tiers = e.getValue();
			Part best = null;
			for (Part p : tiers)
			{
				if (p.buildable(levels))
				{
					best = p;
				}
			}
			final String ordinal = built == 1 ? "2nd" : "";
			if (best != null)
			{
				out.add(new Option(best, true, Schematics.needed(best), "", StatDelta.between(null, best), ordinal));
			}
			else if (showLocked && UpgradeFinder.gap(tiers.get(0), levels) <= UpgradeFinder.SOON)
			{
				final Part first = tiers.get(0);
				out.add(new Option(first, false, Schematics.needed(first), Upgrade.lockText(first, levels),
					StatDelta.between(null, first), ordinal));
			}
		}
		return out;
	}

	/** What kind of spot takes these options: "CANNON SPOT", "CHUM OR MISC SPOT" ... */
	static String kind(List<Part> options)
	{
		final Set<String> f = new LinkedHashSet<>();
		for (Part p : options)
		{
			f.add(p.family());
		}
		final Set<String> rest = new LinkedHashSet<>(f);
		rest.remove(Families.CANNON);
		rest.remove(Families.BALLISTIC);
		if (f.size() == 1 && f.contains(Families.CARGO))
		{
			return "CARGO HOLD SPOT";
		}
		if (f.size() == 1 && f.contains(Families.INOCULATION))
		{
			return "INOCULATION SPOT";
		}
		if (f.contains(Families.CARGO))
		{
			return "ANY FACILITY SPOT";
		}
		if (f.contains(Families.HOOK) || f.contains(Families.NET))
		{
			return "HOOK OR NET SPOT";
		}
		if (f.contains(Families.CANNON) && rest.isEmpty())
		{
			return "CANNON SPOT";
		}
		if (f.contains(Families.CHUM))
		{
			return f.size() == 1 ? "CHUM SPOT" : "CHUM OR MISC SPOT";
		}
		if (f.contains(Families.ANCHOR))
		{
			return "ANCHOR OR MISC SPOT";
		}
		if (f.contains(Families.CANNON))
		{
			return "CANNON OR MISC SPOT";
		}
		return "MISC SPOT";
	}

	/** The free hotspots grouped by kind, each option listed once (in the first group that takes it). */
	static List<Group> groups(Boat boat, Levels levels, boolean showLocked)
	{
		final Map<String, List<Boat.Hotspot>> byKind = new LinkedHashMap<>();
		for (Boat.Hotspot h : boat.hotspots)
		{
			if (h.free())
			{
				byKind.computeIfAbsent(kind(h.options), k -> new ArrayList<>()).add(h);
			}
		}
		final List<String> order = new ArrayList<>(byKind.keySet());
		order.sort((a, b) -> rank(a) - rank(b));
		final Set<Integer> listed = new HashSet<>();
		final List<Group> out = new ArrayList<>();
		for (String label : order)
		{
			final List<Boat.Hotspot> spots = byKind.get(label);
			final List<Integer> numbers = new ArrayList<>();
			for (Boat.Hotspot h : spots)
			{
				numbers.add(h.index);
			}
			final List<Option> fresh = new ArrayList<>();
			boolean also = false;
			for (Option o : options(boat, spots.get(0), levels, showLocked))
			{
				if (listed.add(o.part.row))
				{
					fresh.add(o);
				}
				else
				{
					also = true;
				}
			}
			out.add(new Group(label, Collections.unmodifiableList(numbers), Collections.unmodifiableList(fresh), also));
		}
		return out;
	}

	private static int rank(String label)
	{
		final String[] order = {"CANNON SPOT", "CANNON OR MISC SPOT", "CHUM SPOT", "CHUM OR MISC SPOT", "MISC SPOT",
			"ANCHOR OR MISC SPOT", "HOOK OR NET SPOT", "CARGO HOLD SPOT", "INOCULATION SPOT", "ANY FACILITY SPOT"};
		for (int i = 0; i < order.length; i++)
		{
			if (order[i].equals(label))
			{
				return i;
			}
		}
		return order.length;
	}

	/**
	 * The best pick for a spot: the option you can build now with the most of its materials in hand (the share of
	 * materials fully owned); ties go to the game's order. null when nothing can be built.
	 */
	static Option bestPick(List<Option> options, Materials materials)
	{
		Option best = null;
		double bestShare = -1;
		for (Option o : options)
		{
			if (!o.buildable)
			{
				continue;
			}
			final double share = materials.ownedShare(o.part.materials, 1);
			if (share > bestShare)
			{
				best = o;
				bestShare = share;
			}
		}
		return best;
	}
}
