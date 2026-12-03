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
		final List<HotspotAdvisor.Group> freeGroups;
		/** The options of each free hotspot, by hotspot index. */
		final Map<Integer, List<HotspotAdvisor.Option>> freeOptions;

		BoatView(Boat boat, Stats totals, List<Upgrade> upgrades, List<HotspotAdvisor.Group> freeGroups,
			Map<Integer, List<HotspotAdvisor.Option>> freeOptions)
		{
			this.boat = boat;
			this.totals = totals;
			this.upgrades = Collections.unmodifiableList(upgrades);
			this.freeGroups = Collections.unmodifiableList(freeGroups);
			this.freeOptions = Collections.unmodifiableMap(freeOptions);
		}

		int readyCount()
		{
			return (int) upgrades.stream().filter(u -> u.state == Upgrade.State.READY).count();
		}
	}

	/** Null model: not logged in. */
	static final PanelModel LOGGED_OUT = new PanelModel(false, new Levels(1, 1), 0, Collections.emptyList(), 0,
		new Materials(Holdings.EMPTY, id -> ""), true, false, true);

	final boolean loggedIn;
	final Levels levels;
	final int owned;
	final List<BoatView> boats;
	/** The boat to select first: the one you are on, else the last boarded, else the first. */
	final int defaultIndex;
	final Materials materials;
	final boolean showLocked;
	final boolean materialsInRows;
	final boolean wikiOnRightClick;
	/** Each material's picture, fetched on the client thread. */
	private final Map<Integer, java.awt.Image> pictures;

	PanelModel(boolean loggedIn, Levels levels, int owned, List<BoatView> boats, int defaultIndex, Materials materials,
		boolean showLocked, boolean materialsInRows, boolean wikiOnRightClick)
	{
		this(loggedIn, levels, owned, boats, defaultIndex, materials, showLocked, materialsInRows, wikiOnRightClick,
			Collections.emptyMap());
	}

	PanelModel(boolean loggedIn, Levels levels, int owned, List<BoatView> boats, int defaultIndex, Materials materials,
		boolean showLocked, boolean materialsInRows, boolean wikiOnRightClick, Map<Integer, java.awt.Image> pictures)
	{
		this.pictures = pictures;
		this.loggedIn = loggedIn;
		this.levels = levels;
		this.owned = owned;
		this.boats = Collections.unmodifiableList(boats);
		this.defaultIndex = defaultIndex;
		this.materials = materials;
		this.showLocked = showLocked;
		this.materialsInRows = materialsInRows;
		this.wikiOnRightClick = wikiOnRightClick;
	}

	/** A material's picture, or null. */
	java.awt.Image picture(int itemId)
	{
		return pictures.get(itemId);
	}

	/** Builds the model. Client thread when {@code game} is live. */
	static PanelModel build(GameData game, PartCatalog catalog, Levels levels, Holdings holdings,
		SailingShipwrightConfig config)
	{
		final FleetReader.Fleet fleet = FleetReader.read(game, catalog);
		final List<BoatView> views = new ArrayList<>();
		final Map<Integer, String> names = new HashMap<>();
		final Map<Integer, java.awt.Image> pictures = new HashMap<>();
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
					if (u.state != Upgrade.State.LOCKED)
					{
						kept.add(u);
					}
				}
				upgrades = kept;
			}
			final Map<Integer, List<HotspotAdvisor.Option>> free = new LinkedHashMap<>();
			for (Boat.Hotspot h : boat.hotspots)
			{
				if (h.free())
				{
					free.put(h.index, HotspotAdvisor.options(boat, h, levels, config.showLocked()));
				}
			}
			for (Upgrade u : upgrades)
			{
				for (Part p : new Part[]{u.current, u.target, u.next})
				{
					nameAll(game, names, pictures, p);
				}
			}
			for (List<HotspotAdvisor.Option> list : free.values())
			{
				for (HotspotAdvisor.Option o : list)
				{
					nameAll(game, names, pictures, o.part);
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
			views.add(new BoatView(boat, totals, upgrades, HotspotAdvisor.groups(boat, levels, config.showLocked()), free));
		}
		final Holdings h = new Holdings(holdings, config.countInventory());
		return new PanelModel(true, levels, fleet.owned(), views, defaultIndex >= 0 ? defaultIndex : lastIndex,
			new Materials(h, id -> names.getOrDefault(id, "Item " + id)), config.showLocked(), config.materialsInRows(),
			config.wikiOnRightClick(), pictures);
	}

	private static void nameAll(GameData game, Map<Integer, String> names, Map<Integer, java.awt.Image> pictures, Part p)
	{
		if (p == null)
		{
			return;
		}
		for (Part.Need n : p.materials)
		{
			names.computeIfAbsent(n.itemId, game::itemName);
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
