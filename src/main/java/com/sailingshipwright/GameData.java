package com.sailingshipwright;

import java.util.List;

/**
 * Everything the plugin reads from the game, behind one interface so the logic is tested without a client. The live
 * implementation ({@link ClientGameData}) must be called on the client thread.
 */
interface GameData
{
	/** A varbit's value. */
	int varbit(int varbitId);

	/** The DB rows of {@code table} whose {@code column} (tuple element {@code tuple}) equals {@code value}. */
	List<Integer> rowsByValue(int table, int column, int tuple, Object value);

	/** One element per list entry of a DB field: element {@code tuple} of every entry (empty when none). */
	Object[] field(int row, int column, int tuple);

	/** An item's name. */
	String itemName(int itemId);

	/** The item a noted or placeholder id stands for. */
	int canonical(int itemId);

	/** Whether the item is a bank note. */
	boolean noted(int itemId);

	/** Whether the item stacks in the inventory (nails, tar, runes; a note too). */
	boolean stackable(int itemId);

	/** The item's picture (it may fill in later), or null. */
	java.awt.Image itemImage(int itemId);
}
