package com.sailingshipwright;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import static org.junit.Assert.assertTrue;

/**
 * The build list's "Suggested | All" switch (the user's pick "C", 2026-12-12): All lists everything that fits the boat,
 * the built rows open, with the facilities the free spots take marked "optional", and the page opens with the "you are
 * here" line a third of the way down the window (a quarter in a short one).
 */
public class ListAllTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();

	private PanelModel model(boolean showLocked)
	{
		return PanelModel.build(game, new PartCatalog(game), new Levels(70, 65), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
				@Override
				public boolean showLocked()
				{
					return showLocked;
				}
			}, null);
	}

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	private static List<Recommend.Row> optional(Recommend.Road road)
	{
		final List<Recommend.Row> out = new ArrayList<>();
		for (Recommend.Row r : road.openable())
		{
			if (r.optional)
			{
				out.add(r);
			}
		}
		return out;
	}

	// ---- the data

	@Test
	public void allListsTheFacilitiesTheFreeSpotsTakeThatAreNotOnTheBoat()
	{
		final PanelModel m = model(true);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		final List<Recommend.Row> optional = optional(skiff.allRoad);
		assertFalse("the skiff has optional facilities in All", optional.isEmpty());
		assertTrue("Suggested has none", optional(skiff.road).isEmpty());
		final Set<String> nowFamilies = new HashSet<>();
		for (Recommend.Row r : optional)
		{
			assertTrue(r.name, r.tag == null && r.hotspot >= 0);
			assertTrue("a spot that is free: " + r.name, skiff.boat.hotspots.stream().anyMatch(h -> h.index == r.hotspot && h.free()
				&& h.options.contains(r.part)));
			assertEquals("not on the boat: " + r.name, 0, skiff.boat.built(r.part.family()));
			assertEquals(PanelModel.key(skiff.boat, r.hotspot, r.part), r.gatherKey);
			if (r.kind == Recommend.Kind.NOW)
			{
				assertTrue("one row to build now per kind: " + r.name, nowFamilies.add(r.part.family()));
			}
		}
		for (PanelModel.BoatView v : m.boats)
		{
			final Set<String> ids = new HashSet<>();
			for (Recommend.Row r : v.allRoad.built)
			{
				assertTrue(r.id(), ids.add("b" + r.id()));
			}
			for (Recommend.Row r : v.allRoad.openable())
			{
				assertTrue("unique: " + r.id(), ids.add(r.id()));
			}
			assertEquals(v.allRoad.now.size(), v.allRoad.now.stream().filter(r -> r.ready).count());
			for (Recommend.Row r : v.road.openable())
			{
				assertNotNull("All keeps what Suggested has: " + r, v.allRoad.find(r.id()));
			}
			assertTrue(v.allRoad.now.size() >= v.road.now.size());
		}
	}

	@Test
	public void aKindWithTiersGetsItsLaterTiersAsLevelRowsAndNoTwoOfAGroupAreBuiltNow()
	{
		final PanelModel m = model(true);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		for (Recommend.Row now : skiff.allRoad.now)
		{
			if (now.tag != null)
			{
				continue;
			}
			for (Recommend.Row later : skiff.allRoad.levels)
			{
				if (later.tag == null && later.part.family().equals(now.part.family()))
				{
					assertTrue(now.part.name + " then " + later.part.name, later.part.sailing >= now.part.sailing);
					assertEquals(now.optional, later.optional);
				}
			}
		}
	}

	@Test
	public void withLockedUpgradesHiddenAllHasNoLevelRows()
	{
		final PanelModel.BoatView skiff = boat(model(false), Boat.SKIFF);
		assertTrue(skiff.allRoad.levels.isEmpty());
		assertTrue(skiff.allRoad.lockedHidden);
	}

	@Test
	public void theCountIsTheNowRowsOfTheModeInForce()
	{
		final PanelModel m = model(true);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		final int n = skiff.allRoad.now.size();
		assertEquals(n + (n == 1 ? " upgrade available" : " upgrades available"), BuildList.readyWords(skiff.allRoad));
	}

	// ---- the look

	@Test
	public void anOptionalRowsShortLineHasNoOptionalWordAndItsNameIsInDimGrey()
	{
		final PanelModel m = model(true);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		final Recommend.Row r = optional(skiff.allRoad).get(0);
		final BufferedImage img = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		final Ink ink = new Ink(g, 142, false, null);
		final BuildList.Fitted line = BuildList.lineFor(ink, r, ink.width);
		g.dispose();
		assertFalse(line.text, line.text.startsWith("optional"));
		assertEquals(new java.awt.Color(150, 165, 185), BuildList.OPTIONAL_INK);
	}

	/** A pass of the whole list at a zoom, in All, the built rows open; returns what it said and the ink. */
	private Ink paintAll(PanelModel m, PanelModel.BoatView v, float zoom, boolean all)
	{
		final BufferedImage img = new BufferedImage(Math.round(225 * zoom / 1.5f), 6000, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(zoom, zoom);
		final Ink ink = new Ink(g, Math.round(225 / 1.5f * 1.5f / zoom), true, null);
		ink.zoom = zoom;
		ink.listAll = all;
		ink.builtOpen = all;
		ink.spoken = new ArrayList<>();
		ink.starts = new ArrayList<>();
		ink.fonts = new ArrayList<>();
		BuildList.paint(ink, m, v, 0, ink.width);
		g.dispose();
		return ink;
	}

	@Test
	public void theSwitchTheCountAndTheOptionalRowsAreNeverCutAtAnyTextSize()
	{
		final PanelModel m = model(true);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		for (float zoom : new float[]{1.5f, 1.75f, 2.0f})
		{
			for (boolean all : new boolean[]{false, true})
			{
				final Ink ink = paintAll(m, skiff, zoom, all);
				assertTrue("nothing cut with an ellipsis at " + zoom, ink.cut.isEmpty());
				for (int i = 0; i < ink.spoken.size(); i++)
				{
					assertFalse(ink.spoken.get(i), ink.spoken.get(i).contains("…"));
					assertTrue(ink.spoken.get(i) + " at " + zoom + ": " + ink.fonts.get(i).getSize2D() * zoom,
						zoom < 1.5f || ink.fonts.get(i).getSize2D() * zoom >= 8.9f || ink.spoken.get(i).length() <= 1);
				}
				assertTrue(ink.spoken.contains(BuildList.SUGGESTED));
				assertTrue(ink.spoken.contains(BuildList.ALL));
				assertEquals(all, ink.spoken.contains(BuildList.OPTIONAL_KEY));
				final String count = BuildList.readyWords(skiff.roadFor(all));
				assertTrue("the count " + count + " at " + zoom, ink.spoken.contains(count));
				// Everything said keeps inside the panel's width.
				for (int i = 0; i < ink.spoken.size(); i++)
				{
					final float right = ink.starts.get(i) + Ink.width(ink.g, ink.fonts.get(i), ink.spoken.get(i));
					assertTrue(ink.spoken.get(i) + " ends at " + right + " of " + ink.width, right <= ink.width + 0.5f);
				}
			}
		}
	}

	// ---- short lines are whole (the lead, 2026-12-12)

	private static String joined(BuildList.Fitted f)
	{
		return String.join(" ", f.lines);
	}

	@Test
	public void anOptionalRowsLineIsOneOfItsFormsOnOneLineAt175AndWholeWhenItWrapsAt200()
	{
		final PanelModel m = model(true);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		final Ink ink = paintAll(m, skiff, 1.75f, true);
		for (Recommend.Row r : optional(skiff.allRoad))
		{
			final BuildList.Fitted f = BuildList.lineFor(ink, r, ink.width);
			assertEquals(r.name + ": " + f.lines, 1, f.lines.size());
			assertTrue(r.name + ": " + f.text, BuildList.forms(r.line).contains(f.text));
		}
		final Ink wide = paintAll(m, skiff, 2.0f, true);
		for (Recommend.Row r : optional(skiff.allRoad))
		{
			final BuildList.Fitted f = BuildList.lineFor(wide, r, wide.width);
			assertTrue(r.name + ": " + f.lines, f.lines.size() <= BuildList.MOST_LINES);
			if (f.lines.size() > 1)
			{
				assertTrue(r.name + " is its first clause whole: " + joined(f), r.line.startsWith(joined(f)));
			}
		}
	}

	@Test
	public void noShortLineEndsOnAWordThatCannotEndAPhraseAtAnyTextSize()
	{
		final PanelModel m = model(true);
		for (float zoom : new float[]{1.5f, 1.75f, 2.0f})
		{
			for (PanelModel.BoatView v : m.boats)
			{
				final Ink ink = paintAll(m, v, zoom, true);
				final List<Recommend.Row> rows = new ArrayList<>(v.allRoad.now);
				rows.addAll(v.allRoad.levels);
				for (Recommend.Row r : rows)
				{
					final BuildList.Fitted f = BuildList.lineFor(ink, r, ink.width);
					assertFalse(zoom + ": " + f.lines, BuildList.dangles(f.lines.get(f.lines.size() - 1)));
					assertTrue(f.lines.size() <= BuildList.MOST_LINES);
				}
			}
		}
	}

	@Test
	public void theRowUnderATwoLineRowIsNotOverlappedAndItsDetailsStartUnderIt()
	{
		final PanelModel m = model(true);
		final PanelModel.BoatView skiff = boat(m, Boat.SKIFF);
		for (float zoom : new float[]{1.5f, 1.75f, 2.0f})
		{
			final Ink ink = paintAll(m, skiff, zoom, true);
			final List<float[]> tops = new ArrayList<>();
			int two = 0;
			final List<Recommend.Row> rows = new ArrayList<>(skiff.allRoad.now);
			rows.addAll(skiff.allRoad.levels);
			for (Recommend.Row r : rows)
			{
				final float[] t = ink.layout.tops.get(r.id());
				assertNotNull(r.id(), t);
				tops.add(t);
				final boolean wraps = BuildList.lineFor(ink, r, ink.width).lines.size() > 1
					|| BuildList.rowNamed(ink, r.name, BuildList.NAME, BuildList.wordsRoom(ink, ink.width)).lines.size() > 1;
				two += wraps ? 1 : 0;
				assertEquals(r.name, BuildList.cell(ink) * (wraps ? 2 : 1), t[1], 0.01f);
							}
			tops.sort((x, y) -> Float.compare(x[0], y[0]));
			for (int i = 0; i + 1 < tops.size(); i++)
			{
				assertTrue("rows meet but do not overlap", tops.get(i + 1)[0] >= tops.get(i)[0] + tops.get(i)[1] - 0.01f);
			}
			if (zoom == 2.0f)
			{
				assertTrue(two > 0);
			}
			else if (zoom == 1.75f)
			{
				assertEquals("one line each at 175 %", 0, two);
			}
		}
	}

	// ---- the view

	private static final class Window
	{
		final JScrollPane scroll;
		final SailingShipwrightPanel panel;
		final List<Object[]> written = new ArrayList<>();
		final int height;

		Window(PanelModel model, int height, boolean all)
		{
			this(model, height, all, false, true);
		}

		Window(PanelModel model, int height, boolean all, boolean openSuggested, boolean openAll)
		{
			this.height = height;
			panel = new SailingShipwrightPanel(() ->
			{
			}, new SailingShipwrightConfig()
			{
				@Override
				public boolean listAll()
				{
					return all;
				}

				@Override
				public boolean builtOpenSuggested()
				{
					return openSuggested;
				}

				@Override
				public boolean builtOpenAll()
				{
					return openAll;
				}
			}, (key, value) -> written.add(new Object[]{key, value}), k ->
			{
			});
			scroll = new JScrollPane(panel, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			scroll.setBorder(null);
			scroll.getVerticalScrollBar().setPreferredSize(new Dimension(0, 0));
			panel.setModel(model);
			layout();
		}

		void layout()
		{
			for (int i = 0; i < 4; i++)
			{
				scroll.setSize(237, height);
				scroll.doLayout();
				scroll.getViewport().doLayout();
				panel.doLayout();
				panel.view().getPreferredSize();
			}
		}

		JViewport port()
		{
			return scroll.getViewport();
		}

		/** Where the "you are here" line's top sits in the window, in pixels. */
		int lineInWindow()
		{
			final int offset = SwingUtilities.convertPoint(panel.view(), 0, 0, port().getView()).y;
			return offset + Math.round(panel.view().listLayout().lineTop * ShipwrightView.DEFAULT_ZOOM) - port().getViewPosition().y;
		}
	}

	/** A window built on the Swing thread, as the client does, so what the view queues runs after it is laid out. */
	private static Window window(PanelModel model, int height, boolean all) throws InterruptedException
	{
		final Window[] made = new Window[1];
		onSwing(() -> made[0] = new Window(model, height, all));
		return made[0];
	}

	private static void swing() throws InterruptedException
	{
		for (int i = 0; i < 3; i++)
		{
			final CountDownLatch done = new CountDownLatch(1);
			SwingUtilities.invokeLater(done::countDown);
			assertTrue(done.await(5, TimeUnit.SECONDS));
		}
	}

	private static void onSwing(Runnable step) throws InterruptedException
	{
		final CountDownLatch done = new CountDownLatch(1);
		SwingUtilities.invokeLater(() ->
		{
			step.run();
			done.countDown();
		});
		assertTrue(done.await(5, TimeUnit.SECONDS));
		swing();
	}

	@Test
	public void theFoldStartsOpenInAllAndClosedInSuggestedAndTheSwitchWritesTheKey() throws InterruptedException
	{
		final PanelModel m = model(true);
		final Window w = window(m, 733, false);
		swing();
		assertFalse(w.panel.view().builtUnfolded());
		onSwing(() ->
		{
			w.panel.view().setListAll(true);
			w.layout();
		});
		assertTrue("All opens the fold", w.panel.view().builtUnfolded());
		// The player may fold it again.
		final Ink.Region fold = foldRegion(w);
		assertNotNull(fold);
		onSwing(() ->
		{
			fold.click.run();
			w.layout();
		});
		assertFalse(w.panel.view().builtUnfolded());
		assertEquals("how the line was left is stored for All", 1, w.written.size());
		assertEquals(SailingShipwrightConfig.BUILT_OPEN_ALL, w.written.get(0)[0]);
		assertEquals(Boolean.FALSE, w.written.get(0)[1]);
		w.written.clear();
		// The switch's cells are buttons with tips; a press on "Suggested" while All is in force flips it back and writes it.
		onSwing(() -> w.panel.view().setListAll(true));
		final Ink.Region toSuggested = tipRegion(w, BuildList.TIP_SUGGESTED);
		assertNotNull(toSuggested);
		onSwing(() ->
		{
			toSuggested.click.run();
			w.layout();
		});
		assertFalse(w.panel.view().builtUnfolded());
		assertEquals(1, w.written.size());
		assertEquals(SailingShipwrightConfig.LIST_ALL, w.written.get(0)[0]);
		assertEquals(Boolean.FALSE, w.written.get(0)[1]);
		final Ink.Region toAll = tipRegion(w, BuildList.TIP_ALL);
		assertNotNull(toAll);
		onSwing(() ->
		{
			toAll.click.run();
			w.layout();
		});
		assertFalse("All is as the player left it", w.panel.view().builtUnfolded());
		assertEquals(Boolean.TRUE, w.written.get(1)[1]);
	}

	@Test
	public void aNewPanelStartsWithTheFoldAsItWasLeftInEachMode() throws InterruptedException
	{
		final Window[] made = new Window[2];
		onSwing(() ->
		{
			made[0] = new Window(model(true), 733, false, true, false);
			made[1] = new Window(model(true), 733, true, true, false);
		});
		assertTrue("left open in Suggested", made[0].panel.view().builtUnfolded());
		assertFalse("left folded in All", made[1].panel.view().builtUnfolded());
		// "Reset to default" puts the stored choices back, and the panel follows.
		onSwing(() ->
		{
			made[0].panel.setBuiltKept(false, true);
			made[1].panel.setBuiltKept(false, true);
		});
		assertFalse(made[0].panel.view().builtUnfolded());
		assertTrue(made[1].panel.view().builtUnfolded());
		assertTrue("following the settings writes nothing", made[0].written.isEmpty() && made[1].written.isEmpty());
	}

	@Test
	public void aPanelStartedWithTheSettingOnShowsAllAtOnce() throws InterruptedException
	{
		final Window w = window(model(true), 733, true);
		swing();
		assertTrue(w.panel.view().builtUnfolded());
	}

	private static Ink.Region foldRegion(Window w)
	{
		w.panel.view().getPreferredSize();
		final java.awt.Rectangle line = w.panel.view().listLayout().builtLine;
		for (Ink.Region r : w.panel.view().regions())
		{
			if (line != null && r.bounds.equals(line) && r.click != null)
			{
				return r;
			}
		}
		return null;
	}

	private static Ink.Region tipRegion(Window w, String title)
	{
		w.panel.view().getPreferredSize();
		for (Ink.Region r : w.panel.view().regions())
		{
			if (r.tip != null && r.tip.title.equals(title))
			{
				return r;
			}
		}
		return null;
	}

	// ---- the page stays where the player has it (the user, 2026-12-12)

	@Test
	public void flippingTheSwitchSwitchingBoatsAndAModelUpdateLeaveThePageWhereItIs() throws InterruptedException
	{
		final Window w = window(model(true), 733, false);
		swing();
		assertEquals("the page opens at the top", 0, w.port().getViewPosition().y);
		w.port().setViewPosition(new Point(0, 40));
		onSwing(() -> w.panel.setModel(model(true)));
		assertEquals(40, w.port().getViewPosition().y);
		onSwing(() ->
		{
			w.panel.view().setListAll(true);
			w.layout();
		});
		assertEquals("the switch flips the list in place", 40, w.port().getViewPosition().y);
		onSwing(() ->
		{
			w.panel.view().selectBoat(0);
			w.layout();
		});
		w.port().setViewPosition(new Point(0, 40));
		onSwing(() ->
		{
			w.panel.view().selectBoat(1);
			w.layout();
		});
		assertEquals("another boat: the page stays", 40, w.port().getViewPosition().y);
		// The panel being shown (the tab opened) moves nothing either.
		onSwing(() ->
		{
			w.panel.view().addNotify();
			w.layout();
		});
		assertEquals(40, w.port().getViewPosition().y);
	}
}
