package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Per slot of a boat, the best tier buildable at your levels, the tier after it, or why there is none. Tiers are the
 * option list's order: the game's own (runelite-api.md 1a).
 */
final class UpgradeFinder
{
	/** A tier this many levels away or fewer is shown locked ("2 to go"); further off, the slot reads MAX. */
	static final int SOON = 5;

	private UpgradeFinder()
	{
	}

	/** One slot: {@code current} is the built tier (null for empty) among {@code tiers}. */
	static Upgrade evaluate(String tag, String title, Slot slot, List<Integer> hotspots, List<Part> tiers, Part current,
		Levels levels)
	{
		final int at = current == null ? -1 : tiers.indexOf(current);
		int best = -1;
		for (int i = at + 1; i < tiers.size(); i++)
		{
			if (tiers.get(i).buildable(levels))
			{
				best = i;
			}
		}
		if (best >= 0)
		{
			final Part target = tiers.get(best);
			final Part next = best + 1 < tiers.size() ? tiers.get(best + 1) : null;
			return new Upgrade(tag, title, slot, hotspots, current, target, next, Upgrade.State.READY,
				StatDelta.between(current, target), tiers, false);
		}
		if (at + 1 >= tiers.size())
		{
			return new Upgrade(tag, title, slot, hotspots, current, null, null, Upgrade.State.TOP, Collections.emptyList(),
				tiers, false);
		}
		final Part next = tiers.get(at + 1);
		if (gap(next, levels) <= SOON)
		{
			return new Upgrade(tag, title, slot, hotspots, current, next, null, Upgrade.State.LOCKED,
				StatDelta.between(current, next), tiers, false);
		}
		return new Upgrade(tag, title, slot, hotspots, current, null, next, Upgrade.State.MAX, Collections.emptyList(),
			tiers, false);
	}

	/** The most levels a part is away in either skill (0 when buildable). */
	static int gap(Part p, Levels levels)
	{
		return Math.max(0, Math.max(p.sailing - levels.sailing, p.construction - levels.construction));
	}

	/**
	 * Every slot of a boat: the core parts (hull, sails, keel, helm, the cargo hold as E, the brazier when built or
	 * close), then each built facility, identical upgrades of one family joined ("HOOKS ×2").
	 */
	static List<Upgrade> forBoat(Boat boat, Levels levels)
	{
		final List<Upgrade> out = new ArrayList<>();
		for (Slot slot : Slot.values())
		{
			if (slot == Slot.BRAZIER)
			{
				final Upgrade cargo = cargo(boat, levels);
				if (cargo != null)
				{
					out.add(cargo);
				}
			}
			if (!boat.has(slot))
			{
				continue;
			}
			final Upgrade u = evaluate(slot.letter, slot.title, slot, Collections.emptyList(), boat.options.get(slot),
				boat.part(slot), levels);
			// An empty slot (no brazier yet) is shown only when something can be built there soon.
			if (u.current != null || u.state == Upgrade.State.READY || u.state == Upgrade.State.LOCKED)
			{
				out.add(u);
			}
		}

		final Map<String, List<Integer>> groups = new LinkedHashMap<>();
		final Map<String, Boat.Hotspot> first = new LinkedHashMap<>();
		final Boat.Hotspot cargoSpot = boat.cargoHotspot();
		for (Boat.Hotspot h : boat.hotspots)
		{
			if (h.built == null || h == cargoSpot)
			{
				continue;
			}
			final List<Part> tiers = familyTiers(h.options, h.built.family());
			final Upgrade probe = evaluate("", "", null, Collections.emptyList(), tiers, h.built, levels);
			final String key = h.built.row + ">" + (probe.target == null ? "-" : probe.target.row) + ":" + probe.state;
			groups.computeIfAbsent(key, k -> new ArrayList<>()).add(h.index);
			first.putIfAbsent(key, h);
		}
		for (Map.Entry<String, List<Integer>> e : groups.entrySet())
		{
			final Boat.Hotspot h = first.get(e.getKey());
			final List<Integer> spots = e.getValue();
			final StringBuilder tag = new StringBuilder();
			for (int index : spots)
			{
				if (tag.length() > 0)
				{
					tag.append('·');
				}
				tag.append(index + 1);
			}
			String title = shortTitle(h.built.family());
			if (spots.size() > 1)
			{
				title = title + "S ×" + spots.size();
			}
			out.add(evaluate(tag.toString(), title, null, spots, familyTiers(h.options, h.built.family()), h.built, levels));
		}
		return out;
	}

	/** The cargo hold as callout E, from its hotspot; null when the boat has none built. */
	private static Upgrade cargo(Boat boat, Levels levels)
	{
		final Boat.Hotspot h = boat.cargoHotspot();
		if (h == null || h.built == null)
		{
			return null;
		}
		return evaluate("E", "CARGO HOLD", null, Collections.singletonList(h.index),
			familyTiers(h.options, Families.CARGO), h.built, levels);
	}

	/** The options of one family, in the hotspot's order. */
	static List<Part> familyTiers(List<Part> options, String family)
	{
		final List<Part> out = new ArrayList<>();
		for (Part p : options)
		{
			if (family.equals(p.family()))
			{
				out.add(p);
			}
		}
		return out;
	}

	/** A short upper-case title for a facility family. */
	static String shortTitle(String family)
	{
		switch (family)
		{
			case Families.HOOK:
				return "HOOK";
			case Families.NET:
				return "NET";
			case Families.CHUM:
				return "CHUM STATION";
			default:
				return family.toUpperCase(Locale.ROOT);
		}
	}
}
