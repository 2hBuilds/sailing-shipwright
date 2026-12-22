package com.sailingshipwright;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The user's picks of 2026-12-13, from real renders: an opened row's gold frame with the same gap on its right as on
 * its left ("A"), the dot beside a level 8 px at 175 % with the level on its middle and the road's line moved right
 * ("8 px with C"), and the Suggested | All switch in deep blue ("C").
 */
public class RowPolishTest
{
	private static final float ZOOM = 1.75f;

	private static PanelModel model()
	{
		final FakeGameData game = FakeGameData.exampleAccount();
		return PanelModel.build(game, new PartCatalog(game), new Levels(70, 65), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
			}, null);
	}

	private static PanelModel.BoatView skiff(PanelModel m)
	{
		return m.boats.stream().filter(v -> v.boat.type == Boat.SKIFF).findFirst().orElseThrow(AssertionError::new);
	}

	private static Ink ink()
	{
		final Graphics2D g = new BufferedImage(225, 6000, BufferedImage.TYPE_INT_ARGB).createGraphics();
		final Ink ink = new Ink(g, Math.round(225 / ZOOM), true, null);
		ink.zoom = ZOOM;
		ink.spoken = new ArrayList<>();
		ink.starts = new ArrayList<>();
		ink.fonts = new ArrayList<>();
		ink.inks = new ArrayList<>();
		ink.baselines = new ArrayList<>();
		return ink;
	}

	private static boolean amber(int argb)
	{
		final int r = (argb >> 16) & 0xff;
		final int g = (argb >> 8) & 0xff;
		final int b = argb & 0xff;
		// The frame is a one-pixel line, softened at its edges: any clear lean to amber counts.
		return r - b > 30 && g > 70;
	}

	@Test
	public void p1AnOpenedRowsFrameHasTheSameGapOnItsRightAsOnItsLeft()
	{
		final PanelModel m = model();
		final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
		{
		}, new SailingShipwrightConfig()
		{
		}, (key, value) ->
		{
		}, key ->
		{
		});
		final JScrollPane scroll = new JScrollPane(panel, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setPreferredSize(new java.awt.Dimension(0, 0));
		panel.setModel(m);
		final int boat = m.boats.indexOf(skiff(m));
		panel.view().selectBoat(boat);
		panel.view().select("U:" + skiff(m).road.levels.get(0).tag);
		BufferedImage img = null;
		for (int i = 0; i < 3; i++)
		{
			scroll.setSize(237, 300);
			scroll.doLayout();
			scroll.getViewport().doLayout();
			panel.doLayout();
			panel.view().getPreferredSize();
			img = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_ARGB);
			final Graphics2D g = img.createGraphics();
			panel.paint(g);
			g.dispose();
		}
		final ShipwrightView view = panel.view();
		final float[] at = view.listLayout().tops.get(skiff(m).road.levels.get(0).id());
		// The frame's sides, read down the middle of the opened block.
		final int y0 = view.getY() + Math.round((at[0] + at[1] * 0.6f) * ZOOM);
		final int y1 = y0 + 60;
		double left = -1;
		double right = -1;
		for (int x = view.getX(); x < view.getX() + 20; x++)
		{
			if (column(img, x, y0, y1) && left < 0)
			{
				left = x;
			}
		}
		for (int x = view.getX() + view.getWidth() - 1; x > view.getX() + view.getWidth() - 20; x--)
		{
			if (column(img, x, y0, y1) && right < 0)
			{
				right = x;
			}
		}
		assertTrue("the frame's sides were found: " + left + ", " + right, left >= 0 && right >= 0);
		final double leftGap = left - view.getX();
		final double rightGap = view.getX() + view.getWidth() - 1 - right;
		assertEquals("gap left " + leftGap + ", right " + rightGap, leftGap, rightGap, 1.0);
	}

	/** Whether column {@code x} is amber all the way from {@code y0} to {@code y1}: a side of the frame. */
	private static boolean column(BufferedImage img, int x, int y0, int y1)
	{
		for (int y = y0; y < y1; y++)
		{
			if (!amber(img.getRGB(x, y)))
			{
				return false;
			}
		}
		return true;
	}

	@Test
	public void p2TheDotIs8PxAndItsLevelSitsOnItsMiddle7AndAHalfPxAway()
	{
		assertEquals("8 px at 175 %", 8f, BuildList.DOT * ZOOM, 0.01f);
		final PanelModel m = model();
		final PanelModel.BoatView v = skiff(m);
		final Ink ink = ink();
		BuildList.paint(ink, m, v, 0, ink.width);
		final float lx = (31f + 3.5f) / 1.5f * ink.gutter();
		int checked = 0;
		for (Recommend.Row r : v.road.levels)
		{
			final float[] t = ink.layout.tops.get(r.id());
			final float mid = t[0] + BuildList.cell(ink) / 2f;
			for (int i = 0; i < ink.spoken.size(); i++)
			{
				final Font f = ink.fonts.get(i);
				if (!ink.spoken.get(i).equals(r.level) || Math.abs(ink.baselines.get(i) - mid) > 6f)
				{
					continue;
				}
				final Rectangle2D b = f.createGlyphVector(ink.g.getFontRenderContext(), r.level).getVisualBounds();
				final double glyphMid = ink.baselines.get(i) + b.getY() + b.getHeight() / 2;
				assertEquals(r.name + ": the level on the dot's middle", mid, glyphMid, 0.5 / ZOOM);
				final float end = ink.starts.get(i) + Ink.width(ink.g, f, r.level);
				assertEquals(r.name + ": 7.5 px from the dot", 7.5f, (lx - BuildList.DOT / 2f - end) * ZOOM, 0.5f);
				checked++;
			}
		}
		assertEquals("every level row was checked", v.road.levels.size(), checked);
	}

	@Test
	public void p4ARowsPictureSits4PxRightOfItsBoxLikeABuiltRowsSmallerOne()
	{
		assertEquals("4 px at 175 %", 4f, BuildList.PICTURE_NUDGE * ZOOM, 0.01f);
		// A built row's picture is centred in the same box, smaller: at 175 % its left edge is as far in.
		final Ink ink = ink();
		final float g = ink.gutter();
		final float builtH = Math.min(23f / 1.5f * g, BuildList.cell(ink) - 4f);
		final float builtW = 26f / 1.5f * g * builtH / (23f / 1.5f * g);
		assertEquals(BuildList.PICTURE_NUDGE, (34f / 1.5f * g - builtW) / 2f, 0.1f);
	}

	@Test
	public void p5ALevelRingIsTheLineBlueAndItsLevelStaysAmber()
	{
		assertEquals(Ink.LINE_DIM, BuildList.LEVEL_RING);
		final PanelModel m = model();
		final PanelModel.BoatView v = skiff(m);
		final Ink ink = ink();
		BuildList.paint(ink, m, v, 0, ink.width);
		final Recommend.Row first = v.road.levels.get(0);
		final float[] t = ink.layout.tops.get(first.id());
		final float mid = t[0] + BuildList.cell(ink) / 2f;
		boolean seen = false;
		for (int i = 0; i < ink.spoken.size(); i++)
		{
			if (ink.spoken.get(i).equals(first.level) && Math.abs(ink.baselines.get(i) - mid) < 6f)
			{
				assertEquals(Ink.AMBER, ink.inks.get(i));
				seen = true;
			}
		}
		assertTrue("the level was drawn", seen);
		// The ring itself, read off a real paint: the pixel on its left edge, on its middle, is the line blue.
		final BufferedImage img = new BufferedImage(Math.round(ink.width * ZOOM) + 2, Math.round((t[0] + 40) * ZOOM) + 2,
			BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(ZOOM, ZOOM);
		final Ink paint = new Ink(g, ink.width, true, null);
		paint.zoom = ZOOM;
		BuildList.paint(paint, m, v, 0, ink.width);
		final float lx = (31f + 3.5f) / 1.5f * paint.gutter();
		final int px = Math.round((lx - BuildList.DOT / 2f) * ZOOM);
		final int py = Math.round(mid * ZOOM);
		boolean blue = false;
		for (int dx = -1; dx <= 1; dx++)
		{
			final int rgb = img.getRGB(px + dx, py);
			final int r = (rgb >> 16) & 0xff;
			final int b = rgb & 0xff;
			blue |= b > 150 && b - r > 60;
		}
		assertTrue("the ring is blue", blue);
	}

	@Test
	public void p6EveryPartsNameIsOneLineAt175AndMastAndSailsIsSails()
	{
		assertEquals("Sails › mahogany", BuildList.listName("Mast & sails › mahogany"));
		assertEquals("Hull › mahogany", BuildList.listName("Hull › mahogany"));
		final PanelModel m = model();
		final Ink ink = ink();
		final int room = BuildList.wordsRoom(ink, ink.width);
		int names = 0;
		for (PanelModel.BoatView v : m.boats)
		{
			// Every tier of every part, not only what this account's boats list: the user met one the tests never had.
			for (Upgrade u : v.upgrades)
			{
				for (Part tier : u.tiers)
				{
					final String name = Recommend.display(u, tier);
					assertEquals(name, 1, BuildList.rowNamed(ink, name, BuildList.NAME, room).lines.size());
					names++;
				}
			}
			for (Recommend.Row r : v.allRoad.openable())
			{
				assertEquals(r.name, 1, BuildList.rowNamed(ink, r.name, BuildList.NAME, room).lines.size());
				names++;
			}
		}
		assertTrue("names were checked", names > 50);
	}

	@Test
	public void p7ARowToBuildNowShowsTheLevelItsTierNeedsInGreenBesideItsDot()
	{
		final PanelModel m = model();
		final PanelModel.BoatView v = skiff(m);
		assertTrue("the skiff has rows to build now", !v.road.now.isEmpty());
		final Ink ink = ink();
		BuildList.paint(ink, m, v, 0, ink.width);
		final float lx = (31f + 3.5f) / 1.5f * ink.gutter();
		for (Recommend.Row r : v.road.now)
		{
			final String level = String.valueOf(r.part.sailing);
			assertEquals(level, BuildList.nowLevel(r, true));
			final float[] t = ink.layout.tops.get(r.id());
			final float mid = t[0] + BuildList.cell(ink) / 2f;
			boolean seen = false;
			for (int i = 0; i < ink.spoken.size(); i++)
			{
				if (ink.spoken.get(i).equals(level) && Math.abs(ink.baselines.get(i) - mid) < 6f && ink.starts.get(i) < lx)
				{
					assertEquals(r.name + ": green", Ink.GREEN, ink.inks.get(i));
					final float end = ink.starts.get(i) + Ink.width(ink.g, ink.fonts.get(i), level);
					assertEquals(r.name + ": 7.5 px from the dot", 7.5f, (lx - BuildList.DOT / 2f - end) * ZOOM, 0.5f);
					seen = true;
				}
			}
			assertTrue(r.name + ": its level is drawn", seen);
		}
	}

	@Test
	public void p9TheRowsToBuildNowCountUpwardByLevelInBothLists()
	{
		final PanelModel m = model();
		int checked = 0;
		for (PanelModel.BoatView v : m.boats)
		{
			for (boolean all : new boolean[]{false, true})
			{
				int last = 0;
				for (Recommend.Row r : v.roadFor(all).now)
				{
					assertTrue(v.boat.name + ": " + r.name + " at " + r.part.sailing + " after " + last, r.part.sailing >= last);
					last = r.part.sailing;
					checked++;
				}
			}
		}
		assertTrue("rows were checked", checked > 3);
	}

	@Test
	public void p8TheTitlesTwoHIsTheFamilyOrangeAndTheRestWhite()
	{
		for (int percent : new int[]{150, 175, 200})
		{
			final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
			{
			}, new SailingShipwrightConfig()
			{
			}, (key, value) ->
			{
			}, key ->
			{
			});
			panel.setModel(model());
			panel.setTextSize(percent);
			SailingShipwrightPanel.Header header = null;
			for (java.awt.Component c : panel.getComponents())
			{
				if (c instanceof SailingShipwrightPanel.Header)
				{
					header = (SailingShipwrightPanel.Header) c;
				}
			}
			assertTrue(header != null);
			header.setSize(225, header.getPreferredSize().height);
			header.setSize(225, header.getPreferredSize().height);
			header.record = true;
			final BufferedImage img = new BufferedImage(225, header.getHeight(), BufferedImage.TYPE_INT_ARGB);
			final Graphics2D g = img.createGraphics();
			header.paint(g);
			g.dispose();
			final Ink ink = header.lastInk;
			final int at = ink.spoken.indexOf("2h");
			assertTrue(percent + " %: \"2h\" is drawn on its own", at >= 0);
			assertEquals(net.runelite.client.ui.ColorScheme.BRAND_ORANGE, ink.inks.get(at));
			assertTrue(percent + " %: the rest follows in white", ink.spoken.get(at + 1).startsWith(" SAILING"));
			assertEquals(Ink.WHITE, ink.inks.get(at + 1));
		}
	}

	@Test
	public void p3TheSwitchIsDeepBlueWithTheChosenWordWhite()
	{
		final PanelModel m = model();
		for (boolean all : new boolean[]{false, true})
		{
			final Ink ink = ink();
			ink.listAll = all;
			BuildList.paint(ink, m, skiff(m), 0, ink.width);
			assertEquals(Ink.RULE, BuildList.SWITCH_ON);
			assertEquals(all ? Ink.LABEL : Ink.WHITE, ink.inks.get(ink.spoken.indexOf(BuildList.SUGGESTED)));
			assertEquals(all ? Ink.WHITE : Ink.LABEL, ink.inks.get(ink.spoken.indexOf(BuildList.ALL)));
		}
	}

	/**
	 * The user, 2026-12-14: the drawing's and the stats' boxes had more room on their right than the gold frame ("can
	 * you make all bounding boxes be the same as the gold one?"). On a real paint at 150, 175 and 200 %, each box's
	 * two gaps to the view's edges are the same, and all three boxes share their sides.
	 */
	@Test
	public void p10EveryBoxHasTheGoldFramesEqualGapsAndTheSameSides()
	{
		for (final int size : new int[]{150, 175, 200})
		{
			final PanelModel m = model();
			final SailingShipwrightPanel panel = new SailingShipwrightPanel(() ->
			{
			}, new SailingShipwrightConfig()
			{
				@Override
				public TextSize textSize()
				{
					return TextSize.nearest(size);
				}
			}, (key, value) ->
			{
			}, key ->
			{
			});
			final JScrollPane scroll = new JScrollPane(panel, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			scroll.setBorder(null);
			scroll.getVerticalScrollBar().setPreferredSize(new java.awt.Dimension(0, 0));
			panel.setModel(m);
			panel.view().selectBoat(m.boats.indexOf(skiff(m)));
			panel.view().select("U:" + skiff(m).road.levels.get(0).tag);
			BufferedImage img = null;
			for (int i = 0; i < 3; i++)
			{
				scroll.setSize(237, 300);
				scroll.doLayout();
				scroll.getViewport().doLayout();
				panel.doLayout();
				panel.view().getPreferredSize();
				img = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_ARGB);
				final Graphics2D g = img.createGraphics();
				panel.paint(g);
				g.dispose();
			}
			final ShipwrightView view = panel.view();
			final int[] sheet = sides(img, view, Ink.LINE);
			final int[] stats = sides(img, view, Ink.RULE);
			final int[] gold = sides(img, view, Ink.AMBER);
			final int left = view.getX();
			final int right = view.getX() + view.getWidth() - 1;
			for (int[] box : new int[][]{sheet, stats, gold})
			{
				assertEquals(size + " %: gaps " + (box[0] - left) + " and " + (right - box[1]),
					box[0] - left, right - box[1], 1.0);
			}
			assertEquals(size + " %: the drawing and the gold frame share a left side", sheet[0], gold[0], 1.0);
			assertEquals(size + " %: the stats and the gold frame share a left side", stats[0], gold[0], 1.0);
			assertEquals(size + " %: the drawing and the gold frame share a right side", sheet[1], gold[1], 1.0);
			assertEquals(size + " %: the stats and the gold frame share a right side", stats[1], gold[1], 1.0);
		}
	}

	/**
	 * The user, 2026-12-15: armour reads as a positive number (the wiki's flat armour), and every stat has a tip saying
	 * what it does, ending "Click to see what raises it.".
	 */
	@Test
	public void p11ArmourIsPositiveAndEveryStatHasATip()
	{
		assertEquals("4", StatDelta.armour(400));
		assertEquals("None", StatDelta.armour(0));
		final PanelModel m = model();
		for (PanelModel.BoatView v : m.boats)
		{
			final Ink ink = ink();
			StatsBox.paint(ink, m, v, 0, ink.width);
			int tips = 0;
			for (Ink.Region r : ink.regions)
			{
				if (r.tip != null && StatsBox.TIP_CLICK.equals(r.tip.hint) && r.click != null)
				{
					assertTrue(v.boat.name + ": " + r.tip.title + " says what it does", !r.tip.description.isEmpty());
					assertTrue(r.tip.title, !r.tip.title.contains("-"));
					tips++;
				}
			}
			assertEquals(v.boat.name + ": a tip on each of the nine stats", 9, tips);
			final StatsBox.Cell armour = StatsBox.cell(v, Stats.Kind.ARMOUR);
			if (!armour.value.equals("None"))
			{
				assertTrue(StatsBox.tip(armour, v.boat.type == Boat.RAFT).description.startsWith("Every hit on the boat does " + armour.value + " less damage."));
			}
		}
	}

	/**
	 * The user, 2026-12-15: the "N built / N upgrades available" line moves up under the switch when that lets the first
	 * row start a square higher ("not have that awkward gap"), at height "B". At every place the list can fall on the
	 * panel's grid: the first row still starts on a grid line, the line's click area stays clear of the switch, and for
	 * some places the line does move up.
	 */
	@Test
	public void p12TheBuiltLineTucksUnderTheSwitchSoTheFirstRowStartsASquareHigher()
	{
		final PanelModel m = model();
		for (PanelModel.BoatView v : m.boats)
		{
			int highest = Integer.MIN_VALUE;
			final java.util.List<Integer> ys = new ArrayList<>();
			for (int offset = 0; offset < Ink.GRID_SQUARE; offset++)
			{
				final Ink ink = ink();
				ink.gridTop = offset;
				BuildList.paint(ink, m, v, 0, ink.width);
				final BuildList.Layout l = ink.layout;
				if (l.builtLine == null || l.nowTop < 0)
				{
					continue;
				}
				final float abs = offset + l.nowTop * ZOOM;
				final float off = abs % Ink.GRID_SQUARE;
				assertTrue(v.boat.name + " at " + offset + ": the first row on a grid line (" + off + ")",
					off < 0.6f || off > Ink.GRID_SQUARE - 0.6f);
				for (Ink.Region r : ink.regions)
				{
					if (r.tip != null && (BuildList.TIP_SUGGESTED.equals(r.tip.title) || BuildList.TIP_ALL.equals(r.tip.title)))
					{
						assertFalse(v.boat.name + " at " + offset + ": the built line's click area is clear of the switch",
							r.bounds.intersects(l.builtLine));
					}
				}
				highest = Math.max(highest, l.builtLine.y);
				ys.add(l.builtLine.y);
			}
			if (!ys.isEmpty())
			{
				final int top = highest;
				assertTrue(v.boat.name + ": the line moves up for some places", ys.stream().anyMatch(y -> y < top));
			}
		}
	}

	/**
	 * A box's left and right sides in {@code img}: in the view's outer 12 pixels on each side, the column with the
	 * longest unbroken run of pixels close to {@code c} (a vertical line of the box).
	 */
	private static int[] sides(BufferedImage img, ShipwrightView view, java.awt.Color c)
	{
		final int x0 = view.getX();
		final int x1 = view.getX() + view.getWidth() - 1;
		final int[] out = {-1, -1};
		int bestL = 0;
		int bestR = 0;
		for (int x = x0 - 2; x <= x1 + 2; x++)
		{
			if (x > x0 + 12 && x < x1 - 12)
			{
				continue;
			}
			int run = 0;
			int best = 0;
			for (int y = view.getY(); y < Math.min(img.getHeight(), view.getY() + view.getHeight()); y++)
			{
				run = near(img.getRGB(x, y), c) ? run + 1 : 0;
				best = Math.max(best, run);
			}
			if (x <= x0 + 12 && best > bestL)
			{
				bestL = best;
				out[0] = x;
			}
			if (x >= x1 - 12 && best > bestR)
			{
				bestR = best;
				out[1] = x;
			}
		}
		assertTrue("a box in " + c + " was found: " + bestL + ", " + bestR, bestL > 20 && bestR > 20);
		return out;
	}

	private static boolean near(int argb, java.awt.Color c)
	{
		final int r = (argb >> 16) & 0xff;
		final int g = (argb >> 8) & 0xff;
		final int b = argb & 0xff;
		return Math.abs(r - c.getRed()) + Math.abs(g - c.getGreen()) + Math.abs(b - c.getBlue()) < 60;
	}
}
