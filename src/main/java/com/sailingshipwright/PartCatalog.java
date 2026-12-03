package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.DBTableID.SailingCombatFacility;

/**
 * Turns DB rows into {@link Part}s and keeps them, so a row is read once per catalog. Rows are per boat SIZE (the
 * Bronze keel of a skiff is not the sloop's), so a part is always reached through its boat type's option list.
 */
final class PartCatalog
{
	private final GameData game;
	private final Map<Integer, Part> parts = new HashMap<>();

	PartCatalog(GameData game)
	{
		this.game = game;
	}

	/** The part at {@code row} of {@code table}; null for row -1. */
	Part part(PartTable table, int row)
	{
		if (row < 0)
		{
			return null;
		}
		return parts.computeIfAbsent(row, r -> read(table, r));
	}

	/** Every row of an option list column, as parts, in the game's order. */
	List<Part> options(PartTable table, int boatRow, int column)
	{
		final int[] rows = Rows.ints(game.field(boatRow, column, 0));
		final List<Part> out = new ArrayList<>(rows.length);
		for (int row : rows)
		{
			if (row >= 0)
			{
				out.add(part(table, row));
			}
		}
		return Collections.unmodifiableList(out);
	}

	private Part read(PartTable table, int row)
	{
		final String name = Rows.firstString(game.field(row, table.colName, 0));
		final String description = Rows.firstString(game.field(row, table.colDescription, 0));
		final int sailing = Rows.firstInt(game.field(row, table.colSailing, 0), 1);
		final int construction = Rows.firstInt(game.field(row, table.colConstruction, 0), 1);
		final int[] items = Rows.ints(game.field(row, table.colMaterial, 0));
		final int[] quantities = Rows.ints(game.field(row, table.colMaterial, 1));
		final List<Part.Need> materials = new ArrayList<>(items.length);
		for (int i = 0; i < items.length; i++)
		{
			if (items[i] >= 0)
			{
				materials.add(new Part.Need(items[i], i < quantities.length && quantities[i] > 0 ? quantities[i] : 1));
			}
		}
		final Stats stats = Stats.read(game, Rows.firstInt(game.field(row, table.colStats, 0), -1));
		Part.Combat combat = null;
		if (table.colCombat >= 0)
		{
			final int combatRow = Rows.firstInt(game.field(row, table.colCombat, 0), -1);
			if (combatRow >= 0)
			{
				combat = new Part.Combat(
					Rows.firstInt(game.field(combatRow, SailingCombatFacility.COL_ACCURACY, 0), 0),
					Rows.firstInt(game.field(combatRow, SailingCombatFacility.COL_DAMAGE, 0), 0),
					Rows.firstInt(game.field(combatRow, SailingCombatFacility.COL_RANGED_LEVEL_REQUIRED, 0), 1));
			}
		}
		return new Part(row, table, name, description, sailing, construction, materials, stats, combat);
	}
}
