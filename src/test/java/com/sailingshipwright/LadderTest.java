package com.sailingshipwright;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * The tier ladder (the user's pick "A2 + A4", 2026-12-05; frozen that day): every tier of a part as a dot, a click on
 * a tier above the built one shows that tier in the card with the step over the tier in between, and resting the
 * mouse on a tier shows its card. The example account's hulls: Wooden, Oak, Teak, Mahogany, Camphor, Ironwood,
 * Rosewood at Sailing 1, 20, 31, 48, 67, 81, 93; the sloop has Mahogany built, the raft Oak.
 */
public class LadderTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();
	private final PartCatalog catalog = new PartCatalog(game);
	private final List<String> asked = new ArrayList<>();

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
			out.add(r.kind + (r.shown ? "*" : "") + (r.under.isEmpty() ? "" : ":" + r.under));
		}
		return out;
	}

	// ---- the ladder itself

	@Test
	public void l1EveryTierIsBehindBuiltReadyOrLocked()
	{
		final Upgrade u = hull(boat(model(70, 65, null), Boat.SLOOP));
		assertEquals(7, u.tiers.size());
		assertEquals("[PAST, PAST, PAST, BUILT:built, READY*:ready, LOCKED:81, LOCKED:93]",
			kinds(Ladder.rungs(u, new Levels(70, 65))).toString());
	}

	@Test
	public void l2SeveralTiersCanBeReadyAndTheProposedOneIsTheOneShown()
	{
		// The raft has Oak; at 70/65 Teak, Mahogany and Camphor can all be built, and Camphor is proposed.
		final Upgrade u = hull(boat(model(70, 65, null), Boat.RAFT));
		assertEquals("[PAST, BUILT:built, READY:ready, READY:ready, READY*:ready, LOCKED:81, LOCKED:93]",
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

	// ---- looking ahead

	@Test
	public void l5ATierPickedAboveTheProposedOneIsComparedWithWhatIsBuilt()
	{
		final Levels levels = new Levels(70, 65);
		final Upgrade u = hull(boat(model(70, 65, null), Boat.SLOOP));
		final Part ironwood = tier(u, "ironwood");
		final Upgrade ahead = Ladder.ahead(u, ironwood.row, levels);
		assertTrue(ahead.ahead);
		assertSame(ironwood, ahead.target);
		assertSame("still compared with the built tier", u.current, ahead.current);
		assertEquals(Upgrade.State.LOCKED, ahead.state);
		assertEquals(StatDelta.between(u.current, ironwood).toString(), ahead.changes.toString());
		assertFalse(ahead.changes.isEmpty());
		assertEquals("Sailing 81, 11 to go", ahead.lockText(levels));
		assertEquals("the same ladder", u.tiers, ahead.tiers);
		assertEquals("[PAST, PAST, PAST, BUILT:built, READY:ready, LOCKED*:81, LOCKED:93]", kinds(Ladder.rungs(ahead, levels)).toString());
	}

	@Test
	public void l6OnlyATierAboveTheBuiltOneCanBePicked()
	{
		final Levels levels = new Levels(70, 65);
		final Upgrade u = hull(boat(model(70, 65, null), Boat.SLOOP));
		assertSame("the proposed tier is the card as it is", u, Ladder.ahead(u, u.target.row, levels));
		assertSame("the built tier", u, Ladder.ahead(u, u.current.row, levels));
		assertSame("a tier behind", u, Ladder.ahead(u, tier(u, "oak").row, levels));
		assertSame("no such tier", u, Ladder.ahead(u, -5, levels));
	}

	@Test
	public void l7APickedTierYouCanBuildIsReady()
	{
		// The raft at 70/65: Camphor is proposed; Teak, picked, can be built too.
		final Levels levels = new Levels(70, 65);
		final Upgrade u = hull(boat(model(70, 65, null), Boat.RAFT));
		final Upgrade teak = Ladder.ahead(u, tier(u, "teak").row, levels);
		assertEquals(Upgrade.State.READY, teak.state);
		assertTrue(teak.ahead);
	}

	@Test
	public void l8TheStepIsOverTheTierJustUnderTheShownOne()
	{
		final Levels levels = new Levels(70, 65);
		final Upgrade sloop = hull(boat(model(70, 65, null), Boat.SLOOP));
		assertNull("Camphor is the very next tier above Mahogany: no step", Ladder.before(sloop));
		assertSame(tier(sloop, "camphor"), Ladder.before(Ladder.ahead(sloop, tier(sloop, "ironwood").row, levels)));
		assertSame(tier(sloop, "ironwood"), Ladder.before(Ladder.ahead(sloop, tier(sloop, "rosewood").row, levels)));

		final Upgrade raft = hull(boat(model(70, 65, null), Boat.RAFT));
		assertSame("Oak built, Camphor proposed: the step is over Mahogany", tier(raft, "mahogany"), Ladder.before(raft));
		assertNull("Teak is the very next tier above Oak", Ladder.before(Ladder.ahead(raft, tier(raft, "teak").row, levels)));
	}

	@Test
	public void l9TheStepIsSaidInOneLine()
	{
		final Levels levels = new Levels(70, 65);
		// Raft hull HP: Oak 30, Mahogany 50, Camphor 80; base speed 1.5, 2.0, 2.5.
		final Upgrade raft = hull(boat(model(70, 65, null), Boat.RAFT));
		final String line = PartCard.stepLine(raft);
		assertTrue(line, line.startsWith("over mahogany: "));
		assertTrue(line, line.contains("HP +30"));
		assertEquals("the very next tier: no line", "", PartCard.stepLine(Ladder.ahead(raft, tier(raft, "teak").row, levels)));
		assertEquals("", PartCard.stepLine(hull(boat(model(70, 65, null), Boat.SLOOP))));
	}

	// ---- the materials of a tier further up can be gathered ahead

	@Test
	public void l10TheBoxButtonWorksForATierPickedAhead()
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
		assertTrue(PanelModel.onCard(key, raft.boat, "U:" + u.tag));
		assertNull("the built tier is nothing to gather for", model(50, 45, PanelModel.key(raft.boat, u.tag, u.current)).gather);
		assertEquals(key, PanelModel.key(raft.boat, Ladder.ahead(u, camphor.row, new Levels(50, 45))));
	}

	// ---- the card in the panel, driven as the mouse drives it

	private ShipwrightView raftHullCard(PanelModel m)
	{
		final ShipwrightView view = new ShipwrightView(url ->
		{
		}, asked::add);
		view.setSize(225, 2400);
		view.setModel(m);
		view.selectBoat(m.boats.indexOf(boat(m, Boat.RAFT)));
		view.select("U:" + hull(boat(m, Boat.RAFT)).tag);
		return view;
	}

	/** The ladder's region for a tier, found by the name on its card. */
	private static Ink.Region rung(ShipwrightView view, String partName)
	{
		view.getPreferredSize();
		for (Ink.Region r : view.regions())
		{
			if (r.tip != null && r.tip.title.equals(partName))
			{
				return r;
			}
		}
		return null;
	}

	@Test
	public void l11AClickOnATierShowsItAndAClickOnTheProposedTierPutsTheCardBack()
	{
		final ShipwrightView view = raftHullCard(model(50, 45, null));
		assertEquals("Click to compare", rung(view, "Camphor hull").tip.hint);
		assertEquals("the proposed tier is the one shown", "", rung(view, "Mahogany hull").tip.hint);
		assertNull("the built tier and the ones behind take no click", rung(view, "Oak hull"));

		rung(view, "Camphor hull").click.run();
		assertEquals("Camphor is the one shown now", "", rung(view, "Camphor hull").tip.hint);
		assertEquals("Click to compare", rung(view, "Mahogany hull").tip.hint);

		rung(view, "Mahogany hull").click.run();
		assertEquals("Click to compare", rung(view, "Camphor hull").tip.hint);
		assertTrue("no check was lit: nothing asked of the plugin", asked.isEmpty());
	}

	@Test
	public void l12RestingOnATierShowsItsLevelWhatItChangesAndItsMaterials()
	{
		final ShipwrightView view = raftHullCard(model(50, 45, null));
		final HoverCard.Content card = rung(view, "Camphor hull").tip;
		assertEquals("Needs Sailing 67, 17 to go", card.subtitle);
		final List<String> labels = new ArrayList<>();
		for (Object[] row : card.rows)
		{
			labels.add(row[0] + "=" + row[1]);
		}
		assertTrue(labels.toString(), labels.contains("Hull hp=30 > 80"));
		assertTrue("the bank holds 15 camphor logs: " + labels, labels.contains("Camphor logs=15 / 10"));
		assertEquals("Ready to build", rung(view, "Teak hull").tip.subtitle);
	}

	@Test
	public void l13ACheckLitForOneTierGoesOutWhenAnotherTierIsPicked()
	{
		final PanelModel plain = model(50, 45, null);
		final PanelModel.BoatView raft = boat(plain, Boat.RAFT);
		final Upgrade u = hull(raft);
		final String camphorKey = PanelModel.key(raft.boat, u.tag, tier(u, "camphor"));
		final ShipwrightView view = raftHullCard(plain);
		rung(view, "Camphor hull").click.run();
		view.setModel(model(50, 45, camphorKey));
		assertTrue("lit for the tier the card shows: it stays", asked.isEmpty());

		rung(view, "Ironwood hull").click.run();
		assertEquals(1, asked.size());
		assertNull("put out whatever is lit", asked.get(0));
	}

	@Test
	public void l14ACheckForATierTheCardIsNotShowingIsPutOut()
	{
		final PanelModel plain = model(50, 45, null);
		final PanelModel.BoatView raft = boat(plain, Boat.RAFT);
		final Upgrade u = hull(raft);
		final ShipwrightView view = raftHullCard(plain);
		view.setModel(model(50, 45, PanelModel.key(raft.boat, u.tag, tier(u, "camphor"))));
		assertEquals("the card shows Mahogany, the check is for Camphor", 1, asked.size());
		assertNull(asked.get(0));
	}

	@Test
	public void l15SelectingAnotherCardForgetsThePickedTier()
	{
		final PanelModel plain = model(50, 45, null);
		final ShipwrightView view = raftHullCard(plain);
		rung(view, "Camphor hull").click.run();
		assertEquals("", rung(view, "Camphor hull").tip.hint);
		final Upgrade other = boat(plain, Boat.RAFT).upgrades.stream().filter(x -> x.slot != Slot.HULL).findFirst()
			.orElseThrow(AssertionError::new);
		view.select("U:" + other.tag);
		view.select("U:" + hull(boat(plain, Boat.RAFT)).tag);
		assertEquals("back on the hull: the proposed tier again", "Click to compare", rung(view, "Camphor hull").tip.hint);
	}
}
