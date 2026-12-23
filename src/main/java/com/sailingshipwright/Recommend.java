package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.runelite.api.gameval.DBTableID;

/**
 * What to build next on a boat, as one plain list (the user's pick "N2", 2026-12-05): first what can be built now
 * and may have been missed, then what the next levels bring, the nearest first. One row per part: its next tier,
 * and for a facility that is not on the boat yet, the best tier that fits a free spot when one of the things most
 * players do with a boat wants it.
 *
 * <p>Why a part is wanted (the Barracuda Trials on a skiff, salvaging on any boat) is NOT in the game's tables: it
 * is the table {@link #WANTS} below, taken from the OSRS Wiki (docs/research, 2026-12-05), to be read against the
 * wiki again at each release. Levels, materials, pictures and what a part does are the game's own.
 */
final class Recommend
{
	static final String TEMPOR = "Tempor Tantrum";
	static final String JUBBLY = "Jubbly Jive";
	static final String GWENITH = "Gwenith Glide";
	static final String SALVAGING = "salvaging";

	/** Where a row sits on the road. */
	enum Kind
	{
		BUILT,
		NOW,
		LEVEL
	}

	/** One recommended part. */
	static final class Row
	{
		/** What "open part" selects: "U:A" for a part or built facility, "S:4" for a free spot. */
		final String key;
		/** The upgrade's tag, or null for a facility that is not built yet. */
		final String tag;
		final Part part;
		/** "HULL" for a part's next tier (the tier follows it), or the facility's own name. */
		final String head;
		/** "mahogany", or "" for a facility named whole. */
		final String tier;
		final boolean ready;
		/** "ready" (to build), or the level that unlocks it as the ladder writes it ("lvl 53", "lvl C75"). */
		final String when;
		/** How many of the part the row builds (both hooks: 2). */
		final int times;
		/** What it does: the game's own description of a facility, the change in the boat's numbers for a part. */
		final String does;
		/** "Gwenith Glide needs it. Helps: Jubbly Jive, salvaging." or "". */
		final String why;
		/** "Needs: Jubbly Jive, Shark rank" (a reward it is built with, its schematic) or "". */
		final String needs;
		/** The item whose picture is the part's own (the game's skill guide), or -1. */
		final int picture;
		/** Where the row sits on the road: built, to build now, or at a level. */
		final Kind kind;
		/** What stands at the row's left: nothing for a row to build now, the level ("52", "C62"), or a built tier's Sailing level. */
		final String level;
		/** The upgrade the row belongs to; null for a facility that is not on the boat. */
		final Upgrade upgrade;
		/** The free hotspot a facility that is not on the boat would take; -1 for the others. */
		final int hotspot;
		/** The key of the row's inventory check ({@link PanelModel#key}); null for a built row. */
		final String gatherKey;
		/** "Hull › mahogany", "Hooks ×2 › mithril", or a facility named whole ("Inoculation station"). */
		final String name;
		/** What it does in one short line (the changes against what is built, else a plain sentence). */
		final String line;

		/** true: a facility the boat does not have and nothing suggests; only the list that shows everything has it. */
		final boolean optional;

		Row(String key, String tag, Part part, String head, String tier, boolean ready, String when, int times, String does,
			String why, String needs, int picture, Kind kind, String level, Upgrade upgrade, int hotspot, String gatherKey,
			String name, String line)
		{
			this(key, tag, part, head, tier, ready, when, times, does, why, needs, picture, kind, level, upgrade, hotspot,
				gatherKey, name, line, false);
		}

		Row(String key, String tag, Part part, String head, String tier, boolean ready, String when, int times, String does,
			String why, String needs, int picture, Kind kind, String level, Upgrade upgrade, int hotspot, String gatherKey,
			String name, String line, boolean optional)
		{
			this.optional = optional;
			this.kind = kind;
			this.level = level;
			this.upgrade = upgrade;
			this.hotspot = hotspot;
			this.gatherKey = gatherKey;
			this.name = name;
			this.line = line;
			this.key = key;
			this.tag = tag;
			this.part = part;
			this.head = head;
			this.tier = tier;
			this.ready = ready;
			this.when = when;
			this.times = times;
			this.does = does;
			this.why = why;
			this.needs = needs;
			this.picture = picture;
		}

		/** One row's name among a boat's rows: the card and the tier. */
		String id()
		{
			return key + ":" + part.row;
		}

		@Override
		public String toString()
		{
			return (tier.isEmpty() ? head : head + " > " + tier) + " " + when;
		}
	}

	/** A reward item of a Barracuda Trial and where it comes from, read from the game ("Jubbly Jive, Shark rank"). */
	static final class Unlock
	{
		final int itemId;
		final String from;

		Unlock(int itemId, String from)
		{
			this.itemId = itemId;
			this.from = from;
		}
	}

	/** Why something is wanted: a core part from a tier up, or a facility. */
	private static final class Want
	{
		/** The core part, or null when {@link #family} names a facility. */
		final Slot slot;
		final String family;
		/** The tier it is wanted from ({@link #rank}); 0: any. */
		final int from;
		/** true: only on a skiff (the trials are sailed in one). */
		final boolean skiff;
		final String goal;
		/** true: the goal cannot be done without it; false: it helps. */
		final boolean needs;
		/** true: every tier above the built one helps (hooks, the cargo hold), not only the first. */
		final boolean everyTier;

		Want(Slot slot, String family, int from, boolean skiff, String goal, boolean needs, boolean everyTier)
		{
			this.slot = slot;
			this.family = family;
			this.from = from;
			this.skiff = skiff;
			this.goal = goal;
			this.needs = needs;
			this.everyTier = everyTier;
		}
	}

	private static final String CATCHER = "wind catcher";
	private static final String EXTRACTOR = "crystal extractor";
	private static final String STATION = "salvaging station";

	/**
	 * The wiki's requirements and advice, 2026-12-05 (docs/research/goals-2026-12-05.md): the trials' are the same
	 * for every rank. Tier numbers are {@link #rank}'s: iron and oak 1, mithril 3, adamant and camphor 4.
	 */
	private static final List<Want> WANTS = Collections.unmodifiableList(Arrays.asList(
		// The Tempor Tantrum: gentle rapids and stormy seas.
		new Want(Slot.HELM, null, 1, true, TEMPOR, true, false),
		new Want(Slot.SAILS, null, 1, true, TEMPOR, true, false),
		new Want(Slot.HULL, null, 1, true, TEMPOR, false, false),
		// The Jubbly Jive: strong rapids and fetid waters.
		new Want(Slot.HELM, null, 3, true, JUBBLY, true, false),
		new Want(null, Families.INOCULATION, 0, true, JUBBLY, true, false),
		new Want(null, CATCHER, 0, true, JUBBLY, false, false),
		new Want(Slot.HULL, null, 4, true, JUBBLY, false, false),
		// The Gwenith Glide: crystal-flecked waters, and a catcher to finish in time.
		new Want(Slot.KEEL, null, 4, true, GWENITH, true, false),
		new Want(null, CATCHER, 0, true, GWENITH, true, false),
		new Want(Slot.HULL, null, 4, true, GWENITH, false, false),
		new Want(Slot.SAILS, null, 4, true, GWENITH, false, false),
		new Want(null, EXTRACTOR, 0, true, GWENITH, false, false),
		// Salvaging: hooks, somewhere to sort and to store, and the parts that open more wrecks.
		new Want(null, Families.HOOK, 0, false, SALVAGING, true, false),
		new Want(null, Families.HOOK, 0, false, SALVAGING, false, true),
		new Want(null, STATION, 0, false, SALVAGING, false, false),
		new Want(null, Families.CARGO, 0, false, SALVAGING, false, true),
		new Want(Slot.HELM, null, 4, false, SALVAGING, false, false),
		new Want(Slot.KEEL, null, 4, false, SALVAGING, false, false),
		new Want(Slot.BRAZIER, null, 0, false, SALVAGING, false, false),
		new Want(null, CATCHER, 0, false, SALVAGING, false, false),
		new Want(null, EXTRACTOR, 0, false, SALVAGING, false, false)));

	/** The facilities worth a row while they are not on the boat, in the order they are listed. */
	private static final List<String> MISSED = Collections.unmodifiableList(Arrays.asList(
		Families.INOCULATION, CATCHER, EXTRACTOR, Families.HOOK, STATION));

	private static final List<String> METALS = Arrays.asList("bronze", "iron", "steel", "mithril", "adamant", "rune", "dragon");
	private static final List<String> WOODS = Arrays.asList("wooden", "oak", "teak", "mahogany", "camphor", "ironwood", "rosewood");

	private Recommend()
	{
	}

	/**
	 * A part's tier as a number, 0 the first: bronze 0 .. dragon 6, wooden (or a first tier named without one) 0 ..
	 * rosewood 6; 0 for a part with no tiers; -1 for no part.
	 */
	static int rank(Part p)
	{
		if (p == null)
		{
			return -1;
		}
		final String tier = p.tier();
		final int metal = METALS.indexOf(tier);
		return metal >= 0 ? metal : Math.max(0, WOODS.indexOf(tier));
	}

	/** The trials' reward items and where each comes from, from the game's own table; empty when it is not there. */
	static List<Unlock> unlocks(GameData game)
	{
		final int[] trials = {DBTableID.SailingBtTrialCore.Row.SAILING_BT_TEMPOR_TANTRUM,
			DBTableID.SailingBtTrialCore.Row.SAILING_BT_JUBBLY_JIVE, DBTableID.SailingBtTrialCore.Row.SAILING_BT_GWENITH_GLIDE};
		final int[] columns = {DBTableID.SailingBtTrialCore.COL_REWARD_SWORDFISH, DBTableID.SailingBtTrialCore.COL_REWARD_SHARK,
			DBTableID.SailingBtTrialCore.COL_REWARD_MARLIN};
		final String[] ranks = {"Swordfish", "Shark", "Marlin"};
		final List<Unlock> out = new ArrayList<>();
		for (int trial : trials)
		{
			final String name = Rows.firstString(game.field(trial, DBTableID.SailingBtTrialCore.COL_TRIAL_NAME, 0));
			if (name == null || name.isEmpty())
			{
				continue;
			}
			for (int i = 0; i < columns.length; i++)
			{
				final int item = Rows.firstInt(game.field(trial, columns[i], 0), -1);
				if (item >= 0)
				{
					out.add(new Unlock(item, "a " + name + " reward (" + ranks[i] + " rank)"));
				}
			}
		}
		return out;
	}

	/**
	 * The rows for a boat: what can be built now first, in the boat's own order; then what needs a level, the
	 * nearest first. With {@code all}, every facility a free spot takes that is not on the boat has its tiers listed too.
	 */
	static List<Row> rows(Boat boat, List<Upgrade> upgrades, Levels levels, List<Unlock> unlocks, boolean all)
	{
		final List<Row> ready = new ArrayList<>();
		final List<Row> locked = new ArrayList<>();
		for (Upgrade u : upgrades)
		{
			final Part tier = u.state == Upgrade.State.READY || u.state == Upgrade.State.LOCKED ? u.target
				: u.state == Upgrade.State.MAX ? u.next : null;
			if (tier == null)
			{
				continue;
			}
			final boolean can = tier.buildable(levels);
			(can ? ready : locked).add(tierRow(boat, u, tier, can, levels, unlocks));
		}
		for (String family : MISSED)
		{
			final Row row = missed(boat, family, levels, unlocks);
			if (row != null)
			{
				(row.ready ? ready : locked).add(row);
			}
		}
		if (all)
		{
			final Set<String> have = new HashSet<>();
			for (Row r : ready)
			{
				have.add(r.id());
			}
			for (Row r : locked)
			{
				have.add(r.id());
			}
			for (String family : freeFamilies(boat))
			{
				final boolean suggested = missed(boat, family, levels, unlocks) != null;
				for (Row r : spotTiers(boat, family, levels, unlocks, !suggested))
				{
					if (have.add(r.id()))
					{
						(r.ready ? ready : locked).add(r);
					}
				}
			}
		}
		locked.sort((a, b) -> Integer.compare(UpgradeFinder.gap(a.part, levels), UpgradeFinder.gap(b.part, levels)));
		ready.addAll(locked);
		return Collections.unmodifiableList(ready);
	}

	/** The facility kinds some free hotspot takes that are not on the boat, in the order the spots list them. */
	private static List<String> freeFamilies(Boat boat)
	{
		final List<String> out = new ArrayList<>();
		for (Boat.Hotspot h : boat.hotspots)
		{
			if (!h.free())
			{
				continue;
			}
			for (Part p : h.options)
			{
				final String family = p.family();
				if (boat.built(family) == 0 && !out.contains(family))
				{
					out.add(family);
				}
			}
		}
		return out;
	}

	/**
	 * Every tier of one facility kind that the first free spot taking it offers, as its own row: the best tier that can
	 * be built as a row to build now (the lower ones are skipped, as the road skips them for a part), every tier above it
	 * at its level; all at a level when none can be built.
	 */
	private static List<Row> spotTiers(Boat boat, String family, Levels levels, List<Unlock> unlocks, boolean optional)
	{
		for (Boat.Hotspot h : boat.hotspots)
		{
			if (!h.free())
			{
				continue;
			}
			final List<Part> tiers = new ArrayList<>();
			int best = -1;
			for (Part p : h.options)
			{
				if (family.equals(p.family()))
				{
					tiers.add(p);
					best = p.buildable(levels) ? tiers.size() - 1 : best;
				}
			}
			if (tiers.isEmpty())
			{
				continue;
			}
			final List<Row> out = new ArrayList<>();
			for (int i = Math.max(best, 0); i < tiers.size(); i++)
			{
				final Part tier = tiers.get(i);
				out.add(spotRow(boat, h.index, tier, i == best, tier.name, levels, unlocks, optional));
			}
			return out;
		}
		return Collections.emptyList();
	}


	/** The row for one tier of an upgrade: built-over, to build now, or at a level. */
	private static Row tierRow(Boat boat, Upgrade u, Part tier, boolean can, Levels levels, List<Unlock> unlocks)
	{
		final String family = u.slot == null ? tier.family() : null;
		return new Row("U:" + u.tag, u.tag, tier, u.title, tier.tier(), can,
			can ? "ready" : "lvl " + Ladder.unlocks(tier, levels), u.count(),
			does(tier, StatDelta.between(u.current, tier), u.slot == null),
			why(boat, u.slot, family, u.current, tier), needs(tier, unlocks), PartPictures.item(tier),
			can ? Kind.NOW : Kind.LEVEL, can ? "" : Ladder.roadLevel(tier, levels), u, -1,
			PanelModel.key(boat, u.tag, tier), display(u, tier), shortLine(u.current, tier));
	}

	/** A row's name: "Hull › mahogany" for a part with tiers, the part's own name when it has one tier only. */
	static String display(Upgrade u, Part tier)
	{
		if (u == null || u.tiers.size() < 2)
		{
			return tier.name;
		}
		final String title = u.title.toLowerCase(Locale.ROOT);
		return title.substring(0, 1).toUpperCase(Locale.ROOT) + title.substring(1) + " › " + tier.tier();
	}

	/**
	 * What a tier does in one short line: the changes it makes to what is built, else the plain sentence, else the
	 * first sentence of the game's own description.
	 */
	static String shortLine(Part built, Part tier)
	{
		final String summary = Wording.summary(StatDelta.between(built, tier), tier);
		if (!Wording.NO_CHANGE.equals(summary) || tier.description == null || tier.description.trim().isEmpty())
		{
			return summary;
		}
		final String d = tier.description.trim();
		final int dot = d.indexOf(". ");
		return dot > 0 ? d.substring(0, dot) : d.endsWith(".") ? d.substring(0, d.length() - 1) : d;
	}

	/** The whole road of a boat: what is built, what can be built now, and what every later level brings. */
	static final class Road
	{
		/** The Sailing level the boat's type needs to be bought. */
		final int bought;
		final List<Row> built;
		final List<Row> now;
		final List<Row> levels;
		/**
		 * The tiers that can be built but are not the best one. The list does not show them; one picked on the tier dots
		 * takes the place of its part's row while it is open.
		 */
		final List<Row> skipped;
		/** true: "show locked upgrades" is off, so no level rows are listed. */
		final boolean lockedHidden;

		Road(int bought, List<Row> built, List<Row> now, List<Row> levels, boolean lockedHidden)
		{
			this(bought, built, now, levels, Collections.emptyList(), lockedHidden);
		}

		Road(int bought, List<Row> built, List<Row> now, List<Row> levels, List<Row> skipped, boolean lockedHidden)
		{
			this.skipped = Collections.unmodifiableList(skipped);
			this.bought = bought;
			this.built = Collections.unmodifiableList(built);
			this.now = Collections.unmodifiableList(now);
			this.levels = Collections.unmodifiableList(levels);
			this.lockedHidden = lockedHidden;
		}

		/** Every row that opens (to build now, then at a level), in the order the road lists them. */
		List<Row> openable()
		{
			final List<Row> out = new ArrayList<>(now);
			out.addAll(levels);
			return out;
		}

		/** The row with this id (one that opens, a skipped tier's, or a built one), or null. */
		Row find(String id)
		{
			final Row open = findOpenable(id);
			if (open != null)
			{
				return open;
			}
			for (Row r : skipped)
			{
				if (r.id().equals(id))
				{
					return r;
				}
			}
			return builtRow(id);
		}

		/** What the list shows where {@code row} stands: the skipped tier of the same part that is open, else the row. */
		Row inPlaceOf(Row row, String openId)
		{
			for (Row r : skipped)
			{
				if (r.id().equals(openId) && r.tag.equals(row.tag))
				{
					return r;
				}
			}
			return row;
		}

		/** The row a tier dot opens: the tier's row in the list, or a skipped tier's; null when built or behind. */
		Row pick(String tag, int partRow)
		{
			for (Row r : skipped)
			{
				if (tag.equals(r.tag) && r.part.row == partRow)
				{
					return r;
				}
			}
			return ofTier(tag, partRow);
		}

		/** The row to build now or at a level with this id, or null. */
		Row findOpenable(String id)
		{
			if (id == null)
			{
				return null;
			}
			for (Row r : openable())
			{
				if (r.id().equals(id))
				{
					return r;
				}
			}
			return null;
		}

		/** The built row with this id, or null. */
		Row builtRow(String id)
		{
			if (id == null)
			{
				return null;
			}
			for (Row r : built)
			{
				if (r.id().equals(id))
				{
					return r;
				}
			}
			return null;
		}

		/** The built row of the part tagged {@code tag}, or null (a part with nothing built). */
		Row builtOf(String tag)
		{
			for (Row r : built)
			{
				if (tag.equals(r.tag))
				{
					return r;
				}
			}
			return null;
		}

		/** The first row that can be opened for the part tagged {@code tag} (to build now, else at a level), or null. */
		Row firstOf(String tag)
		{
			for (Row r : openable())
			{
				if (tag.equals(r.tag))
				{
					return r;
				}
			}
			return null;
		}

		/** The row that builds {@code tier} of the upgrade tagged {@code tag}, or null (built, behind, or skipped over). */
		Row ofTier(String tag, int partRow)
		{
			for (Row r : openable())
			{
				if (tag.equals(r.tag) && r.part.row == partRow)
				{
					return r;
				}
			}
			return null;
		}
	}

	/**
	 * The road of a boat: a row for everything built (by the level its tier needs), every row that can be built now
	 * (the boat's own order), and every tier above the best buildable one at its level, with a wanted facility that is
	 * not on the boat when a free spot takes it. Rows held back only by Construction sort first among the levels.
	 */
	static Road road(Boat boat, List<Upgrade> upgrades, Levels levels, List<Unlock> unlocks, boolean showLocked)
	{
		return road(boat, upgrades, levels, unlocks, showLocked, false);
	}

	/** The same road; with {@code everything}, the facilities the free spots take that are not on the boat are in it too. */
	static Road road(Boat boat, List<Upgrade> upgrades, Levels levels, List<Unlock> unlocks, boolean showLocked,
		boolean everything)
	{
		final List<Row> all = rows(boat, upgrades, levels, unlocks, everything);
		final List<Row> now = new ArrayList<>();
		final List<Row> later = new ArrayList<>();
		for (Row r : all)
		{
			if (r.ready)
			{
				now.add(r);
			}
			else if (r.tag == null && showLocked)
			{
				later.add(r);
			}
		}
		final List<Row> built = new ArrayList<>();
		final List<Row> skipped = new ArrayList<>();
		for (Upgrade u : upgrades)
		{
			if (u.state == Upgrade.State.READY)
			{
				for (Part tier : u.tiers.subList(u.tiers.indexOf(u.current) + 1, u.tiers.indexOf(u.target)))
				{
					if (tier.buildable(levels))
					{
						skipped.add(tierRow(boat, u, tier, true, levels, unlocks));
					}
				}
			}
			if (u.current == null)
			{
				continue;
			}
			built.add(new Row("U:" + u.tag, u.tag, u.current, u.title, u.current.tier(), false, "built", u.count(), "", "", "",
				PartPictures.item(u.current), Kind.BUILT, String.valueOf(u.current.sailing), u, -1, null,
				display(u, u.current), ""));
			if (showLocked)
			{
				final int at = u.tiers.indexOf(u.current);
				final int best = u.state == Upgrade.State.READY ? u.tiers.indexOf(u.target) : -1;
				for (int i = Math.max(at, best) + 1; i < u.tiers.size(); i++)
				{
					final Part tier = u.tiers.get(i);
					if (!tier.buildable(levels))
					{
						later.add(tierRow(boat, u, tier, false, levels, unlocks));
					}
				}
			}
		}
		built.sort((a, b) -> Integer.compare(a.part.sailing, b.part.sailing));
		// The rows to build now by the level their tier needs too, now that each shows it (the user, 2026-12-13): the
		// whole road counts upward. The sort is stable, so rows of one level keep the parts' order.
		now.sort((a, b) -> Integer.compare(a.part == null ? 0 : a.part.sailing, b.part == null ? 0 : b.part.sailing));
		later.sort((a, b) ->
		{
			final boolean ca = a.part.sailing <= levels.sailing;
			final boolean cb = b.part.sailing <= levels.sailing;
			if (ca != cb)
			{
				return ca ? -1 : 1;
			}
			return ca ? Integer.compare(a.part.construction, b.part.construction) : Integer.compare(a.part.sailing, b.part.sailing);
		});
		return new Road(boat.levelRequired, built, now, later, skipped, !showLocked);
	}

	/**
	 * A wanted facility the boat does not have, when a free spot takes it and the boat may hold another: the best
	 * tier that can be built, else its first tier with the level it needs. null otherwise.
	 */
	private static Row missed(Boat boat, String family, Levels levels, List<Unlock> unlocks)
	{
		if (boat.built(family) > 0 || !wanted(boat, family))
		{
			return null;
		}
		for (Boat.Hotspot h : boat.hotspots)
		{
			if (!h.free())
			{
				continue;
			}
			Part first = null;
			Part best = null;
			for (Part p : h.options)
			{
				if (!family.equals(p.family()))
				{
					continue;
				}
				first = first == null ? p : first;
				best = p.buildable(levels) ? p : best;
			}
			if (first == null)
			{
				continue;
			}
			final Part tier = best != null ? best : first;
			return spotRow(boat, h.index, tier, best != null, tier.name, levels, unlocks);
		}
		return null;
	}

	/**
	 * The row of a facility tier that a free spot takes: on the road when the facility is wanted and not on the boat,
	 * and in the list of what fits a spot.
	 */
	static Row spotRow(Boat boat, int hotspot, Part tier, boolean can, String name, Levels levels, List<Unlock> unlocks)
	{
		return spotRow(boat, hotspot, tier, can, name, levels, unlocks, false);
	}

	private static Row spotRow(Boat boat, int hotspot, Part tier, boolean can, String name, Levels levels, List<Unlock> unlocks,
		boolean optional)
	{
		return new Row("S:" + hotspot, null, tier, tier.name, "", can,
			can ? "ready" : "lvl " + Ladder.unlocks(tier, levels), 1,
			does(tier, StatDelta.between(null, tier), true), why(boat, null, tier.family(), null, tier), needs(tier, unlocks),
			PartPictures.item(tier), can ? Kind.NOW : Kind.LEVEL,
			can ? "" : Ladder.roadLevel(tier, levels), null, hotspot, PanelModel.key(boat, hotspot, tier),
			name, shortLine(null, tier), optional);
	}

	/** What fits a free spot, one row an option (the best tier you can build, else the first tier and its level). */
	static List<Row> spotRows(Boat boat, int hotspot, List<HotspotAdvisor.Option> options, Levels levels, List<Unlock> unlocks)
	{
		final List<Row> out = new ArrayList<>();
		for (HotspotAdvisor.Option o : options)
		{
			final String name = o.ordinal.isEmpty() ? o.part.name : o.ordinal + " " + o.part.name.toLowerCase(Locale.ROOT);
			out.add(spotRow(boat, hotspot, o.part, o.buildable, name, levels, unlocks));
		}
		return Collections.unmodifiableList(out);
	}

	private static boolean wanted(Boat boat, String family)
	{
		for (Want w : WANTS)
		{
			if (family.equals(w.family) && (!w.skiff || boat.type == Boat.SKIFF))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * What a part does. A facility: the game's own description, and after it the change in the boat's numbers when
	 * it has one. A core part, and a facility that comes in tiers (a hook, a cannon, a cargo hold, a net): what the
	 * tier changes, because the game describes those only by what they are made of ("a sturdy hull").
	 */
	private static String does(Part tier, List<StatDelta.Change> changes, boolean facility)
	{
		final String summary = Wording.summary(changes, tier);
		final boolean says = !Wording.NO_CHANGE.equals(summary);
		final String description = tier.description == null ? "" : tier.description.trim();
		if (description.isEmpty() || !facility || tiered(tier))
		{
			return says || description.isEmpty() ? sentence(summary) : description;
		}
		return says && !changes.isEmpty() ? description + " " + sentence(summary) : description;
	}

	private static boolean tiered(Part p)
	{
		final String family = p.family();
		return Families.CANNON.equals(family) || Families.HOOK.equals(family) || Families.NET.equals(family)
			|| Families.CARGO.equals(family) || Families.ANCHOR.equals(family);
	}

	private static String sentence(String s)
	{
		return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1) + (s.endsWith(".") ? "" : ".");
	}

	/**
	 * Who wants this tier: "Jubbly Jive needs it. Helps: salvaging." A want counts when this row is what meets it:
	 * the built tier is below the tier it starts at and this one is not (or it is a facility not yet built).
	 */
	static String why(Boat boat, Slot slot, String family, Part current, Part tier)
	{
		final List<String> needs = new ArrayList<>();
		final List<String> helps = new ArrayList<>();
		for (Want w : WANTS)
		{
			if (w.skiff && boat.type != Boat.SKIFF)
			{
				continue;
			}
			if (w.slot != null ? w.slot != slot : !w.family.equals(family))
			{
				continue;
			}
			final boolean meets = w.everyTier ? current != null : rank(current) < w.from && rank(tier) >= w.from;
			if (!meets)
			{
				continue;
			}
			final List<String> list = w.needs ? needs : helps;
			if (!list.contains(w.goal))
			{
				list.add(w.goal);
			}
		}
		helps.removeAll(needs);
		final StringBuilder out = new StringBuilder();
		if (!needs.isEmpty())
		{
			final String who = String.join(" and ", needs);
			out.append(who.substring(0, 1).toUpperCase(Locale.ROOT)).append(who.substring(1))
				.append(needs.size() == 1 ? " needs it." : " need it.");
		}
		if (!helps.isEmpty())
		{
			out.append(out.length() > 0 ? " " : "").append("Helps: ").append(String.join(", ", helps)).append('.');
		}
		return out.toString();
	}

	/** What must be had before it can be built: a trial's reward among its materials, its schematic. */
	static String needs(Part tier, List<Unlock> unlocks)
	{
		final List<String> out = new ArrayList<>();
		for (Part.Need n : tier.materials)
		{
			for (Unlock u : unlocks)
			{
				if (u.itemId == n.itemId && !out.contains(u.from))
				{
					out.add(u.from);
				}
			}
		}
		if (Schematics.needed(tier))
		{
			out.add("the schematic");
		}
		return out.isEmpty() ? "" : "Needs " + String.join(" and ", out) + ".";
	}
}
