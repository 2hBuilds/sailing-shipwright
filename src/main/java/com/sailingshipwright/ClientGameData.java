package com.sailingshipwright;

import java.util.Collections;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.client.game.ItemManager;

/** The live {@link GameData}: the client and the item manager. Client thread only. */
final class ClientGameData implements GameData
{
	private final Client client;
	private final ItemManager itemManager;

	ClientGameData(Client client, ItemManager itemManager)
	{
		this.client = client;
		this.itemManager = itemManager;
	}

	@Override
	public int varbit(int varbitId)
	{
		return client.getVarbitValue(varbitId);
	}

	@Override
	public List<Integer> rowsByValue(int table, int column, int tuple, Object value)
	{
		try
		{
			final List<Integer> rows = client.getDBRowsByValue(table, column, tuple, value);
			return rows == null ? Collections.emptyList() : rows;
		}
		catch (RuntimeException e)
		{
			// A column with no index, or a table this client does not have: nothing found.
			return Collections.emptyList();
		}
	}

	@Override
	public Object[] field(int row, int column, int tuple)
	{
		try
		{
			final Object[] values = client.getDBTableField(row, column, tuple);
			return values == null ? new Object[0] : values;
		}
		catch (RuntimeException e)
		{
			// "tuple index too large" and the like: the field has no such element.
			return new Object[0];
		}
	}

	@Override
	public String itemName(int itemId)
	{
		try
		{
			return itemManager.getItemComposition(itemId).getName();
		}
		catch (RuntimeException e)
		{
			// An id the cache does not know: show the number rather than lose the whole panel.
			return "Item " + itemId;
		}
	}

	@Override
	public boolean noted(int itemId)
	{
		try
		{
			return itemManager.getItemComposition(itemId).getNote() != -1;
		}
		catch (RuntimeException e)
		{
			return false;
		}
	}

	@Override
	public boolean stackable(int itemId)
	{
		try
		{
			return itemManager.getItemComposition(itemId).isStackable();
		}
		catch (RuntimeException e)
		{
			return false;
		}
	}

	@Override
	public java.awt.Image itemImage(int itemId)
	{
		try
		{
			return itemManager.getImage(itemId);
		}
		catch (RuntimeException e)
		{
			return null;
		}
	}

	@Override
	public int canonical(int itemId)
	{
		return itemManager.canonicalize(itemId);
	}
}
