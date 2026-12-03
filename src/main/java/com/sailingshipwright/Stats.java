package com.sailingshipwright;

import java.util.EnumMap;
import java.util.Map;
import net.runelite.api.gameval.DBTableID.SailingBoatFacilityStats;

/**
 * One row of {@code SailingBoatFacilityStats} (table 164): the effect numbers of a part or facility, raw as the game
 * stores them. A boat's totals add its parts' rows up ({@link #plus}): numbers are summed, levels and immunities take
 * the highest (runelite-api.md 4c; live check L3 confirms the rule).
 */
final class Stats
{
	enum Kind
	{
		HP(SailingBoatFacilityStats.COL_BOAT_HP_MAX, true),
		ARMOUR(SailingBoatFacilityStats.COL_BOAT_ARMOUR, true),
		STORM(SailingBoatFacilityStats.COL_BOAT_STORMRESISTANCE, false),
		RAPIDS(SailingBoatFacilityStats.COL_BOAT_RAPIDRESISTANCE, false),
		CRYSTAL_HELM(SailingBoatFacilityStats.COL_BOAT_CRYSTALHELM_RESISTANCE, false),
		BASE_SPEED(SailingBoatFacilityStats.COL_BOAT_BASESPEED, true),
		SPEED_CAP(SailingBoatFacilityStats.COL_BOAT_SPEEDCAP, true),
		ACCELERATION(SailingBoatFacilityStats.COL_BOAT_ACCELERATION, true),
		BOOST(SailingBoatFacilityStats.COL_BOAT_SPEEDBOOST_DURATION, true),
		CARGO(SailingBoatFacilityStats.COL_BOAT_CARGOHOLD_SIZE, true),
		FETID(SailingBoatFacilityStats.COL_BOAT_FETID_WATER_RESISTANT, false),
		CRYSTAL_FLECKED(SailingBoatFacilityStats.COL_BOAT_CRYSTAL_FLECKED_RESISTANT, false),
		TANGLED_KELP(SailingBoatFacilityStats.COL_BOAT_TANGLED_KELP_RESISTANT, false),
		ICY_SEAS(SailingBoatFacilityStats.COL_BOAT_ICY_SEAS_RESISTANT, false),
		WIND_MOTES(SailingBoatFacilityStats.COL_BOAT_MAX_WIND_MOTES, true),
		RECOVERY_COST(SailingBoatFacilityStats.COL_BOAT_ADDITIONAL_RECOVERY_COST_PERCENTAGE, true),
		AMMO_SAVE(SailingBoatFacilityStats.COL_BOAT_AMMO_SAVE_PERCENTAGE, true),
		AUTO_REPAIR(SailingBoatFacilityStats.COL_BOAT_AUTO_REPAIR_RATE, true);

		final int column;
		/** true: totals add up; false: the highest counts. */
		final boolean summed;

		Kind(int column, boolean summed)
		{
			this.column = column;
			this.summed = summed;
		}
	}

	static final Stats NONE = new Stats(new EnumMap<>(Kind.class));

	private final Map<Kind, Integer> values;

	private Stats(Map<Kind, Integer> values)
	{
		this.values = values;
	}

	/** Reads a stats row; row -1 (none) gives {@link #NONE}. */
	static Stats read(GameData game, int row)
	{
		if (row < 0)
		{
			return NONE;
		}
		final Map<Kind, Integer> values = new EnumMap<>(Kind.class);
		for (Kind kind : Kind.values())
		{
			final int value = Rows.firstInt(game.field(row, kind.column, 0), 0);
			if (value != 0)
			{
				values.put(kind, value);
			}
		}
		return new Stats(values);
	}

	int get(Kind kind)
	{
		return values.getOrDefault(kind, 0);
	}

	/** These stats with one value replaced. */
	Stats with(Kind kind, int value)
	{
		final Map<Kind, Integer> copy = new EnumMap<>(values);
		if (value != 0)
		{
			copy.put(kind, value);
		}
		else
		{
			copy.remove(kind);
		}
		return new Stats(copy);
	}

	boolean has(Kind kind)
	{
		return get(kind) != 0;
	}

	/** These stats with {@code other}'s added by each kind's rule. */
	Stats plus(Stats other)
	{
		final Map<Kind, Integer> sum = new EnumMap<>(values);
		for (Kind kind : Kind.values())
		{
			final int a = get(kind);
			final int b = other.get(kind);
			final int c = kind.summed ? a + b : Math.max(a, b);
			if (c != 0)
			{
				sum.put(kind, c);
			}
			else
			{
				sum.remove(kind);
			}
		}
		return new Stats(sum);
	}
}
