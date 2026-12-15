package com.sailingshipwright;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * "upgrade available" in place of "upgrade", the opened row inside ONE gold frame, the details set at 10.5 px and the
 * key to the tier dots (the user's picture "upgrade-available", 2026-12-05).
 */
public class UpgradeAvailableTest
{
	private final FakeGameData game = FakeGameData.exampleAccount();

	private PanelModel model(int sailing, int construction)
	{
		return PanelModel.build(game, new PartCatalog(game), new Levels(sailing, construction), FakeGameData.exampleHoldings(),
			new SailingShipwrightConfig()
			{
			}, null);
	}

	private static PanelModel.BoatView boat(PanelModel m, int type)
	{
		return m.boats.stream().filter(v -> v.boat.type == type).findFirst().orElseThrow(AssertionError::new);
	}

	/** The upgrade of {@code tag} made ready: its first tier built, its last one to build. */
	private static Upgrade ready(Upgrade u)
	{
		return new Upgrade(u.tag, u.title, u.slot, u.hotspots, u.tiers.get(0), u.tiers.get(u.tiers.size() - 1), null,
			Upgrade.State.READY, Collections.<StatDelta.Change>emptyList(), u.tiers);
	}

	/** The view with every core part and the cargo hold ready to upgrade. */
	private static PanelModel.BoatView allReady(PanelModel.BoatView v)
	{
		final List<Upgrade> ups = new ArrayList<>();
		for (Upgrade u : v.upgrades)
		{
			ups.add(u.slot != null || u.tag.equals("E") ? ready(u) : u);
		}
		return new PanelModel.BoatView(v.boat, v.totals, ups, v.spotRows, v.road);
	}

	/** The view with the upgrade of {@code tag} replaced by {@code with}. */
	private static PanelModel.BoatView replaced(PanelModel.BoatView v, String tag, Upgrade with)
	{
		final List<Upgrade> ups = new ArrayList<>();
		for (Upgrade u : v.upgrades)
		{
			ups.add(u.tag.equals(tag) ? with : u);
		}
		return new PanelModel.BoatView(v.boat, v.totals, ups, v.spotRows, v.road);
	}

	// ---- the callouts never meet each other

	/** The sizes the panel is drawn at: {width in layout units, text zoom}; the screen width is the same, 234 px, in each. */
	private static final float[][] SIZES = {{234f, 1f}, {187.2f, 1.25f}, {156f, 1.5f}, {133.7f, 1.75f}, {117f, 2f}};

	/** What one drawing laid down: each callout's box in the sheet's units, the picture, and the regions. */
	private static final class Drawn
	{
		final List<Rectangle2D> boxes = new ArrayList<>();
		BufferedImage image;
		List<Ink.Region> regions;
		float k;
		float zoom;

		/** The colour of the pixel at the sheet's point (x, y). */
		int at(float x, float y)
		{
			return image.getRGB(Math.round((1 + x * k) * zoom), Math.round((1 + y * k) * zoom));
		}

		/**
		 * Whether a pixel within two pixels of the sheet's point is mostly {@code c}: closer to it than to the sheet's ground
		 * by more than half the gap between the two (an outline a pixel wide is blended with the ground).
		 */
		boolean near(float x, float y, Color c)
		{
			final int px = Math.round((1 + x * k) * zoom);
			final int py = Math.round((1 + y * k) * zoom);
			final double gap = distance(Ink.SHEET, c);
			for (int dx = -2; dx <= 2; dx++)
			{
				for (int dy = -2; dy <= 2; dy++)
				{
					final Color got = new Color(image.getRGB(px + dx, py + dy), true);
					if (got.getAlpha() > 200 && distance(got, c) < 0.5 * gap)
					{
						return true;
					}
				}
			}
			return false;
		}

		private static double distance(Color a, Color b)
		{
			return Math.sqrt(Math.pow(a.getRed() - b.getRed(), 2) + Math.pow(a.getGreen() - b.getGreen(), 2)
				+ Math.pow(a.getBlue() - b.getBlue(), 2));
		}
	}

	/** Paints the drawing of {@code v} at one of the sizes, with {@code selected} chosen, and returns what it laid down. */
	private Drawn drawn(PanelModel m, PanelModel.BoatView v, String selected, float[] size)
	{
		final BufferedImage img = new BufferedImage(Math.round(size[0] * size[1]) + 4, 700, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		// On the sheet's own ground, as on the page: a line one pixel wide that falls between two pixels still shows in both.
		g.setColor(Ink.SHEET);
		g.fillRect(0, 0, img.getWidth(), img.getHeight());
		g.scale(size[1], size[1]);
		final Ink ink = new Ink(g, Math.round(size[0]) + 2, true, null);
		ink.zoom = size[1];
		final Drawn d = new Drawn();
		ink.marked = d.boxes;
		BoatDrawing.paint(ink, m, v, selected, k ->
		{
		}, 1, 1, Math.round(size[0]));
		g.dispose();
		d.image = img;
		d.regions = ink.regions;
		d.k = Math.round(size[0]) / 210f;
		d.zoom = size[1];
		return d;
	}

	private static void assertClear(String what, List<Rectangle2D> laid)
	{
		for (int i = 0; i < laid.size(); i++)
		{
			final Rectangle2D a = laid.get(i);
			assertTrue(what + ": inside the sheet " + a, a.getMinX() >= 0 && a.getMaxX() <= 210);
			for (int j = i + 1; j < laid.size(); j++)
			{
				final Rectangle2D b = laid.get(j);
				assertFalse(what + ": " + a + " meets " + b, a.getMinX() < b.getMaxX() && a.getMaxX() > b.getMinX()
					&& a.getMinY() < b.getMaxY() && a.getMaxY() > b.getMinY());
			}
		}
	}

	@Test
	public void withHelmCargoHoldAndKeelAllReadyNoCalloutMeetsAnotherAtAnySizeOrSelection()
	{
		final PanelModel m = model(70, 65);
		for (PanelModel.BoatView v : m.boats)
		{
			final PanelModel.BoatView all = allReady(v);
			for (float[] size : SIZES)
			{
				for (String selected : new String[]{null, "U:A", "U:B", "U:C", "U:D", "U:E"})
				{
					assertClear(v.boat.name + " all ready, " + selected + " at " + size[1], drawn(m, all, selected, size).boxes);
				}
			}
		}
	}

	@Test
	public void theRealBoatsCalloutsNeverMeetAtAnyLevels()
	{
		for (int[] levels : new int[][]{{1, 1}, {50, 40}, {70, 65}, {99, 1}, {99, 99}})
		{
			final PanelModel m = model(levels[0], levels[1]);
			for (PanelModel.BoatView v : m.boats)
			{
				for (float[] size : SIZES)
				{
					assertClear(levels[0] + "/" + levels[1] + " " + v.boat.name, drawn(m, v, null, size).boxes);
				}
			}
		}
	}

	@Test
	public void everyBoatHasOneLineCalloutsInTheirOwnRows()
	{
		final PanelModel m = model(70, 65);
		for (PanelModel.BoatView v : m.boats)
		{
			for (Rectangle2D r : drawn(m, allReady(v), null, SIZES[2]).boxes)
			{
				assertEquals(v.boat.name + ": one line, 14 high", 14.0, r.getHeight(), 0.01);
			}
		}
	}

	// ---- the colour of each state

	private static Upgrade state(Upgrade base, Part current, Part target, Part next, Upgrade.State state)
	{
		return new Upgrade(base.tag, base.title, base.slot, base.hotspots, current, target, next, state,
			Collections.<StatDelta.Change>emptyList(), base.tiers);
	}

	@Test
	public void eachStateFillsTheLetterCellAndOutlinesTheBoxInItsColourAndTheSelectedOneStaysAmber()
	{
		final PanelModel m = model(70, 65);
		final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
		final Upgrade base = sloop.upgrades.stream().filter(u -> u.tag.equals(Slot.HULL.letter)).findFirst().orElseThrow(AssertionError::new);
		final Part first = base.tiers.get(0);
		final Part last = base.tiers.get(base.tiers.size() - 1);
		final Object[][] cases = {
			{state(base, first, last, null, Upgrade.State.READY), Ink.GREEN, Ink.AMBER_INK},
			{state(base, null, last, null, Upgrade.State.READY), Ink.GREEN, Ink.AMBER_INK},
			{state(base, first, last, null, Upgrade.State.LOCKED), Ink.BEST, Ink.NAVY_INK},
			{state(base, first, null, last, Upgrade.State.MAX), Ink.BEST, Ink.NAVY_INK},
			{state(base, last, null, null, Upgrade.State.TOP), Ink.TOP, Ink.NAVY_INK},
			{state(base, null, last, null, Upgrade.State.LOCKED), Ink.AMBER, Ink.AMBER_INK}};
		for (Object[] c : cases)
		{
			final Upgrade u = (Upgrade) c[0];
			assertEquals(c[1], BoatDrawing.stateColour(u));
			assertEquals(c[2], BoatDrawing.stateInk(u));
			for (float[] size : SIZES)
			{
				final Drawn d = drawn(m, replaced(sloop, base.tag, u), null, size);
				final Rectangle2D hull = d.boxes.get(0);
				final float x = (float) hull.getX();
				final float y = (float) hull.getY() + 1;
				assertTrue(u.state + "/" + (u.current == null) + ": the letter cell is filled " + c[1] + " at " + size[1],
					d.near(x + 2f, y + 8f, (Color) c[1]));
				assertTrue("and the outline too", d.near(x + (float) hull.getWidth() - 0.5f, y + 6f, (Color) c[1]));
				assertFalse("the box's ground is the sheet's, not the state's", d.near(x + (float) hull.getWidth() - 4f, y + 6f, (Color) c[1])
					&& new Color(d.at(x + (float) hull.getWidth() - 4f, y + 6f), true).equals(c[1]));
			}
		}
		// Selected: an amber box, whatever its state.
		for (Object[] c : cases)
		{
			final Drawn d = drawn(m, replaced(sloop, base.tag, (Upgrade) c[0]), "U:" + base.tag, SIZES[2]);
			final Rectangle2D hull = d.boxes.get(0);
			assertTrue("the selected callout is amber", d.near((float) hull.getMaxX() - 1.5f, (float) hull.getY() + 7f, Ink.AMBER));
		}
		// No upgrade: the plain callout, no state colour on it.
		assertNull(BoatDrawing.stateColour(null));
	}

	// ---- the legend

	@Test
	public void theLegendHasTheTwoColoursInWords()
	{
		final BufferedImage img = new BufferedImage(260, 40, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(1.5, 1.5);
		final Ink ink = new Ink(g, 158, true, null);
		ink.spoken = new ArrayList<>();
		BoatDrawing.legend(ink, 0, 10, 158);
		g.dispose();
		assertEquals(Arrays.asList("upgrade available", "best for your level"), ink.spoken.subList(0, 2));
		assertFalse(ink.spoken.contains("built"));
		assertFalse(ink.spoken.contains("free"));
		// The two squares are in the colours the callouts are.
		boolean green = false;
		boolean blue = false;
		for (int x = 0; x < img.getWidth(); x++)
		{
			for (int y = 0; y < img.getHeight(); y++)
			{
				final int argb = img.getRGB(x, y);
				green |= argb == Ink.GREEN.getRGB();
				blue |= argb == Ink.BEST.getRGB();
			}
		}
		assertTrue(green && blue);
	}

	// ---- the tips

	@Test
	public void everyCalloutWithAStateCarriesATipWithTheWordsOfItsState()
	{
		final PanelModel m = model(70, 65);
		final PanelModel.BoatView sloop = boat(m, Boat.SLOOP);
		final Upgrade base = sloop.upgrades.stream().filter(u -> u.tag.equals(Slot.HULL.letter)).findFirst().orElseThrow(AssertionError::new);
		final Part first = base.tiers.get(0);
		final Part last = base.tiers.get(base.tiers.size() - 1);
		final String click = "Click to open it in the list.";
		final Part far = new Part(last.row, last.table, last.name, "", 72, 70, last.materials, last.stats, null);
		final Object[][] cases = {
			{state(base, first, last, null, Upgrade.State.READY), "Upgrade available", "Hull: " + first.tier() + " → " + last.tier(), click},
			{state(base, null, last, null, Upgrade.State.READY), "Upgrade available", "Hull: build " + last.tier(), click},
			{state(base, first, far, null, Upgrade.State.LOCKED), "Best for your level",
				"Hull: " + first.tier() + ". Next: " + far.tier() + " at Sailing 72.", click},
			{state(base, first, null, far, Upgrade.State.MAX), "Best for your level",
				"Hull: " + first.tier() + ". Next: " + far.tier() + " at Sailing 72.", click},
			{state(base, last, null, null, Upgrade.State.TOP), "Top tier built", "Hull: " + last.tier() + ".", "Click to see it in the list."},
			{state(base, null, far, null, Upgrade.State.LOCKED), "Needs a level", "Hull: " + far.tier() + " at Sailing 72.", ""}};
		for (Object[] c : cases)
		{
			final Upgrade u = (Upgrade) c[0];
			final HoverCard.Content tip = BoatDrawing.tip(u, "HULL", m.levels);
			assertEquals(c[1], tip.title);
			assertEquals(c[2], tip.description);
			assertEquals(c[3], tip.hint);
			// And the drawing's own hull callout carries it.
			final Drawn d = drawn(m, replaced(sloop, base.tag, u), null, SIZES[2]);
			int carrying = 0;
			for (Ink.Region r : d.regions)
			{
				if (r.tip != null && r.tip.title.equals(c[1]) && r.tip.description.equals(c[2]) && r.tip.hint.equals(c[3]))
				{
					carrying++;
				}
			}
			assertTrue(c[2] + " is on a callout", carrying >= 1);
		}
		assertEquals("Mast & sails: " + first.tier() + " → " + last.tier(),
			BoatDrawing.tip(state(base, first, last, null, Upgrade.State.READY), "MAST & SAILS", m.levels).description);
		assertNull(BoatDrawing.tip(null, "HULL", m.levels));
		// Every callout of the real boats has one, and no more than the callouts.
		for (PanelModel.BoatView v : m.boats)
		{
			final Drawn d = drawn(m, v, null, SIZES[2]);
			int tips = 0;
			for (Ink.Region r : d.regions)
			{
				tips += r.tip != null ? 1 : 0;
			}
			assertTrue(v.boat.name + ": at least hull, mast and helm", tips >= 3);
			assertTrue(v.boat.name + ": no more tips than callouts", tips <= d.boxes.size());
		}
	}

	@Test
	public void aCalloutsClickStillSelectsItsPartAndItsRightClickStillOpensTheWiki()
	{
		final PanelModel m = model(70, 65);
		final PanelModel.BoatView sloop = allReady(boat(m, Boat.SLOOP));
		final BufferedImage img = new BufferedImage(160, 700, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		final Ink ink = new Ink(g, 158, true, null);
		ink.marked = new ArrayList<>();
		final List<String> picked = new ArrayList<>();
		BoatDrawing.paint(ink, m, sloop, null, picked::add, 1, 1, 156);
		g.dispose();
		final Rectangle2D hull = ink.marked.get(0);
		final float k = 156f / 210f;
		final int px = 1 + Math.round((float) (hull.getX() + hull.getWidth() / 2) * k);
		final int py = 1 + Math.round((float) (hull.getY() + 7) * k);
		Ink.Region found = null;
		for (Ink.Region r : ink.regions)
		{
			if (r.bounds.contains(px, py) && r.tip != null)
			{
				found = r;
			}
		}
		assertNotNull(found);
		found.click.run();
		assertEquals(Collections.singletonList("U:A"), picked);
		final Upgrade u = BoatDrawing.find(sloop, Slot.HULL.letter);
		assertEquals(PartCard.wiki(m, u.current.name), found.wiki);
		assertFalse(found.wiki.isEmpty());
	}

	// ---- the open row's one frame

	private static Ink paintRow(PanelModel m, PanelModel.BoatView v, String openId, String litKey, BufferedImage[] image)
	{
		return paintRow(m, v, openId, litKey, image, 1.5f);
	}

	/** The road with a row opened at a text size, on a page 237 px wide. */
	private static Ink paintRow(PanelModel m, PanelModel.BoatView v, String openId, String litKey, BufferedImage[] image, float zoom)
	{
		// As the view lays a page out: about a unit narrower than the view, moved right so both sides have the same gap.
		final int units = Math.round(237 / zoom - 1f);
		final BufferedImage img = new BufferedImage(237, 7000, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.scale(zoom, zoom);
		g.translate((237 / zoom - (units - 1)) / 2f, 0);
		final Ink ink = new Ink(g, units, true, null);
		ink.zoom = zoom;
		ink.builtOpen = true;
		ink.openId = openId;
		ink.gatherKey = litKey;
		ink.spoken = new ArrayList<>();
		ink.fonts = new ArrayList<>();
		ink.starts = new ArrayList<>();
		ink.baselines = new ArrayList<>();
		BuildList.paint(ink, m, v, 0, units);
		g.dispose();
		if (image != null)
		{
			image[0] = img;
		}
		return ink;
	}

	private static boolean amber(int argb)
	{
		final Color c = new Color(argb, true);
		return c.getAlpha() > 90 && c.getRed() > 200 && c.getGreen() > 150 && c.getBlue() < 140;
	}

	@Test
	public void anOpenRowsFrameStartsAtTheRowsTopAndEnclosesItsHead()
	{
		final PanelModel m = model(70, 65);
		for (PanelModel.BoatView v : m.boats)
		{
			for (Recommend.Row r : v.road.openable())
			{
				final BufferedImage[] image = new BufferedImage[1];
				final Ink ink = paintRow(m, v, r.id(), null, image);
				final float[] at = ink.layout.tops.get(r.id());
				assertNotNull(r.name, at);
				final float zoom = 1.5f;
				final int rowTop = Math.round(at[0] * zoom);
				final int bottom = Math.round((at[0] + at[1]) * zoom);
				int first = -1;
				int amberRows = 0;
				for (int y = 0; y < image[0].getHeight(); y++)
				{
					if (amber(image[0].getRGB(1, y)))
					{
						first = first < 0 ? y : first;
						amberRows += y >= rowTop && y <= bottom ? 1 : 0;
					}
				}
				assertTrue(r.name + ": the frame's top " + first + " is at or above the row's top " + rowTop, first >= 0
					&& first <= rowTop + 1);
				assertTrue(r.name + ": and not far above it", first >= rowTop - 3);
				assertTrue(r.name + ": the left edge runs unbroken from the row's top to the foot of the details: " + amberRows
					+ " of " + (bottom - rowTop), amberRows >= (bottom - rowTop) * 0.9);
				// The head stays on the panel's ground (nothing painted), the details lie on their darker block.
				assertEquals(r.name + ": the head has no block", 0, new Color(image[0].getRGB(8, rowTop + 4), true).getAlpha());
				// (a short line on two lines makes the row taller, so the block is looked for near the details' foot)
				final int details = Math.round((at[0] + at[1] - 3f) * zoom);
				assertEquals(r.name + ": the details have their block", 255, new Color(image[0].getRGB(8, details), true).getAlpha());
			}
		}
	}

	// ---- the key to the dots

	/** Every kind of dot, in the key's order. */
	private static final List<RowDetails.KeyKind> ALL = Arrays.asList(RowDetails.KeyKind.values());

	@Test
	public void theKeyListsExactlyTheKindsOfDotThatAppearInTheFixedOrder()
	{
		final PanelModel m = model(70, 65);
		final Upgrade hull = boat(m, Boat.SLOOP).upgrades.stream().filter(u -> u.tag.equals(Slot.HULL.letter)).findFirst()
			.orElseThrow(AssertionError::new);
		boolean allFive = false;
		boolean sawPartial = false;
		for (int built = 1; built < hull.tiers.size() - 1; built++)
		{
			for (int sailing = 1; sailing <= 99; sailing += 1)
			{
				final Levels levels = new Levels(sailing, 99);
				final Upgrade u = new Upgrade(hull.tag, hull.title, hull.slot, hull.hotspots, hull.tiers.get(built), null, null,
					Upgrade.State.MAX, Collections.<StatDelta.Change>emptyList(), hull.tiers);
				final List<Ladder.Rung> rungs = Ladder.rungs(u, levels);
				final List<RowDetails.KeyKind> kinds = RowDetails.keyKinds(rungs);
				final boolean past = built > 0;
				final boolean locked = rungs.stream().anyMatch(r -> r.kind == Ladder.Kind.LOCKED);
				final long ready = rungs.stream().filter(r -> r.kind == Ladder.Kind.READY).count();
				final List<RowDetails.KeyKind> expected = new ArrayList<>();
				expected.add(RowDetails.KeyKind.BUILT);
				if (ready >= 1)
				{
					expected.add(RowDetails.KeyKind.BEST);
				}
				if (ready >= 2)
				{
					expected.add(RowDetails.KeyKind.ALSO);
				}
				if (locked)
				{
					expected.add(RowDetails.KeyKind.LEVEL);
				}
				if (past)
				{
					expected.add(RowDetails.KeyKind.OLDER);
				}
				assertEquals("built " + built + " at Sailing " + sailing, expected, kinds);
				allFive |= kinds.equals(ALL);
				sawPartial |= kinds.size() < 5;
			}
		}
		assertTrue("some part shows all five kinds (past, built, best, skipped, locked)", allFive);
		assertTrue("and some fewer", sawPartial);

		// A next tier you can build and nothing behind it: only "built now" and "upgrade available".
		final Levels top = new Levels(99, 99);
		final Upgrade first = new Upgrade(hull.tag, hull.title, hull.slot, hull.hotspots, hull.tiers.get(0), hull.tiers.get(1), null,
			Upgrade.State.READY, Collections.<StatDelta.Change>emptyList(), hull.tiers.subList(0, 2));
		assertEquals(Arrays.asList(RowDetails.KeyKind.BUILT, RowDetails.KeyKind.BEST), RowDetails.keyKinds(Ladder.rungs(first, top)));
	}

	@Test
	public void anOpenedRowSaysTheKeysWordsAfterTheTiersAndANoTierPartHasNoKey()
	{
		final PanelModel m = model(70, 65);
		boolean keyed = false;
		boolean none = false;
		for (PanelModel.BoatView v : m.boats)
		{
			for (Recommend.Row r : v.road.openable())
			{
				final List<String> said = paintRow(m, v, r.id(), null, null).spoken;
				final List<String> words = new ArrayList<>();
				for (RowDetails.KeyKind k : ALL)
				{
					words.add(k.words);
				}
				final List<String> heard = new ArrayList<>();
				for (String s : said)
				{
					if (words.contains(s))
					{
						heard.add(s);
					}
				}
				if (r.upgrade != null && r.upgrade.tiers.size() >= 2)
				{
					final List<String> expected = new ArrayList<>();
					for (RowDetails.KeyKind k : RowDetails.keyKinds(Ladder.rungs(r.upgrade, m.levels)))
					{
						expected.add(k.words);
					}
					// The same words may stand in the list's own rows (a tier name, a part): the key's come in order.
					assertTrue(r.name + ": " + heard + " holds " + expected, Collections.indexOfSubList(heard, expected) >= 0);
					keyed = true;
				}
				else
				{
					assertTrue(r.name + ": no dots, no key " + heard, heard.isEmpty());
					none = true;
				}
			}
		}
		assertTrue(keyed);
		assertTrue("a part with no ladder was met", none);
	}

	// ---- the type of the details

	@Test
	public void noTextInAnOpenedRowsDetailsIsUnderTenAndAHalfPixelsFrom150To200PercentButTheTierNamesAndAFitStepDown()
	{
		for (float zoom : new float[]{1.5f, 1.75f, 2f})
		{
			assertTrue(zoom + "", detailsTypeChecked(zoom) > 300);
		}
	}

	/** Checks the type of every opened row at {@code zoom} (a stat's name and the tier names may step down to 9 px); returns how many strings. */
	private int detailsTypeChecked(float zoom)
	{
		final PanelModel m = model(70, 65);
		int checked = 0;
		for (PanelModel.BoatView v : m.boats)
		{
			for (Recommend.Row r : v.road.openable())
			{
				for (int variant = 0; variant < 2; variant++)
				{
					final String litKey = variant == 1 ? r.gatherKey : null;
					final Ink closed = paintRow(m, v, null, null, null, zoom);
					final Ink open = paintRow(m, v, r.id(), litKey, null, zoom);
					final int extra = open.spoken.size() - closed.spoken.size();
					assertTrue(r.name, extra > 0);
					int p = 0;
					while (p < closed.spoken.size() && closed.spoken.get(p).equals(open.spoken.get(p)))
					{
						p++;
					}
					assertEquals(r.name + ": the rest of the list reads the same", closed.spoken.subList(p, closed.spoken.size()),
						open.spoken.subList(p + extra, open.spoken.size()));
					final List<String> ladder = new ArrayList<>();
					if (r.upgrade != null && r.upgrade.tiers.size() >= 2)
					{
						for (Ladder.Rung rung : Ladder.rungs(r.upgrade, m.levels))
						{
							ladder.add("✓ " + rung.part.tier());
							ladder.add(rung.part.tier());
							ladder.add(rung.under);
						}
					}
					for (int i = p; i < p + extra; i++)
					{
						final Font f = open.fonts.get(i);
						final float px = f.getSize2D() * zoom;
						final String s = open.spoken.get(i);
						checked++;
						if (px >= 10.5f - 0.01f || ladder.contains(s))
						{
							assertTrue(r.name + ": \"" + s + "\" at " + px, px >= 9f - 0.01f);
							continue;
						}
						// The only other step down is a stat's name or its figures that do not fit their half of the line.
						assertTrue(r.name + ": \"" + s + "\" is set at " + px + " px", px >= 9f - 0.01f && s.length() > 8);
					}
				}
			}
		}
		return checked;
	}

	/** Whole, inside the page and clear of one another: every opened row, lit or not, at the big text sizes. */
	@Test
	public void anOpenedRowsDetailsAreWholeInsideAndClearOfEachOtherFrom150To200Percent()
	{
		for (Levels levels : new Levels[]{new Levels(70, 65), new Levels(1, 1), new Levels(99, 99)})
		{
			final PanelModel m = model(levels.sailing, levels.construction);
			for (float zoom : new float[]{1.5f, 1.75f, 2f})
			{
				for (PanelModel.BoatView v : m.boats)
				{
					for (Recommend.Row r : v.road.openable())
					{
						for (int variant = 0; variant < 2; variant++)
						{
							final Ink ink = paintRow(m, v, r.id(), variant == 1 ? r.gatherKey : null, null, zoom);
							final String what = levels.sailing + "/" + levels.construction + " at " + zoom + ", " + v.boat.name + ", " + r.name
								+ (variant == 1 ? " lit" : "");
							assertEquals(what, Collections.emptyList(), ink.cut);
							PanelFrameTest.assertInsideAndClear(what, ink);
						}
					}
				}
			}
		}
	}
}
