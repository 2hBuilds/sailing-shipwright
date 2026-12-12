package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.VarbitID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Everything the panel shows, built on the client thread and handed to the panel on the EDT. Immutable: the panel
 * never touches the client.
 */
final class PanelModel
{
	private static final Logger log = LoggerFactory.getLogger(PanelModel.class);

	/** One boat as the panel shows it. */
	static final class BoatView
	{
		final Boat boat;
		final Stats totals;
		final List<Upgrade> upgrades;
		/** What fits each free hotspot, one row an option, by hotspot index. */
		final Map<Integer, List<Recommend.Row>> spotRows;
		/** The boat's whole road: what is built, what can be built now, what every later level brings. */
		final Recommend.Road road;

		/** The same road with everything that fits the boat in it (the list's "All"); the suggested road when not told. */
		final Recommend.Road allRoad;

		BoatView(Boat boat, Stats totals, List<Upgrade> upgrades, Map<Integer, List<Recommend.Row>> spotRows,
			Recommend.Road road)
		{
			this(boat, totals, upgrades, spotRows, road, road);
		}

		BoatView(Boat boat, Stats totals, List<Upgrade> upgrades, Map<Integer, List<Recommend.Row>> spotRows,
			Recommend.Road road, Recommend.Road allRoad)
		{
			this.allRoad = allRoad;
			this.road = road;
			this.boat = boat;
			this.totals = totals;
			this.upgrades = Collections.unmodifiableList(upgrades);
			this.spotRows = Collections.unmodifiableMap(spotRows);
		}

		/** The road the list shows: everything that fits the boat when {@code all}, else the suggestions. */
		Recommend.Road roadFor(boolean all)
		{
			return all ? allRoad : road;
		}

		/** How many things can be built now: the road's "n ready", which the tabs count too. */
		int readyCount()
		{
			return road.now.size();
		}

		/** The row that fits a free spot, by its id, or null. */
		Recommend.Row spotRow(int hotspot, String id)
		{
			if (id == null)
			{
				return null;
			}
			for (Recommend.Row r : spotRows.getOrDefault(hotspot, Collections.emptyList()))
			{
				if (r.id().equals(id))
				{
					return r;
				}
			}
			return null;
		}
	}

	/** Null model: not logged in. */
	static final PanelModel LOGGED_OUT = new PanelModel(false, new Levels(1, 1), 0, Collections.emptyList(), 0,
		new Materials(Holdings.EMPTY, id -> ""), true, true);

	final boolean loggedIn;
	final Levels levels;
	final int owned;
	final List<BoatView> boats;
	/** The boat to select first: the one you are on, else the last boarded, else the first. */
	final int defaultIndex;
	final Materials materials;
	final boolean showLocked;
	final boolean wikiOnRightClick;
	/** Each material's picture, fetched on the client thread. */
	private final Map<Integer, java.awt.Image> pictures;
	/** What the box button is lit for; null when it is not lit. */
	final GatherTarget gather;

	/** The upgrade or free-spot option the inventory check is on. */
	static final class GatherTarget
	{
		final String key;
		final Part part;
		/** How many of the part the upgrade builds (both hooks: 2). */
		final int times;

		GatherTarget(String key, Part part, int times)
		{
			this.key = key;
			this.part = part;
			this.times = times;
		}
	}

	/** The key of an upgrade's box button: the boat's slot and the upgrade's tag. */
	static String key(Boat boat, Upgrade u)
	{
		return key(boat, u.tag, u.target);
	}

	/** The key of an upgrade card's box button for one tier of its part (null: no tier). */
	static String key(Boat boat, String tag, Part tier)
	{
		return boat.slot + "|U:" + tag + ":" + (tier == null ? 0 : tier.row);
	}

	/** The key of a free-spot option's box button: the boat's slot, the hotspot and the option's row. */
	static String key(Boat boat, int hotspotIndex, Part option)
	{
		return boat.slot + "|O:" + hotspotIndex + ":" + option.row;
	}

	private static GatherTarget target(List<BoatView> views, String key)
	{
		if (key == null)
		{
			return null;
		}
		for (BoatView v : views)
		{
			for (Upgrade u : v.upgrades)
			{
				if (u.target != null && key.equals(key(v.boat, u)))
				{
					return new GatherTarget(key, u.target, u.count());
				}
				// A tier picked on the ladder, further up than the proposed one: its materials can be gathered ahead.
				for (int i = (u.current == null ? -1 : u.tiers.indexOf(u.current)) + 1; i < u.tiers.size(); i++)
				{
					final Part tier = u.tiers.get(i);
					if (!tier.materials.isEmpty() && key.equals(key(v.boat, u.tag, tier)))
					{
						return new GatherTarget(key, tier, u.count());
					}
				}
			}
			// What fits a free spot, and a facility that is not built yet, further off than the spots show.
			final List<Recommend.Row> rows = new ArrayList<>(v.road.openable());
			rows.addAll(v.allRoad.openable());
			v.spotRows.values().forEach(rows::addAll);
			for (Recommend.Row r : rows)
			{
				if (key.equals(r.gatherKey))
				{
					return new GatherTarget(key, r.part, r.times);
				}
			}
		}
		return null;
	}

	PanelModel(boolean loggedIn, Levels levels, int owned, List<BoatView> boats, int defaultIndex, Materials materials,
		boolean showLocked, boolean wikiOnRightClick)
	{
		this(loggedIn, levels, owned, boats, defaultIndex, materials, showLocked, wikiOnRightClick,
			Collections.emptyMap(), null);
	}

	PanelModel(boolean loggedIn, Levels levels, int owned, List<BoatView> boats, int defaultIndex, Materials materials,
		boolean showLocked, boolean wikiOnRightClick, Map<Integer, java.awt.Image> pictures,
		String gatherKey)
	{
		this.pictures = pictures;
		this.gather = target(boats, gatherKey);
		this.loggedIn = loggedIn;
		this.levels = levels;
		this.owned = owned;
		this.boats = Collections.unmodifiableList(boats);
		this.defaultIndex = defaultIndex;
		this.materials = materials;
		this.showLocked = showLocked;
		this.wikiOnRightClick = wikiOnRightClick;
	}

	/** A material's picture, or a part's own (the item the game's skill guide shows for it); null when not there. */
	java.awt.Image picture(int itemId)
	{
		return pictures.get(itemId);
	}

	/**
	 * Builds the model, the box button lit for {@code gatherKey} (null: not lit). Client thread when {@code game} is
	 * live.
	 */
	static PanelModel build(GameData game, PartCatalog catalog, Levels levels, Holdings holdings,
		SailingShipwrightConfig config, String gatherKey)
	{
		final FleetReader.Fleet fleet = FleetReader.read(game, catalog);
		final List<BoatView> views = new ArrayList<>();
		final Map<Integer, String> names = new HashMap<>();
		final Map<Integer, java.awt.Image> pictures = new HashMap<>();
		final Map<Integer, Boolean> stackable = new HashMap<>();
		final List<Recommend.Unlock> unlocks = Recommend.unlocks(game);
		int defaultIndex = -1;
		final int lastBoarded = game.varbit(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED);
		int lastIndex = 0;
		for (Boat boat : fleet.visible(config.hideQuestBoats()))
		{
			List<Upgrade> upgrades = UpgradeFinder.forBoat(boat, levels);
			if (!config.showLocked())
			{
				final List<Upgrade> kept = new ArrayList<>();
				for (Upgrade u : upgrades)
				{
					// With the setting off a close tier reads as plain MAX (the part stays; its "2 to go" goes).
					kept.add(u.state != Upgrade.State.LOCKED ? u : new Upgrade(u.tag, u.title, u.slot, u.hotspots, u.current,
						null, u.target, Upgrade.State.MAX, java.util.Collections.emptyList(), u.tiers));
				}
				upgrades = kept;
			}
			final Map<Integer, List<Recommend.Row>> spots = new LinkedHashMap<>();
			for (Boat.Hotspot h : boat.hotspots)
			{
				if (h.free())
				{
					spots.put(h.index, Recommend.spotRows(boat, h.index, HotspotAdvisor.options(boat, h, levels, config.showLocked()),
						levels, unlocks));
				}
			}
			for (Upgrade u : upgrades)
			{
				for (Part p : new Part[]{u.current, u.target, u.next})
				{
					nameAll(game, names, pictures, stackable, p);
				}
				// Every tier of the ladder: a tier opened on it shows its materials, and the lists show its picture.
				for (Part p : u.tiers)
				{
					nameAll(game, names, pictures, stackable, p);
					picture(game, pictures, PartPictures.item(p));
				}
			}
			Stats totals = boat.totals();
			if (boat.aboard)
			{
				totals = live(game, totals);
				defaultIndex = views.size();
			}
			if (boat.slot == lastBoarded)
			{
				lastIndex = views.size();
			}
			final Recommend.Road road = Recommend.road(boat, upgrades, levels, unlocks, config.showLocked());
			final Recommend.Road allRoad = Recommend.road(boat, upgrades, levels, unlocks, config.showLocked(), true);
			final List<Recommend.Row> shown = new ArrayList<>(road.built);
			shown.addAll(road.openable());
			shown.addAll(allRoad.openable());
			spots.values().forEach(shown::addAll);
			for (Recommend.Row r : shown)
			{
				// A facility that is not built yet, or what fits a free spot: its materials and its picture too.
				nameAll(game, names, pictures, stackable, r.part);
				picture(game, pictures, r.picture);
			}
			views.add(new BoatView(boat, totals, upgrades, spots, road, allRoad));
		}
		final Holdings h = new Holdings(holdings, config.countInventory());
		return new PanelModel(true, levels, fleet.owned(), views, defaultIndex >= 0 ? defaultIndex : lastIndex,
			new Materials(h, id -> names.getOrDefault(id, "Item " + id), id -> stackable.getOrDefault(id, false)),
			config.showLocked(), config.wikiOnRightClick(), pictures, gatherKey);
	}

	private static void picture(GameData game, Map<Integer, java.awt.Image> pictures, int itemId)
	{
		if (itemId >= 0 && !pictures.containsKey(itemId))
		{
			final java.awt.Image image = game.itemImage(itemId);
			if (image != null)
			{
				pictures.put(itemId, image);
			}
		}
	}

	private static void nameAll(GameData game, Map<Integer, String> names, Map<Integer, java.awt.Image> pictures,
		Map<Integer, Boolean> stackable, Part p)
	{
		if (p == null)
		{
			return;
		}
		for (Part.Need n : p.materials)
		{
			names.computeIfAbsent(n.itemId, game::itemName);
			stackable.computeIfAbsent(n.itemId, game::stackable);
			if (!pictures.containsKey(n.itemId))
			{
				final java.awt.Image image = game.itemImage(n.itemId);
				if (image != null)
				{
					pictures.put(n.itemId, image);
				}
			}
		}
	}

	/**
	 * The boat you are on: the game's own side-panel numbers win over the parts' sum (runelite-api.md 1c); a
	 * difference is logged for live check L3.
	 */
	private static Stats live(GameData game, Stats sum)
	{
		final Object[][] pairs = {
			{Stats.Kind.HP, VarbitID.SAILING_SIDEPANEL_BOAT_HP_MAX},
			{Stats.Kind.BASE_SPEED, VarbitID.SAILING_SIDEPANEL_BOAT_BASESPEED},
			{Stats.Kind.SPEED_CAP, VarbitID.SAILING_SIDEPANEL_BOAT_SPEEDCAP},
			{Stats.Kind.ACCELERATION, VarbitID.SAILING_SIDEPANEL_BOAT_ACCELERATION},
			{Stats.Kind.BOOST, VarbitID.SAILING_SIDEPANEL_BOAT_SPEEDBOOST_DURATION},
			{Stats.Kind.STORM, VarbitID.SAILING_SIDEPANEL_BOAT_STORMRESISTANCE},
			{Stats.Kind.RAPIDS, VarbitID.SAILING_SIDEPANEL_BOAT_RAPIDRESISTANCE},
		};
		Stats out = sum;
		for (Object[] p : pairs)
		{
			final Stats.Kind kind = (Stats.Kind) p[0];
			final int value = game.varbit((Integer) p[1]);
			if (value > 0 && value != sum.get(kind))
			{
				log.debug("live {} {} differs from the parts' sum {}", kind, value, sum.get(kind));
				out = out.with(kind, value);
			}
		}
		return out;
	}
}
