package com.sailingshipwright;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What could go in one of a boat's free hotspots: per family the best tier you can build (or the first one a level away). */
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
}
