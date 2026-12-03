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

	private final Map<Integer, Integer> bank;
	private final Map<Integer, Integer> inventory;
	/** false until the bank has been opened once on this account. */
	final boolean bankSeen;
	/** When the bank was last seen, epoch ms; 0 when never. */
	final long bankSeenAt;
	final boolean countInventory;

	Holdings(Map<Integer, Integer> bank, Map<Integer, Integer> inventory, boolean bankSeen, long bankSeenAt,
		boolean countInventory)
	{
		this.bank = Collections.unmodifiableMap(new HashMap<>(bank));
		this.inventory = Collections.unmodifiableMap(new HashMap<>(inventory));
		this.bankSeen = bankSeen;
		this.bankSeenAt = bankSeenAt;
		this.countInventory = countInventory;
	}

	/** The same holdings, with the "Count inventory" setting applied. */
	Holdings(Holdings other, boolean countInventory)
	{
		this(other.bank, other.inventory, other.bankSeen, other.bankSeenAt, countInventory);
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
