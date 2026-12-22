package com.sailingshipwright;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * What the player has: the last bank seen on this account and the inventory now, each keyed by the canonical item
 * (a noted item counts as its unnoted one). Immutable.
 */
final class Holdings
{
	static final Holdings EMPTY = new Holdings(Collections.emptyMap(), Collections.emptyMap(), false, 0L, true);

	/** The inventory's size. */
	static final int INVENTORY_SLOTS = 28;

	private final Map<Integer, Integer> bank;
	/** Everything carried, notes counted as their item. */
	private final Map<Integer, Integer> inventory;
	/** Of {@link #inventory}, how many are carried as notes, by the item they stand for. */
	private final Map<Integer, Integer> inventoryNoted;
	/** What is worn. It only matters for tools ({@link Tools}): a worn item is never a material. */
	private final Map<Integer, Integer> worn;
	/** false until the bank has been opened once on this account. */
	final boolean bankSeen;
	/** When the bank was last seen, epoch ms; 0 when never. */
	final long bankSeenAt;
	final boolean countInventory;
	/** Empty inventory slots now. */
	final int freeSlots;

	Holdings(Map<Integer, Integer> bank, Map<Integer, Integer> inventory, boolean bankSeen, long bankSeenAt,
		boolean countInventory)
	{
		this(bank, inventory, Collections.emptyMap(), Collections.emptyMap(), INVENTORY_SLOTS, bankSeen, bankSeenAt,
			countInventory);
	}

	Holdings(Map<Integer, Integer> bank, Map<Integer, Integer> inventory, Map<Integer, Integer> inventoryNoted,
		Map<Integer, Integer> worn, int freeSlots, boolean bankSeen, long bankSeenAt, boolean countInventory)
	{
		this.bank = Collections.unmodifiableMap(new HashMap<>(bank));
		this.inventory = Collections.unmodifiableMap(new HashMap<>(inventory));
		this.inventoryNoted = Collections.unmodifiableMap(new HashMap<>(inventoryNoted));
		this.worn = Collections.unmodifiableMap(new HashMap<>(worn));
		this.freeSlots = freeSlots;
		this.bankSeen = bankSeen;
		this.bankSeenAt = bankSeenAt;
		this.countInventory = countInventory;
	}

	/** The same holdings, with the "Count inventory" setting applied. */
	Holdings(Holdings other, boolean countInventory)
	{
		this(other.bank, other.inventory, other.inventoryNoted, other.worn, other.freeSlots, other.bankSeen,
			other.bankSeenAt, countInventory);
	}

	/** Of a container's items, the ones that are notes, by the item they stand for. */
	static Map<Integer, Integer> countNoted(GameData game, int[] ids, int[] quantities)
	{
		final Map<Integer, Integer> out = new HashMap<>();
		for (int i = 0; i < ids.length; i++)
		{
			if (ids[i] >= 0 && quantities[i] > 0 && game.noted(ids[i]))
			{
				out.merge(game.canonical(ids[i]), quantities[i], Integer::sum);
			}
		}
		return out;
	}

	/** Carried now, notes included, whatever the "Count inventory" setting says (the inventory check's own question). */
	int carried(int itemId)
	{
		return inventory.getOrDefault(itemId, 0);
	}

	/** Of the carried, how many are notes. */
	int carriedNoted(int itemId)
	{
		return inventoryNoted.getOrDefault(itemId, 0);
	}

	/** How many are worn now. */
	int worn(int itemId)
	{
		return worn.getOrDefault(itemId, 0);
	}

	/** Adds a container's items into a map by canonical id (ids and quantities side by side; -1 / 0 skipped). */
	static Map<Integer, Integer> count(GameData game, int[] ids, int[] quantities)
	{
		final Map<Integer, Integer> out = new HashMap<>();
		for (int i = 0; i < ids.length; i++)
		{
			if (ids[i] < 0 || quantities[i] <= 0)
			{
				continue;
			}
			out.merge(game.canonical(ids[i]), quantities[i], Integer::sum);
		}
		return out;
	}

	int bank(int itemId)
	{
		return bank.getOrDefault(itemId, 0);
	}

	int inventory(int itemId)
	{
		return countInventory ? inventory.getOrDefault(itemId, 0) : 0;
	}

	/** Bank plus, when counted, inventory. */
	int have(int itemId)
	{
		return bank(itemId) + inventory(itemId);
	}
}
