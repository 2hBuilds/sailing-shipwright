package com.sailingshipwright;

import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The inventory check is only ever for the part in front of the player (the user's rule, 2026-12-04): closing the
 * open row, opening another row or another boat puts the lit check out. The panel's view is driven as the mouse drives it; what it
 * asks of the plugin is recorded.
 */
public class GatherSelectionTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();
	private final PartCatalog catalog = new PartCatalog(game);
	/** What the view asked of the plugin: a key to light or put out, or null for "put out whatever is lit". */
	private final List<String> asked = new ArrayList<>();
	private ShipwrightView view;
	private PanelModel plain;
	private PanelModel.BoatView sloop;
	private Upgrade first;
	private Upgrade second;

	private PanelModel model(String litKey)
	{
		return PanelModel.build(game, catalog, new Levels(70, 65), FakeGameData.exampleHoldings(), new SailingShipwrightConfig()
		{
		}, litKey);
	}

	@Before
	public void setUp()
	{
		view = new ShipwrightView(url ->
		{
		}, asked::add);
		plain = model(null);
		sloop = plain.boats.get(0);
		for (Upgrade u : sloop.upgrades)
		{
			if (u.target != null && !u.target.materials.isEmpty())
			{
				if (first == null)
				{
					first = u;
				}
				else if (second == null)
				{
					second = u;
				}
			}
		}
		assertNotNull(first);
		assertNotNull("the sloop has two upgrades with materials", second);
		view.setModel(plain);
	}

	private Recommend.Row rowOf(Upgrade u)
	{
		for (Recommend.Row r : sloop.road.openable())
		{
			if (u.tag.equals(r.tag))
			{
				return r;
			}
		}
		throw new AssertionError("no row for " + u.tag);
	}

	private void open(Upgrade u)
	{
		view.select("U:" + u.tag);
	}

	@Test
	public void s1TheLitKeyBelongsToItsOwnRow()
	{
		assertEquals("the row's key is the upgrade's key", PanelModel.key(sloop.boat, first), rowOf(first).gatherKey);
		assertFalse(rowOf(first).gatherKey.equals(rowOf(second).gatherKey));
		final String level = sloop.road.levels.get(0).gatherKey;
		assertNotNull("a row at a level has a key too", level);
		assertNotNull("and the model finds its part", model(level).gather);
	}

	@Test
	public void s2TheCheckStaysWhileItsRowIsTheOneOpen()
	{
		open(first);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		assertTrue("lit on the open row: nothing asked", asked.isEmpty());
		open(first);
		assertTrue("the same row again: still lit", asked.isEmpty());
	}

	@Test
	public void s3OpeningAnotherRowPutsTheCheckOut()
	{
		open(first);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		open(second);
		assertEquals(1, asked.size());
		assertNull("put out whatever is lit", asked.get(0));
	}

	@Test
	public void s4ClosingTheRowOrOpeningAnotherBoatPutsTheCheckOut()
	{
		open(first);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		clickRow(rowOf(first));
		assertEquals("a click on the open row closes it", 1, asked.size());
		assertNull(asked.get(0));

		asked.clear();
		open(first);
		assertTrue("back on its row", asked.isEmpty());
		view.selectBoat(1);
		assertEquals(1, asked.size());
		assertNull(asked.get(0));
	}

	@Test
	public void s6ACheckThatArrivesForARowNotOpenIsPutOut()
	{
		// The click's answer comes back from the game a moment later; by then another row was opened.
		open(second);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		assertEquals(1, asked.size());
		assertNull(asked.get(0));
	}

	@Test
	public void s7WithNothingLitOpeningAsksNothing()
	{
		open(second);
		open(first);
		view.selectBoat(1);
		view.setModel(model(null));
		assertTrue(asked.isEmpty());
	}

	@Test
	public void s5ARowThatIsGoneIsNoLongerOpen()
	{
		// The part was built: its row is not on the road any more.
		open(first);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		assertTrue(asked.isEmpty());
		assertNotNull(view.openRowId());
		final Upgrade built = new Upgrade(first.tag, first.title, first.slot, first.hotspots, first.target, null, null,
			Upgrade.State.TOP, java.util.Collections.<StatDelta.Change>emptyList(), first.tiers);
		final PanelModel.BoatView after = new PanelModel.BoatView(sloop.boat, sloop.totals, java.util.Collections.singletonList(built),
			sloop.spotRows,
			Recommend.road(sloop.boat, java.util.Collections.singletonList(built), new Levels(70, 65), java.util.Collections.emptyList(), true));
		view.setModel(new PanelModel(true, plain.levels, plain.owned, java.util.Collections.singletonList(after), 0, plain.materials,
			true, true, java.util.Collections.emptyMap(), PanelModel.key(sloop.boat, first)));
		assertNull("its row is no longer open", view.openRowId());
		// The game side drops a check whose part is built (GameFlowTest); the panel has nothing lit to put out.
		assertTrue(asked.isEmpty());
	}

	/** The click a row takes: found by its first line's region (its name's wiki page). */
	private void clickRow(Recommend.Row row)
	{
		view.setSize(225, 2400);
		view.getPreferredSize();
		for (Ink.Region r : view.regions())
		{
			if (r.click != null && !r.wiki.isEmpty() && r.wiki.get(0).equals(row.part.name) && r.bounds.height >= 18)
			{
				r.click.run();
				return;
			}
		}
		throw new AssertionError("no region for " + row.name);
	}

	private Ink.Region cell(String material)
	{
		view.getPreferredSize();
		for (Ink.Region r : view.regions())
		{
			if (r.card != null && r.card.title.equalsIgnoreCase(material))
			{
				return r;
			}
		}
		return null;
	}

	@Test
	public void s8TheMaterialCellsAreThereWhileTheRowIsOpenAndGiveWayToTheCarryViewWhenTheCheckIsOn()
	{
		view.setSize(225, 2400);
		open(first);
		final String material = plain.materials.lines(first.target.materials, first.count()).get(1).name;
		assertNotNull("a cell carries the material's hover card", cell(material));

		view.setModel(model(PanelModel.key(sloop.boat, first)));
		assertNull("lit: the cells give way to the carry view", cell(material));
		assertTrue("the check is still on", asked.isEmpty());

		view.setModel(model(null));
		assertNotNull("not lit: the cells are back", cell(material));
	}
}
