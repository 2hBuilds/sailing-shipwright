package com.sailingshipwright;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The frame of the one-page panel: the default text size, the boat tabs with their eye, the stats box, the legend
 * line and the marks beside the callouts. Painters are driven with an {@link Ink} in measuring mode (and, where a
 * pixel is the evidence, on an image); the panel itself is driven as the mouse drives it.
 */
public class PanelFrameTest
{
	private static PanelModel model(int boats, Levels levels)
	{
		final FakeGameData game = FakeGameData.exampleAccount();
		if (boats == 2)
		{
			game.clearSlot(2);
		}
		if (boats >= 4)
		{
			game.boat(3, Boat.SLOOP, 3, 1, 1, 1, 3, 3, 3, 3);
		}
		if (boats == 5)
		{
			game.boat(4, Boat.SKIFF, 7, 2, 0, 2, 4, 4, 4, 3);
		}
		return PanelModel.build(game, new PartCatalog(game), levels, FakeGameData.exampleHoldings(), new SailingShipwrightConfig()
		{
		}, null);
	}

	private static PanelModel model(int boats)
	{
		return model(boats, new Levels(70, 65));
	}

	private static Ink measuring(int widthPx, float zoom)
	{
		final Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		final Ink ink = new Ink(g, Math.round(widthPx / zoom), false, null);
		ink.zoom = zoom;
		return ink;
	}

	// ---- t1 the default text size and the zoom

	private static SailingShipwrightPanel panel(PanelModel model, List<Object[]> written)
	{
		final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
		{
		}, new SailingShipwrightConfig()
		{
		}, (key, value) -> written.add(new Object[]{key, value}), key ->
		{
		});
		// A short window, as RuneLite holds the panel: the build list's box stays at its minimum, so the page's
		// length follows what is above it.
		final javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(panel, javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setPreferredSize(new java.awt.Dimension(0, 0));
		panel.setModel(model);
		for (int i = 0; i < 3; i++)
		{
			scroll.setSize(237, 300);
			scroll.doLayout();
			scroll.getViewport().doLayout();
			panel.doLayout();
			panel.view().getPreferredSize();
		}
		return panel;
	}

	private static int height(SailingShipwrightPanel panel)
	{
		return panel.view().getPreferredSize().height;
	}

	/** The width of the first stats cell, in layout units: it follows the zoom, the page's width being fixed in pixels. */
	private static int cellWidth(SailingShipwrightPanel panel)
	{
		panel.view().getPreferredSize();
		for (Ink.Region r : panel.view().regions())
		{
			if (r.bounds.height == StatsBox.ROW && r.bounds.x == StatsBox.PAD && r.click != null && r.wiki.isEmpty() && r.tip != null
				&& StatsBox.TIP_CLICK.equals(r.tip.hint) && r.card == null)
			{
				return r.bounds.width;
			}
		}
		throw new AssertionError("no stats cell");
	}

	@Test
	public void t1TheViewsZoomFollowsTheTextSize()
	{
		assertEquals("175 % is the default zoom", 1.75f, ShipwrightView.DEFAULT_ZOOM, 0f);
		final SailingShipwrightPanel panel = panel(model(3), new ArrayList<>());
		final int atDefault = cellWidth(panel);
		panel.setTextSize(100);
		final int small = cellWidth(panel);
		panel.setTextSize(125);
		final int middle = cellWidth(panel);
		panel.setTextSize(150);
		final int large = cellWidth(panel);
		assertTrue("smaller text lays out in more units: " + small + " " + middle + " " + large, small > middle && middle > large);
		panel.setTextSize(175);
		assertEquals("a panel nobody touched is at 175 %", cellWidth(panel), atDefault);
	}

	@Test
	public void t1bTheTextSizeGoesUpToTwoHundredAndNoFurther()
	{
		final SailingShipwrightPanel panel = panel(model(3), new ArrayList<>());
		final int width = panel.view().getWidth();
		panel.setTextSize(200);
		final int at200 = cellWidth(panel);
		// The stats ledger at 200 %: one column or two, each its share of the page's width in layout units (the page is
		// about width / 2.0 units wide when the zoom is 2.0).
		assertTrue("a zoom of 2.0 at 200 %: " + at200, at200 == column(width, 2f, 1) || at200 == column(width, 2f, 2));
		panel.setTextSize(250);
		assertEquals("250 % is held at 200 %", at200, cellWidth(panel));
		panel.setTextSize(1000);
		assertEquals(at200, cellWidth(panel));
		panel.setTextSize(150);
		assertEquals("and back to 150 % is 150 %", column(width, 1.5f, 2), cellWidth(panel));
		panel.setTextSize(50);
		assertEquals("the smallest is 75 %", column(width, 0.75f, 2), cellWidth(panel));
	}

	/** A stats line's width in layout units: the page's width at {@code zoom}, {@code cols} columns to the ledger. */
	private static int column(int width, float zoom, int cols)
	{
		final int page = Math.max(1, Math.round(width / zoom - 1f));
		return Math.round((page - 1f - 2f * StatsBox.PAD) / cols);
	}

	/** The header's own texts at every text size: whole, inside the panel and clear of the support pair and of each other. */
	@Test
	public void t1cTheHeaderFitsThePanelFrom75To200Percent()
	{
		for (int percent : new int[]{75, 100, 125, 150, 175, 200})
		{
			for (int px : new int[]{213, 225})
			{
				for (boolean in : new boolean[]{true, false})
				{
					final PanelModel model = in ? model(3) : PanelModel.LOGGED_OUT;
					final SailingShipwrightPanel panel = panel(model, new ArrayList<>());
					panel.setTextSize(percent);
					SailingShipwrightPanel.Header found = null;
					for (java.awt.Component c : panel.getComponents())
					{
						if (c instanceof SailingShipwrightPanel.Header)
						{
							found = (SailingShipwrightPanel.Header) c;
						}
					}
					assertNotNull(found);
					final SailingShipwrightPanel.Header header = found;
					header.setSize(px, header.getPreferredSize().height);
					header.setSize(px, header.getPreferredSize().height);
					header.record = true;
					final BufferedImage img = new BufferedImage(px, header.getHeight(), BufferedImage.TYPE_INT_ARGB);
					final Graphics2D g = img.createGraphics();
					header.paint(g);
					final Ink ink = header.lastInk;
					assertNotNull(ink);
					// The header is drawn in real pixels, its sizes following the text size from 175 %.
					final float f = percent / 175f;
					final String what = percent + " %, " + px + " px, logged " + (in ? "in" : "out");
					final int pair = ((java.awt.Container) header.getComponent(0)).getPreferredSize().width;
					final float unitsWide = px;
					assertEquals(what, Collections.emptyList(), ink.cut);
					assertFalse(what + ": the header says something", ink.spoken.isEmpty());
					assertInsideAndClear(what, ink);
					for (int i = 0; i < ink.spoken.size(); i++)
					{
						final float end = ink.starts.get(i) + Ink.width(ink.g, ink.fonts.get(i), ink.spoken.get(i).stripTrailing());
						if (ink.baselines.get(i) <= Math.round((22 - 6) * f) + 1f)
						{
							assertTrue(what + ": \"" + ink.spoken.get(i) + "\" keeps clear of the support pair: " + end + " of " + unitsWide
								+ ", pair " + pair, end <= unitsWide - pair + 0.5f);
						}
						assertTrue(what + ": inside the header's height", ink.baselines.get(i) <= header.getHeight() - 1f);
					}
					if (in)
					{
						assertTrue(what + ": the levels and the boats are all there", ink.spoken.contains("SAILING ") && ink.spoken.contains("CONSTR. ")
							&& ink.spoken.contains("3/3"));
					}
					g.dispose();
				}
			}
		}
	}

	// ---- t2 the tabs

	@Test
	public void t2TheOpenTabIsWideAndEveryOtherOpensItsBoat()
	{
		for (int boats = 2; boats <= 5; boats++)
		{
			final PanelModel m = model(boats);
			assertEquals(boats, m.boats.size());
			for (int open = 0; open < boats; open++)
			{
				final Ink ink = measuring(225, 1.5f);
				final List<Integer> opened = new ArrayList<>();
				ink.selectBoat = opened::add;
				BoatTabs.paint(ink, m, m.boats.get(open), false, 2, ink.width);
				final List<Ink.Region> narrow = new ArrayList<>();
				for (Ink.Region r : ink.regions)
				{
					if (r.tip == null && r.bounds.height == BoatTabs.NARROW_H && r.click != null)
					{
						narrow.add(r);
					}
				}
				assertEquals("every other boat has a narrow tab", boats - 1, narrow.size());
				final Rectangle wide = ink.selectedTab;
				assertNotNull(wide);
				for (Ink.Region r : narrow)
				{
					assertEquals(boats == 2 ? BoatTabs.NARROW_TWO : BoatTabs.NARROW_MANY, r.bounds.width);
					assertTrue("the wide tab is wider than any narrow one", wide.width > r.bounds.width);
					r.click.run();
				}
				final List<Integer> expected = new ArrayList<>();
				for (int i = 0; i < boats; i++)
				{
					if (i != open)
					{
						expected.add(i);
					}
				}
				assertEquals("left to right, the tabs are the boats in their own order", expected, opened);
				int before = 0;
				for (Ink.Region r : narrow)
				{
					before += r.bounds.x < wide.x ? 1 : 0;
				}
				assertEquals("the wide tab sits where its boat is in the order", open, before);
			}
		}
	}

	// ---- t3 nothing cut

	@Test
	public void t3NothingIsCutWithAnEllipsisFromOneHundredToTwoHundred()
	{
		for (int boats : new int[]{2, 3, 4, 5})
		{
			final PanelModel m = model(boats);
			for (int percent : new int[]{100, 125, 150, 175, 200})
			{
				for (int px : new int[]{213, 225})
				{
					final float zoom = percent / 100f;
					for (PanelModel.BoatView open : m.boats)
					{
						final Ink ink = measuring(px, zoom);
						BoatTabs.paint(ink, m, open, false, 2, ink.width);
						StatsBox.paint(ink, m, open, 100, ink.width);
						BoatDrawing.legend(ink, 0, 200, ink.width);
						BuildList.paint(ink, m, open, 300, ink.width);
						assertEquals(boats + " boats, " + percent + " %, " + px + " px, " + open.boat.name, Collections.emptyList(),
							ink.cut);
					}
				}
			}
		}
	}

	/** The tabs: two rows from the point the open tab would be under {@link BoatTabs#WIDE_MIN}, one row otherwise. */
	@Test
	public void t3cTheTabsGoOnTwoRowsWhenTheOpenTabWouldBeTooNarrow()
	{
		for (int boats : new int[]{3, 4, 5})
		{
			final PanelModel m = model(boats);
			for (int percent : new int[]{100, 125, 150, 175, 200})
			{
				for (int px : new int[]{213, 225})
				{
					final float zoom = percent / 100f;
					for (PanelModel.BoatView open : m.boats)
					{
						final Ink ink = measuring(px, zoom);
						final List<Integer> opened = new ArrayList<>();
						ink.selectBoat = opened::add;
						final int end = BoatTabs.paint(ink, m, open, false, 2, ink.width);
						final String what = boats + " boats, " + percent + " %, " + px + " px";
						final boolean two = BoatTabs.stacked(boats, ink.width);
						final Rectangle wide = ink.selectedTab;
						assertNotNull(what, wide);
						assertEquals(what, two, wide.y > 2);
						assertTrue(what + ": the open tab has room: " + wide.width, wide.width >= BoatTabs.WIDE_MIN);
						assertEquals(what + ": the tabs end where the open tab does", wide.y + BoatTabs.JOIN, end);
						final List<Rectangle> narrow = new ArrayList<>();
						for (Ink.Region r : ink.regions)
						{
							if (r.tip == null && r.bounds.height == BoatTabs.NARROW_H && r.click != null)
							{
								narrow.add(r.bounds);
								r.click.run();
							}
						}
						assertEquals(what, boats - 1, narrow.size());
						final List<Integer> expected = new ArrayList<>();
						for (int i = 0; i < boats; i++)
						{
							if (m.boats.get(i) != open)
							{
								expected.add(i);
							}
						}
						assertEquals(what + ": the narrow tabs are the other boats in order", expected, opened);
						for (int i = 0; i < narrow.size(); i++)
						{
							assertTrue(what + ": a narrow tab is inside the page", narrow.get(i).x >= 0
								&& narrow.get(i).x + narrow.get(i).width <= ink.width);
							assertFalse(what + ": a narrow tab is clear of the open one", narrow.get(i).intersects(wide));
							for (int j = i + 1; j < narrow.size(); j++)
							{
								assertFalse(what + ": narrow tabs are clear of each other", narrow.get(i).intersects(narrow.get(j)));
							}
						}
					}
				}
			}
		}
	}

	// ---- t3b the smallest type (the user could hardly read the first sizes, 2026-12-05)

	@Test
	public void t3bNoTextOfTheTabsTheStatsBoxTheLegendOrTheRoadIsUnderNinePixelsFrom150To200Percent()
	{
		final java.util.Set<String> kinds = new java.util.HashSet<>(java.util.Arrays.asList("SLOOP", "SKIFF", "RAFT"));
		int checked = 0;
		for (float zoom : new float[]{1.5f, 1.75f, 2f})
		{
			// The page's width in units at the real panel's 213 px, and at the 225 px of the off-client renders.
			for (int units : new int[]{150, Math.round(213 / zoom)})
			{
				for (int boats : new int[]{2, 3, 5})
				{
					final PanelModel m = model(boats);
					for (PanelModel.BoatView open : m.boats)
					{
						for (int variant = 0; variant < 3; variant++)
						{
							final BufferedImage img = new BufferedImage(Math.round(units * zoom), 4000, BufferedImage.TYPE_INT_ARGB);
							final Graphics2D g = img.createGraphics();
							g.scale(zoom, zoom);
							final Ink ink = new Ink(g, units, true, null);
							ink.zoom = zoom;
							ink.builtOpen = true;
							ink.spoken = new ArrayList<>();
							ink.fonts = new ArrayList<>();
							if (variant > 0 && !open.road.now.isEmpty())
							{
								// A row opened in place, and then with its inventory check lit.
								ink.openId = open.road.now.get(0).id();
								ink.gatherKey = variant == 2 ? open.road.now.get(0).gatherKey : null;
							}
							BoatTabs.paint(ink, m, open, false, 2, units);
							StatsBox.paint(ink, m, open, 40, units);
							BoatDrawing.legend(ink, 0, 140, units);
							BuildList.paint(ink, m, open, 170, units);
							g.dispose();
							assertEquals(ink.spoken.size(), ink.fonts.size());
							for (int i = 0; i < ink.spoken.size(); i++)
							{
								final float px = ink.fonts.get(i).getSize2D() * zoom;
								final String said = ink.spoken.get(i);
								checked++;
								if (px >= 9f - 0.01f)
								{
									continue;
								}
								assertTrue(boats + " boats at " + zoom + ": \"" + said + "\" is set at " + px
									+ " px; only a five-boat tab's kind may be under 9", boats >= 3 && kinds.contains(said) && px >= 8f - 0.01f);
							}
						}
					}
				}
			}
		}
		assertTrue("something was checked", checked > 1500);
	}

	// ---- t3d nothing overlaps and everything is inside, 100 to 200 %

	/** Every string a pass wrote is inside {@code 0..width} and clear of every other string on its own baseline. */
	static void assertInsideAndClear(String what, Ink ink)
	{
		final int n = ink.spoken.size();
		assertEquals(n, ink.starts.size());
		assertEquals(n, ink.baselines.size());
		// Measured on the pass's own graphics (its scale is part of the font metrics), without a trailing space.
		final Graphics2D g = ink.g;
		for (int i = 0; i < n; i++)
		{
			final float start = ink.starts.get(i);
			final float end = start + Ink.width(g, ink.fonts.get(i), ink.spoken.get(i).stripTrailing());
			assertTrue(what + ": \"" + ink.spoken.get(i) + "\" starts at " + start, start >= -0.5f);
			assertTrue(what + ": \"" + ink.spoken.get(i) + "\" ends at " + end + " of " + ink.width, end <= ink.width + 0.5f);
			for (int j = i + 1; j < n; j++)
			{
				if (Math.abs(ink.baselines.get(i) - ink.baselines.get(j)) > 0.01f)
				{
					continue;
				}
				final float s2 = ink.starts.get(j);
				final float e2 = s2 + Ink.width(g, ink.fonts.get(j), ink.spoken.get(j).stripTrailing());
				assertTrue(what + ": \"" + ink.spoken.get(i) + "\" (" + start + ".." + end + ") meets \"" + ink.spoken.get(j) + "\" ("
					+ s2 + ".." + e2 + ")", end <= s2 + 0.01f || e2 <= start + 0.01f);
			}
		}
	}

	@Test
	public void t3dNothingOverlapsAndEverythingIsInsideFromOneHundredToTwoHundred()
	{
		for (int boats : new int[]{2, 3, 5})
		{
			final PanelModel m = model(boats);
			for (int percent : new int[]{100, 125, 150, 175, 200})
			{
				final float zoom = percent / 100f;
				for (int px : new int[]{213, 225})
				{
					final int units = Math.round(px / zoom);
					for (PanelModel.BoatView open : m.boats)
					{
						for (int variant = 0; variant < 3; variant++)
						{
							final BufferedImage img = new BufferedImage(px, 4000, BufferedImage.TYPE_INT_ARGB);
							final Graphics2D g = img.createGraphics();
							g.scale(zoom, zoom);
							final Ink ink = new Ink(g, units, true, null);
							ink.zoom = zoom;
							ink.builtOpen = true;
							ink.spoken = new ArrayList<>();
							ink.fonts = new ArrayList<>();
							ink.starts = new ArrayList<>();
							ink.baselines = new ArrayList<>();
							if (variant > 0 && !open.road.now.isEmpty())
							{
								ink.openId = open.road.now.get(0).id();
								ink.gatherKey = variant == 2 ? open.road.now.get(0).gatherKey : null;
							}
							int y = BoatTabs.paint(ink, m, open, false, 2, units) + 4;
							y = BoatDrawing.legend(ink, 0, y, units) + 4;
							y = StatsBox.paint(ink, m, open, y, units) + 4;
							BuildList.paint(ink, m, open, y, units);
							final String what = boats + " boats, " + percent + " %, " + px + " px, " + open.boat.name + ", variant " + variant;
							assertInsideAndClear(what, ink);
							assertEquals(what, Collections.emptyList(), ink.cut);
							g.dispose();
						}
					}
				}
			}
		}
	}

	@Test
	public void t6cTheStatsBoxHasThreeColumnsWhereTheyFitAndTwoWhereTheyDoNot()
	{
		final PanelModel m = model(3);
		for (int percent : new int[]{75, 100, 125, 150, 175, 200})
		{
			final float zoom = percent / 100f;
			for (int px : new int[]{213, 225})
			{
				final int units = Math.round(px / zoom - 1f);
				for (PanelModel.BoatView view : m.boats)
				{
					final Ink ink = measuring(px, zoom);
					final int end = StatsBox.paint(ink, m, view, 10, units);
					final List<Rectangle> cells = new ArrayList<>();
					for (Ink.Region r : ink.regions)
					{
						if (r.bounds.height == StatsBox.ROW && r.click != null)
						{
							cells.add(r.bounds);
						}
					}
					final String what = percent + " %, " + px + " px, " + view.boat.name;
					assertEquals(what, 9, cells.size());
					final long columns = cells.stream().map(r -> r.x).distinct().count();
					assertTrue(what + ": two columns up to 175 % (the user's pick C), one or two after: " + columns,
						columns == 2 || (columns == 1 && percent > 175));
					if (percent <= 175)
					{
						assertEquals(what, 2, columns);
					}
					for (int i = 0; i < cells.size(); i++)
					{
						assertTrue(what + ": inside the box", cells.get(i).x >= 0 && cells.get(i).x + cells.get(i).width <= units
							&& cells.get(i).y + cells.get(i).height <= end);
						for (int j = i + 1; j < cells.size(); j++)
						{
							assertFalse(what + ": cells are clear of each other", cells.get(i).intersects(cells.get(j)));
						}
					}
				}
			}
		}
	}

	// ---- t4 the eye

	private static Ink.Region eye(SailingShipwrightPanel panel)
	{
		panel.view().getPreferredSize();
		for (Ink.Region r : panel.view().regions())
		{
			if (r.tip != null && r.tip.title.endsWith("drawings"))
			{
				return r;
			}
		}
		return null;
	}

	private static int callouts(SailingShipwrightPanel panel)
	{
		panel.view().getPreferredSize();
		// The drawings lie between the tabs and the stats box: the part regions with names to look up in the wiki.
		int statsTop = Integer.MAX_VALUE;
		for (Ink.Region r : panel.view().regions())
		{
			if (r.bounds.height == StatsBox.ROW && r.click != null && r.wiki.isEmpty() && r.tip != null
				&& StatsBox.TIP_CLICK.equals(r.tip.hint))
			{
				statsTop = Math.min(statsTop, r.bounds.y);
			}
		}
		int n = 0;
		for (Ink.Region r : panel.view().regions())
		{
			n += r.click != null && !r.wiki.isEmpty() && r.bounds.y >= BoatTabs.JOIN && r.bounds.y < statsTop ? 1 : 0;
		}
		return n;
	}

	@Test
	public void t4TheEyeHidesAndShowsTheDrawingsAndStoresTheChoice()
	{
		final List<Object[]> written = new ArrayList<>();
		final SailingShipwrightPanel panel = panel(model(3), written);
		final int tall = height(panel);
		assertTrue("the drawings are on its page", callouts(panel) > 0);
		assertEquals("Hide drawings", eye(panel).tip.title);

		eye(panel).click.run();
		assertEquals("one setting asked for", 1, written.size());
		assertEquals(SailingShipwrightConfig.HIDE_DRAWINGS, written.get(0)[0]);
		assertEquals(Boolean.TRUE, written.get(0)[1]);
		assertEquals("the callouts are gone", 0, callouts(panel));
		assertTrue("and the page is shorter by the two drawings and the legend: " + tall + " " + height(panel), height(panel) < tall - 150);
		assertEquals("Show drawings", eye(panel).tip.title);

		eye(panel).click.run();
		assertEquals(SailingShipwrightConfig.HIDE_DRAWINGS, written.get(1)[0]);
		assertEquals(Boolean.FALSE, written.get(1)[1]);
		assertTrue(callouts(panel) > 0);
		assertEquals(tall, height(panel));
		assertEquals("Hide drawings", eye(panel).tip.title);

		// The stored setting reaches the view too (a start with the setting on, or a change made in RuneLite's own list).
		panel.setDrawingsHidden(true);
		assertEquals(0, callouts(panel));
		assertEquals("a setting that arrives is not stored again", 2, written.size());
	}

	// ---- t5 the eye's pixels

	private static final String[] BANK_EYE = {"....XXXX....", "..XX....XX..", ".X...XX...X.", "X...XXXX...X", "X...XXXX...X", ".X...XX...X.",
		"..XX....XX..", "....XXXX...."};

	@Test
	public void t5TheEyeIsTheBankPluginsGrid()
	{
		final boolean[][] open = EyeGlyph.grid(false);
		int on = 0;
		for (int row = 0; row < 12; row++)
		{
			for (int col = 0; col < 12; col++)
			{
				final boolean expected = row >= 2 && row <= 9 && BANK_EYE[row - 2].charAt(col) == 'X';
				assertEquals(row + "," + col, expected, open[row][col]);
				on += expected ? 1 : 0;
			}
		}
		final boolean[][] slashed = EyeGlyph.grid(true);
		for (int i = 0; i < 12; i++)
		{
			final int row = 11 - i;
			assertTrue("the slash", slashed[row][i]);
			if (i > 0)
			{
				assertFalse("cleared beside the slash", slashed[row][i - 1]);
			}
			if (i < 11)
			{
				assertFalse("cleared beside the slash", slashed[row][i + 1]);
			}
			for (int col = 0; col < 12; col++)
			{
				if (col < i - 1 || col > i + 1)
				{
					assertEquals("the rest is the open eye", open[row][col], slashed[row][col]);
				}
			}
		}

		// Painted: every pixel a whole block, no blend, at 1.5 (one screen pixel a grid pixel) and at 2 (two).
		for (float zoom : new float[]{1.5f, 2f})
		{
			final BufferedImage img = new BufferedImage(60, 60, BufferedImage.TYPE_INT_ARGB);
			final Graphics2D g = img.createGraphics();
			g.scale(zoom, zoom);
			EyeGlyph.paint(g, zoom, 3, 3, false, false);
			g.dispose();
			int painted = 0;
			for (int y = 0; y < 60; y++)
			{
				for (int x = 0; x < 60; x++)
				{
					final int argb = img.getRGB(x, y);
					if ((argb >>> 24) != 0)
					{
						painted++;
						assertEquals("one ink, no blend", EyeGlyph.SHOWN.getRGB(), argb);
					}
				}
			}
			final int cell = zoom >= 2f ? 2 : 1;
			assertEquals(on * cell * cell, painted);
		}
	}

	// ---- t6 the stats box

	private static boolean greenIn(BufferedImage img, Rectangle r, float scale)
	{
		for (int y = (int) (r.y * scale); y < (r.y + r.height) * scale; y++)
		{
			for (int x = (int) (r.x * scale); x < (r.x + r.width) * scale; x++)
			{
				final Color c = new Color(img.getRGB(x, y));
				if (Math.abs(c.getRed() - Ink.GREEN.getRed()) < 25 && Math.abs(c.getGreen() - Ink.GREEN.getGreen()) < 25
					&& Math.abs(c.getBlue() - Ink.GREEN.getBlue()) < 25)
				{
					return true;
				}
			}
		}
		return false;
	}

	private static boolean redIn(BufferedImage img, Rectangle r, float scale)
	{
		for (int y = (int) (r.y * scale); y < (r.y + r.height) * scale; y++)
		{
			for (int x = (int) (r.x * scale); x < (r.x + r.width) * scale; x++)
			{
				final Color c = new Color(img.getRGB(x, y));
				if (c.getRed() > 200 && c.getGreen() < 170 && c.getBlue() < 150)
				{
					return true;
				}
			}
		}
		return false;
	}

	private static BufferedImage paintBox(PanelModel m, PanelModel.BoatView view, List<Ink.Region> regions)
	{
		final float scale = 3f;
		final BufferedImage img = new BufferedImage(Math.round(150 * scale), Math.round(110 * scale), BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(scale, scale);
		final Ink ink = new Ink(g, 150, true, null);
		ink.zoom = 1.5f;
		StatsBox.paint(ink, m, view, 0, 150);
		regions.addAll(ink.regions);
		g.dispose();
		return img;
	}

	@Test
	public void t6TheStatsBoxHasNineCellsInThreeColumnsAndTheBoatsOwnValues()
	{
		boolean someArrow = false;
		boolean someNone = false;
		final PanelModel m = model(3);
		for (PanelModel.BoatView view : m.boats)
		{
			final List<Ink.Region> regions = new ArrayList<>();
			final BufferedImage img = paintBox(m, view, regions);
			final List<Ink.Region> cells = new ArrayList<>();
			for (Ink.Region r : regions)
			{
				if (r.bounds.height == StatsBox.ROW && r.click != null)
				{
					cells.add(r);
				}
			}
			assertEquals(9, cells.size());
			cells.sort((a, b) -> a.bounds.y != b.bounds.y ? Integer.compare(a.bounds.y, b.bounds.y) : Integer.compare(a.bounds.x, b.bounds.x));
			assertEquals("two columns", 2, cells.stream().map(r -> r.bounds.x).distinct().count());
			assertEquals("five lines", 5, cells.stream().map(r -> r.bounds.y).distinct().count());

			final List<StatsBox.Cell> expected = StatsBox.cells(view);
			assertEquals(9, expected.size());
			assertEquals(String.valueOf(view.totals.get(Stats.Kind.HP)), expected.get(0).value);
			assertEquals(StatDelta.speed(view.totals.get(Stats.Kind.BASE_SPEED)), expected.get(1).value);
			assertEquals("the cap is a cell of its own", StatDelta.speed(view.totals.get(Stats.Kind.SPEED_CAP)), expected.get(2).value);
			assertEquals(view.totals.get(Stats.Kind.BOOST) + "t", expected.get(4).value);
			assertEquals(StatDelta.armour(view.totals.get(Stats.Kind.ARMOUR)), expected.get(5).value);
			assertEquals(String.valueOf(view.totals.get(Stats.Kind.CARGO)), expected.get(6).value);
			assertEquals(StatDelta.rapids(view.totals.get(Stats.Kind.RAPIDS)), expected.get(7).value);
			assertEquals(StatDelta.storm(view.totals.get(Stats.Kind.STORM)), expected.get(8).value);

			for (int i = 0; i < 9; i++)
			{
				final boolean rises = StatPaths.readyNow(StatsBox.steps(m, view, expected.get(i)));
				// The label's own row only: the green arrow is the only green in a cell.
				final Rectangle cell = cells.get(i).bounds;
				final Rectangle labelRow = new Rectangle(cell.x, cell.y, cell.width, 7);
				assertEquals(view.boat.name + " " + expected.get(i).label, rises, greenIn(img, labelRow, 3f));
				someArrow |= rises;
				someNone |= !rises;
			}
		}
		assertTrue("some cell has an arrow and some has none", someArrow && someNone);
	}

	@Test
	public void t6TheWatersShowATickOrACross()
	{
		final PanelModel m = model(3);
		final PanelModel.BoatView base = m.boats.get(0);
		final Rectangle waters = new Rectangle(0, StatsBox.PAD + 5 * StatsBox.ROW + 1, 150, 12);
		final Stats.Kind[] kinds = {Stats.Kind.FETID, Stats.Kind.CRYSTAL_FLECKED, Stats.Kind.TANGLED_KELP, Stats.Kind.ICY_SEAS};
		Stats none = base.totals;
		Stats all = base.totals;
		for (Stats.Kind k : kinds)
		{
			none = none.with(k, 0);
			all = all.with(k, 1);
		}
		final PanelModel.BoatView noneView = new PanelModel.BoatView(base.boat, none, base.upgrades, base.spotRows,
			base.road);
		final PanelModel.BoatView allView = new PanelModel.BoatView(base.boat, all, base.upgrades, base.spotRows,
			base.road);
		BufferedImage img = paintBox(m, noneView, new ArrayList<>());
		assertTrue("four crosses", redIn(img, waters, 3f));
		assertFalse("and no tick", greenIn(img, waters, 3f));
		img = paintBox(m, allView, new ArrayList<>());
		assertTrue("four ticks", greenIn(img, waters, 3f));
		assertFalse("and no cross", redIn(img, waters, 3f));
		final PanelModel.BoatView someView = new PanelModel.BoatView(base.boat, none.with(Stats.Kind.FETID, 1), base.upgrades,
			base.spotRows, base.road);
		img = paintBox(m, someView, new ArrayList<>());
		assertTrue(greenIn(img, waters, 3f) && redIn(img, waters, 3f));
		assertEquals(4, StatsBox.WATERS.length);
	}

	// ---- t7 the callouts' colours and tips

	@Test
	public void t7ACalloutIsColouredByItsStateOnEveryRealBoat()
	{
		assertNull("no upgrade, no state colour", BoatDrawing.stateColour(null));
		assertNull("and no tip", BoatDrawing.tip(null, "HULL", new Levels(70, 65)));
		boolean ready = false;
		boolean locked = false;
		boolean max = false;
		for (Levels levels : new Levels[]{new Levels(1, 1), new Levels(50, 40), new Levels(70, 65), new Levels(99, 1), new Levels(99, 99)})
		{
			for (PanelModel.BoatView view : model(3, levels).boats)
			{
				for (Upgrade u : view.upgrades)
				{
					final java.awt.Color colour = BoatDrawing.stateColour(u);
					final HoverCard.Content tip = BoatDrawing.tip(u, "HULL", levels);
					assertNotNull(tip);
					switch (u.state)
					{
						case READY:
							assertEquals(Ink.GREEN, colour);
							assertEquals("Upgrade available", tip.title);
							ready = true;
							break;
						case LOCKED:
							assertEquals(u.current == null ? Ink.AMBER : Ink.BEST, colour);
							assertEquals(u.current == null ? "Needs a level" : "Best for your level", tip.title);
							locked = true;
							break;
						case MAX:
							assertEquals(Ink.BEST, colour);
							assertEquals("Best for your level", tip.title);
							assertTrue(tip.description, tip.description.endsWith(" at " + Ladder.roadLevelWords(u.next, levels) + "."));
							max = true;
							break;
						default:
							assertEquals(Ink.TOP, colour);
							assertEquals("Top tier built", tip.title);
					}
				}
			}
		}
		assertTrue(ready && locked && max);

		// Construction the one short: the tip spells it out, "Construction" and its level.
		final Levels short1 = new Levels(99, 1);
		boolean sawC = false;
		for (PanelModel.BoatView view : model(3, short1).boats)
		{
			for (Upgrade u : view.upgrades)
			{
				sawC |= BoatDrawing.tip(u, "HULL", short1).description.matches(".* at Construction \\d+\\.");
			}
		}
		assertTrue("with Construction 1 a tier is held back by Construction", sawC);
	}
}
