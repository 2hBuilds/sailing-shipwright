package com.sailingshipwright;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** One part or facility row: what it is, what it needs and what it does. Immutable. */
final class Part
{
	/** One material: an item and how many. */
	static final class Need
	{
		final int itemId;
		final int quantity;

		Need(int itemId, int quantity)
		{
			this.itemId = itemId;
			this.quantity = quantity;
		}
	}

	/** A cannon's numbers ({@code SailingCombatFacility}). */
	static final class Combat
	{
		final int accuracy;
		final int damage;
		final int rangedLevel;

		Combat(int accuracy, int damage, int rangedLevel)
		{
			this.accuracy = accuracy;
			this.damage = damage;
			this.rangedLevel = rangedLevel;
		}
	}

	final int row;
	final PartTable table;
	final String name;
	final String description;
	final int sailing;
	final int construction;
	final List<Need> materials;
	final Stats stats;
	/** null when not a cannon. */
	final Combat combat;

	Part(int row, PartTable table, String name, String description, int sailing, int construction, List<Need> materials,
		Stats stats, Combat combat)
	{
		this.row = row;
		this.table = table;
		this.name = name;
		this.description = description;
		this.sailing = sailing;
		this.construction = construction;
		this.materials = Collections.unmodifiableList(materials);
		this.stats = stats;
		this.combat = combat;
	}

	/**
	 * The tier word, lower case: "camphor" from "Camphor hull", "adamant" from "Adamant cannon", "advanced" from
	 * "Advanced chum station", "spreader" from "Chum spreader"; "basic" for a first tier named without one
	 * ("Cargo hold", "Chum station").
	 */
	String tier()
	{
		final String lower = name.toLowerCase(Locale.ROOT).trim();
		final int space = lower.indexOf(' ');
		final String first = space < 0 ? lower : lower.substring(0, space);
		if (Families.isTier(first))
		{
			return first;
		}
		if (lower.startsWith("chum ") && !lower.equals("chum station"))
		{
			return lower.substring(5);
		}
		for (String plain : new String[]{"cargo hold", "chum station", "teleport focus", "teleportation focus", "wind catcher",
			"fathom stone", "salvaging hook", "trawling net"})
		{
			if (lower.equals(plain))
			{
				return "basic";
			}
		}
		return first;
	}

	/** The family this facility belongs to: the name without its tier word, chum, focus and catcher kinds joined. */
	String family()
	{
		return Families.of(name);
	}

	/** Whether the levels are met. */
	boolean buildable(Levels levels)
	{
		return levels.sailing >= sailing && levels.construction >= construction;
	}

	@Override
	public String toString()
	{
		return name;
	}
}
