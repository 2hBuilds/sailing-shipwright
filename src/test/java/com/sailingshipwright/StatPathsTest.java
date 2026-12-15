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
 * What raises each stat next (the user's pick "4 + 2 + 1", green arrows only, 2026-12-05; the hover card, "2", was
 * taken out again the same day at the user's word). The
 * example sloop at Sailing 70 / Construction 65: Mahogany hull (Camphor ready, HP 100 to 160, speed 2.0 to 2.5;
 * Ironwood at 81, HP 200; Rosewood at 93, speed 3.0), a keel with Adamant ready (HP +10).
 */
public class StatPathsTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();
	private final PartCatalog catalog = new PartCatalog(game);
	private final Levels levels = new Levels(70, 65);

	private PanelModel model()
	{
		return PanelModel.build(game, catalog, levels, FakeGameData.exampleHoldings(), new SailingShipwrightConfig()
		{
		}, null);
	}

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	private static List<String> words(List<StatPaths.Step> steps)
	{
		final List<String> out = new ArrayList<>();
		for (StatPaths.Step s : steps)
		{
			out.add(s.toString());
		}
		return out;
	}

	@Test
	public void p1ReadyStepsComeFirstThenTheLockedOnesNearestFirst()
	{
		final List<StatPaths.Step> hp = StatPaths.steps(boat(model(), Boat.SLOOP), Stats.Kind.HP, null, levels);
		final List<String> w = words(hp);
		assertTrue(w.toString(), w.contains("Hull > camphor +60 upgrade"));
		assertTrue(w.toString(), w.contains("Keel > adamant +10 upgrade"));
		assertTrue(w.toString(), w.contains("Hull > ironwood +100 lvl 81"));
		boolean lockedSeen = false;
		int lastGap = -1;
		for (StatPaths.Step s : hp)
		{
			if (!s.ready)
			{
				lockedSeen = true;
				final int gap = UpgradeFinder.gap(s.tier, levels);
				assertTrue("locked steps, the nearest level first: " + w, gap >= lastGap);
				lastGap = gap;
			}
			else
			{
				assertFalse("no ready step after a locked one: " + w, lockedSeen);
			}
		}
		assertTrue(StatPaths.readyNow(hp));
	}

	@Test
	public void p2ALockedStepIsTheFirstTierThatRaisesTheStatFurther()
	{
		// Camphor and Ironwood both sail at 2.5; only Rosewood, at 93, is faster than what can be built now.
		final List<String> speed = words(StatPaths.steps(boat(model(), Boat.SLOOP), Stats.Kind.BASE_SPEED, Stats.Kind.SPEED_CAP, levels));
		assertTrue(speed.toString(), speed.contains("Hull > camphor +25% upgrade"));
		assertTrue(speed.toString(), speed.contains("Hull > rosewood +50% lvl 93"));
		assertFalse("Ironwood is no faster than Camphor: " + speed, speed.toString().contains("ironwood"));
	}

	@Test
	public void p3TheSpeedCellNamesTheCapToo()
	{
		// The raft's hull, Oak to Camphor: speed 1.5 to 2.5 and the cap 2.5 to 3.0.
		final List<String> speed = words(StatPaths.steps(boat(model(), Boat.RAFT), Stats.Kind.BASE_SPEED, Stats.Kind.SPEED_CAP, levels));
		assertTrue(speed.toString(), speed.contains("Hull > camphor +67% · cap +0.5 upgrade"));
	}

	@Test
	public void p4OnePartGivesAtMostOneReadyAndOneLockedStep()
	{
		for (Stats.Kind kind : new Stats.Kind[]{Stats.Kind.HP, Stats.Kind.BASE_SPEED, Stats.Kind.ACCELERATION, Stats.Kind.BOOST,
			Stats.Kind.ARMOUR, Stats.Kind.CARGO, Stats.Kind.RAPIDS, Stats.Kind.STORM})
		{
			final List<StatPaths.Step> steps = StatPaths.steps(boat(model(), Boat.SLOOP), kind, null, levels);
			final List<String> seen = new ArrayList<>();
			for (StatPaths.Step s : steps)
			{
				final String key = s.upgrade.tag + (s.ready ? ":ready" : ":locked");
				assertFalse(kind + ": " + words(steps), seen.contains(key));
				seen.add(key);
				assertFalse("every step says how much", s.amount.isEmpty());
			}
		}
	}

	@Test
	public void p5AStatNothingRaisesHasNoStepsAndNoArrow()
	{
		// With every level at 99 nothing is locked; a stat no ready tier raises has an empty list.
		final Levels top = new Levels(99, 99);
		final PanelModel m = PanelModel.build(game, catalog, top, FakeGameData.exampleHoldings(), new SailingShipwrightConfig()
		{
		}, null);
		for (Stats.Kind kind : Stats.Kind.values())
		{
			for (StatPaths.Step s : StatPaths.steps(boat(m, Boat.SLOOP), kind, null, top))
			{
				assertTrue("nothing is locked at 99", s.ready);
			}
		}
		assertFalse(StatPaths.readyNow(new ArrayList<>()));
	}

	// ---- the stats block, driven as the mouse drives it

	private final List<String> asked = new ArrayList<>();

	private ShipwrightView view()
	{
		final ShipwrightView view = new ShipwrightView(url ->
		{
		}, asked::add);
		view.setSize(225, 2400);
		view.setModel(model());
		return view;
	}

	/** The stats box's cells in order: hitpoints, speed, speed cap, acceleration, wind, armour, cargo, rapids, storms. */
	private static final int HITPOINTS = 0;
	private static final int CARGO = 6;

	private static Ink.Region cell(ShipwrightView view, int index)
	{
		view.getPreferredSize();
		final List<Ink.Region> cells = new ArrayList<>();
		for (Ink.Region r : view.regions())
		{
			if (r.bounds.height == StatsBox.ROW && r.click != null && r.wiki.isEmpty() && r.tip != null && StatsBox.TIP_CLICK.equals(r.tip.hint) && r.card == null)
			{
				cells.add(r);
			}
		}
		assertEquals("the nine stats", 9, cells.size());
		return cells.get(index);
	}

	/** Whether the list's box shows an answer: only the road has the "you are here" line. */
	private static boolean answering(ShipwrightView view)
	{
		view.getPreferredSize();
		return view.listLayout().lineTop < 0;
	}

	/** The row of the stat's answer for a part, or null (also while the box shows the road). */
	private static Ink.Region listRow(ShipwrightView view, String partName)
	{
		if (!answering(view))
		{
			return null;
		}
		for (Ink.Region r : view.regions())
		{
			if (r.tip == null && r.card == null && r.click != null && !r.wiki.isEmpty() && r.wiki.get(0).equals(partName)
				&& r.bounds.height >= 18)
			{
				return r;
			}
		}
		return null;
	}

	@Test
	public void p6AStatHasNoHoverCardButATipSayingWhatItDoes()
	{
		// The user's word, 2026-12-05: the hover card of future upgrades on a stat goes, the click stays. Then, 2026-12-15:
		// a short tip on each stat saying what it does, and that a click shows what raises it.
		final ShipwrightView view = view();
		for (int i = 0; i < 9; i++)
		{
			assertNull(cell(view, i).card);
			assertEquals(StatsBox.TIP_CLICK, cell(view, i).tip.hint);
		}
	}

	@Test
	public void p7AClickFillsTheBoxWithTheListAndASecondClickPutsTheRoadBack()
	{
		final ShipwrightView view = view();
		assertFalse("the road to begin with", answering(view));
		cell(view, HITPOINTS).click.run();
		assertTrue("the answer fills the box", answering(view));
		assertNotNull("with a row for the Ironwood hull", listRow(view, "Ironwood hull"));

		cell(view, HITPOINTS).click.run();
		assertFalse("the road is back", answering(view));
		assertNull(listRow(view, "Ironwood hull"));
		assertTrue("nothing is asked of the plugin", asked.isEmpty());
	}

	@Test
	public void p8AClickOnARowOpensThatPartOnThatTier()
	{
		final ShipwrightView view = view();
		cell(view, HITPOINTS).click.run();
		listRow(view, "Ironwood hull").click.run();
		final String open = view.openRowId();
		assertNotNull("the hull's row is open in the build list", open);
		assertTrue("and it is the Ironwood one: " + open, open.startsWith("U:A:"));
		assertFalse("the road is back in the box", answering(view));
		view.getPreferredSize();
		boolean ironwood = false;
		for (Ink.Region r : view.regions())
		{
			ironwood |= r.tip != null && r.tip.title.equals("Ironwood hull");
		}
		assertTrue("its tiers are shown, Ironwood among them", ironwood);
	}

	@Test
	public void p9PinningAnotherStatSwapsTheList()
	{
		final ShipwrightView view = view();
		cell(view, HITPOINTS).click.run();
		assertNotNull(listRow(view, "Ironwood hull"));
		cell(view, CARGO).click.run();
		assertTrue(answering(view));
		assertNull("the hull raises no cargo: the hitpoints list is gone", listRow(view, "Ironwood hull"));
		cell(view, CARGO).click.run();
		cell(view, HITPOINTS).click.run();
		assertNotNull(listRow(view, "Ironwood hull"));
	}
}
