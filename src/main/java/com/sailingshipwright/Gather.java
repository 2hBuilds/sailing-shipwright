package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;

/**
 * One upgrade's materials against what the player CARRIES: what is in the inventory and usable, what is there but
 * noted, what the bank can add, and what is owned nowhere. It answers the inventory check: are you ready to build,
 * and if not, what to do at the bank. A facility is also built with a saw and a hammer ({@link Tools}), carried or
 * worn. Immutable; no client.
 *
 * <p>Materials must be in the inventory to build, and a shipyard has no bank (OSRS Wiki, Shipbuilding; researched
 * 2026-12-04). No source says whether NOTED materials are accepted; by the game's general rule a note is another
 * item, so a noted material does not count here and is flagged "un-note". {@link #NOTES_COUNT} is the one switch
 * should a test at a shipyard show otherwise.
 */
final class Gather
{
	/** Whether a noted material counts as carried. */
	static final boolean NOTES_COUNT = false;

	/** One material. */
	static final class Row
	{
		final int itemId;
		final String name;
		final int need;
		/** Usable in the inventory now (unnoted, or noted too when notes count). */
		final int carried;
		/** In the inventory but noted (0 when notes count). */
		final int noted;
		final int bank;
		final boolean stackable;

		Row(int itemId, String name, int need, int carried, int noted, int bank, boolean stackable)
		{
			this.itemId = itemId;
			this.name = name;
			this.need = need;
			this.carried = carried;
			this.noted = noted;
			this.bank = bank;
			this.stackable = stackable;
		}

		boolean ok()
		{
			return carried >= need;
		}

		/** Still to add to the inventory. */
		int missing()
		{
			return Math.max(0, need - carried);
		}

		/** Of the missing, how many are carried as notes: un-note these. */
		int unnote()
		{
			return Math.min(missing(), noted);
		}

		/** Of the missing, how many to take out of the bank (after the notes). */
		int take()
		{
			return Math.min(missing() - unnote(), bank);
		}

		/** Of the missing, how many the player owns nowhere. */
		int lacking()
		{
			return missing() - unnote() - take();
		}

		Materials.Status status()
		{
			return ok() ? Materials.Status.ALL : carried > 0 || noted > 0 ? Materials.Status.SOME : Materials.Status.NONE;
		}

		/** The short word at the row's end: "" when carried, else "noted", "bank 400" or "-10". */
		String tag()
		{
			if (ok())
			{
				return "";
			}
			if (unnote() == missing())
			{
				return "noted";
			}
			if (lacking() == 0)
			{
				return "bank " + Materials.amount(bank);
			}
			return "-" + Materials.amount(lacking());
		}

		/** Inventory slots this material takes when fully carried. */
		int slots()
		{
			return stackable ? 1 : need;
		}

		/** Of those, the slots it fills now. */
		int slotsFilled()
		{
			return stackable ? (carried > 0 ? 1 : 0) : Math.min(carried, need);
		}
	}

	/** One tool a facility is built with. */
	static final class Tool
	{
		final Tools.Kind kind;
		/** An unnoted one is in the inventory. */
		final boolean inInventory;
		final boolean worn;
		/** The bank has one. */
		final boolean banked;
		/** The item to picture: the first that serves and that the bank has, else the plain saw or hammer. */
		final int itemId;

		private Tool(Tools.Kind kind, Holdings holdings)
		{
			this.kind = kind;
			boolean inInventory = false;
			boolean worn = false;
			boolean banked = false;
			int itemId = kind.ids()[0];
			for (int id : kind.ids())
			{
				inInventory |= holdings.carried(id) > holdings.carriedNoted(id);
				worn |= holdings.worn(id) > 0;
				if (!banked && holdings.bank(id) > 0)
				{
					banked = true;
					itemId = id;
				}
			}
			this.inInventory = inInventory;
			this.worn = worn;
			this.banked = banked;
			this.itemId = itemId;
		}

		boolean held()
		{
			return inInventory || worn;
		}

		/** Held, and taking no inventory slot. */
		boolean wornOnly()
		{
			return worn && !inInventory;
		}

		/** "Saw" or "Hammer". */
		String name()
		{
			return kind.word.substring(0, 1).toUpperCase(Locale.ROOT) + kind.word.substring(1);
		}

		/** Where a missing one is: "" when held, else "in bank" or "free at the shipyard". */
		String words()
		{
			return held() ? "" : banked ? "in bank" : "free at the shipyard";
		}
	}

	final List<Row> rows;
	/** The saw and the hammer for a facility; empty when the part needs none. */
	final List<Tool> tools;
	/** Empty inventory slots now. */
	final int freeSlots;

	Gather(List<Row> rows, List<Tool> tools, int freeSlots)
	{
		this.rows = Collections.unmodifiableList(rows);
		this.tools = Collections.unmodifiableList(tools);
		this.freeSlots = freeSlots;
	}

	/** The check for {@code needs}, {@code times} over (both hooks: 2); a facility's also looks for the tools. */
	static Gather of(List<Part.Need> needs, int times, Holdings holdings, IntFunction<String> names, IntPredicate stackable,
		boolean facility)
	{
		final Map<Integer, Integer> total = new LinkedHashMap<>();
		for (Part.Need n : needs)
		{
			total.merge(n.itemId, n.quantity * times, Integer::sum);
		}
		final List<Row> rows = new ArrayList<>();
		for (Map.Entry<Integer, Integer> e : total.entrySet())
		{
			final int id = e.getKey();
			final int noted = holdings.carriedNoted(id);
			final int unnoted = holdings.carried(id) - noted;
			rows.add(new Row(id, names.apply(id), e.getValue(), NOTES_COUNT ? unnoted + noted : unnoted,
				NOTES_COUNT ? 0 : noted, holdings.bank(id), stackable.test(id)));
		}
		final List<Tool> tools = new ArrayList<>();
		if (facility)
		{
			for (Tools.Kind kind : Tools.Kind.values())
			{
				tools.add(new Tool(kind, holdings));
			}
		}
		return new Gather(rows, tools, holdings.freeSlots);
	}

	/** The tools neither carried nor worn. */
	List<Tool> missingTools()
	{
		return tools.stream().filter(t -> !t.held()).collect(Collectors.toList());
	}

	/** How many materials are fully carried. */
	int carriedCount()
	{
		return (int) rows.stream().filter(Row::ok).count();
	}

	boolean ready()
	{
		return carriedCount() == rows.size() && missingTools().isEmpty();
	}

	/** Slots the whole build takes in an inventory. */
	int slotsNeeded()
	{
		return rows.stream().mapToInt(Row::slots).sum() + (int) tools.stream().filter(t -> !t.wornOnly()).count();
	}

	/** Of those, the slots carried materials and tools fill now. */
	int slotsFilled()
	{
		return rows.stream().mapToInt(Row::slotsFilled).sum() + (int) tools.stream().filter(t -> t.inInventory).count();
	}

	/** More slots needed than are free (a noted stack gives its slot back when banked); 0 when it fits. */
	int slotsShort()
	{
		final int freed = (int) rows.stream().filter(r -> r.noted > 0).count();
		return Math.max(0, slotsNeeded() - slotsFilled() - freeSlots - freed);
	}

	/** The row for an item, or null. */
	Row row(int itemId)
	{
		for (Row r : rows)
		{
			if (r.itemId == itemId)
			{
				return r;
			}
		}
		return null;
	}

	/**
	 * What to do next, in one plain line: "ready to build", or "At the bank: un-note 5 lead bar, take 180 mithril
	 * nails + 20 swamp tar.", then what is owned nowhere ("Still to get: 10 mahogany hull parts."), and last a tool
	 * the bank has none of ("Free at the shipyard: a hammer.").
	 */
	String errand()
	{
		if (ready())
		{
			return "ready to build";
		}
		final List<String> unnote = new ArrayList<>();
		final List<String> take = new ArrayList<>();
		final List<String> lacking = new ArrayList<>();
		for (Row r : rows)
		{
			final String name = r.name.toLowerCase(Locale.ROOT);
			if (r.unnote() > 0)
			{
				unnote.add(Materials.amount(r.unnote()) + " " + name);
			}
			if (r.take() > 0)
			{
				take.add(Materials.amount(r.take()) + " " + name);
			}
			if (r.lacking() > 0)
			{
				lacking.add(Materials.amount(r.lacking()) + " " + name);
			}
		}
		final List<String> shipyard = new ArrayList<>();
		for (Tool t : missingTools())
		{
			if (t.banked)
			{
				take.add("1 " + t.kind.word);
			}
			else
			{
				shipyard.add("a " + t.kind.word);
			}
		}
		final List<String> bank = new ArrayList<>();
		if (!unnote.isEmpty())
		{
			bank.add("un-note " + String.join(" + ", unnote));
		}
		if (!take.isEmpty())
		{
			bank.add("take " + String.join(" + ", take));
		}
		final List<String> sentences = new ArrayList<>();
		if (!bank.isEmpty())
		{
			sentences.add("At the bank: " + String.join(", ", bank) + ".");
		}
		if (!lacking.isEmpty())
		{
			sentences.add("Still to get: " + String.join(" + ", lacking) + ".");
		}
		if (slotsShort() > 0)
		{
			sentences.add("Free up " + slotsShort() + (slotsShort() == 1 ? " slot." : " slots."));
		}
		if (!shipyard.isEmpty())
		{
			sentences.add("Free at the shipyard: " + String.join(" and ", shipyard) + ".");
		}
		return String.join(" ", sentences);
	}
}
