package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * The tier ladder (the user's pick "A2 + A4", 2026-12-05; frozen that day): every tier of a part as a dot, behind
 * you, built, ready or locked, and its materials can be gathered ahead of the level. How the dots look and click in an
 * opened row is BuildListTest's. The example account's hulls: Wooden, Oak, Teak, Mahogany, Camphor, Ironwood,
 * Rosewood at Sailing 1, 20, 31, 48, 67, 81, 93; the sloop has Mahogany built, the raft Oak.
 */
public class LadderTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();
	private final PartCatalog catalog = new PartCatalog(game);

	private PanelModel model(int sailing, int construction, String litKey)
	{
		return PanelModel.build(game, catalog, new Levels(sailing, construction), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
			}, litKey);
	}

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	private static Upgrade hull(PanelModel.BoatView v)
	{
		return v.upgrades.stream().filter(u -> u.slot == Slot.HULL).findFirst().orElseThrow(AssertionError::new);
	}

	private static Part tier(Upgrade u, String word)
	{
		return u.tiers.stream().filter(p -> p.tier().equals(word)).findFirst().orElseThrow(AssertionError::new);
	}

	private static List<String> kinds(List<Ladder.Rung> rungs)
	{
		final List<String> out = new ArrayList<>();
		for (Ladder.Rung r : rungs)
		{
			out.add(r.kind + (r.under.isEmpty() ? "" : ":" + r.under));
		}
		return out;
	}

	// ---- the ladder itself

	@Test
	public void l1EveryTierIsBehindBuiltReadyOrLocked()
	{
		final Upgrade u = hull(boat(model(70, 65, null), Boat.SLOOP));
		assertEquals(7, u.tiers.size());
		assertEquals("[PAST, PAST, PAST, BUILT:built, READY:upgrade, LOCKED:81, LOCKED:93]",
			kinds(Ladder.rungs(u, new Levels(70, 65))).toString());
	}

	@Test
	public void l2SeveralTiersCanBeReady()
	{
		// The raft has Oak; at 70/65 Teak, Mahogany and Camphor can all be built, and Camphor is proposed.
		final Upgrade u = hull(boat(model(70, 65, null), Boat.RAFT));
		assertEquals("[PAST, BUILT:built, READY:upgrade, READY:upgrade, READY:upgrade, LOCKED:81, LOCKED:93]",
			kinds(Ladder.rungs(u, new Levels(70, 65))).toString());
	}

	@Test
	public void l3ALockedTierSaysTheLevelFurthestShort()
	{
		final Upgrade u = hull(boat(model(70, 65, null), Boat.SLOOP));
		final Part ironwood = tier(u, "ironwood");
		assertEquals("Sailing is 11 short, Construction 10", "81", Ladder.unlocks(ironwood, new Levels(70, 65)));
		assertEquals("Construction is the one short", "C75", Ladder.unlocks(ironwood, new Levels(85, 60)));
	}

	@Test
	public void l4APartWithOneTierHasNoLadder()
	{
		final Upgrade u = hull(boat(model(70, 65, null), Boat.SLOOP));
		final Part only = u.tiers.get(0);
		final Upgrade single = UpgradeFinder.evaluate("X", "ONE", null, Collections.emptyList(), Collections.singletonList(only),
			only, new Levels(70, 65));
		assertTrue(Ladder.rungs(single, new Levels(70, 65)).isEmpty());
	}

	// ---- the materials of a tier further up can be gathered ahead

	@Test
	public void l10TheCheckWorksForATierAheadOfYourLevels()
	{
		// At 50/45 the raft's proposed hull is Mahogany; Camphor is locked and has materials.
		final PanelModel plain = model(50, 45, null);
		final PanelModel.BoatView raft = boat(plain, Boat.RAFT);
		final Upgrade u = hull(raft);
		assertEquals("mahogany", u.target.tier());
		final Part camphor = tier(u, "camphor");
		final String key = PanelModel.key(raft.boat, u.tag, camphor);
		final PanelModel lit = model(50, 45, key);
		assertNotNull(lit.gather);
		assertSame(camphor.name, lit.gather.part.name);
		assertNull("the built tier is nothing to gather for", model(50, 45, PanelModel.key(raft.boat, u.tag, u.current)).gather);
		final Recommend.Row row = raft.road.ofTier(u.tag, camphor.row);
		assertNotNull("camphor has a row on the road, at its level", row);
		assertEquals(key, row.gatherKey);
	}
}
