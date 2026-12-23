package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.DBTableID.SailingBoat;
import net.runelite.api.gameval.DBTableID.SailingBoatFacilityStats;
import net.runelite.api.gameval.DBTableID.SailingBoatHotspot;
import net.runelite.api.gameval.DBTableID.SailingBoatNameOptions;
import net.runelite.api.gameval.DBTableID.SailingBtTrialCore;
import net.runelite.api.gameval.DBTableID.SailingCombatFacility;
import net.runelite.api.gameval.DBTableID.SailingDock;
import net.runelite.api.gameval.VarbitID;

/**
 * A slice of the game's Sailing tables and varbits, enough for the example account of the design briefs (Sailing 70,
 * Construction 65; sloop "Salty Sea Dog", skiff "Swift Tern", raft "Driftwood"). Every number is cited: [api] =
 * runelite-api.md 4c (read from the game cache), [parts] = boats-and-parts.md, [fac] = facilities.md, [mats] =
 * mockups/VARIATIONS-03-BRIEF.md and VARIATIONS-03G-BRIEF.md (materials and the example bank). Materials are filled in
 * for the tiers the tests and pictures use; other tiers carry none. Row ids are made up, except the SailingBoat and
 * name-option rows, whose gameval Row constants the code uses.
 */
final class FakeGameData implements GameData
{
	// ---- items (made-up ids; names as the game spells them)
	static final int LARGE_CAMPHOR_HULL_PARTS = 1;
	static final int ADAMANTITE_NAILS = 2;
	static final int SWAMP_TAR = 3;
	static final int LEAD_BAR = 4;
	static final int CAMPHOR_LOGS = 5;
	static final int BOLT_OF_CANVAS = 6;
	static final int LARGE_ADAMANT_KEEL_PARTS = 7;
	static final int CAMPHOR_PLANK = 8;
	static final int ADAMANTITE_BAR = 9;
	static final int ROPE = 10;
	static final int MAHOGANY_PLANK = 11;
	static final int WATER_RUNE = 12;
	static final int LAW_RUNE = 13;
	static final int STEEL_BAR = 14;
	static final int MITHRIL_BAR = 15;
	static final int MITHRIL_NAILS = 16;
	static final int FISHING_BAIT = 17;
	static final int KNIFE = 18;
	static final int MAGIC_STONE = 19;
	static final int MOLTEN_GLASS = 20;
	static final int CUPRONICKEL_BAR = 21;
	static final int TEAK_PLANK = 22;
	static final int STEEL_NAILS = 23;
	static final int OAK_PLANK = 24;
	static final int IRON_NAILS = 25;
	static final int BARREL_STAND = 26;
	static final int IRONWOOD_PLANK = 27;
	static final int HEART_OF_ITHELL = 28;
	static final int CHARCOAL = 29;
	static final int TINDERBOX = 30;
	static final int RELICYMS_BALM = 31;
	static final int AIR_RUNE = 32;
	static final int ADAMANT_KEEL_PARTS = 33;
	static final int CAMPHOR_HULL_PARTS = 34;
	static final int RUNE_NAILS = 35;
	static final int RUNITE_BAR = 36;
	static final int WIND_MOTE = 37;
	/** The noted camphor plank (T17). */
	static final int CAMPHOR_PLANK_NOTED = 108;
	/** The noted lead bar (the inventory check). */
	static final int LEAD_BAR_NOTED = 104;

	private static final Map<Integer, String> NAMES = new HashMap<>();

	static
	{
		final Object[] n = {
			LARGE_CAMPHOR_HULL_PARTS, "Large camphor hull parts", ADAMANTITE_NAILS, "Adamantite nails", SWAMP_TAR, "Swamp tar",
			LEAD_BAR, "Lead bar", CAMPHOR_LOGS, "Camphor logs", BOLT_OF_CANVAS, "Bolt of canvas",
			LARGE_ADAMANT_KEEL_PARTS, "Large adamant keel parts", CAMPHOR_PLANK, "Camphor plank", ADAMANTITE_BAR, "Adamantite bar",
			ROPE, "Rope", MAHOGANY_PLANK, "Mahogany plank", WATER_RUNE, "Water rune", LAW_RUNE, "Law rune", STEEL_BAR, "Steel bar",
			MITHRIL_BAR, "Mithril bar", MITHRIL_NAILS, "Mithril nails", FISHING_BAIT, "Fishing bait", KNIFE, "Knife",
			MAGIC_STONE, "Magic stone", MOLTEN_GLASS, "Molten glass", CUPRONICKEL_BAR, "Cupronickel bar", TEAK_PLANK, "Teak plank",
			STEEL_NAILS, "Steel nails", OAK_PLANK, "Oak plank", IRON_NAILS, "Iron nails", BARREL_STAND, "Barrel stand",
			IRONWOOD_PLANK, "Ironwood plank", HEART_OF_ITHELL, "Heart of Ithell", CHARCOAL, "Charcoal", TINDERBOX, "Tinderbox",
			RELICYMS_BALM, "Relicym's balm(4)", AIR_RUNE, "Air rune", ADAMANT_KEEL_PARTS, "Adamant keel parts",
			CAMPHOR_HULL_PARTS, "Camphor hull parts", RUNE_NAILS, "Rune nails", RUNITE_BAR, "Runite bar", WIND_MOTE, "Wind mote",
			CAMPHOR_PLANK_NOTED, "Camphor plank", LEAD_BAR_NOTED, "Lead bar"};
		for (int i = 0; i < n.length; i += 2)
		{
			NAMES.put((Integer) n[i], (String) n[i + 1]);
		}
	}

	// ---- the store
	final Map<Integer, Integer> varbits = new HashMap<>();
	private final Map<Integer, Integer> tableOf = new HashMap<>();
	private final Map<Integer, Map<Integer, List<Object[]>>> cells = new HashMap<>();
	private int nextRow = 100_000;

	@Override
	public int varbit(int varbitId)
	{
		return varbits.getOrDefault(varbitId, 0);
	}

	@Override
	public List<Integer> rowsByValue(int table, int column, int tuple, Object value)
	{
		final List<Integer> out = new ArrayList<>();
		for (Map.Entry<Integer, Integer> e : tableOf.entrySet())
		{
			if (e.getValue() != table)
			{
				continue;
			}
			for (Object[] entry : cells.get(e.getKey()).getOrDefault(column, Collections.emptyList()))
			{
				if (tuple < entry.length && value.equals(entry[tuple]))
				{
					out.add(e.getKey());
					break;
				}
			}
		}
		Collections.sort(out);
		return out;
	}

	@Override
	public Object[] field(int row, int column, int tuple)
	{
		final Map<Integer, List<Object[]>> r = cells.get(row);
		if (r == null || !r.containsKey(column))
		{
			return new Object[0];
		}
		final List<Object[]> entries = r.get(column);
		final Object[] out = new Object[entries.size()];
		for (int i = 0; i < out.length; i++)
		{
			out[i] = tuple < entries.get(i).length ? entries.get(i)[tuple] : null;
		}
		return out;
	}

	@Override
	public String itemName(int itemId)
	{
		return NAMES.getOrDefault(itemId, "Item " + itemId);
	}

	@Override
	public boolean noted(int itemId)
	{
		return itemId == CAMPHOR_PLANK_NOTED || itemId == LEAD_BAR_NOTED;
	}

	@Override
	public boolean stackable(int itemId)
	{
		// Nails, swamp tar, runes and bait stack; hull parts, keel parts, canvas, planks and bars do not (OSRS Wiki
		// item pages, researched 2026-12-04). A note stacks.
		return noted(itemId) || itemId == ADAMANTITE_NAILS || itemId == MITHRIL_NAILS || itemId == STEEL_NAILS
			|| itemId == IRON_NAILS || itemId == RUNE_NAILS || itemId == SWAMP_TAR || itemId == WATER_RUNE
			|| itemId == LAW_RUNE || itemId == AIR_RUNE || itemId == FISHING_BAIT;
	}

	@Override
	public java.awt.Image itemImage(int itemId)
	{
		// A stand-in picture for the off-client renders: a small grey-blue bundle, the client draws the real one.
		final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(36, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
		final java.awt.Graphics2D g = img.createGraphics();
		g.setColor(new java.awt.Color(120, 150, 140));
		for (int i = 0; i < 4; i++)
		{
			g.fillRect(9 + i * 5, 6, 3, 18);
			g.fillRect(7 + i * 5, 5, 7, 3);
		}
		g.dispose();
		return img;
	}

	@Override
	public int canonical(int itemId)
	{
		return itemId == CAMPHOR_PLANK_NOTED ? CAMPHOR_PLANK : itemId == LEAD_BAR_NOTED ? LEAD_BAR : itemId;
	}

	// ---- builders

	private int newRow(int table)
	{
		final int row = nextRow++;
		return row(table, row);
	}

	private int row(int table, int row)
	{
		tableOf.put(row, table);
		cells.put(row, new HashMap<>());
		return row;
	}

	/** One-element entries, one per value. */
	private void put(int row, int column, Object... values)
	{
		final List<Object[]> entries = new ArrayList<>();
		for (Object v : values)
		{
			entries.add(new Object[]{v});
		}
		cells.get(row).put(column, entries);
	}

	private void putTuples(int row, int column, List<Object[]> tuples)
	{
		cells.get(row).put(column, tuples);
	}

	private int stats(Object... kindValue)
	{
		final int row = newRow(SailingBoatFacilityStats.ID);
		for (int i = 0; i < kindValue.length; i += 2)
		{
			put(row, ((Stats.Kind) kindValue[i]).column, kindValue[i + 1]);
		}
		return row;
	}

	/** A part or facility row: name, levels, materials as item/qty pairs, stats as kind/value pairs. */
	private int part(PartTable table, int tableId, String name, int sailing, int construction, int[] mats, Object... stats)
	{
		final int row = newRow(tableId);
		put(row, table.colName, name);
		put(row, table.colDescription, name + ".");
		put(row, table.colSailing, sailing);
		put(row, table.colConstruction, construction);
		final List<Object[]> m = new ArrayList<>();
		for (int i = 0; i < mats.length; i += 2)
		{
			m.add(new Object[]{mats[i], mats[i + 1]});
		}
		putTuples(row, table.colMaterial, m);
		put(row, table.colStats, stats(stats));
		return row;
	}

	private static int[] mats(int... itemQty)
	{
		return itemQty;
	}

	private static final int[] NONE = {};

	// ---- the example account

	/** Tier names, low to high. */
	private static final String[] WOODS = {"Wooden", "Oak", "Teak", "Mahogany", "Camphor", "Ironwood", "Rosewood"};
	private static final String[] METALS = {"Bronze", "Iron", "Steel", "Mithril", "Adamant", "Rune", "Dragon"};

	/** Sizes: 0 raft, 1 skiff, 2 sloop. */
	private final List<List<Integer>> hulls = new ArrayList<>();
	private final List<List<Integer>> sails = new ArrayList<>();
	private final List<List<Integer>> helms = new ArrayList<>();
	private final List<List<Integer>> keels = new ArrayList<>();
	private final List<List<Integer>> cargoHolds = new ArrayList<>();
	private final List<Integer> cannons = new ArrayList<>();
	private final List<Integer> hooks = new ArrayList<>();
	private final List<Integer> nets = new ArrayList<>();
	private final List<Integer> chums = new ArrayList<>();
	private final List<Integer> movement = new ArrayList<>();
	private final List<Integer> provisioning = new ArrayList<>();
	private int ballistic;
	private int anchor;
	private int inoculation;
	private int brazier;
	private final Map<Integer, List<Integer>> hotspotOptions = new LinkedHashMap<>();

	/** The example account with the example bank's boats; see {@link #exampleHoldings()} for the items. */
	static FakeGameData exampleAccount()
	{
		final FakeGameData g = new FakeGameData();
		g.buildParts();
		g.buildFacilities();
		g.buildBoats();
		g.buildFleet();
		g.buildTrials();
		return g;
	}

	/** The Barracuda Trials' names and reward items, as the game's table holds them (the Shark rank's are real materials). */
	private void buildTrials()
	{
		final Object[][] trials = {
			{SailingBtTrialCore.Row.SAILING_BT_TEMPOR_TANTRUM, "Tempor Tantrum", 9001, BARREL_STAND, 9003},
			{SailingBtTrialCore.Row.SAILING_BT_JUBBLY_JIVE, "Jubbly Jive", 9004, WIND_MOTE, 9006},
			{SailingBtTrialCore.Row.SAILING_BT_GWENITH_GLIDE, "Gwenith Glide", 9007, HEART_OF_ITHELL, 9009}};
		for (Object[] t : trials)
		{
			final int row = row(SailingBtTrialCore.ID, (Integer) t[0]);
			put(row, SailingBtTrialCore.COL_TRIAL_NAME, t[1]);
			put(row, SailingBtTrialCore.COL_REWARD_SWORDFISH, t[2]);
			put(row, SailingBtTrialCore.COL_REWARD_SHARK, t[3]);
			put(row, SailingBtTrialCore.COL_REWARD_MARLIN, t[4]);
		}
	}

	private void buildParts()
	{
		for (int size = 0; size < 3; size++)
		{
			// Hulls [parts] 3.1 / [api]: base speed 192,192,256,256,320,320,384; levels; HP and cap per size.
			final int[] hullSail = {1, 20, 31, 48, 67, 81, 93};
			final int[] hullCon = {1, 8, 23, 41, 59, 75, 84};
			final int[] speed = {192, 192, 256, 256, 320, 320, 384};
			final int[][] hp = {{20, 30, 40, 50, 80, 100, 120}, {30, 45, 60, 75, 120, 150, 180}, {40, 60, 80, 100, 160, 200, 240}};
			final int[][] cap = {{320, 320, 320, 320, 384, 384, 448}, {384, 384, 384, 384, 384, 384, 448}, {448, 448, 448, 448, 448, 448, 448}};
			final List<Integer> h = new ArrayList<>();
			for (int t = 0; t < 7; t++)
			{
				int[] m = NONE;
				if (t == 4 && size == 2)
				{
					m = mats(LARGE_CAMPHOR_HULL_PARTS, 16, ADAMANTITE_NAILS, 600, SWAMP_TAR, 25, LEAD_BAR, 5); // [mats]
				}
				else if (t == 4 && size == 0)
				{
					m = mats(CAMPHOR_LOGS, 10, ROPE, 6, SWAMP_TAR, 10, LEAD_BAR, 5); // [mats] 03G raft
				}
				else if (t == 2 && size == 0)
				{
					m = mats(TEAK_PLANK, 10, STEEL_NAILS, 50, SWAMP_TAR, 5); // not the game's: a tier under the best needs some
				}
				else if (t == 4)
				{
					m = mats(CAMPHOR_HULL_PARTS, 10, ADAMANTITE_NAILS, 300, SWAMP_TAR, 20, LEAD_BAR, 5); // [parts] 3.1
				}
				h.add(part(PartTable.HULL, 178, WOODS[t] + " hull", hullSail[t], hullCon[t], m,
					Stats.Kind.HP, hp[size][t], Stats.Kind.BASE_SPEED, speed[t], Stats.Kind.SPEED_CAP, cap[size][t]));
			}
			hulls.add(h);

			// Sails [parts] 3.3: boost 20..36 (mahogany raft 26), acceleration 64 from camphor, storm 0/1/1/1/2/2/2.
			final int[] sailSail = {1, 24, 36, 52, 68, 83, 94};
			final int[] sailCon = {1, 11, 26, 45, 60, 77, 85};
			final int[] boost = {20, 22, 24, size == 0 ? 26 : 27, 30, 33, 36};
			final int[] storm = {0, 1, 1, 1, 2, 2, 2};
			final List<Integer> s = new ArrayList<>();
			for (int t = 0; t < 7; t++)
			{
				int[] m = NONE;
				if (t == 4)
				{
					final int[] logs = {5, 10, 15};
					final int[] nails = {20, 40, 60};
					final int[] canvas = {5, 5, 10};
					m = mats(CAMPHOR_LOGS, logs[size], ADAMANTITE_NAILS, nails[size], BOLT_OF_CANVAS, canvas[size]); // [mats], [parts] 3.3
				}
				s.add(part(PartTable.SAIL, 179, WOODS[t] + " sails", sailSail[t], sailCon[t], m,
					Stats.Kind.BOOST, boost[t], Stats.Kind.ACCELERATION, t >= 4 ? 64 : 0, Stats.Kind.STORM, storm[t]));
			}
			sails.add(s);

			// Helms [parts] 3.2: rapids 0/1/1/2/2/3/4, kelp from adamant, crystallised helm rune 1 / dragon 2.
			final int[] helmSail = {1, 17, 38, 55, 72, 87, 96};
			final int[] helmCon = {1, 14, 30, 47, 59, 81, 86};
			final int[] rapids = {0, 1, 1, 2, 2, 3, 4};
			final List<Integer> hm = new ArrayList<>();
			for (int t = 0; t < 7; t++)
			{
				int[] m = NONE;
				if (t == 4)
				{
					final int[] planks = {2, 3, 4};
					final int[] bars = {4, 6, 8};
					m = mats(CAMPHOR_PLANK, planks[size], ADAMANTITE_BAR, bars[size]); // [mats], [parts] 3.2
				}
				else if (t == 3)
				{
					final int[] planks = {2, 3, 4};
					final int[] bars = {4, 6, 8};
					m = mats(MAHOGANY_PLANK, planks[size], MITHRIL_BAR, bars[size]); // [mats] 03G raft
				}
				hm.add(part(PartTable.HELM, 181, METALS[t] + " helm", helmSail[t], helmCon[t], m,
					Stats.Kind.RAPIDS, rapids[t], Stats.Kind.TANGLED_KELP, t >= 4 ? 1 : 0,
					Stats.Kind.CRYSTAL_HELM, t == 5 ? 1 : t == 6 ? 2 : 0));
			}
			helms.add(hm);

			// Keels (skiff and sloop) [api]/[parts] 3.4: HP per size, armour 100..1000, crystal-flecked from adamant.
			final List<Integer> k = new ArrayList<>();
			if (size > 0)
			{
				final int[] keelSail = {1, 22, 39, 54, 66, 85, 97};
				final int[] keelCon = {1, 17, 32, 50, 62, 78, 87};
				final int[][] keelHp = {{50, 50, 60, 60, 70, 80, 80}, {70, 70, 90, 90, 100, 120, 120}};
				final int[] armour = {100, 200, 300, 400, 600, 800, 1000};
				for (int t = 0; t < 7; t++)
				{
					int[] m = NONE;
					if (t == 4)
					{
						m = size == 2 ? mats(LARGE_ADAMANT_KEEL_PARTS, 16, LEAD_BAR, 5) : mats(ADAMANT_KEEL_PARTS, 10, LEAD_BAR, 5);
					}
					k.add(part(PartTable.KEEL, 177, METALS[t] + " keel", keelSail[t], keelCon[t], m,
						Stats.Kind.HP, keelHp[size - 1][t], Stats.Kind.ARMOUR, armour[t], Stats.Kind.CRYSTAL_FLECKED, t >= 4 ? 1 : 0));
				}
			}
			keels.add(k);

			// Cargo holds [fac] 9: sizes per boat; camphor needs 8 camphor planks, 32 adamantite nails, 3 lead bars.
			final int[] holdSail = {1, 18, 29, 46, 60, 80, 89};
			final int[] holdCon = {1, 11, 21, 41, 53, 77, 84};
			final int[][] holdSize = {{20, 30, 45, 60, 80, 105, 120}, {30, 45, 60, 90, 120, 150, 180}, {40, 60, 90, 120, 160, 210, 240}};
			final String[] holdNames = {"Basic", "Oak", "Teak", "Mahogany", "Camphor", "Ironwood", "Rosewood"};
			final List<Integer> c = new ArrayList<>();
			for (int t = 0; t < 7; t++)
			{
				final int[] m = t == 4 ? mats(CAMPHOR_PLANK, 8, ADAMANTITE_NAILS, 32, LEAD_BAR, 3) : NONE;
				c.add(part(PartTable.FACILITY, 176, holdNames[t] + " cargo hold", holdSail[t], holdCon[t], m,
					Stats.Kind.CARGO, holdSize[size][t]));
			}
			cargoHolds.add(c);
		}
		// Eternal brazier [parts] 3.6: 78 / 72, icy seas.
		brazier = part(PartTable.BRAZIER, 185, "Eternal brazier", 78, 72,
			mats(IRONWOOD_PLANK, 4, RUNE_NAILS, 16, RUNITE_BAR, 6, CUPRONICKEL_BAR, 6), Stats.Kind.ICY_SEAS, 1);
	}

	private void buildFacilities()
	{
		// Cannons [fac] 3: levels, accuracy, ranged strength (= the DB's damage [api]), Ranged to fire.
		final int[] cs = {28, 35, 47, 57, 69, 80, 92};
		final int[] cc = {21, 28, 39, 50, 61, 76, 84};
		final int[] acc = {30, 42, 60, 78, 98, 163, 194};
		final int[] dmg = {8, 10, 12, 15, 23, 26, 32};
		final int[] rng = {1, 1, 5, 20, 30, 40, 60};
		for (int t = 0; t < 7; t++)
		{
			final int[] m = t == 4 ? mats(CAMPHOR_PLANK, 4, ADAMANTITE_NAILS, 16, ADAMANTITE_BAR, 8) // [mats]
				: t == 2 ? mats(TEAK_PLANK, 4, STEEL_NAILS, 16, STEEL_BAR, 8) : NONE;
			final int row = part(PartTable.FACILITY, 176, METALS[t] + " cannon", cs[t], cc[t], m);
			final int combat = newRow(SailingCombatFacility.ID);
			put(combat, SailingCombatFacility.COL_ACCURACY, acc[t]);
			put(combat, SailingCombatFacility.COL_DAMAGE, dmg[t]);
			put(combat, SailingCombatFacility.COL_RANGED_LEVEL_REQUIRED, rng[t]);
			put(row, PartTable.FACILITY.colCombat, combat);
			cannons.add(row);
		}
		// Salvaging hooks [fac] 5.
		final int[] hs = {15, 21, 27, 44, 59, 74, 86};
		final int[] hc = {1, 9, 18, 30, 52, 66, 78};
		for (int t = 0; t < 7; t++)
		{
			final int[] m = t == 4 ? mats(CAMPHOR_PLANK, 4, ADAMANTITE_NAILS, 16, ADAMANTITE_BAR, 6, ROPE, 1, LEAD_BAR, 3) : NONE; // [mats]
			hooks.add(part(PartTable.FACILITY, 176, METALS[t] + " salvaging hook", hs[t], hc[t], m));
		}
		// Trawling nets [fac] 6.
		final String[] netNames = {"Rope", "Linen", "Hemp", "Cotton"};
		final int[] ns = {56, 65, 76, 84};
		final int[] nc = {45, 61, 70, 73};
		for (int t = 0; t < 4; t++)
		{
			nets.add(part(PartTable.FACILITY, 176, netNames[t] + " trawling net", ns[t], nc[t], NONE));
		}
		// Chum facilities [fac] 6.1.
		chums.add(part(PartTable.FACILITY, 176, "Chum station", 56, 45,
			mats(MAHOGANY_PLANK, 10, MITHRIL_NAILS, 40, STEEL_BAR, 2, FISHING_BAIT, 1000, KNIFE, 1)));
		chums.add(part(PartTable.FACILITY, 176, "Advanced chum station", 68, 61,
			mats(CAMPHOR_PLANK, 10, ADAMANTITE_NAILS, 40, STEEL_BAR, 2, FISHING_BAIT, 1000, KNIFE, 1)));
		chums.add(part(PartTable.FACILITY, 176, "Chum spreader", 82, 74, NONE));
		// Movement [fac] 6.2, 7.
		movement.add(part(PartTable.FACILITY, 176, "Wind catcher", 53, 47,
			mats(TEAK_PLANK, 4, STEEL_NAILS, 16, STEEL_BAR, 8, LEAD_BAR, 4, AIR_RUNE, 10000), Stats.Kind.WIND_MOTES, 2));
		movement.add(part(PartTable.FACILITY, 176, "Gale catcher", 79, 70, NONE, Stats.Kind.WIND_MOTES, 3));
		movement.add(part(PartTable.FACILITY, 176, "Crystal extractor", 73, 67,
			mats(IRONWOOD_PLANK, 6, CUPRONICKEL_BAR, 5, MAGIC_STONE, 2, HEART_OF_ITHELL, 1)));
		movement.add(part(PartTable.FACILITY, 176, "Teleport focus", 55, 49,
			mats(MAHOGANY_PLANK, 8, MITHRIL_NAILS, 32, LEAD_BAR, 4, MAGIC_STONE, 1)));
		movement.add(part(PartTable.FACILITY, 176, "Greater teleport focus", 75, 69, NONE));
		movement.add(part(PartTable.FACILITY, 176, "Fathom stone", 70, 62,
			mats(CAMPHOR_PLANK, 10, ADAMANTITE_NAILS, 40, MOLTEN_GLASS, 4, CUPRONICKEL_BAR, 2)));
		movement.add(part(PartTable.FACILITY, 176, "Fathom pearl", 91, 83, NONE));
		// Provisioning [fac] 8.
		provisioning.add(part(PartTable.FACILITY, 176, "Range", 16, 6, mats(STEEL_BAR, 4, CHARCOAL, 2, TINDERBOX, 1)));
		provisioning.add(part(PartTable.FACILITY, 176, "Keg", 33, 25, mats(OAK_PLANK, 5, IRON_NAILS, 20, BARREL_STAND, 1)));
		provisioning.add(part(PartTable.FACILITY, 176, "Salvaging station", 42, 34, mats(TEAK_PLANK, 4, STEEL_NAILS, 16)));
		provisioning.add(part(PartTable.FACILITY, 176, "Bosun's workbench", 63, 54,
			mats(CAMPHOR_PLANK, 6, ADAMANTITE_NAILS, 24, LEAD_BAR, 5), Stats.Kind.AUTO_REPAIR, 10));
		ballistic = part(PartTable.FACILITY, 176, "Ballistic attractor", 50, 44,
			mats(MAHOGANY_PLANK, 10, WATER_RUNE, 5000, LAW_RUNE, 1000, LEAD_BAR, 5, STEEL_BAR, 5), Stats.Kind.AMMO_SAVE, 60); // [mats]
		anchor = part(PartTable.FACILITY, 176, "Anchor", 37, 29, mats(STEEL_BAR, 8, LEAD_BAR, 6, ROPE, 1));
		inoculation = part(PartTable.FACILITY, 176, "Inoculation station", 40, 37,
			mats(TEAK_PLANK, 8, STEEL_NAILS, 32, RELICYMS_BALM, 6), Stats.Kind.FETID, 1);
	}

	@SafeVarargs
	private final int hotspot(List<Integer>... lists)
	{
		final int row = newRow(SailingBoatHotspot.ID);
		final List<Integer> all = new ArrayList<>();
		for (List<Integer> l : lists)
		{
			all.addAll(l);
		}
		put(row, SailingBoatHotspot.COL_OPTION, all.toArray());
		hotspotOptions.put(row, all);
		return row;
	}

	/** Hotspot tiles as the live client gave them on 2026-12-03 (coordgrid: level 1, x, y), by hotspot index. */
	private static final int[][] TILES = {
		{3843, 6458},
		{3843, 6453, 3843, 6452, 3843, 6451, 3844, 6451, 3843, 6450, 3843, 6449, 3844, 6449},
		{3842, 6442, 3842, 6441, 3844, 6441, 3842, 6439, 3844, 6439, 3842, 6438, 3844, 6438, 3842, 6437, 3844, 6437,
			3842, 6436, 3844, 6436, 3842, 6440, 3844, 6440}};

	private void boatType(int row, int typeId, String name, int size, boolean temporary, int level, List<Integer> spots)
	{
		row(166, row);
		put(row, SailingBoat.COL_TYPE_ID, typeId);
		put(row, SailingBoat.COL_NAME, name);
		put(row, SailingBoat.COL_TEMPORARY_BOAT, temporary ? 1 : 0);
		put(row, SailingBoat.COL_LEVEL_REQUIRED, level);
		put(row, SailingBoat.COL_FACILITY_AMOUNT, spots.size());
		put(row, SailingBoat.COL_HULL_OPTION, hulls.get(size).toArray());
		put(row, SailingBoat.COL_SAIL_OPTION, sails.get(size).toArray());
		put(row, SailingBoat.COL_STEERING_OPTION, helms.get(size).toArray());
		put(row, SailingBoat.COL_KEEL_OPTION, keels.get(size).toArray());
		put(row, SailingBoat.COL_BRAZIER_OPTION, brazier);
		final List<Object[]> tuples = new ArrayList<>();
		for (int i = 0; i < spots.size(); i++)
		{
			final int x = TILES[size][2 * i];
			final int y = TILES[size][2 * i + 1];
			tuples.add(new Object[]{(1 << 28) | (x << 14) | y, 0, 0, spots.get(i)}); // (coordgrid, int, int, dbrow) [api] 4b
		}
		putTuples(row, SailingBoat.COL_HOTSPOT, tuples);
	}

	private void buildBoats()
	{
		final List<Integer> misc = new ArrayList<>(movement);
		misc.addAll(provisioning);
		misc.add(ballistic);
		final List<Integer> anchorMisc = new ArrayList<>(Collections.singletonList(anchor));
		anchorMisc.addAll(movement);
		final List<Integer> hookNet = new ArrayList<>(hooks);
		hookNet.addAll(nets);
		final List<Integer> one = Collections.singletonList(inoculation);

		// Raft [fac] 2.1: one spot for a cargo hold, hook, cannon, range, keg, wind / gale catcher or focus.
		final List<Integer> raftAny = new ArrayList<>(cargoHolds.get(0));
		raftAny.addAll(hooks);
		raftAny.addAll(cannons);
		raftAny.addAll(provisioning.subList(0, 2));
		raftAny.addAll(movement.subList(0, 2));
		raftAny.addAll(movement.subList(3, 5));
		boatType(SailingBoat.Row.SAILING_BOAT_RAFT, Boat.RAFT, "Raft", 0, false, 1, Collections.singletonList(hotspot(raftAny)));

		// Skiff [fac] 2.2, front to back.
		boatType(SailingBoat.Row.SAILING_BOAT_SKIFF, Boat.SKIFF, "Skiff", 1, false, 15, Arrays.asList(
			hotspot(cargoHolds.get(1)), hotspot(one), hotspot(hookNet), hotspot(chums),
			hotspot(chums, misc), hotspot(cannons, misc), hotspot(anchorMisc)));

		// Sloop [fac] 2.3, front to back: 13 spots.
		final List<Integer> cannonOnly = new ArrayList<>(cannons);
		cannonOnly.add(ballistic);
		boatType(SailingBoat.Row.SAILING_BOAT_SLOOP, Boat.SLOOP, "Sloop", 2, false, 50, Arrays.asList(
			hotspot(cargoHolds.get(2)), hotspot(one), hotspot(hookNet), hotspot(hookNet),
			hotspot(chums, misc), hotspot(chums, misc), hotspot(cannons, misc), hotspot(cannons, misc),
			hotspot(cannonOnly), hotspot(cannonOnly), hotspot(misc), hotspot(misc), hotspot(anchorMisc)));

		// Will and Anne's boat: a quest boat, COL_TEMPORARY_BOAT = 1 [api] 1a.
		boatType(SailingBoat.Row.SAILING_BOAT_WILL_ANNE, 3, "Will and Anne's boat", 1, true, 1, Collections.emptyList());

		// Name words (SailingBoatNameOptions; value v = option v-1, 0 = the default).
		row(187, SailingBoatNameOptions.Row.SAILING_BOAT_NAME_PREFIX_OPTIONS);
		put(SailingBoatNameOptions.Row.SAILING_BOAT_NAME_PREFIX_OPTIONS, SailingBoatNameOptions.COL_DEFAULT, "");
		put(SailingBoatNameOptions.Row.SAILING_BOAT_NAME_PREFIX_OPTIONS, SailingBoatNameOptions.COL_OPTION, "Salty", "Swift");
		row(187, SailingBoatNameOptions.Row.SAILING_BOAT_NAME_DESCRIPTOR_OPTIONS);
		put(SailingBoatNameOptions.Row.SAILING_BOAT_NAME_DESCRIPTOR_OPTIONS, SailingBoatNameOptions.COL_DEFAULT, "");
		put(SailingBoatNameOptions.Row.SAILING_BOAT_NAME_DESCRIPTOR_OPTIONS, SailingBoatNameOptions.COL_OPTION, "Sea");
		row(187, SailingBoatNameOptions.Row.SAILING_BOAT_NAME_NOUN_OPTIONS);
		put(SailingBoatNameOptions.Row.SAILING_BOAT_NAME_NOUN_OPTIONS, SailingBoatNameOptions.COL_DEFAULT, "Boat");
		put(SailingBoatNameOptions.Row.SAILING_BOAT_NAME_NOUN_OPTIONS, SailingBoatNameOptions.COL_OPTION, "Dog", "Tern", "Driftwood");

		// Docks.
		final int sarim = newRow(SailingDock.ID);
		put(sarim, SailingDock.COL_DOCK_ID, 3);
		put(sarim, SailingDock.COL_NICE_NAME, "Port Sarim");
		final int pandemonium = newRow(SailingDock.ID);
		put(pandemonium, SailingDock.COL_DOCK_ID, 7);
		put(pandemonium, SailingDock.COL_NICE_NAME, "The Pandemonium");
	}

	/** The value a hotspot varbit holds for {@code facility}: its option index + 1. */
	private int spotValue(int slotIndex, int boatRow, int h, int facility)
	{
		final int spotRow = (Integer) field(boatRow, SailingBoat.COL_HOTSPOT, 3)[h];
		return hotspotOptions.get(spotRow).indexOf(facility) + 1;
	}

	private void buildFleet()
	{
		// Slot 1: sloop "Salty Sea Dog", aboard. Mahogany hull and sails, mithril keel and helm [mats] DESIGN-BRIEF.
		boat(0, Boat.SLOOP, 3, 1, 1, 1, 3, 3, 3, 3);
		final int sloop = SailingBoat.Row.SAILING_BOAT_SLOOP;
		spot(0, sloop, 0, cargoHolds.get(2).get(3));
		spot(0, sloop, 1, inoculation);
		spot(0, sloop, 2, hooks.get(1));
		spot(0, sloop, 3, hooks.get(1));
		spot(0, sloop, 8, cannons.get(2));
		spot(0, sloop, 10, movement.get(0));
		// Slot 2: skiff "Swift Tern" at The Pandemonium. Camphor hull and sails, adamant keel, mithril helm [mats] 03G.
		boat(1, Boat.SKIFF, 7, 2, 0, 2, 4, 4, 4, 3);
		final int skiff = SailingBoat.Row.SAILING_BOAT_SKIFF;
		spot(1, skiff, 0, cargoHolds.get(1).get(3));
		spot(1, skiff, 1, inoculation);
		spot(1, skiff, 2, hooks.get(4));
		spot(1, skiff, 3, chums.get(0));
		spot(1, skiff, 5, movement.get(0));
		// Slot 3: raft "Driftwood" at Port Sarim. Oak hull and sails, iron helm, oak cargo hold [mats] 03G.
		boat(2, Boat.RAFT, 3, 0, 0, 3, 1, 1, 0, 1);
		spot(2, SailingBoat.Row.SAILING_BOAT_RAFT, 0, cargoHolds.get(0).get(1));
		varbits.put(VarbitID.SAILING_BOARDED_BOAT, 1);
		varbits.put(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED, 1);
	}

	/** Sets slot {@code i}'s varbits. Name words are option values (0 = default). */
	void boat(int i, int type, int port, int name1, int name2, int name3, int hull, int sail, int keel, int helm)
	{
		varbits.put(BoatVarbits.OWNED[i], 1);
		varbits.put(BoatVarbits.TYPE[i], type);
		varbits.put(BoatVarbits.PORT[i], port);
		varbits.put(BoatVarbits.NAME_1[i], name1);
		varbits.put(BoatVarbits.NAME_2[i], name2);
		varbits.put(BoatVarbits.NAME_3[i], name3);
		varbits.put(BoatVarbits.HULL[i], hull);
		varbits.put(BoatVarbits.SAIL[i], sail);
		varbits.put(BoatVarbits.KEEL[i], keel);
		varbits.put(BoatVarbits.STEERING[i], helm);
	}

	/** Builds {@code facility} in slot {@code i}'s hotspot {@code h}. */
	void spot(int i, int boatRow, int h, int facility)
	{
		varbits.put(BoatVarbits.HOTSPOT[i][h], spotValue(i, boatRow, h, facility));
	}

	/** Empties slot {@code i}. */
	void clearSlot(int i)
	{
		for (int[] list : new int[][]{BoatVarbits.OWNED, BoatVarbits.TYPE, BoatVarbits.PORT, BoatVarbits.NAME_1,
			BoatVarbits.NAME_2, BoatVarbits.NAME_3, BoatVarbits.HULL, BoatVarbits.SAIL, BoatVarbits.KEEL, BoatVarbits.STEERING})
		{
			varbits.remove(list[i]);
		}
		for (int h = 0; h < BoatVarbits.HOTSPOTS; h++)
		{
			varbits.remove(BoatVarbits.HOTSPOT[i][h]);
		}
	}

	/** A stats block read back through a fresh stats row (for the fix tests). */
	Stats statsRow(Object... kindValue)
	{
		return Stats.read(this, stats(kindValue));
	}

	int cannon(int tier)
	{
		return cannons.get(tier);
	}

	/** The example bank and inventory [mats]: adamantite nails split 420 bank + 30 inventory (picture 2). */
	static Holdings exampleHoldings()
	{
		final Map<Integer, Integer> bank = new HashMap<>();
		final int[] b = {
			LARGE_CAMPHOR_HULL_PARTS, 16, ADAMANTITE_NAILS, 420, SWAMP_TAR, 120, LEAD_BAR, 9, CAMPHOR_LOGS, 15,
			BOLT_OF_CANVAS, 4, CAMPHOR_PLANK, 30, ADAMANTITE_BAR, 12, ROPE, 6, MAHOGANY_PLANK, 40, WATER_RUNE, 12000,
			LAW_RUNE, 300, STEEL_BAR, 25, MITHRIL_BAR, 10, KNIFE, 1};
		for (int i = 0; i < b.length; i += 2)
		{
			bank.put(b[i], b[i + 1]);
		}
		final Map<Integer, Integer> inv = new HashMap<>();
		inv.put(ADAMANTITE_NAILS, 30);
		return new Holdings(bank, inv, true, System.currentTimeMillis() - 3 * 60_000L, true);
	}
}
