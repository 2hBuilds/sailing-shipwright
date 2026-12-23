package com.sailingshipwright;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Picking a tier that can be built but is not the best one: a click on its dot in the opened row shows that tier in the
 * row's place, with its own materials and inventory check. The example raft has an oak hull; teak and mahogany can be
 * built and camphor is the best.
 */
public class TierPickTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();
	private final PartCatalog catalog = new PartCatalog(game);
	private final List<String> asked = new ArrayList<>();
	private ShipwrightView view;
	private PanelModel.BoatView raft;
	private Upgrade hull;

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
		view.setSize(225, 2400);
		final PanelModel m = model(null);
		view.setModel(m);
		raft = m.boats.stream().filter(v -> v.boat.type == Boat.RAFT).findFirst().orElseThrow(AssertionError::new);
		view.selectBoat(m.boats.indexOf(raft));
		hull = raft.upgrades.stream().filter(u -> u.slot == Slot.HULL).findFirst().orElseThrow(AssertionError::new);
		view.select("U:" + hull.tag);
	}

	private Part tier(String name)
	{
		return hull.tiers.stream().filter(p -> p.tier().equals(name)).findFirst().orElseThrow(AssertionError::new);
	}

	/** The dot of a tier in the opened row: the region with the tier's own card. */
	private Ink.Region dot(String name)
	{
		view.getPreferredSize();
		final String title = tier(name).name;
		return view.regions().stream()
			.filter(r -> r.tip != null && title.equals(r.tip.title) || r.card != null && title.equals(r.card.title))
			.findFirst().orElseThrow(() -> new AssertionError("no dot for " + name));
	}

	private void pick(String name)
	{
		final Ink.Region dot = dot(name);
		assertNotNull(name + " can be clicked", dot.click);
		dot.click.run();
	}

	private String idOf(String name)
	{
		return "U:" + hull.tag + ":" + tier(name).row;
	}

	private String keyOf(String name)
	{
		return PanelModel.key(raft.boat, hull.tag, tier(name));
	}

	@Test
	public void aClickOnASkippedTierShowsItInTheRowsPlaceAndTheBestOneCanBePickedAgain()
	{
		for (boolean all : new boolean[]{false, true})
		{
			view.setListAll(all);
			view.select("U:" + hull.tag);
			assertEquals(idOf("camphor"), view.openRowId());
			pick("teak");
			assertEquals(idOf("teak"), view.openRowId());
			view.getPreferredSize();
			assertTrue("the picked tier has the row", view.listLayout().tops.containsKey(idOf("teak")));
			assertFalse("in place of the best one", view.listLayout().tops.containsKey(idOf("camphor")));
			assertNull("the open tier's own dot does nothing", dot("teak").click);
			pick("mahogany");
			assertEquals(idOf("mahogany"), view.openRowId());
			pick("camphor");
			assertEquals(idOf("camphor"), view.openRowId());
		}
	}

	@Test
	public void theInventoryCheckIsForThePickedTierAndGoesOutWhenAnotherIsPicked()
	{
		pick("teak");
		final PanelModel lit = model(keyOf("teak"));
		assertNotNull(lit.gather);
		assertEquals(tier("teak").row, lit.gather.part.row);
		view.setModel(lit);
		assertEquals("a refresh leaves the pick open", idOf("teak"), view.openRowId());
		assertTrue("and its check on", asked.isEmpty());
		pick("mahogany");
		assertEquals(1, asked.size());
		assertNull("another tier puts it out", asked.get(0));
	}

	@Test
	public void theCheckButtonOfAPickedTierAsksForThatTier()
	{
		pick("teak");
		view.getPreferredSize();
		view.regions().stream().filter(r -> r.tip != null && "Inventory check".equals(r.tip.title)).findFirst()
			.orElseThrow(AssertionError::new).click.run();
		assertEquals(List.of(keyOf("teak")), asked);
	}

	@Test
	public void closingAPickedTierBringsTheBestOneBack()
	{
		pick("teak");
		view.getPreferredSize();
		final String name = tier("teak").name;
		view.regions().stream().filter(r -> r.click != null && r.wiki.contains(name) && r.bounds.x == 1).findFirst()
			.orElseThrow(AssertionError::new).click.run();
		assertNull(view.openRowId());
		view.getPreferredSize();
		assertTrue(view.listLayout().tops.containsKey(idOf("camphor")));
		assertFalse(view.listLayout().tops.containsKey(idOf("teak")));
	}

	@Test
	public void theSkippedTiersAreNeitherListedNorCounted()
	{
		for (Recommend.Road road : new Recommend.Road[]{raft.road, raft.allRoad})
		{
			assertEquals(1, road.now.stream().filter(r -> hull.tag.equals(r.tag)).count());
			assertEquals(List.of("teak", "mahogany"), road.skipped.stream().filter(r -> hull.tag.equals(r.tag))
				.map(r -> r.tier).collect(Collectors.toList()));
		}
	}
}
