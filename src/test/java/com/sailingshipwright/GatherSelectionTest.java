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
 * The inventory check is only ever for the part in front of the player (the user's rule, 2026-12-04): selecting
 * another part, spot or boat puts the lit box button out. The panel's view is driven as the mouse drives it; what it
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

	@Test
	public void s1TheLitKeyBelongsToItsOwnCardOnly()
	{
		final String key = PanelModel.key(sloop.boat, first);
		assertTrue(PanelModel.onCard(key, sloop.boat, "U:" + first.tag));
		assertFalse(PanelModel.onCard(key, sloop.boat, "U:" + second.tag));
		assertFalse("an upgrade is not a spot", PanelModel.onCard(key, sloop.boat, "S:9"));
		assertFalse("nor the same card on another boat", PanelModel.onCard(key, plain.boats.get(1).boat, "U:" + first.tag));
		assertFalse(PanelModel.onCard(key, sloop.boat, ""));

		final int spot = sloop.boat.hotspots.get(9).index;
		final String option = PanelModel.key(sloop.boat, spot, sloop.freeOptions.get(spot).get(0).part);
		assertTrue("any option of the selected spot", PanelModel.onCard(option, sloop.boat, "S:" + spot));
		assertFalse("spot 1 is not spot 10", PanelModel.onCard(PanelModel.key(sloop.boat, 10, sloop.freeOptions.get(spot).get(0).part),
			sloop.boat, "S:1"));
	}

	@Test
	public void s2TheCheckStaysWhileItsCardIsTheOneShown()
	{
		view.select("U:" + first.tag);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		assertTrue("lit on the shown card: nothing asked", asked.isEmpty());
		view.select("U:" + first.tag);
		assertTrue("the same card again: still lit", asked.isEmpty());
	}

	@Test
	public void s3SelectingAnotherPartPutsTheCheckOut()
	{
		view.select("U:" + first.tag);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		view.select("U:" + second.tag);
		assertEquals(1, asked.size());
		assertNull("put out whatever is lit", asked.get(0));
	}

	@Test
	public void s4SelectingASpotOrAnotherBoatPutsTheCheckOut()
	{
		view.select("U:" + first.tag);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		view.select("S:" + sloop.boat.hotspots.get(9).index);
		assertEquals(1, asked.size());
		assertNull(asked.get(0));

		asked.clear();
		view.select("U:" + first.tag);
		assertTrue("back on its card", asked.isEmpty());
		view.selectBoat(1);
		assertEquals(1, asked.size());
		assertNull(asked.get(0));
	}

	@Test
	public void s5ACheckLitOnASpotsOptionStaysWithThatSpot()
	{
		final int spot = sloop.boat.hotspots.get(9).index;
		final String key = PanelModel.key(sloop.boat, spot, sloop.freeOptions.get(spot).get(0).part);
		view.select("S:" + spot);
		view.setModel(model(key));
		assertTrue(asked.isEmpty());
		view.select("U:" + first.tag);
		assertEquals(1, asked.size());
		assertNull(asked.get(0));
	}

	@Test
	public void s6ACheckThatArrivesForACardNoLongerShownIsPutOut()
	{
		// The click's answer comes back from the game a moment later; by then another part was selected.
		view.select("U:" + second.tag);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		assertEquals(1, asked.size());
		assertNull(asked.get(0));
	}

	@Test
	public void s7WithNothingLitSelectingAsksNothing()
	{
		view.select("U:" + second.tag);
		view.select("S:" + sloop.boat.hotspots.get(9).index);
		view.selectBoat(1);
		view.setModel(model(null));
		assertTrue(asked.isEmpty());
	}

	private Ink.Region row(String material)
	{
		view.getPreferredSize();
		for (Ink.Region r : view.regions())
		{
			if (!r.wiki.isEmpty() && r.wiki.get(0).equalsIgnoreCase(material) && r.click != null)
			{
				return r;
			}
		}
		return null;
	}

	private Ink.Region pictureCard()
	{
		view.getPreferredSize();
		for (Ink.Region r : view.regions())
		{
			if (r.card != null)
			{
				return r;
			}
		}
		return null;
	}

	@Test
	public void s8AMaterialRowStillOpensWhileTheCheckIsOn()
	{
		// Seen in game, 2026-12-04: with the check on, a row could not be opened to reach the item's hover card.
		view.setSize(225, 2400);
		view.select("U:" + first.tag);
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		final String material = plain.materials.lines(first.target.materials, first.count()).get(1).name;
		assertNull("closed to begin with", pictureCard());

		final Ink.Region closed = row(material);
		assertNotNull("the row takes a click", closed);
		closed.click.run();
		final Ink.Region picture = pictureCard();
		assertNotNull("opened: the item's picture carries its hover card", picture);
		assertEquals(material, picture.card.title);
		assertTrue("the check is still on", asked.isEmpty());

		row(material).click.run();
		assertNull("a second click closes it", pictureCard());
	}

	@Test
	public void s9ARowOpenedInThePlainTableStaysOpenWhenTheCheckGoesOn()
	{
		view.setSize(225, 2400);
		view.select("U:" + first.tag);
		final String material = plain.materials.lines(first.target.materials, first.count()).get(1).name;
		row(material).click.run();
		assertNotNull(pictureCard());
		view.setModel(model(PanelModel.key(sloop.boat, first)));
		assertNotNull("the same row, still open, in the check's table", pictureCard());
		assertEquals(material, pictureCard().card.title);
	}
}
