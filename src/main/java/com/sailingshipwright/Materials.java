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

	/** The inventory check for a part's materials, {@code times} over, and the tools when it is a facility. */
	Gather gather(Part part, int times)
	{
		return Gather.of(part.materials, times, holdings, names, stackable, part.table == PartTable.FACILITY);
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

	/** The summary under a materials table: "get adamantite nails ×150, then build" / "all carried - ready to build". */
	String verdict(List<Line> lines, boolean schematic)
	{
		final List<String> missing = new ArrayList<>();
		boolean usesInventory = false;
		boolean carried = true;
		for (Line l : lines)
		{
			carried &= l.inventory >= l.need;
			if (l.shortBy() > 0)
			{
				missing.add("get " + l.name.toLowerCase(java.util.Locale.ROOT) + " ×" + String.format("%,d", l.shortBy()));
			}
			else if (l.bank < l.need)
			{
				usesInventory = true;
			}
		}
		if (missing.isEmpty())
		{
			// "ready to build" only when everything is carried: what is in the bank still has to be taken out.
			final boolean allCarried = carried || !holdings.bankSeen;
			final String where = allCarried ? "all carried" : usesInventory ? "all in your bank and inventory" : "all in your bank";
			return schematic ? where + " - needs the schematic" : allCarried ? where + " - ready to build" : where;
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
