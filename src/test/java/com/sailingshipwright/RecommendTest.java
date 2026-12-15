package com.sailingshipwright;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * What to build next on a boat (the user's pick "N2", 2026-12-05): the rows, their order, who wants a part and what
 * it needs first. The example account: a sloop (mahogany hull and sails, mithril keel and helm, iron hooks, a wind
 * catcher), a skiff (camphor hull and sails, adamant keel, mithril helm, inoculation station, adamant hook, wind
 * catcher; two spots free) and a raft. A "bare skiff" is the skiff with oak and iron parts and every spot free.
 */
public class RecommendTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();
	private final PartCatalog catalog = new PartCatalog(game);

	private PanelModel model(Levels levels)
	{
		levelsUsed = levels;
		return PanelModel.build(game, catalog, levels, FakeGameData.exampleHoldings(), new SailingShipwrightConfig()
		{
		}, null);
	}

	/** The rows of a boat, as the engine lists them (the road is built from these). */
	private List<Recommend.Row> rowsOf(PanelModel.BoatView v)
	{
		return Recommend.rows(v.boat, v.upgrades, levelsUsed, Recommend.unlocks(game), false);
	}

	/** The levels of the model last built (the rows depend on them). */
	private Levels levelsUsed = new Levels(70, 65);

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	/** The skiff with oak hull and sails, an iron keel and helm, and nothing built in its seven spots. */
	private void bareSkiff()
	{
		game.clearSlot(1);
		game.boat(1, Boat.SKIFF, 7, 2, 0, 2, 1, 1, 1, 1);
	}

	private static Recommend.Row row(List<Recommend.Row> rows, String words)
	{
		for (Recommend.Row r : rows)
		{
			if (r.toString().startsWith(words))
			{
				return r;
			}
		}
		return null;
	}

	private static List<String> words(List<Recommend.Row> rows)
	{
		final List<String> out = new ArrayList<>();
		for (Recommend.Row r : rows)
		{
			out.add(r.toString());
		}
		return out;
	}

	@Test
	public void r1WhatCanBeBuiltComesFirstThenTheNearestLevel()
	{
		final Levels levels = new Levels(70, 65);
		final List<Recommend.Row> rows = rowsOf(boat(model(levels), Boat.SLOOP));
		assertFalse(rows.isEmpty());
		boolean lockedSeen = false;
		int lastGap = -1;
		final List<String> cards = new ArrayList<>();
		for (Recommend.Row r : rows)
		{
			// One row per part; two facilities that are not built may point at the same free spot.
			assertFalse("one row per part: " + words(rows), cards.contains(r.id()) || (r.tag != null && cards.contains(r.key)));
			cards.add(r.id());
			cards.add(r.tag == null ? r.id() : r.key);
			if (r.ready)
			{
				assertFalse("nothing ready after a locked row: " + words(rows), lockedSeen);
				assertEquals("ready", r.when);
			}
			else
			{
				lockedSeen = true;
				final int gap = UpgradeFinder.gap(r.part, levels);
				assertTrue("the nearest level first: " + words(rows), gap >= lastGap);
				lastGap = gap;
				assertTrue(r.when, r.when.startsWith("lvl "));
			}
		}
		assertTrue(lockedSeen);
		assertEquals(boat(model(levels), Boat.SLOOP).road.now.size(), rows.stream().filter(r -> r.ready).count());
	}

	@Test
	public void r2APartListsItsNextTierAndATopTierPartNothing()
	{
		// Sailing 70 / Construction 65: the sloop's Mahogany hull has Camphor ready; its keel has Adamant ready.
		final List<Recommend.Row> rows = rowsOf(boat(model(new Levels(70, 65)), Boat.SLOOP));
		final Recommend.Row hull = row(rows, "HULL > camphor");
		assertNotNull(words(rows).toString(), hull);
		assertTrue(hull.ready);
		assertEquals("U:A", hull.key);
		assertEquals("A", hull.tag);

		// At 99 everything can be built: the rows are all ready, and each is the top tier of its part.
		final Levels top = new Levels(99, 99);
		for (Recommend.Row r : rowsOf(boat(model(top), Boat.SLOOP)))
		{
			assertTrue(r.toString(), r.ready);
		}
		assertNotNull(row(rowsOf(boat(model(top), Boat.SLOOP)), "HULL > rosewood"));

		// A hull that is the best for your levels lists the next one with the level it needs.
		final Recommend.Row next = row(rowsOf(boat(model(new Levels(50, 45)), Boat.SLOOP)), "HULL > camphor");
		assertNotNull(next);
		assertFalse(next.ready);
		assertEquals("lvl 67", next.when);
	}

	@Test
	public void r3AWantedFacilityThatIsNotBuiltGetsARowWhenASpotIsFree()
	{
		// The example skiff has two spots free and no crystal extractor (Sailing 73, Construction 67).
		final List<Recommend.Row> rows = rowsOf(boat(model(new Levels(70, 70)), Boat.SKIFF));
		final Recommend.Row extractor = row(rows, "Crystal extractor");
		assertNotNull(words(rows).toString(), extractor);
		assertFalse(extractor.ready);
		assertEquals("lvl 73", extractor.when);
		assertNull("not a built part: no tag", extractor.tag);
		assertTrue(extractor.key, extractor.key.startsWith("S:"));
		assertEquals("", extractor.tier);

		assertTrue(row(rowsOf(boat(model(new Levels(80, 80)), Boat.SKIFF)), "Crystal extractor").ready);
	}

	@Test
	public void r4WhatIsBuiltOrNotWantedIsNotListedAsMissed()
	{
		final List<Recommend.Row> rows = rowsOf(boat(model(new Levels(80, 80)), Boat.SKIFF));
		for (Recommend.Row r : rows)
		{
			if (r.tag == null)
			{
				final String family = r.part.family();
				assertFalse("built already: " + r, family.equals(Families.INOCULATION) || family.equals("wind catcher")
					|| family.equals(Families.HOOK));
				assertFalse("no goal wants it: " + r, family.equals(Families.ANCHOR) || family.equals("range")
					|| family.equals(Families.KEG) || family.equals("teleport focus") || family.equals(Families.CANNON));
			}
		}
		// The raft's one spot is taken: nothing can be missed on it.
		for (Recommend.Row r : rowsOf(boat(model(new Levels(80, 80)), Boat.RAFT)))
		{
			assertNotNull(r.toString(), r.tag);
		}
	}

	@Test
	public void r5AMithrilHelmIsWhatTheJubblyJiveNeedsOnASkiffOnly()
	{
		bareSkiff();
		final Levels levels = new Levels(60, 60);
		final Recommend.Row helm = row(rowsOf(boat(model(levels), Boat.SKIFF)), "HELM > mithril");
		assertNotNull(words(rowsOf(boat(model(levels), Boat.SKIFF))).toString(), helm);
		assertEquals("Jubbly Jive needs it.", helm.why);

		// The sloop's mithril helm goes to adamant at 72: no trial is sailed in a sloop.
		final Recommend.Row sloopHelm = row(rowsOf(boat(model(new Levels(80, 80)), Boat.SLOOP)), "HELM > ");
		assertNotNull(sloopHelm);
		assertFalse(sloopHelm.why, sloopHelm.why.contains("Jubbly") || sloopHelm.why.contains("Tempor")
			|| sloopHelm.why.contains("Gwenith"));
		assertTrue(sloopHelm.why, sloopHelm.why.contains("salvaging"));
	}

	@Test
	public void r6AWantCountsOnlyForTheRowThatMeetsIt()
	{
		bareSkiff();
		// Sailing 40: the iron helm's best tier is steel - past iron (the Tempor Tantrum's), short of mithril.
		final Recommend.Row steel = row(rowsOf(boat(model(new Levels(40, 40)), Boat.SKIFF)), "HELM > steel");
		assertNotNull(steel);
		assertEquals("", steel.why);
		// Sailing 80: adamant is past mithril (the Jubbly Jive needs it) and is what salvaging's wrecks ask for.
		final Recommend.Row adamant = row(rowsOf(boat(model(new Levels(80, 80)), Boat.SKIFF)), "HELM > adamant");
		assertNotNull(adamant);
		assertEquals("Jubbly Jive needs it. Helps: salvaging.", adamant.why);
		// The oak mast meets the Tempor Tantrum already; camphor sails help the Gwenith Glide.
		final Recommend.Row sails = row(rowsOf(boat(model(new Levels(80, 80)), Boat.SKIFF)), "MAST & SAILS > ");
		assertNotNull(sails);
		assertEquals("Helps: Gwenith Glide.", sails.why);
	}

	@Test
	public void r7TheWindCatcherIsNamedWhereverItHelps()
	{
		bareSkiff();
		final List<Recommend.Row> rows = rowsOf(boat(model(new Levels(60, 60)), Boat.SKIFF));
		final Recommend.Row catcher = row(rows, "Wind catcher");
		assertNotNull(words(rows).toString(), catcher);
		assertTrue(catcher.ready);
		assertEquals("Gwenith Glide needs it. Helps: Jubbly Jive, salvaging.", catcher.why);
		final Recommend.Row station = row(rows, "Inoculation station");
		assertNotNull(station);
		assertEquals("Jubbly Jive needs it.", station.why);
		final Recommend.Row hook = row(rows, "Adamant salvaging hook");
		assertNotNull(words(rows).toString(), hook);
		assertEquals("Salvaging needs it.", hook.why);
	}

	@Test
	public void r8WhatMustBeHadFirstIsReadFromTheGame()
	{
		final List<Recommend.Row> rows = rowsOf(boat(model(new Levels(80, 80)), Boat.SKIFF));
		assertEquals("Needs a Gwenith Glide reward (Shark rank).", row(rows, "Crystal extractor").needs);
		// The sloop's brazier needs its schematic; a plain part needs nothing first.
		final List<Recommend.Row> sloop = rowsOf(boat(model(new Levels(80, 80)), Boat.SLOOP));
		final Recommend.Row brazier = row(sloop, "BRAZIER");
		assertNotNull(words(sloop).toString(), brazier);
		assertEquals("Needs the schematic.", brazier.needs);
		assertEquals("", row(sloop, "HULL > ").needs);
	}

	@Test
	public void r9EveryPartHasTheGamesOwnPicture()
	{
		final PanelModel m = model(new Levels(80, 80));
		for (PanelModel.BoatView v : m.boats)
		{
			for (Recommend.Row r : rowsOf(v))
			{
				assertTrue("a picture for " + r + " on a " + v.boat.typeName, r.picture > 0);
				assertNotNull("fetched for the panel: " + r, m.picture(r.picture));
			}
		}
		final Recommend.Row hull = row(rowsOf(boat(m, Boat.SKIFF)), "HULL > ");
		final Recommend.Row sloopHull = row(rowsOf(boat(m, Boat.SLOOP)), "HULL > ");
		assertNotNull(hull);
		assertNotNull(sloopHull);
		// The game draws a picture only for the plain item of a tier, not for its skiff and sloop items.
		assertEquals(net.runelite.api.gameval.ItemID.SAILING_SKILLGUIDE_IRONWOOD_HULL, hull.picture);
		assertEquals(net.runelite.api.gameval.ItemID.SAILING_SKILLGUIDE_CAMPHOR_HULL, sloopHull.picture);
		assertEquals(net.runelite.api.gameval.ItemID.SAILING_SKILLGUIDE_CRYSTAL_EXTRACTOR,
			row(rowsOf(boat(m, Boat.SKIFF)), "Crystal extractor").picture);
		assertEquals(-1, PartPictures.item(null));
	}

	@Test
	public void r10TheCountIsWhatCanBeBuiltNow()
	{
		final List<Recommend.Row> rows = rowsOf(boat(model(new Levels(70, 65)), Boat.SLOOP));
		int ready = 0;
		for (Recommend.Row r : rows)
		{
			ready += r.ready ? 1 : 0;
		}
		assertEquals(ready, boat(model(new Levels(70, 65)), Boat.SLOOP).road.now.size());
		assertTrue(ready > 0);
	}

	@Test
	public void r11AFacilityIsDescribedInTheGamesWordsAndAPartByItsNumbers()
	{
		final List<Recommend.Row> rows = rowsOf(boat(model(new Levels(70, 65)), Boat.SLOOP));
		final Recommend.Row hull = row(rows, "HULL > camphor");
		assertTrue("the hull's numbers, not \"Camphor hull.\": " + hull.does, hull.does.contains("+") || hull.does.contains("→"));
		final Recommend.Row extractor = row(rowsOf(boat(model(new Levels(70, 70)), Boat.SKIFF)), "Crystal extractor");
		assertTrue(extractor.does, extractor.does.startsWith("Crystal extractor."));
	}
}
