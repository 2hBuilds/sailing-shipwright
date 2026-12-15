package com.sailingshipwright;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * What the build list answers besides the road (the user's word, 2026-12-05: "a tapped spot and a clicked stat
 * show their answer inside the list"): a click on a callout opens the part's row, a tap on a free
 * spot lists what fits it, a click on a stat lists what raises it, "× back" and another boat put the road back. Also
 * the level a level row writes, the short line's smallest type, and the tabs' count. The view is driven as the
 * mouse drives it, on a 225 x 733 sidebar.
 */
public class BoxAnswersTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();

	private PanelModel model(int sailing, int construction, String lit)
	{
		return PanelModel.build(game, new PartCatalog(game), new Levels(sailing, construction), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
			}, lit);
	}

	private PanelModel model()
	{
		return model(70, 65, null);
	}

	private final List<String> asked = new ArrayList<>();
	private final List<String> browsed = new ArrayList<>();

	private ShipwrightView view(PanelModel m)
	{
		final ShipwrightView view = new ShipwrightView(browsed::add, asked::add);
		view.setSize(225, 733);
		view.setModel(m);
		view.getPreferredSize();
		return view;
	}

	private static List<Ink.Region> regions(ShipwrightView view)
	{
		view.getPreferredSize();
		return view.regions();
	}

	/** The click on a row of the box (a road row, an option, a way up) found by its part's wiki name. */
	private static Ink.Region row(ShipwrightView view, String partName)
	{
		for (Ink.Region r : regions(view))
		{
			if (r.click != null && r.tip == null && r.card == null && !r.wiki.isEmpty() && r.wiki.get(0).equals(partName)
				&& r.bounds.height >= 18)
			{
				return r;
			}
		}
		return null;
	}

	/** The "× back" in the title line: a click 9 units high above the box. */
	private static Ink.Region back(ShipwrightView view)
	{
		for (Ink.Region r : regions(view))
		{
			if (r.click != null && r.tip == null && r.card == null && r.wiki.isEmpty() && r.bounds.height == BuildList.BACK_H)
			{
				return r;
			}
		}
		return null;
	}

	/** Whether the box shows the road: only the road has the "you are here" line. */
	private static boolean road(ShipwrightView view)
	{
		view.getPreferredSize();
		return view.listLayout().lineTop >= 0;
	}

	private static PanelModel.BoatView skiff(PanelModel m)
	{
		return m.boats.stream().filter(v -> v.boat.type == Boat.SKIFF).findFirst().orElseThrow(AssertionError::new);
	}

	private static int skiffIndex(PanelModel m)
	{
		return m.boats.indexOf(skiff(m));
	}

	/** A free spot of the skiff with something that fits it. */
	private static int freeSpot(PanelModel.BoatView v)
	{
		for (Map.Entry<Integer, List<Recommend.Row>> e : v.spotRows.entrySet())
		{
			if (!e.getValue().isEmpty())
			{
				return e.getKey();
			}
		}
		throw new AssertionError("no free spot with options");
	}

	private BufferedImage paint(ShipwrightView view)
	{
		final BufferedImage img = new BufferedImage(225, Math.max(1100, view.getPreferredSize().height),
			BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		view.paint(g);
		g.dispose();
		return img;
	}

	private static boolean amberNear(BufferedImage img, int cx, int cy, int radius)
	{
		for (int y = cy - radius; y <= cy + radius; y++)
		{
			for (int x = cx - radius; x <= cx + radius; x++)
			{
				if (x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight())
				{
					final Color c = new Color(img.getRGB(x, y), true);
					if (c.getRed() > 110 && c.getGreen() > 80 && c.getRed() - c.getBlue() > 40)
					{
						return true;
					}
				}
			}
		}
		return false;
	}

	// ---- t27 a click on a callout

	@Test
	public void t27AClickOnACalloutScrollsTheRoadToThePartsRowAndOpensIt()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m);
		view.selectBoat(skiffIndex(m));
		view.getPreferredSize();
		final PanelModel.BoatView skiff = skiff(m);
		// A part whose row is far down the road, at a level.
		Recommend.Row far = null;
		for (Recommend.Row r : skiff.road.levels)
		{
			if (r.tag != null)
			{
				far = r;
			}
		}
		assertNotNull(far);
		final Recommend.Row first = skiff.road.firstOf(far.tag);
		view.select("U:" + far.tag);
		view.getPreferredSize();
		assertEquals("the part's first row opens", first.id(), view.openRowId());
		final float[] top = view.listLayout().tops.get(first.id());
		assertNotNull("and it is laid out on the page", top);
		final Ink.Region click = row(view, first.part.name);
		assertNotNull("its row is on show", click);
	}

	@Test
	public void t27APartAtItsTopTierHasItsBuiltRowOutlinedAndNothingOpens()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m);
		view.selectBoat(skiffIndex(m));
		final PanelModel.BoatView skiff = skiff(m);
		Upgrade top = null;
		for (Upgrade u : skiff.upgrades)
		{
			if (u.state == Upgrade.State.TOP && skiff.road.builtOf(u.tag) != null)
			{
				top = u;
			}
		}
		assertNotNull("a part with its top tier built", top);
		assertNull(skiff.road.firstOf(top.tag));
		view.select("U:" + top.tag);
		view.getPreferredSize();
		assertNull("no row opens", view.openRowId());
		final Recommend.Row built = skiff.road.builtOf(top.tag);
		final float[] at = view.listLayout().tops.get(built.id());
		assertTrue("the built rows unfold so it can be seen", view.builtUnfolded());
		assertNotNull("the built row is laid out", at);

		// Its foot is drawn in amber (the page's rows are laid at the default zoom's pixels to the unit).
		final float zoom = ShipwrightView.DEFAULT_ZOOM;
		final int py = Math.round((at[0] + at[1] - 0.5f) * zoom);
		assertTrue("the outline is amber", amberNear(paint(view), Math.round(60 * zoom), py, 2));

		// Another click moves it: a part with a row to build opens that row and the outline goes.
		final Recommend.Row next = firstPartRow(skiff);
		view.select("U:" + next.tag);
		assertEquals(next.id(), view.openRowId());
	}

	/**
	 * The first row to build now that belongs to a part (a facility the boat lacks has no part tag to select by); the rows
	 * go by level, so it need not be the very first.
	 */
	private static Recommend.Row firstPartRow(PanelModel.BoatView v)
	{
		return v.road.now.stream().filter(r -> r.tag != null).findFirst().orElseThrow(AssertionError::new);
	}

	// ---- t28 a free spot

	@Test
	public void t28AFreeSpotListsWhatFitsAnOptionOpensWithItsMaterialsAndTheCheckAndBackRestoresTheRoad()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m);
		view.selectBoat(skiffIndex(m));
		final PanelModel.BoatView skiff = skiff(m);
		// The road as it is left: a row open.
		final Recommend.Row opened = skiff.road.now.get(0);
		row(view, opened.part.name).click.run();
		final String openId = view.openRowId();
		assertEquals(opened.id(), openId);

		final int spot = freeSpot(skiff);
		view.select("S:" + spot);
		assertFalse("the list shows the spot's answer", road(view));
		assertNull("nothing of it is open yet", view.openRowId());
		// Every option is laid out on the page.
		for (Recommend.Row option : skiff.spotRows.get(spot))
		{
			assertNotNull(option.name + " is listed", view.listLayout().tops.get(option.id()));
		}
		assertNotNull("the first option is on show", row(view, skiff.spotRows.get(spot).get(0).part.name));

		final Recommend.Row option = skiff.spotRows.get(spot).stream().filter(r -> !r.part.materials.isEmpty()).findFirst()
			.orElseThrow(AssertionError::new);
		row(view, option.part.name).click.run();
		assertEquals(option.id(), view.openRowId());
		Ink.Region check = null;
		Ink.Region wiki = null;
		for (Ink.Region r : regions(view))
		{
			if (r.tip != null && r.tip.title.equals("Inventory check"))
			{
				check = r;
			}
			if (r.click != null && r.wiki.isEmpty() && r.tip == null && r.card == null && r.bounds.height == Math.round(RowDetails.BUTTON))
			{
				wiki = r;
			}
		}
		assertNotNull("the check button", check);
		assertNotNull("the wiki link", wiki);
		boolean cells = false;
		for (Ink.Region r : regions(view))
		{
			cells |= r.card != null;
		}
		assertTrue("the materials are cells with their hover cards", cells);
		check.click.run();
		assertEquals(Collections.singletonList(option.gatherKey), asked);
		wiki.click.run();
		assertEquals(Collections.singletonList(WikiLinks.searchUrl(option.part.name)), browsed);

		// Back: the road as it was, with its open row.
		final Ink.Region back = back(view);
		assertNotNull("× back", back);
		back.click.run();
		assertTrue(road(view));
		assertEquals(openId, view.openRowId());
	}

	@Test
	public void t28ASecondTapOnTheSameSpotPutsTheRoadBackAndANotFreeSpotAnswersNothing()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m);
		view.selectBoat(skiffIndex(m));
		final int spot = freeSpot(skiff(m));
		view.select("S:" + spot);
		assertFalse(road(view));
		view.select("S:" + spot);
		assertTrue(road(view));
		view.select("S:99");
		assertTrue("a spot that is not free has no answer", road(view));
	}

	// ---- t29 a stat

	@Test
	public void t29AStatClickOutlinesTheCellListsWhatRaisesItAndARowReturnsToTheRoadWithItOpen()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m);
		final PanelModel.BoatView sloop = m.boats.get(0);
		Ink.Region cell = null;
		int found = 0;
		for (Ink.Region r : regions(view))
		{
			if (r.bounds.height == StatsBox.ROW && r.click != null && r.wiki.isEmpty() && r.tip != null && StatsBox.TIP_CLICK.equals(r.tip.hint) && r.card == null)
			{
				if (found++ == 0)
				{
					cell = r;
				}
			}
		}
		assertEquals(9, found);
		cell.click.run();
		assertFalse("the box lists what raises hitpoints", road(view));
		final List<StatPaths.Step> steps = StatPaths.steps(sloop, Stats.Kind.HP, null, m.levels);
		assertFalse(steps.isEmpty());
		for (StatPaths.Step s : steps)
		{
			assertNotNull(s + " is a row", row(view, s.tier.name));
		}
		// The cell is outlined: amber on its left edge.
		final BufferedImage img = paint(view);
		assertTrue("the cell is outlined", amberNear(img, Math.round((cell.bounds.x + 1) * ShipwrightView.DEFAULT_ZOOM),
			Math.round((cell.bounds.y + cell.bounds.height / 2f) * ShipwrightView.DEFAULT_ZOOM), 2));

		final StatPaths.Step first = steps.get(0);
		row(view, first.tier.name).click.run();
		assertTrue("the road is back", road(view));
		final Recommend.Row target = sloop.road.ofTier(first.upgrade.tag, first.tier.row);
		assertEquals("with that part's row open", target.id(), view.openRowId());

		// A second click on the stat closes the answer.
		for (Ink.Region r : regions(view))
		{
			if (r.bounds.height == StatsBox.ROW && r.click != null && r.wiki.isEmpty() && r.tip != null && StatsBox.TIP_CLICK.equals(r.tip.hint) && r.card == null)
			{
				r.click.run();
				break;
			}
		}
		assertFalse(road(view));
		for (Ink.Region r : regions(view))
		{
			if (r.bounds.height == StatsBox.ROW && r.click != null && r.wiki.isEmpty() && r.tip != null && StatsBox.TIP_CLICK.equals(r.tip.hint) && r.card == null)
			{
				r.click.run();
				break;
			}
		}
		assertTrue("a second click closes it", road(view));
	}

	// ---- t30 another boat

	@Test
	public void t30AnotherBoatClosesAnyAnswerAndAnyOpenRowAndPutsALitCheckOut()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m);
		final int index = skiffIndex(m);
		view.selectBoat(index);
		final PanelModel.BoatView skiff = skiff(m);
		final int spot = freeSpot(skiff);
		view.select("S:" + spot);
		final Recommend.Row option = skiff.spotRows.get(spot).stream().filter(r -> !r.part.materials.isEmpty()).findFirst()
			.orElseThrow(AssertionError::new);
		row(view, option.part.name).click.run();
		assertEquals(option.id(), view.openRowId());
		view.setModel(model(70, 65, option.gatherKey));
		assertTrue("lit for the open option: nothing asked", asked.isEmpty());

		view.selectBoat(0);
		assertTrue("the road shows", road(view));
		assertNull("no row is open", view.openRowId());
		assertEquals("the check is put out", Collections.singletonList(null), asked);

		view.selectBoat(index);
		assertTrue("and it stays closed when the skiff comes back", road(view));
		assertNull(view.openRowId());

		// A stat's answer too.
		view.select("U:" + firstPartRow(skiff).tag);
		assertNotNull(view.openRowId());
		for (Ink.Region r : regions(view))
		{
			if (r.bounds.height == StatsBox.ROW && r.click != null && r.wiki.isEmpty() && r.tip != null && StatsBox.TIP_CLICK.equals(r.tip.hint) && r.card == null)
			{
				r.click.run();
				break;
			}
		}
		assertFalse(road(view));
		view.selectBoat(2);
		assertTrue(road(view));
		assertNull(view.openRowId());
	}

	// ---- the level a level row writes (review fix 1)

	@Test
	public void aLevelRowSaysSailingWhileSailingIsShortAndCOnlyWhenConstructionIsTheOneShort()
	{
		// A part held back by both skills reads its Sailing level, not "C" and the Construction level.
		final Part both = new Part(999, PartTable.FACILITY, "Both", "", 77, 80, Collections.emptyList(), Stats.NONE, null);
		assertEquals("77", Ladder.roadLevel(both, new Levels(60, 50)));
		assertEquals("the ladder's dots keep their own rule", "C80", Ladder.unlocks(both, new Levels(76, 50)));
		assertEquals("Sailing met, Construction short", "C80", Ladder.roadLevel(both, new Levels(77, 50)));
		assertEquals("Sailing short, Construction met", "77", Ladder.roadLevel(both, new Levels(60, 80)));

		boolean sawC = false;
		for (Levels levels : new Levels[]{new Levels(70, 65), new Levels(60, 40), new Levels(70, 1), new Levels(99, 20), new Levels(40, 99)})
		{
			final PanelModel m = model(levels.sailing, levels.construction, null);
			for (PanelModel.BoatView v : m.boats)
			{
				boolean constructionOnly = true;
				int last = 0;
				for (Recommend.Row r : v.road.levels)
				{
					final boolean onlyConstruction = r.part.sailing <= levels.sailing;
					final String expected = onlyConstruction ? "C" + r.part.construction : String.valueOf(r.part.sailing);
					assertEquals(r.name + " at " + levels.sailing + "/" + levels.construction, expected, r.level);
					sawC |= onlyConstruction;
					assertTrue("Construction-only rows sort first under the line", constructionOnly || !onlyConstruction);
					if (!onlyConstruction)
					{
						assertTrue("then by the Sailing level written", Integer.parseInt(r.level) >= last);
						last = Integer.parseInt(r.level);
					}
					constructionOnly = onlyConstruction;
				}
			}
		}
		assertTrue("some row was held back by Construction alone", sawC);
	}

	// ---- the short line's smallest type (review fix 2)

	@Test
	public void aShortLinesTypeNeverFallsUnderSixAndAHalfPixelsAtOneAndAHalfAndNothingIsCut()
	{
		for (Levels levels : new Levels[]{new Levels(1, 1), new Levels(50, 45), new Levels(70, 65), new Levels(99, 99)})
		{
			final PanelModel m = model(levels.sailing, levels.construction, null);
			for (float zoom : new float[]{1f, 1.25f, 1.5f, 1.75f, 2f})
			{
				final int w = Math.round(225 / zoom);
				final Ink ink = new Ink(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics(), w, false, null);
				ink.zoom = zoom;
				for (PanelModel.BoatView v : m.boats)
				{
					final List<Recommend.Row> rows = new ArrayList<>(v.road.now);
					rows.addAll(v.road.levels);
					for (Recommend.Row r : rows)
					{
						final BuildList.Fitted f = BuildList.lineFor(ink, r, w);
						assertTrue(r.line + ": " + f.font.getSize2D(), f.font.getSize2D() >= Ink.SMALL - BuildList.STEP_DOWN - 0.001f);
						assertFalse(f.text.endsWith("…"));
						if (zoom == 1.5f)
						{
							assertTrue("at 150 % the type is " + f.font.getSize2D() * zoom + " px: " + r.line,
								f.font.getSize2D() * zoom >= 9f - 0.01f);
						}
					}
				}
				assertEquals(Collections.emptyList(), ink.cut);
			}
		}
	}

	@Test
	public void aLongLineLosesItsTrailingClausesBeforeItsTypeGoesSmaller()
	{
		final Ink ink = new Ink(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics(), 100, false, null);
		ink.zoom = 1.5f;
		final String line = "speed 2.0 → 2.5 · HP +60 · armour +10, cargo +30 slots, storms resisted a little more";
		final BuildList.Fitted f = BuildList.fit(ink, line, Ink.ui(Ink.SMALL, false, 0f), 60);
		assertTrue(f.text, f.text.length() < line.length());
		assertTrue("only trailing clauses go", line.startsWith(f.text));
		assertTrue(ink.textWidth(f.font, f.text) <= 60);
		assertTrue(f.font.getSize2D() >= Ink.SMALL - 0.4f - 0.001f);
		assertFalse(f.text.endsWith("…"));
	}

	@Test
	public void everyStatsAnswerTitleFitsBesideBackAtNineToTenPixels()
	{
		final PanelModel m = model();
		for (PanelModel.BoatView v : m.boats)
		{
			for (StatsBox.Cell c : StatsBox.cells(v))
			{
				final Ink ink = new Ink(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics(), 150, false, null);
				ink.zoom = 1.5f;
				final java.awt.Font head = Ink.ui(BuildList.TITLE, false, 0.3f);
				final String title = BuildList.answerTitle(v, -1, c.kind);
				final float back = Ink.width(ink.g, head, "× back");
				final java.awt.Font sized = ink.shrinkTo(title, head, Math.round(150 - 16 - back), Ink.SMALL_FLOOR);
				assertTrue(title + " is " + ink.textWidth(sized, title), ink.textWidth(sized, title) <= Math.round(150 - 16 - back));
			}
		}
	}

	// ---- the tabs' count (review fix 5)

	@Test
	public void theTabsCountIsTheRoadsNReady()
	{
		final PanelModel m = model();
		for (PanelModel.BoatView v : m.boats)
		{
			assertEquals(v.road.now.size(), v.readyCount());
			final BufferedImage img = new BufferedImage(300, 60, BufferedImage.TYPE_INT_ARGB);
			final Graphics2D g = img.createGraphics();
			g.scale(1.5, 1.5);
			final Ink ink = new Ink(g, 158, true, null);
			ink.spoken = new ArrayList<>();
			BoatTabs.paint(ink, m, v, false, 2, 158);
			g.dispose();
			final String chip = "Δ" + v.road.now.size();
			assertEquals(v.boat.name, v.road.now.isEmpty() ? 0 : 1, Collections.frequency(ink.spoken, chip));
			assertEquals(v.road.now.isEmpty() ? "" : v.road.now.size() + (v.road.now.size() == 1 ? " upgrade available" : " upgrades available"), BuildList.readyWords(v.road));
		}
	}

	@Test
	public void theOpenAnswerSurvivesAModelUpdateButNotTheSpotBeingBuilt()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m);
		view.selectBoat(skiffIndex(m));
		final int spot = freeSpot(skiff(m));
		view.select("S:" + spot);
		view.setModel(model());
		assertFalse("a game tick keeps the answer", road(view));

		// The spot is taken: the model has no free spot there any more.
		final PanelModel.BoatView skiff = skiff(m);
		final Map<Integer, List<Recommend.Row>> without = new java.util.LinkedHashMap<>(skiff.spotRows);
		without.remove(spot);
		final PanelModel.BoatView built = new PanelModel.BoatView(skiff.boat, skiff.totals, skiff.upgrades, without, skiff.road);
		final List<PanelModel.BoatView> boats = new ArrayList<>(m.boats);
		boats.set(skiffIndex(m), built);
		view.setModel(new PanelModel(true, m.levels, m.owned, boats, m.defaultIndex, m.materials, true, true, Collections.emptyMap(),
			null));
		assertTrue("the spot is built over: the road is back", road(view));
	}

	/**
	 * A tapped spot's options (one opened) and every stat's answer are whole, inside the page and clear of each other,
	 * from 150 to 200 % text.
	 */
	@Test
	public void theAnswersAreWholeInsideAndClearOfEachOtherFrom150To200Percent()
	{
		for (Levels levels : new Levels[]{new Levels(70, 65), new Levels(1, 1), new Levels(99, 99)})
		{
			final PanelModel m = model(levels.sailing, levels.construction, null);
			for (float zoom : new float[]{1.5f, 1.75f, 2f})
			{
				final int units = Math.round(225 / zoom);
				for (PanelModel.BoatView v : m.boats)
				{
					final List<Object[]> asks = new ArrayList<>();
					for (Map.Entry<Integer, List<Recommend.Row>> e : v.spotRows.entrySet())
					{
						asks.add(new Object[]{e.getKey(), null, null});
						if (!e.getValue().isEmpty())
						{
							asks.add(new Object[]{e.getKey(), null, e.getValue().get(0).id()});
						}
					}
					for (StatsBox.Cell c : StatsBox.cells(v))
					{
						asks.add(new Object[]{-1, c.kind, null});
					}
					for (Object[] ask : asks)
					{
						final BufferedImage img = new BufferedImage(225, 6000, BufferedImage.TYPE_INT_ARGB);
						final Graphics2D g = img.createGraphics();
						g.scale(zoom, zoom);
						final Ink ink = new Ink(g, units, true, null);
						ink.zoom = zoom;
						ink.answerSpot = (Integer) ask[0];
						ink.pinnedStat = (Stats.Kind) ask[1];
						ink.openId = (String) ask[2];
						ink.spoken = new ArrayList<>();
						ink.fonts = new ArrayList<>();
						ink.starts = new ArrayList<>();
						ink.baselines = new ArrayList<>();
						BuildList.paint(ink, m, v, 0, units);
						final String what = levels.sailing + "/" + levels.construction + " at " + zoom + ", " + v.boat.name + ", spot "
							+ ask[0] + ", stat " + ask[1] + ", open " + ask[2];
						assertEquals(what, Collections.emptyList(), ink.cut);
						assertFalse(what, ink.spoken.isEmpty());
						PanelFrameTest.assertInsideAndClear(what, ink);
						g.dispose();
					}
				}
			}
		}
	}
}
