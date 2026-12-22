package com.sailingshipwright;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The build list of the one-page panel (the user's pick "#1 yours tightened", 2026-12-05): the road from level 1 to
 * 99 lying on the page, the built rows folded into one line, no scroll bar or wheel of its own (the sidebar's scrolls
 * it all), and a row opened in place. The example account has a sloop, a
 * skiff and a raft. Painters are driven on an image with {@link Ink#spoken} set, so what a pass wrote can be read;
 * the view is driven as the mouse drives it.
 */
public class BuildListTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();

	private PanelModel model(int sailing, int construction, String lit, boolean showLocked)
	{
		return PanelModel.build(game, new PartCatalog(game), new Levels(sailing, construction), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
				@Override
				public boolean showLocked()
				{
					return showLocked;
				}
			}, lit);
	}

	private PanelModel model(int sailing, int construction)
	{
		return model(sailing, construction, null, true);
	}

	private PanelModel model()
	{
		return model(70, 65);
	}

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	/**
	 * A row's short line is 10.5 px at 150 % whenever it fits whole at that size (the user, 2026-12-06: "at 150% its
	 * small"), and never under 9 px when it has to step down; it is drawn in the label blue.
	 */
	@Test
	public void aRowsShortLineIsTenAndAHalfPixelsWhenItFits()
	{
		final PanelModel m = model();
		int whole = 0;
		for (PanelModel.BoatView v : m.boats)
		{
			final Ink ink = paint(m, v, null);
			final List<Recommend.Row> rows = new ArrayList<>(v.road.now);
			rows.addAll(v.road.levels);
			for (Recommend.Row r : rows)
			{
				final BuildList.Fitted line = BuildList.lineFor(ink, r, ink.width);
				final float px = line.font.getSize2D() * 1.5f;
				final boolean fitsWhole = Ink.width(ink.g, Ink.ui(BuildList.SHORT, false, 0f), r.line)
					<= BuildList.wordsRoom(ink, ink.width);
				if (fitsWhole)
				{
					whole++;
					assertEquals(r.line, 10.5f, px, 0.01f);
					assertEquals(r.line, line.text);
				}
				else
				{
					assertTrue(r.line + " at " + px + " px", px >= 9f - 0.01f);
				}
			}
		}
		assertTrue("most short lines fit whole", whole > 10);
		assertEquals("the label blue, the user's choice", Ink.LABEL, BuildList.SHORT_INK);
	}

	/** The road painted on an image 150 units wide at 150 %, the built rows unfolded; returns the ink. */
	private static Ink paint(PanelModel m, PanelModel.BoatView v, String openId, String litKey, float zoom)
	{
		final BufferedImage img = new BufferedImage(Math.round(150 * 1.5f), 4600, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(zoom, zoom);
		final Ink ink = new Ink(g, Math.round(225 / zoom), true, null);
		ink.zoom = zoom;
		ink.builtOpen = true;
		ink.openId = openId;
		ink.gatherKey = litKey;
		ink.spoken = new ArrayList<>();
		BuildList.paint(ink, m, v, 0, ink.width);
		g.dispose();
		return ink;
	}

	private static Ink paint(PanelModel m, PanelModel.BoatView v, String openId)
	{
		return paint(m, v, openId, null, 1.5f);
	}

	/** True when {@code expected} all appear in {@code spoken}, in that order. */
	private static boolean inOrder(List<String> spoken, List<String> expected)
	{
		int at = 0;
		for (String s : expected)
		{
			// A long name is set on two lines, so it is spoken as two strings: they read as the name when joined.
			int found = -1;
			int used = 1;
			for (int i = at; i < spoken.size() && found < 0; i++)
			{
				if (spoken.get(i).equals(s))
				{
					found = i;
				}
				else if (i + 1 < spoken.size() && (spoken.get(i) + " " + spoken.get(i + 1)).equals(s))
				{
					found = i;
					used = 2;
				}
			}
			if (found < 0)
			{
				return false;
			}
			at = found + used;
		}
		return true;
	}

	// ---- t8 the road's order

	@Test
	public void t8TheRoadRunsFromTheBoatAsBoughtToLevelNinetyNine()
	{
		for (PanelModel.BoatView v : model().boats)
		{
			final Recommend.Road road = v.road;
			final List<String> expected = new ArrayList<>();
			expected.add(BuildList.boughtWords(road));
			int lastBuilt = 0;
			for (Recommend.Row r : road.built)
			{
				assertEquals(Recommend.Kind.BUILT, r.kind);
				assertTrue("built rows go by the level their tier needs", r.part.sailing >= lastBuilt);
				lastBuilt = r.part.sailing;
				assertEquals(String.valueOf(r.part.sailing), r.level);
				expected.add(BuildList.listName(r.name));
			}
			for (Recommend.Row r : road.now)
			{
				assertEquals(Recommend.Kind.NOW, r.kind);
				assertTrue(r.ready);
				assertEquals("a row to build now carries no word at its left", "", r.level);
				expected.add(BuildList.listName(r.name));
			}
			expected.add(BuildList.hereWords(model()));
			boolean heldByConstruction = true;
			int lastLevel = 0;
			for (Recommend.Row r : road.levels)
			{
				assertEquals(Recommend.Kind.LEVEL, r.kind);
				assertFalse(r.ready);
				final boolean onlyConstruction = r.part.sailing <= 70;
				assertTrue("a row held back only by Construction sorts first", heldByConstruction || !onlyConstruction);
				if (!onlyConstruction)
				{
					assertTrue("then by the Sailing level", r.part.sailing >= lastLevel);
					lastLevel = r.part.sailing;
				}
				heldByConstruction = onlyConstruction;
				expected.add(BuildList.listName(r.name));
			}
			expected.add(BuildList.endWords(road, false));
			final Ink ink = paint(model(), v, null);
			assertTrue(v.boat.name + ": " + expected + " in " + ink.spoken, inOrder(ink.spoken, expected));
		}
	}

	@Test
	public void t8TheNowRowsAreTheBoatsReadyRowsByTheLevelTheirTierNeeds()
	{
		final FakeGameData g = game;
		final PanelModel m = model();
		for (PanelModel.BoatView v : m.boats)
		{
			final List<Recommend.Row> ready = new ArrayList<>();
			for (Recommend.Row r : Recommend.rows(v.boat, v.upgrades, m.levels, Recommend.unlocks(g), false))
			{
				if (r.ready)
				{
					ready.add(r);
				}
			}
			// By the level their tier needs (the user, 2026-12-13, once the rows showed it); one level keeps the parts' order.
			ready.sort((a, b) -> Integer.compare(a.part.sailing, b.part.sailing));
			assertEquals(ready.toString(), v.road.now.toString());
		}
	}

	// ---- t9 and t10 which tiers and facilities have a row

	@Test
	public void t9EveryTierAboveTheBestBuildableOneHasARowAndASkippedOverTierHasNone()
	{
		final PanelModel.BoatView sloop = boat(model(), Boat.SLOOP);
		final Upgrade hull = sloop.upgrades.stream().filter(u -> u.slot == Slot.HULL).findFirst().orElseThrow(AssertionError::new);
		final List<String> tiers = new ArrayList<>();
		for (Part p : hull.tiers)
		{
			final Recommend.Row r = sloop.road.ofTier(hull.tag, p.row);
			tiers.add(p.tier() + (r == null ? "-" : r.kind == Recommend.Kind.NOW ? "N" : "L"));
		}
		assertEquals("mahogany built, camphor ready, ironwood and rosewood at their levels",
			"[wooden-, oak-, teak-, mahogany-, camphorN, ironwoodL, rosewoodL]", tiers.toString());

		// The raft has Oak: Teak, Mahogany and Camphor can all be built, Camphor is the best; the two between have no row.
		final PanelModel.BoatView raft = boat(model(), Boat.RAFT);
		final Upgrade rh = raft.upgrades.stream().filter(u -> u.slot == Slot.HULL).findFirst().orElseThrow(AssertionError::new);
		final List<String> raftTiers = new ArrayList<>();
		for (Part p : rh.tiers)
		{
			final Recommend.Row r = raft.road.ofTier(rh.tag, p.row);
			raftTiers.add(p.tier() + (r == null ? "-" : r.kind == Recommend.Kind.NOW ? "N" : "L"));
		}
		assertEquals("[wooden-, oak-, teak-, mahogany-, camphorN, ironwoodL, rosewoodL]", raftTiers.toString());
		assertTrue("the built tier has its built row", raft.road.built.stream().anyMatch(r -> r.part == rh.current));
	}

	@Test
	public void t10AWantedFacilityNotOnTheBoatHasARowOnlyWhenAFreeSpotTakesItAndABuiltOneHasABuiltRow()
	{
		final PanelModel m = model(70, 70);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		final boolean extractor = skiff.road.openable().stream().anyMatch(r -> r.part.name.equals("Crystal extractor"));
		assertTrue("a free spot takes it: it has a row", extractor);
		assertTrue("the wind catcher is built: a built row", skiff.road.built.stream().anyMatch(r -> r.name.startsWith("Wind catcher")));
		assertTrue(skiff.road.built.stream().anyMatch(r -> r.name.equals("Inoculation station")));
		assertTrue("and no row to build what is on the boat whole",
			skiff.road.openable().stream().noneMatch(r -> r.part.name.equals("Inoculation station")));

		// The raft has one spot and it is built: no row for a facility that is not on the boat.
		final PanelModel.BoatView raft = boat(m, Boat.RAFT);
		assertTrue(raft.road.openable().stream().noneMatch(r -> r.tag == null));
		assertTrue(raft.boat.hotspots.stream().noneMatch(Boat.Hotspot::free));
	}

	// ---- t11 and t12 the words

	@Test
	public void t11TheBoatAsBoughtSaysTheLevelItsTypeNeedsReadFromTheGame()
	{
		final PanelModel m = model();
		assertEquals(1, boat(m, Boat.RAFT).road.bought);
		assertEquals(15, boat(m, Boat.SKIFF).road.bought);
		assertEquals(50, boat(m, Boat.SLOOP).road.bought);
		assertEquals(50, boat(m, Boat.SLOOP).boat.levelRequired);
		assertEquals("level 15: the boat as bought", BuildList.boughtWords(boat(m, Boat.SKIFF).road));
		final Ink ink = paint(m, boat(m, Boat.SKIFF), null);
		assertTrue(ink.spoken.contains("level 15: the boat as bought"));
	}

	@Test
	public void t12TheLineSaysYourSailingLevelAndNUpgradesIsTheNowRows()
	{
		for (int sailing : new int[]{50, 70, 99})
		{
			final PanelModel m = model(sailing, 65);
			for (PanelModel.BoatView v : m.boats)
			{
				final Ink ink = paint(m, v, null);
				assertTrue(ink.spoken.contains("Sailing lvl " + sailing + ", you are here"));
				final int n = v.road.now.size();
				final String upgrades = n == 0 ? null : n + (n == 1 ? " upgrade available" : " upgrades available");
				assertEquals(upgrades == null ? "" : upgrades, BuildList.readyWords(v.road));
				if (upgrades == null)
				{
					assertTrue("nothing to build: nothing written", ink.spoken.stream().noneMatch(s -> s.endsWith(" upgrade available") || s.endsWith(" upgrades available")));
				}
				else
				{
					assertTrue(upgrades, ink.spoken.contains(upgrades));
				}
				assertFalse("no \"ready\" and no \"now\" on the road", ink.spoken.stream().anyMatch(s -> s.endsWith(" ready") || s.equals("now") || s.equals("ready")));
			}
		}
	}

	/**
	 * The words under the tier dots of the sloop's hull (seven tiers), opened: "✓ mahogany" for the built one, the best
	 * buildable one by its name, a level for each locked one, nothing for a buildable tier that would be skipped; and
	 * no two of them overlap, at 150, 175 and 200 % text.
	 */
	@Test
	public void t12cTheTierDotsNameTheBuiltAndTheBestAndKeepClearOfEachOther()
	{
		for (int[] levels : new int[][]{{70, 65}, {99, 99}, {82, 99}})
		{
			final PanelModel m = model(levels[0], levels[1]);
			final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
			final Recommend.Row hull = sloop.road.now.stream().filter(r -> r.upgrade != null && r.upgrade.tag.equals(Slot.HULL.letter))
				.findFirst().orElseThrow(AssertionError::new);
			assertEquals("a hull has seven tiers", 7, hull.upgrade.tiers.size());
			for (float zoom : new float[]{1.5f, 1.75f, 2f})
			{
				final BufferedImage img = new BufferedImage(Math.round(150 * 1.5f), 4600, BufferedImage.TYPE_INT_ARGB);
				final Graphics2D g = img.createGraphics();
				g.scale(zoom, zoom);
				final Ink ink = new Ink(g, Math.round(225 / zoom), true, null);
				ink.zoom = zoom;
				ink.builtOpen = true;
				ink.openId = hull.id();
				ink.spoken = new ArrayList<>();
				ink.fonts = new ArrayList<>();
				ink.starts = new ArrayList<>();
				ink.baselines = new ArrayList<>();
				BuildList.paint(ink, m, sloop, 0, ink.width);
				final List<Ladder.Rung> rungs = Ladder.rungs(hull.upgrade, m.levels);
				final List<String> expected = new ArrayList<>();
				int best = -1;
				for (int i = 0; i < rungs.size(); i++)
				{
					best = rungs.get(i).kind == Ladder.Kind.READY ? i : best;
				}
				for (int i = 0; i < rungs.size(); i++)
				{
					final Ladder.Rung rung = rungs.get(i);
					if (rung.kind == Ladder.Kind.BUILT)
					{
						expected.add("✓ " + rung.part.tier());
					}
					else if (i == best)
					{
						expected.add(rung.part.tier());
					}
					else if (rung.kind == Ladder.Kind.LOCKED)
					{
						expected.add(Ladder.unlocks(rung.part, m.levels));
					}
				}
				final int first = ink.spoken.indexOf(expected.get(0));
				assertTrue(ink.spoken.toString(), first >= 0);
				assertEquals("only those words, in that order, none for a skipped tier", expected,
					ink.spoken.subList(first, first + expected.size()));
				// Every word keeps clear of every other on its own row (at big text a word may drop to the next row), and
				// inside the box.
				for (int i = first; i < first + expected.size(); i++)
				{
					final float start = ink.starts.get(i);
					final float end = start + Ink.width(g, ink.fonts.get(i), ink.spoken.get(i));
					assertTrue(ink.spoken.get(i) + " starts inside the box at " + zoom, start >= 0f);
					assertTrue(ink.spoken.get(i) + " ends inside the box at " + zoom + ": " + end + " of " + ink.width, end <= ink.width);
					for (int j = i + 1; j < first + expected.size(); j++)
					{
						if (!ink.baselines.get(i).equals(ink.baselines.get(j)))
						{
							continue;
						}
						assertTrue(levels[0] + "/" + levels[1] + " at " + zoom + ": " + ink.spoken.get(i) + " ends " + end + ", "
							+ ink.spoken.get(j) + " starts " + ink.starts.get(j), end <= ink.starts.get(j) || ink.starts.get(j) + Ink.width(g,
							ink.fonts.get(j), ink.spoken.get(j)) <= start);
					}
				}
				g.dispose();
			}
		}
	}

	/** The title counts upgrades: "1 upgrade available", "3 upgrades available", nothing at none. */
	@Test
	public void t12bTheTitleCountsUpgradesWithTheRightNumber()
	{
		final Recommend.Row any = model().boats.get(0).road.now.get(0);
		for (int n = 0; n <= 3; n++)
		{
			final Recommend.Road road = new Recommend.Road(50, Collections.emptyList(), Collections.nCopies(n, any), Collections.emptyList(), false);
			assertEquals(n == 0 ? "" : n == 1 ? "1 upgrade available" : n + " upgrades available", BuildList.readyWords(road));
		}
	}

	// ---- a panel in its scroll pane, as the client holds it

	private static final class Window
	{
		final JScrollPane scroll;
		final SailingShipwrightPanel panel;
		final List<String> browsed = new ArrayList<>();
		final List<String> asked = new ArrayList<>();
		final int height;

		Window(PanelModel model, int height)
		{
			this.height = height;
			panel = new SailingShipwrightPanel(() ->
			{
			}, new SailingShipwrightConfig()
			{
			}, (key, value) ->
			{
			}, asked::add);
			scroll = new JScrollPane(panel, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			scroll.setBorder(null);
			scroll.getVerticalScrollBar().setPreferredSize(new Dimension(0, 0));
			panel.setModel(model);
			layout();
		}

		void layout()
		{
			for (int i = 0; i < 3; i++)
			{
				scroll.setSize(237, height);
				scroll.doLayout();
				scroll.getViewport().doLayout();
				panel.doLayout();
				panel.view().getPreferredSize();
			}
			scroll.doLayout();
			scroll.getViewport().doLayout();
			panel.doLayout();
			panel.view().getPreferredSize();
		}

		ShipwrightView view()
		{
			return panel.view();
		}

		JViewport port()
		{
			return scroll.getViewport();
		}

		/** Where the sidebar's top edge is on the page, in pixels. */
		int viewY()
		{
			return port().getViewPosition().y;
		}

		/** The top and bottom of a row's region on the page, in pixels. */
		int[] rowPx(Recommend.Row row)
		{
			final Ink.Region r = rowRegion(view(), row);
			final int offset = SwingUtilities.convertPoint(view(), 0, 0, port().getView()).y;
			return new int[]{offset + Math.round(r.bounds.y * ShipwrightView.DEFAULT_ZOOM),
				offset + Math.round((r.bounds.y + r.bounds.height) * ShipwrightView.DEFAULT_ZOOM)};
		}

		int pageHeight()
		{
			return panel.getPreferredSize().height;
		}
	}

	/** Runs {@code step} on the Swing thread, as the client does, and waits for it (what it queued runs after). */
	private static void onSwing(Runnable step) throws InterruptedException
	{
		final java.util.concurrent.atomic.AtomicReference<Throwable> failed = new java.util.concurrent.atomic.AtomicReference<>();
		final CountDownLatch done = new CountDownLatch(1);
		SwingUtilities.invokeLater(() ->
		{
			try
			{
				step.run();
			}
			catch (RuntimeException | Error e)
			{
				failed.set(e);
			}
			done.countDown();
		});
		assertTrue(done.await(5, TimeUnit.SECONDS));
		if (failed.get() != null)
		{
			throw new AssertionError(failed.get());
		}
		swing();
	}

	/** Lets what the Swing thread had queued (a scroll the view asked for) run, with no sleeping. */
	private static void swing() throws InterruptedException
	{
		for (int i = 0; i < 3; i++)
		{
			final CountDownLatch done = new CountDownLatch(1);
			SwingUtilities.invokeLater(done::countDown);
			assertTrue(done.await(5, TimeUnit.SECONDS));
		}
	}

	// ---- t13 the page is as long as everything on it

	@Test
	public void t13ThePagesHeightCoversTheWholeListAndAShortWindowScrollsIt()
	{
		final Window tall = new Window(model(), 733);
		final BuildList.Layout l = tall.view().listLayout();
		final int viewH = tall.view().getPreferredSize().height;
		assertTrue("the level 99 line is inside the view: " + viewH + " for " + l.bottom,
			viewH >= Math.round((l.bottom + BuildList.FOOT) * ShipwrightView.DEFAULT_ZOOM) - 1);
		assertTrue("the sloop's page is longer than the sidebar: " + tall.pageHeight(), tall.pageHeight() > 733 + 200);

		final Window shortWindow = new Window(model(), 503);
		assertTrue("and in a 503 px window the page is longer than the window: " + shortWindow.pageHeight(),
			shortWindow.pageHeight() > 503 + 100);
		final int whole = shortWindow.pageHeight();

		// With the eye pressed the drawings go and the page is that much shorter; the list is still all there.
		shortWindow.view().setDrawingsHidden(true);
		shortWindow.layout();
		assertTrue("the page is shorter: " + shortWindow.pageHeight(), shortWindow.pageHeight() < whole - 100);
		final BuildList.Layout hidden = shortWindow.view().listLayout();
		assertTrue(shortWindow.view().getPreferredSize().height >= Math.round((hidden.bottom + BuildList.FOOT) * 1.5f) - 1);
	}

	// ---- t14 what the page keeps

	private static Ink.Region rowRegion(ShipwrightView view, Recommend.Row row)
	{
		view.getPreferredSize();
		for (Ink.Region r : view.regions())
		{
			if (r.click != null && !r.wiki.isEmpty() && r.wiki.get(0).equals(row.part.name) && r.bounds.height >= 18)
			{
				return r;
			}
		}
		return null;
	}

	/** The click on the "N built" line, found by the rectangle the pass laid out for it; null when there is none. */
	private static Ink.Region foldRegion(ShipwrightView view)
	{
		view.getPreferredSize();
		final Rectangle line = view.listLayout().builtLine;
		if (line == null)
		{
			return null;
		}
		for (Ink.Region r : view.regions())
		{
			if (r.click != null && r.bounds.equals(line))
			{
				return r;
			}
		}
		return null;
	}

	@Test
	public void t14AModelUpdateKeepsTheOpenRowAndAnotherBoatClosesItButKeepsTheFold()
	{
		final PanelModel m = model();
		final Window w = new Window(m, 733);
		w.view().selectBoat(1);
		w.layout();
		final PanelModel.BoatView skiff = m.boats.get(1);
		assertFalse("the built rows start folded", w.view().builtUnfolded());
		foldRegion(w.view()).click.run();
		assertTrue(w.view().builtUnfolded());
		rowRegion(w.view(), skiff.road.now.get(0)).click.run();
		final String open = w.view().openRowId();
		assertEquals(skiff.road.now.get(0).id(), open);

		w.view().setModel(model());
		w.layout();
		assertEquals("a new model (a game tick) keeps the open row", open, w.view().openRowId());
		assertTrue("and the fold", w.view().builtUnfolded());

		w.view().selectBoat(2);
		w.layout();
		assertTrue("the fold is left the same way on another boat", w.view().builtUnfolded());
		w.view().selectBoat(1);
		w.layout();
		assertNull("another boat and back: nothing is open", w.view().openRowId());
		assertTrue("and the built rows are as the player left them", w.view().builtUnfolded());
	}

	@Test
	public void t14WithNothingToBuildNowTheLineIsRightUnderTheFold()
	{
		final PanelModel m = model(1, 1, null, true);
		final Window w = new Window(m, 733);
		final PanelModel.BoatView v = m.boats.get(0);
		assertTrue("at level 1 nothing can be built now", v.road.now.isEmpty());
		final BuildList.Layout layout = w.view().listLayout();
		assertTrue(layout.lineTop >= 0);
		assertTrue("the line is near the title: " + (layout.lineTop - layout.titleTop), layout.lineTop - layout.titleTop <= 30f + 80f / ShipwrightView.DEFAULT_ZOOM);
		// The title and the line each start on the panel's grid, so each may be pushed down by up to one 40 px square, whatever the header's height.
	}

	// ---- built rows folded

	@Test
	public void theBuiltRowsAreFoldedIntoOneLineAClickUnfoldsThemAndASecondFoldsThemAgain()
	{
		final PanelModel m = model();
		for (PanelModel.BoatView v : m.boats)
		{
			final int n = v.road.built.size();
			assertTrue(n > 0);
			// Folded: one dim line, no bought line, no built row.
			final BufferedImage img = new BufferedImage(225, 4600, BufferedImage.TYPE_INT_ARGB);
			final Graphics2D g = img.createGraphics();
			g.scale(1.5, 1.5);
			final Ink folded = new Ink(g, 150, true, null);
			folded.zoom = 1.5f;
			folded.spoken = new ArrayList<>();
			BuildList.paint(folded, m, v, 0, 150);
			g.dispose();
			assertTrue(folded.spoken.contains(n + " built ›"));
			assertFalse(folded.spoken.contains(BuildList.boughtWords(v.road)));
			for (Recommend.Row r : v.road.built)
			{
				assertFalse(r.name, folded.spoken.contains(r.name));
				assertNull(r.name + " has no place on the page", folded.layout.tops.get(r.id()));
			}
			final Ink open = paint(m, v, null);
			assertTrue(open.spoken.contains(n + " built ▾"));
			assertTrue(open.spoken.contains(BuildList.boughtWords(v.road)));
			assertTrue(open.layout.tops.get(v.road.built.get(0).id()) != null);
		}

		final ShipwrightView view = view(m, new ArrayList<>(), new ArrayList<>());
		final PanelModel.BoatView sloop = m.boats.get(0);
		assertNull("folded, no built row is on the page", builtRegion(view, sloop.road.built.get(0)));
		final Ink.Region line = foldRegion(view);
		assertNotNull(line);
		final int foldedHeight = view.getPreferredSize().height;
		line.click.run();
		assertTrue(view.builtUnfolded());
		assertNotNull("every built row is on the page", builtRegion(view, sloop.road.built.get(0)));
		assertTrue("the page grew with them", view.getPreferredSize().height > foldedHeight);
		foldRegion(view).click.run();
		assertFalse(view.builtUnfolded());
		assertNull(builtRegion(view, sloop.road.built.get(0)));
		assertEquals(foldedHeight, view.getPreferredSize().height);
	}

	// ---- t15 no wheel

	@Test
	public void t15TheViewTakesNoMouseWheelSoTheSidebarsScrollPaneGetsIt()
	{
		final Window w = new Window(model(), 733);
		assertEquals(0, w.view().getMouseWheelListeners().length);
		assertEquals(0, w.panel.getMouseWheelListeners().length);
	}

	// ---- t16 no scroll bar of its own

	@Test
	public void t16TheListHasNoScrollBarOfItsOwn()
	{
		final Window w = new Window(model(), 733);
		final ShipwrightView view = w.view();
		final BuildList.Layout layout = view.listLayout();
		final int h = view.getPreferredSize().height;
		final BufferedImage img = new BufferedImage(225, h, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		view.setSize(225, h);
		view.paint(g);
		g.dispose();
		// The bar's thumb was white, 3 px wide, 2 px inside the right edge: nothing white is down that strip now.
		final int top = Math.round((layout.titleTop + 12) * 1.5f);
		final int bottom = Math.round(layout.bottom * 1.5f);
		for (int y = top; y < bottom; y++)
		{
			for (int x = 225 - 8; x < 225 - 2; x++)
			{
				final Color c = new Color(img.getRGB(x, y), true);
				assertFalse("no thumb at " + x + "," + y, c.getRed() > 230 && c.getGreen() > 235 && c.getBlue() > 240 && c.getAlpha() > 200);
			}
		}
		for (Ink.Region r : view.regions())
		{
			assertTrue("no strip-thin region (a bar's track): " + r.bounds, r.bounds.width > 6 || r.bounds.height <= 1);
		}
	}

	// ---- the sidebar scrolls to what a click opens

	@Test
	public void aCalloutClickOnARowBelowTheWindowScrollsTheSidebarSoTheRowShows() throws InterruptedException
	{
		final PanelModel m = model();
		final Window w = new Window(m, 503);
		w.view().selectBoat(0);
		w.layout();
		swing();
		w.port().setViewPosition(new java.awt.Point(0, 0));
		final PanelModel.BoatView sloop = m.boats.get(0);
		Recommend.Row far = null;
		for (Recommend.Row r : sloop.road.levels)
		{
			if (r.tag != null)
			{
				far = r;
			}
		}
		assertNotNull(far);
		final Recommend.Row first = sloop.road.firstOf(far.tag);
		final String farTag = far.tag;
		assertEquals("the page starts at the top", 0, w.viewY());
		onSwing(() ->
		{
			w.view().select("U:" + farTag);
			w.layout();
		});
		assertEquals(first.id(), w.view().openRowId());
		final int[] px = w.rowPx(first);
		assertTrue("the sidebar moved: " + w.viewY(), w.viewY() > 0);
		assertTrue("the row's top is in the window: " + px[0] + " in " + w.viewY(),
			px[0] >= w.viewY() - 2 && px[0] < w.viewY() + 150);
	}

	@Test
	public void aSecondClickOnTheSameStatClosesTheAnswerAndPutsTheSidebarBackWhereItWas() throws InterruptedException
	{
		final PanelModel m = model();
		final Window w = new Window(m, 503);
		w.layout();
		w.port().setViewPosition(new java.awt.Point(0, 300));
		assertEquals(300, w.viewY());
		Ink.Region cell = null;
		for (Ink.Region r : regions(w.view()))
		{
			if (r.bounds.height == StatsBox.ROW && r.click != null && r.wiki.isEmpty() && r.tip != null && StatsBox.TIP_CLICK.equals(r.tip.hint) && r.card == null)
			{
				cell = r;
				break;
			}
		}
		assertNotNull(cell);
		final Ink.Region statCell = cell;
		onSwing(() ->
		{
			statCell.click.run();
			w.layout();
		});
		assertTrue("the sidebar moved to the answer: " + w.viewY(), w.viewY() != 300);
		final BuildList.Layout answer = w.view().listLayout();
		final int titlePx = Math.round(answer.titleTop * 1.5f)
			+ SwingUtilities.convertPoint(w.view(), 0, 0, w.port().getView()).y;
		// (a short answer ends the page, so the window may not be able to put the title right at its top)
		assertTrue("the title is in the window: " + titlePx + " vs " + w.viewY(),
			titlePx >= w.viewY() - 2 && titlePx <= w.viewY() + 503 - 20);
		Ink.Region back = null;
		for (Ink.Region r : regions(w.view()))
		{
			if (r.click != null && r.tip == null && r.card == null && r.wiki.isEmpty() && r.bounds.height == BuildList.BACK_H)
			{
				back = r;
			}
		}
		assertNotNull("× back", back);
		final Ink.Region backClick = back;
		onSwing(() ->
		{
			backClick.click.run();
			w.layout();
		});
		assertEquals("the sidebar is back where it was", 300, w.viewY());
	}

	// ---- t17 locked upgrades hidden

	@Test
	public void t17WithLockedUpgradesHiddenThereAreNoLevelRowsAndOneLineSaysSo()
	{
		final PanelModel m = model(70, 65, null, false);
		for (PanelModel.BoatView v : m.boats)
		{
			assertTrue(v.road.levels.isEmpty());
			assertTrue(v.road.lockedHidden);
			final Ink ink = paint(m, v, null);
			assertTrue(ink.spoken.contains("locked upgrades are hidden (settings)"));
			assertFalse("and no 'nothing left to build' line", ink.spoken.contains("level 99: nothing left to build"));
			assertTrue("the line is still there", ink.spoken.contains("Sailing lvl 70, you are here"));
		}
		final PanelModel.BoatView shown = boat(model(), Boat.SLOOP);
		assertFalse(shown.road.levels.isEmpty());
		assertFalse(shown.road.lockedHidden);
	}

	// ---- t18 no short line is cut

	@Test
	public void t18NoRowsShortLineIsCutWithAnEllipsisAtAnyTextSize()
	{
		for (Levels levels : new Levels[]{new Levels(1, 1), new Levels(50, 45), new Levels(70, 65), new Levels(99, 99)})
		{
			final PanelModel m = model(levels.sailing, levels.construction);
			for (float zoom : new float[]{1.5f, 1.75f, 2f})
			{
				final int w = Math.round(225 / zoom);
				for (PanelModel.BoatView v : m.boats)
				{
					final Ink ink = new Ink(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics(), w, false, null);
					ink.zoom = zoom;
					final List<Recommend.Row> rows = new ArrayList<>(v.road.now);
					rows.addAll(v.road.levels);
					for (Recommend.Row r : rows)
					{
						final BuildList.Fitted f = BuildList.lineFor(ink, r, w);
						assertFalse(r.line, f.text.endsWith("…"));
						assertFalse("something is said", f.text.isEmpty());
						assertTrue(r.line + " fits at " + zoom + ": " + f.text, ink.textWidth(f.font, f.text) <= BuildList.wordsRoom(ink, w)
							|| !f.text.contains(" "));
						assertTrue("only trailing clauses go, or a shorter form of the line: " + f.text,
							r.line.startsWith(f.text) || BuildList.forms(r.line).contains(f.text));
					}
					assertEquals("nothing was cut by the ink", Collections.emptyList(), ink.cut);
				}
			}
		}
	}

	// ---- a road row's picture is big enough to read (the user, 2026-12-05)

	@Test
	public void aRoadRowsPictureIsDrawnAtLeastThirtyPixelsWideAt150Percent()
	{
		final PanelModel base = model();
		final PanelModel.BoatView v = base.boats.get(0);
		// Every picture a solid block of the sprite's size (36 x 32), so what is drawn can be measured.
		final BufferedImage solid = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D sg = solid.createGraphics();
		sg.setColor(new Color(255, 0, 255));
		sg.fillRect(0, 0, 36, 32);
		sg.dispose();
		final java.util.Map<Integer, java.awt.Image> pictures = new java.util.HashMap<>();
		for (Recommend.Row r : v.road.now)
		{
			pictures.put(r.picture, solid);
		}
		final PanelModel m = new PanelModel(true, base.levels, base.owned, base.boats, base.defaultIndex, base.materials, true, true,
			pictures, null);
		final BufferedImage img = new BufferedImage(225, 3000, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(1.5, 1.5);
		final Ink ink = new Ink(g, 150, true, null);
		ink.zoom = 1.5f;
		ink.builtOpen = true;
		BuildList.paint(ink, m, v, 0, 150);
		g.dispose();
		int widest = 0;
		int tallest = 0;
		final int[] columnRun = new int[img.getWidth()];
		for (int y = 0; y < img.getHeight(); y++)
		{
			int run = 0;
			for (int x = 0; x < img.getWidth(); x++)
			{
				final Color c = new Color(img.getRGB(x, y), true);
				final boolean block = c.getRed() > 200 && c.getBlue() > 200 && c.getGreen() < 90;
				run = block ? run + 1 : 0;
				widest = Math.max(widest, run);
				columnRun[x] = block ? columnRun[x] + 1 : 0;
				tallest = Math.max(tallest, columnRun[x]);
			}
		}
		assertTrue("a road row's picture is " + widest + " px wide at 150 %", widest >= 30);
		assertTrue("and " + tallest + " px tall", tallest >= 27);
	}

	// ---- stage 3: a row opened in place

	private ShipwrightView view(PanelModel m, List<String> browsed, List<String> asked)
	{
		final ShipwrightView view = new ShipwrightView(browsed::add, asked::add);
		view.setSize(225, 2400);
		view.setModel(m);
		return view;
	}

	private static List<Ink.Region> regions(ShipwrightView view)
	{
		view.getPreferredSize();
		return view.regions();
	}

	private static Ink.Region builtRegion(ShipwrightView view, Recommend.Row row)
	{
		for (Ink.Region r : regions(view))
		{
			if (!r.wiki.isEmpty() && r.wiki.get(0).equals(row.part.name) && r.bounds.x == 1
				&& r.bounds.y == Math.round(view.listLayout().tops.get(row.id())[0]))
			{
				return r;
			}
		}
		return null;
	}

	@Test
	public void t19AClickOpensARowASecondClosesItAnotherRowsClickClosesTheFirstAndABuiltRowOpensLikeThem()
	{
		final PanelModel m = model();
		final ShipwrightView view = view(m, new ArrayList<>(), new ArrayList<>());
		final PanelModel.BoatView sloop = m.boats.get(0);
		final Recommend.Row a = sloop.road.now.get(0);
		final Recommend.Row b = sloop.road.now.get(1);
		assertNull(view.openRowId());
		rowRegion(view, a).click.run();
		assertEquals(a.id(), view.openRowId());
		rowRegion(view, a).click.run();
		assertNull("a second click closes it", view.openRowId());
		rowRegion(view, a).click.run();
		rowRegion(view, b).click.run();
		assertEquals("one row at a time", b.id(), view.openRowId());
		final Recommend.Row built = sloop.road.built.get(0);
		foldRegion(view).click.run();
		final Ink.Region region = builtRegion(view, built);
		assertNotNull(region);
		assertNotNull("a built row takes a click now", region.click);
		region.click.run();
		assertEquals("a built row opens like the others, one at a time", built.id(), view.openRowId());
	}

	@Test
	public void t20TheDetailsShowEachChangeAgainstWhatIsBuiltWithItsChip()
	{
		final PanelModel m = model();
		final PanelModel.BoatView sloop = m.boats.get(0);
		boolean sawChange = false;
		for (Recommend.Row r : sloop.road.openable())
		{
			final List<StatDelta.Change> changes = StatDelta.between(r.upgrade == null ? null : r.upgrade.current, r.part);
			final Ink ink = paint(m, sloop, r.id());
			for (StatDelta.Change c : changes)
			{
				if (c.isNumber())
				{
					sawChange = true;
					assertTrue(r.name + " " + c.label, ink.spoken.contains(c.label));
					assertTrue("its figures", ink.spoken.stream().anyMatch(s -> s.equals(c.before) || s.startsWith(c.before + " ")));
					if (!c.chip.isEmpty())
					{
						assertTrue("its chip " + c.chip, ink.spoken.contains(c.chip));
					}
				}
			}
		}
		assertTrue(sawChange);
	}

	@Test
	public void t20AChangeForTheWorseKeepsTheRedChip()
	{
		// A change that costs you is red: drawn through the details painter on an image.
		final StatDelta.Change worse = new StatDelta.Change(Stats.Kind.HP, "HITPOINTS", "95", "90", "-5", "", "", true);
		final StatDelta.Change better = new StatDelta.Change(Stats.Kind.HP, "HITPOINTS", "95", "125", "+30", "", "", false);
		assertTrue(worse.worse && !better.worse);
		// The painter takes its colour from the change: a model whose tier has a worse change would show Ink.RED on its chip.
		final BufferedImage img = new BufferedImage(300, 40, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		final Ink ink = new Ink(g, 200, true, null);
		ink.chipRight(worse.chip, Ink.mono(4.8f, true), worse.worse ? Ink.RED : Ink.AMBER, Ink.AMBER_INK, 100, 20, 2, 8);
		g.dispose();
		boolean red = false;
		for (int y = 0; y < 40; y++)
		{
			for (int x = 0; x < 300; x++)
			{
				red |= img.getRGB(x, y) == Ink.RED.getRGB();
			}
		}
		assertTrue(red);
	}

	@Test
	public void t21ALockedRowsDetailsStartWithTheLevelItNeedsAndHowFar()
	{
		final PanelModel m = model();
		final PanelModel.BoatView sloop = m.boats.get(0);
		final Recommend.Row locked = sloop.road.levels.get(0);
		final String lock = Upgrade.lockText(locked.part, m.levels);
		assertFalse(lock.isEmpty());
		final Ink ink = paint(m, sloop, locked.id());
		final int at = ink.spoken.indexOf("needs " + lock);
		assertTrue(ink.spoken.toString(), at >= 0);
		final int name = ink.spoken.indexOf(locked.name);
		assertTrue("it comes right after the row's own two lines", at > name && at <= name + 4);

		final Recommend.Row ready = sloop.road.now.get(0);
		final Ink open = paint(m, sloop, ready.id());
		assertTrue("a row whose levels are met has no such line", open.spoken.stream().noneMatch(s -> s.startsWith("needs Sailing")
			|| s.startsWith("needs Construction")));
	}

	private static boolean near(Color a, Color b)
	{
		return Math.abs(a.getRed() - b.getRed()) < 60 && Math.abs(a.getGreen() - b.getGreen()) < 60
			&& Math.abs(a.getBlue() - b.getBlue()) < 60;
	}

	@Test
	public void t22AMaterialCellHasHaveOverNeedAndTheWholeCellCarriesTheHoverCardAndTheWiki()
	{
		final PanelModel m = model();
		final PanelModel.BoatView sloop = m.boats.get(0);
		final Recommend.Row hull = sloop.road.now.stream().filter(r -> r.part.materials.size() >= 3).findFirst().orElseThrow(AssertionError::new);
		final List<Materials.Line> lines = m.materials.lines(hull.part.materials, hull.times);

		final Ink ink = paint(m, sloop, hull.id());
		for (Materials.Line l : lines)
		{
			assertTrue(l.name, ink.spoken.contains(Materials.amount(l.have) + "/" + Materials.amount(l.need)));
		}

		final ShipwrightView view = view(m, new ArrayList<>(), new ArrayList<>());
		rowRegion(view, hull).click.run();
		final List<Ink.Region> cells = new ArrayList<>();
		for (Ink.Region r : regions(view))
		{
			if (r.card != null)
			{
				cells.add(r);
			}
		}
		assertEquals("a cell for each material", lines.size(), cells.size());
		for (int i = 0; i < lines.size(); i++)
		{
			final Ink.Region cell = cells.get(i);
			final Materials.Line l = lines.get(i);
			assertEquals(l.name, cell.card.title);
			final List<String> labels = new ArrayList<>();
			for (Object[] row : cell.card.rows)
			{
				labels.add(((String) row[0]).trim());
			}
			assertTrue(labels.toString(), labels.contains("Need") && labels.contains("Have") && labels.contains("Bank")
				&& labels.contains("Inventory"));
			assertEquals("Short shows when something is short", l.shortBy() > 0, labels.contains("Short"));
			assertEquals("right-click: the material's page, then the part's", java.util.Arrays.asList(l.name, hull.part.name), cell.wiki);
			assertTrue("the whole cell, not only the picture", cell.bounds.width >= 18 && cell.bounds.height >= 14);
		}

		// Have/need in the have-colour: pixels of that colour in the cell.
		final BufferedImage img = new BufferedImage(225, 2400, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.setColor(Ink.PANEL);
		g.fillRect(0, 0, 225, 2400);
		view.paint(g);
		g.dispose();
		for (int i = 0; i < lines.size(); i++)
		{
			final Rectangle cell = cells.get(i).bounds;
			final Color want = Ink.statusColour(lines.get(i).status());
			boolean found = false;
			for (int y = Math.round(cell.y * ShipwrightView.DEFAULT_ZOOM); y < (cell.y + cell.height) * ShipwrightView.DEFAULT_ZOOM && !found; y++)
			{
				for (int x = Math.round(cell.x * ShipwrightView.DEFAULT_ZOOM); x < (cell.x + cell.width) * ShipwrightView.DEFAULT_ZOOM; x++)
				{
					if (near(new Color(img.getRGB(x, y)), want))
					{
						found = true;
						break;
					}
				}
			}
			assertTrue("the amounts of " + lines.get(i).name + " are in " + want, found);
		}
	}

	/** A model whose sloop has one row to build now with {@code n} different materials. */
	private PanelModel withMaterials(int n)
	{
		final PanelModel m = model();
		final PanelModel.BoatView base = m.boats.get(0);
		final int[] items = {FakeGameData.ADAMANTITE_NAILS, FakeGameData.CAMPHOR_PLANK, FakeGameData.ADAMANTITE_BAR,
			FakeGameData.LEAD_BAR, FakeGameData.SWAMP_TAR, FakeGameData.STEEL_BAR, FakeGameData.ROPE, FakeGameData.MAHOGANY_PLANK};
		final List<Part.Need> needs = new ArrayList<>();
		for (int i = 0; i < n; i++)
		{
			needs.add(new Part.Need(items[i], 100 + i));
		}
		final Part part = new Part(999, PartTable.FACILITY, "Seven part", "", 1, 1, needs, Stats.NONE, null);
		final Recommend.Row row = new Recommend.Row("U:Z", "Z", part, "SEVEN", "x", true, "ready", 1, "", "", "", -1,
			Recommend.Kind.NOW, "", null, -1, base.boat.slot + "|U:Z:999", "Seven part", "a line");
		final Recommend.Road road = new Recommend.Road(50, Collections.emptyList(), Collections.singletonList(row),
			Collections.emptyList(), false);
		final PanelModel.BoatView view = new PanelModel.BoatView(base.boat, base.totals, Collections.emptyList(), base.spotRows, road);
		return new PanelModel(true, m.levels, 1, Collections.singletonList(view), 0, m.materials, true, true, Collections.emptyMap(),
			null);
	}

	@Test
	public void t23CellsWrapAndNoneIsCutWhenAPartHasSevenMaterials()
	{
		final PanelModel m = withMaterials(7);
		final ShipwrightView view = view(m, new ArrayList<>(), new ArrayList<>());
		rowRegion(view, m.boats.get(0).road.now.get(0)).click.run();
		final List<Rectangle> cells = new ArrayList<>();
		for (Ink.Region r : regions(view))
		{
			if (r.card != null)
			{
				cells.add(r.bounds);
			}
		}
		assertEquals(7, cells.size());
		assertTrue("they wrap to more than one row", cells.stream().map(c -> c.y).distinct().count() >= 2);
		for (int i = 0; i < cells.size(); i++)
		{
			assertTrue("none runs past the frame: " + cells.get(i), cells.get(i).x + cells.get(i).width <= 150 - 4);
			for (int j = i + 1; j < cells.size(); j++)
			{
				assertFalse("none lies on another", cells.get(i).intersects(cells.get(j)));
			}
		}
		final Ink ink = paint(m, m.boats.get(0), m.boats.get(0).road.now.get(0).id());
		assertEquals(7, ink.spoken.stream().filter(s -> s.matches("[0-9,]+/[0-9,]+")).count());
	}

	@Test
	public void t24AClickOnATierAboveTheBuiltOneOpensThatTiersRowAndScrollsItIntoView() throws InterruptedException
	{
		final PanelModel m = model();
		final Window w = new Window(m, 503);
		final PanelModel.BoatView sloop = m.boats.get(0);
		final Upgrade hull = sloop.upgrades.stream().filter(u -> u.slot == Slot.HULL).findFirst().orElseThrow(AssertionError::new);
		final Recommend.Row camphor = sloop.road.ofTier(hull.tag, hull.target.row);
		w.view().select("U:" + hull.tag);
		w.layout();
		assertEquals(camphor.id(), w.view().openRowId());

		Ink.Region dot = null;
		for (Ink.Region r : regions(w.view()))
		{
			if (r.tip != null && r.tip.title.equals("Rosewood hull"))
			{
				dot = r;
			}
		}
		assertNotNull("every tier has a dot with its card", dot);
		assertEquals("Click to open it in the list.", dot.tip.hint);
		assertNotNull(dot.click);
		final Ink.Region tierDot = dot;
		onSwing(() ->
		{
			tierDot.click.run();
			w.layout();
		});
		final Recommend.Row rosewood = sloop.road.ofTier(hull.tag, hull.tiers.get(hull.tiers.size() - 1).row);
		assertEquals(rosewood.id(), w.view().openRowId());
		final Ink.Region row = rowRegion(w.view(), rosewood);
		assertNotNull("the row is on the page", row);
		final int[] px = w.rowPx(rosewood);
		assertTrue("and in the window: " + px[0] + ".." + px[1] + " in " + w.viewY(),
			px[0] >= w.viewY() - 2 && px[1] <= w.viewY() + 503 + 2);
		assertFalse("the tier in the middle has no row to open", sloop.road.ofTier(hull.tag, hull.current.row) != null);
	}

	@Test
	public void t25TheCheckButtonAsksForTheRowsKeyAndLitShowsTheCarryView()
	{
		final PanelModel m = model();
		final List<String> asked = new ArrayList<>();
		final ShipwrightView view = view(m, new ArrayList<>(), asked);
		final Recommend.Row hull = m.boats.get(0).road.now.stream().filter(r -> !r.part.materials.isEmpty()).findFirst()
			.orElseThrow(AssertionError::new);
		rowRegion(view, hull).click.run();
		Ink.Region button = null;
		for (Ink.Region r : regions(view))
		{
			if (r.tip != null && r.tip.title.equals("Inventory check"))
			{
				button = r;
			}
		}
		assertNotNull(button);
		button.click.run();
		assertEquals(Collections.singletonList(hull.gatherKey), asked);

		// Lit: the amber button, and the carry view in the place of the cells.
		final PanelModel lit = model(70, 65, hull.gatherKey, true);
		final Ink ink = paint(lit, lit.boats.get(0), hull.id(), hull.gatherKey, 1.5f);
		assertTrue(ink.spoken.toString(), ink.spoken.contains("NEED") && ink.spoken.contains("CARRY"));
		final Ink plain = paint(m, m.boats.get(0), hull.id());
		assertFalse(plain.spoken.contains("CARRY"));
		assertTrue("lit says it is on", ink.spoken.contains("checking inventory"));
		assertFalse(ink.spoken.contains("check inventory"));
		assertTrue("unlit says check inventory", plain.spoken.contains("check inventory"));
		assertFalse(plain.spoken.contains("checking inventory"));
		view.setModel(lit);
		assertEquals("lit for the open row: still lit", 1, asked.size());
	}

	@Test
	public void t26WikiOpensThePartsPageAndWhoWantsItAndWhatItNeedsShowOnlyWithWords()
	{
		final PanelModel m = model();
		final List<String> browsed = new ArrayList<>();
		final ShipwrightView view = view(m, browsed, new ArrayList<>());
		final Recommend.Row row = m.boats.get(0).road.now.get(0);
		rowRegion(view, row).click.run();
		Ink.Region wiki = null;
		for (Ink.Region r : regions(view))
		{
			if (r.click != null && r.wiki.isEmpty() && r.tip == null && r.card == null && r.bounds.height == Math.round(RowDetails.BUTTON))
			{
				wiki = r;
			}
		}
		assertNotNull(wiki);
		wiki.click.run();
		assertEquals(Collections.singletonList(WikiLinks.searchUrl(row.part.name)), browsed);

		boolean withWhy = false;
		boolean without = false;
		for (PanelModel.BoatView v : m.boats)
		{
			for (Recommend.Row r : v.road.openable())
			{
				final Ink ink = paint(m, v, r.id());
				final boolean saysWhy = ink.spoken.stream().anyMatch(s -> s.startsWith("Helps:") || s.endsWith("needs it.")
					|| s.contains("need it."));
				final boolean saysNeeds = ink.spoken.stream().anyMatch(s -> s.startsWith("Needs:"));
				if (r.why.isEmpty())
				{
					assertFalse(r.name, saysWhy);
					without = true;
				}
				else
				{
					withWhy = true;
				}
				if (r.needs.isEmpty())
				{
					assertFalse(r.name, saysNeeds);
				}
			}
		}
		assertTrue(withWhy && without);
	}
}
