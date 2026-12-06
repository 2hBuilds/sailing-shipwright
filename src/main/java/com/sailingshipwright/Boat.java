package com.sailingshipwright;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** One owned boat as the game's varbits describe it. Immutable. */
final class Boat
{
	/** Boat types (SailingBoat.COL_TYPE_ID). */
	static final int RAFT = 0;
	static final int SKIFF = 1;
	static final int SLOOP = 2;

	/** One facility hotspot: what may go there and what is built (null = free). */
	static final class Hotspot
	{
		/** The game's index, 0-based; the drawing shows index + 1. */
		final int index;
		final List<Part> options;
		final Part built;
		/** The hotspot's tile in the boat's template, packed as the game packs a coord (level, x, y); -1 unknown. */
		final int coord;

		Hotspot(int index, List<Part> options, Part built, int coord)
		{
			this.index = index;
			this.options = options;
			this.built = built;
			this.coord = coord;
		}

		/** The tile's x in the template, or -1. */
		int tileX()
		{
			return coord < 0 ? -1 : (coord >> 14) & 0x3fff;
		}

		/** The tile's y in the template, or -1. */
		int tileY()
		{
			return coord < 0 ? -1 : coord & 0x3fff;
		}

		boolean free()
		{
			return built == null;
		}

		int number()
		{
			return index + 1;
		}
	}

	/** Slot 1..5. */
	final int slot;
	final int type;
	final String typeName;
	final String name;
	final String location;
	final boolean aboard;
	final boolean temporary;
	/** Each slot's option list; an empty list = the slot is not on this boat (a raft's keel). */
	final Map<Slot, List<Part>> options;
	/** Each slot's part; absent = empty (no brazier). */
	final Map<Slot, Part> parts;
	final List<Hotspot> hotspots;
	/** The Sailing level this type of boat needs to be bought (read from the game's boat table). */
	final int levelRequired;

	Boat(int slot, int type, String typeName, String name, String location, boolean aboard, boolean temporary,
		Map<Slot, List<Part>> options, Map<Slot, Part> parts, List<Hotspot> hotspots, int levelRequired)
	{
		this.levelRequired = levelRequired;
		this.slot = slot;
		this.type = type;
		this.typeName = typeName;
		this.name = name;
		this.location = location;
		this.aboard = aboard;
		this.temporary = temporary;
		this.options = Collections.unmodifiableMap(new EnumMap<>(options));
		this.parts = Collections.unmodifiableMap(parts.isEmpty() ? new EnumMap<>(Slot.class) : new EnumMap<>(parts));
		this.hotspots = Collections.unmodifiableList(hotspots);
	}

	boolean has(Slot slot)
	{
		final List<Part> list = options.get(slot);
		return list != null && !list.isEmpty();
	}

	Part part(Slot slot)
	{
		return parts.get(slot);
	}

	/** The hotspot holding the cargo hold, or the first hotspot whose only options are cargo holds; null if none. */
	Hotspot cargoHotspot()
	{
		for (Hotspot h : hotspots)
		{
			if (h.built != null && Families.CARGO.equals(h.built.family()))
			{
				return h;
			}
		}
		for (Hotspot h : hotspots)
		{
			if (!h.options.isEmpty() && h.options.stream().allMatch(p -> Families.CARGO.equals(p.family())))
			{
				return h;
			}
		}
		return null;
	}

	/** The boat's stats: every part and built facility added up. */
	Stats totals()
	{
		return totalsWith(null, null);
	}

	/**
	 * The stats with one thing swapped: {@code oldPart} (null for a free spot) taken out and {@code newPart} put in,
	 * found by identity among this boat's parts and facilities.
	 */
	Stats totalsWith(Part oldPart, Part newPart)
	{
		Stats sum = Stats.NONE;
		boolean swapped = oldPart == null;
		for (Part p : parts.values())
		{
			if (!swapped && p == oldPart)
			{
				swapped = true;
				continue;
			}
			sum = sum.plus(p.stats);
		}
		for (Hotspot h : hotspots)
		{
			if (h.built == null)
			{
				continue;
			}
			if (!swapped && h.built == oldPart)
			{
				swapped = true;
				continue;
			}
			sum = sum.plus(h.built.stats);
		}
		return newPart == null ? sum : sum.plus(newPart.stats);
	}

	/** How many built facilities belong to {@code family}. */
	int built(String family)
	{
		int n = 0;
		for (Hotspot h : hotspots)
		{
			if (h.built != null && family.equals(h.built.family()))
			{
				n++;
			}
		}
		return n;
	}
}
