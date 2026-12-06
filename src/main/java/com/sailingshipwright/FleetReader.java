package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.DBTableID.SailingBoat;
import net.runelite.api.gameval.DBTableID.SailingBoatHotspot;
import net.runelite.api.gameval.DBTableID.SailingBoatNameOptions;
import net.runelite.api.gameval.DBTableID.SailingDock;
import net.runelite.api.gameval.VarbitID;

/**
 * Reads every owned boat from the {@code SAILING_BOAT_n_*} varbits and the DB tables, the same path the game's own
 * scripts take (runelite-api.md 1a, 4b). Client thread only when given the live {@link GameData}.
 */
final class FleetReader
{
	/** Special PORT values (BoatLocationSpriteData rows; runelite-api.md 1a). */
	static final int PORT_LOST = 253;
	static final int PORT_CAPSIZED = 254;
	static final int PORT_BOTTLED = 255;

	/** The fleet: every owned boat in slot order, quest boats included (the panel hides them by setting). */
	static final class Fleet
	{
		final List<Boat> boats;

		Fleet(List<Boat> boats)
		{
			this.boats = Collections.unmodifiableList(boats);
		}

		/** The boats to show: quest boats left out when {@code hideQuestBoats}. */
		List<Boat> visible(boolean hideQuestBoats)
		{
			final List<Boat> out = new ArrayList<>();
			for (Boat b : boats)
			{
				if (!(hideQuestBoats && b.temporary))
				{
					out.add(b);
				}
			}
			return out;
		}

		/** Boats that count toward the owned-boat limit (quest boats do not). */
		int owned()
		{
			return (int) boats.stream().filter(b -> !b.temporary).count();
		}
	}

	private FleetReader()
	{
	}

	static Fleet read(GameData game, PartCatalog catalog)
	{
		final boolean onBoat = game.varbit(VarbitID.SAILING_BOARDED_BOAT) == 1;
		final boolean shipyard = game.varbit(VarbitID.SAILING_SIDEPANEL_SHIPYARD_MODE) == 1;
		final int lastBoarded = game.varbit(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED);
		final List<Boat> boats = new ArrayList<>();
		for (int i = 0; i < BoatVarbits.SLOTS; i++)
		{
			final Boat boat = readSlot(game, catalog, i, onBoat, shipyard, lastBoarded);
			if (boat != null)
			{
				boats.add(boat);
			}
		}
		return new Fleet(boats);
	}

	/** One slot, or null when it holds no boat. */
	static Boat readSlot(GameData game, PartCatalog catalog, int i, boolean onBoat, boolean shipyard, int lastBoarded)
	{
		final int port = game.varbit(BoatVarbits.PORT[i]);
		// wheresmyboat found OWNED unreliable and also trusts PORT and NAME_2 (runelite-api.md 1a; live check L2).
		final boolean owned = game.varbit(BoatVarbits.OWNED[i]) == 1 || port > 0 || game.varbit(BoatVarbits.NAME_2[i]) > 0;
		if (!owned)
		{
			return null;
		}
		final int type = game.varbit(BoatVarbits.TYPE[i]);
		final List<Integer> boatRows = game.rowsByValue(SailingBoat.ID, SailingBoat.COL_TYPE_ID, 0, type);
		if (boatRows == null || boatRows.isEmpty())
		{
			return null;
		}
		final int boatRow = boatRows.get(0);
		final String typeName = Rows.firstString(game.field(boatRow, SailingBoat.COL_NAME, 0));
		final boolean temporary = Rows.firstInt(game.field(boatRow, SailingBoat.COL_TEMPORARY_BOAT, 0), 0) == 1;
		final int levelRequired = Rows.firstInt(game.field(boatRow, SailingBoat.COL_LEVEL_REQUIRED, 0), 1);

		final Map<Slot, List<Part>> options = new EnumMap<>(Slot.class);
		final Map<Slot, Part> parts = new EnumMap<>(Slot.class);
		for (Slot slot : Slot.values())
		{
			final List<Part> list = catalog.options(slot.table, boatRow, slot.optionColumn);
			options.put(slot, list);
			final int v = game.varbit(slot.varbit(i));
			final int index = slot.mayBeEmpty ? v - 1 : v;
			if (index >= 0 && index < list.size())
			{
				parts.put(slot, list.get(index));
			}
		}

		final int count = Rows.firstInt(game.field(boatRow, SailingBoat.COL_FACILITY_AMOUNT, 0), 0);
		final int[] hotspotRows = Rows.ints(game.field(boatRow, SailingBoat.COL_HOTSPOT, 3));
		// Element 0 is the hotspot's tile in the boat's template (live check L6, 2026-12-03: skiff x 3843-3844, y 6449-6453).
		final int[] coords = Rows.ints(game.field(boatRow, SailingBoat.COL_HOTSPOT, 0));
		final List<Boat.Hotspot> hotspots = new ArrayList<>();
		for (int h = 0; h < Math.min(count, Math.min(hotspotRows.length, BoatVarbits.HOTSPOTS)); h++)
		{
			final List<Part> spotOptions = catalog.options(PartTable.FACILITY, hotspotRows[h], SailingBoatHotspot.COL_OPTION);
			final int v = game.varbit(BoatVarbits.HOTSPOT[i][h]);
			final Part built = v > 0 && v - 1 < spotOptions.size() ? spotOptions.get(v - 1) : null;
			hotspots.add(new Boat.Hotspot(h, spotOptions, built, h < coords.length ? coords[h] : -1));
		}

		final boolean aboard = onBoat && lastBoarded == i + 1;
		final String location = aboard ? "aboard now"
			: shipyard && lastBoarded == i + 1 ? "at the shipyard"
			: place(game, port);
		final String name = name(game, i, typeName);
		return new Boat(i + 1, type, typeName, name, location, aboard, temporary, options, parts, hotspots, levelRequired);
	}

	/** Where a boat is, from its PORT value. */
	static String place(GameData game, int port)
	{
		switch (port)
		{
			case PORT_LOST:
				return "Lost";
			case PORT_CAPSIZED:
				return "Capsized";
			case PORT_BOTTLED:
				return "Bottled";
			default:
				break;
		}
		if (port <= 0)
		{
			return "at sea";
		}
		final List<Integer> rows = game.rowsByValue(SailingDock.ID, SailingDock.COL_DOCK_ID, 0, port);
		if (rows == null || rows.isEmpty())
		{
			return "docked";
		}
		final String dock = Rows.firstString(game.field(rows.get(0), SailingDock.COL_NICE_NAME, 0));
		return dock.isEmpty() ? "docked" : dock;
	}

	/** The boat's name from its three name words (value 0 = the word list's default; v = option v-1). */
	private static String name(GameData game, int i, String typeName)
	{
		final int[] varbits = {BoatVarbits.NAME_1[i], BoatVarbits.NAME_2[i], BoatVarbits.NAME_3[i]};
		final int[] rows = {SailingBoatNameOptions.Row.SAILING_BOAT_NAME_PREFIX_OPTIONS,
			SailingBoatNameOptions.Row.SAILING_BOAT_NAME_DESCRIPTOR_OPTIONS, SailingBoatNameOptions.Row.SAILING_BOAT_NAME_NOUN_OPTIONS};
		final StringBuilder name = new StringBuilder();
		for (int k = 0; k < 3; k++)
		{
			final int v = game.varbit(varbits[k]);
			final String word;
			if (v == 0)
			{
				word = Rows.firstString(game.field(rows[k], SailingBoatNameOptions.COL_DEFAULT, 0));
			}
			else
			{
				final Object[] words = game.field(rows[k], SailingBoatNameOptions.COL_OPTION, 0);
				word = words != null && v - 1 < words.length && words[v - 1] != null ? String.valueOf(words[v - 1]) : "";
			}
			if (!word.trim().isEmpty())
			{
				if (name.length() > 0)
				{
					name.append(' ');
				}
				name.append(word.trim());
			}
		}
		return name.length() == 0 ? typeName : name.toString();
	}
}
