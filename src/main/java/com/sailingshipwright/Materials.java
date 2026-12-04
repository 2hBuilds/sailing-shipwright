package com.sailingshipwright;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/** Have / need for an upgrade's materials, and what all the ready upgrades of a boat still need together. */
final class Materials
{
	enum Status
	{
		/** have >= need: green tick. */
		ALL,
		/** 0 < have < need: amber half-circle. */
		SOME,
		/** have 0: red cross. */
		NONE
	}

	/** One material row. */
	static final class Line
	{
		final int itemId;
		final String name;
		final int need;
		final int have;
		final int bank;
		final int inventory;

		Line(int itemId, String name, int need, int have, int bank, int inventory)
		{
			this.itemId = itemId;
			this.name = name;
			this.need = need;
			this.have = have;
			this.bank = bank;
			this.inventory = inventory;
		}

		Status status()
		{
			return have >= need ? Status.ALL : have > 0 ? Status.SOME : Status.NONE;
		}

		int shortBy()
		{
			return Math.max(0, need - have);
		}
	}

	/** A count as the panel writes it: 1,000. */
	static String amount(int n)
	{
		return String.format(java.util.Locale.ROOT, "%,d", n);
	}

	private final Holdings holdings;
	private final IntFunction<String> names;
	private final IntPredicate stackable;

	Materials(Holdings holdings, IntFunction<String> names)
	{
		this(holdings, names, id -> false);
	}

	Materials(Holdings holdings, IntFunction<String> names, IntPredicate stackable)
	{
		this.holdings = holdings;
		this.names = names;
		this.stackable = stackable;
	}

	/** The inventory check for an upgrade's materials, {@code times} over. */
	Gather gather(List<Part.Need> needs, int times)
	{
		return Gather.of(needs, times, holdings, names, stackable);
	}

	Holdings holdings()
	{
		return holdings;
	}

	/** The rows for one upgrade, {@code times} over (both hooks: 2). */
	List<Line> lines(List<Part.Need> needs, int times)
	{
		final Map<Integer, Integer> total = new LinkedHashMap<>();
		for (Part.Need n : needs)
		{
			total.merge(n.itemId, n.quantity * times, Integer::sum);
		}
		final List<Line> out = new ArrayList<>();
		for (Map.Entry<Integer, Integer> e : total.entrySet())
		{
			out.add(line(e.getKey(), e.getValue()));
		}
		return out;
	}

	/** One material's line: how many are needed against what the bank and the inventory hold. */
	Line line(int itemId, int need)
	{
		return new Line(itemId, names.apply(itemId), need, holdings.have(itemId), holdings.bank(itemId),
			holdings.inventory(itemId));
	}

	/** How many of the materials are fully owned. */
	static int owned(List<Line> lines)
	{
		return (int) lines.stream().filter(l -> l.status() == Status.ALL).count();
	}

	/** The share of materials fully owned (1.0 when the part needs none). */
	double ownedShare(List<Part.Need> needs, int times)
	{
		final List<Line> lines = lines(needs, times);
		return lines.isEmpty() ? 1.0 : owned(lines) / (double) lines.size();
	}

	/** "n/m" for a row. */
	String count(List<Part.Need> needs, int times)
	{
		final List<Line> lines = lines(needs, times);
		return owned(lines) + "/" + lines.size();
	}

	/**
	 * Every ready upgrade's materials added up, minus what you have: short items first (most short first), then the
	 * rest. Shared materials add up across upgrades (the cannon and both hooks: 20 adamantite bars together).
	 */
	List<Line> shortForAll(List<Upgrade> upgrades)
	{
		final Map<Integer, Integer> total = new LinkedHashMap<>();
		for (Upgrade u : upgrades)
		{
			if (u.state != Upgrade.State.READY)
			{
				continue;
			}
			for (Part.Need n : u.target.materials)
			{
				total.merge(n.itemId, n.quantity * u.count(), Integer::sum);
			}
		}
		final List<Line> out = new ArrayList<>();
		for (Map.Entry<Integer, Integer> e : total.entrySet())
		{
			out.add(line(e.getKey(), e.getValue()));
		}
		out.sort((a, b) -> Integer.compare(b.shortBy(), a.shortBy()));
		return out;
	}

	/** The summary under a materials table: "get 150 more adamantite nails, then build" / "all in bank - ready to build". */
	String verdict(List<Line> lines, boolean schematic)
	{
		final List<String> missing = new ArrayList<>();
		boolean usesInventory = false;
		for (Line l : lines)
		{
			if (l.shortBy() > 0)
			{
				missing.add("get " + String.format("%,d", l.shortBy()) + " more " + l.name.toLowerCase(java.util.Locale.ROOT));
			}
			else if (l.bank < l.need)
			{
				usesInventory = true;
			}
		}
		if (missing.isEmpty())
		{
			final String where = !holdings.bankSeen ? "all carried" : usesInventory ? "all in bank + inv" : "all in bank";
			return where + (schematic ? " - needs the schematic" : " - ready to build");
		}
		String text = missing.get(0);
		if (missing.size() == 2)
		{
			text += " and " + missing.get(1).substring(4);
		}
		else if (missing.size() > 2)
		{
			text += " and " + (missing.size() - 1) + " more materials";
		}
		return text + (schematic ? " and the schematic" : ", then build");
	}
}
